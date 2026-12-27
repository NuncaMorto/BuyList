use std::collections::{BTreeMap, HashMap, HashSet};
use std::io::Read;
use std::sync::OnceLock;
use std::time::Duration;

use regex::Regex;
use reqwest::blocking::Client;
use reqwest::header::{HeaderMap, HeaderValue, ACCEPT, ACCEPT_LANGUAGE, USER_AGENT};
use reqwest::redirect::Policy;
use scraper::{Html, Selector};
use serde_json::{Map, Value};
use url::Url;

use crate::fetcher::ensure_rustls_provider;
use crate::parser::{is_generic_store_image, unescape_html_entities};
use crate::price::parse_price_to_cents;
use crate::stores::detect_store;
use crate::url_cleaner::normalize_product_url;
use crate::CoreError;

const SEARCH_USER_AGENT: &str = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";
const SEARCH_TIMEOUT_SECS: u64 = 6;
const DETAILS_TIMEOUT_SECS: u64 = 8;
const MAX_RESPONSE_BYTES: usize = 3 * 1024 * 1024;
const MAX_QUERY_CHARS: usize = 120;
const MAX_SPECS_PER_PRODUCT: usize = 16;
const DEFAULT_MAX_PER_STORE: u32 = 8;
const MAX_ALLOWED_PER_STORE: u32 = 16;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum SearchSegment {
    All,
    FashionSports,
    TechHome,
    HealthGrocery,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProductVariantOption {
    pub group: String,
    pub label: String,
    pub available: bool,
    pub price_cents: Option<i64>,
    pub sku_url: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProductSpec {
    pub key: String,
    pub value: String,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct SearchProductHit {
    pub id: String,
    pub title: String,
    pub url: String,
    pub store_name: String,
    pub store_key: String,
    pub brand: Option<String>,
    pub image_url: Option<String>,
    pub price_cents: Option<i64>,
    pub list_price_cents: Option<i64>,
    pub currency: String,
    pub installments_text: Option<String>,
    pub rating: Option<f32>,
    pub review_count: Option<u32>,
    pub available_sizes: Vec<String>,
    pub material_summary: Option<String>,
    pub variants: Vec<ProductVariantOption>,
    pub specs: Vec<ProductSpec>,
    pub category_hint: Option<String>,
    pub needs_detail_fetch: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct StoreSearchStatus {
    pub store_name: String,
    pub store_key: String,
    pub hit_count: u32,
    pub ok: bool,
    pub error_hint: Option<String>,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct MultiStoreSearchResponse {
    pub query: String,
    pub hits: Vec<SearchProductHit>,
    pub store_statuses: Vec<StoreSearchStatus>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProductDetailsResult {
    pub url: String,
    pub brand: Option<String>,
    pub material_summary: Option<String>,
    pub available_sizes: Vec<String>,
    pub variants: Vec<ProductVariantOption>,
    pub specs: Vec<ProductSpec>,
    pub description_snippet: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum VtexApiKind {
    Catalog,
    IntelligentSearch,
}

#[derive(Debug, Clone, Copy)]
struct VtexStoreConfig {
    name: &'static str,
    key: &'static str,
    base_url: &'static str,
    api_kind: VtexApiKind,
    segment: SearchSegment,
}

const VTEX_STORES: &[VtexStoreConfig] = &[
    // FashionSports
    VtexStoreConfig {
        name: "C&A",
        key: "cea",
        base_url: "https://www.cea.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Under Armour",
        key: "under_armour",
        base_url: "https://www.underarmour.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Olympikus",
        key: "olympikus",
        base_url: "https://www.olympikus.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Mizuno",
        key: "mizuno",
        base_url: "https://www.mizuno.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Track&Field",
        key: "track_field",
        base_url: "https://www.tf.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Hering",
        key: "hering",
        base_url: "https://www.hering.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    VtexStoreConfig {
        name: "Reserva",
        key: "reserva",
        base_url: "https://www.usereserva.com",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::FashionSports,
    },
    // TechHome
    VtexStoreConfig {
        name: "Fast Shop",
        key: "fast_shop",
        base_url: "https://site.fastshop.com.br",
        api_kind: VtexApiKind::IntelligentSearch,
        segment: SearchSegment::TechHome,
    },
    VtexStoreConfig {
        name: "Samsung Brasil",
        key: "samsung",
        base_url: "https://shop.samsung.com/br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::TechHome,
    },
    VtexStoreConfig {
        name: "Electrolux",
        key: "electrolux",
        base_url: "https://loja.electrolux.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::TechHome,
    },
    // HealthGrocery
    VtexStoreConfig {
        name: "Drogaria São Paulo",
        key: "drogaria_sp",
        base_url: "https://www.drogariasaopaulo.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::HealthGrocery,
    },
    VtexStoreConfig {
        name: "Pague Menos",
        key: "pague_menos",
        base_url: "https://www.paguemenos.com.br",
        api_kind: VtexApiKind::Catalog,
        segment: SearchSegment::HealthGrocery,
    },
];

#[derive(Debug, Clone, Copy)]
enum SearchProvider {
    Vtex(VtexStoreConfig),
    AmazonBr,
    Buscape,
}

static SEARCH_CLIENT: OnceLock<Client> = OnceLock::new();
static DETAILS_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_DETAILS_CLIENT: OnceLock<Client> = OnceLock::new();

fn build_client(timeout_secs: u64, bypass_proxy: bool) -> Result<Client, CoreError> {
    ensure_rustls_provider();
    let mut headers = HeaderMap::new();
    headers.insert(USER_AGENT, HeaderValue::from_static(SEARCH_USER_AGENT));
    headers.insert(
        ACCEPT,
        HeaderValue::from_static(
            "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8",
        ),
    );
    headers.insert(
        ACCEPT_LANGUAGE,
        HeaderValue::from_static("pt-BR,pt;q=0.9,en-US;q=0.8"),
    );
    let mut builder = Client::builder()
        .timeout(Duration::from_secs(timeout_secs))
        .redirect(Policy::limited(6))
        .default_headers(headers);
    if bypass_proxy {
        builder = builder.no_proxy();
    }
    builder.build().map_err(|e| CoreError::Network {
        reason: format!("Falha ao inicializar cliente HTTP de busca: {e}"),
    })
}

fn search_client() -> Result<&'static Client, CoreError> {
    if let Some(client) = SEARCH_CLIENT.get() {
        return Ok(client);
    }
    let built = build_client(SEARCH_TIMEOUT_SECS, false)?;
    let _ = SEARCH_CLIENT.set(built);
    Ok(SEARCH_CLIENT.get().expect("SEARCH_CLIENT initialized"))
}

fn details_client(bypass_proxy: bool) -> Result<&'static Client, CoreError> {
    let cell = if bypass_proxy {
        &LOOPBACK_DETAILS_CLIENT
    } else {
        &DETAILS_CLIENT
    };
    if let Some(client) = cell.get() {
        return Ok(client);
    }
    let built = build_client(DETAILS_TIMEOUT_SECS, bypass_proxy)?;
    let _ = cell.set(built);
    Ok(cell.get().expect("DETAILS_CLIENT initialized"))
}

fn is_loopback_url(url_str: &str) -> bool {
    Url::parse(url_str)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .is_some_and(|h| h == "127.0.0.1" || h == "localhost" || h == "[::1]" || h == "::1")
}

fn read_body_limited(response: reqwest::blocking::Response) -> Result<String, CoreError> {
    let mut buf = Vec::with_capacity(32 * 1024);
    let mut limited = response.take((MAX_RESPONSE_BYTES + 1) as u64);
    limited.read_to_end(&mut buf).map_err(|e| CoreError::Network {
        reason: format!("Erro ao ler resposta HTTP: {e}"),
    })?;
    if buf.len() > MAX_RESPONSE_BYTES {
        buf.truncate(MAX_RESPONSE_BYTES);
    }
    Ok(String::from_utf8_lossy(&buf).into_owned())
}

fn fetch_text(client: &Client, url: &str, accept_json: bool) -> Result<String, CoreError> {
    let mut req = client.get(url);
    if accept_json {
        req = req.header(ACCEPT, "application/json, text/plain, */*");
    }
    let resp = req.send().map_err(|e| CoreError::Network {
        reason: friendly_reqwest_error(&e),
    })?;
    let status = resp.status();
    if !status.is_success() {
        return Err(CoreError::Network {
            reason: format!("HTTP {}", status.as_u16()),
        });
    }
    read_body_limited(resp)
}

fn friendly_reqwest_error(err: &reqwest::Error) -> String {
    if err.is_timeout() {
        "Tempo esgotado".to_string()
    } else if err.is_connect() {
        "Falha de conexão".to_string()
    } else {
        "Erro de rede".to_string()
    }
}

fn percent_encode_query(input: &str) -> String {
    let mut out = String::with_capacity(input.len() * 2);
    for byte in input.as_bytes() {
        match *byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(*byte as char);
            }
            _ => {
                out.push('%');
                out.push(hex_upper(byte >> 4));
                out.push(hex_upper(byte & 0x0f));
            }
        }
    }
    out
}

fn hex_upper(nibble: u8) -> char {
    match nibble {
        0..=9 => (b'0' + nibble) as char,
        10..=15 => (b'A' + (nibble - 10)) as char,
        _ => '0',
    }
}

pub fn validate_search_query(raw_query: &str) -> Result<String, CoreError> {
    let trimmed: String = raw_query.split_whitespace().collect::<Vec<_>>().join(" ");
    if trimmed.is_empty() {
        return Err(CoreError::InvalidInput {
            reason: "Digite um termo para pesquisar".to_string(),
        });
    }
    if trimmed.chars().count() > MAX_QUERY_CHARS {
        return Err(CoreError::InvalidInput {
            reason: format!("A busca deve ter no máximo {MAX_QUERY_CHARS} caracteres"),
        });
    }
    Ok(trimmed)
}

fn clamp_max_per_store(max_per_store: u32) -> usize {
    if max_per_store == 0 {
        DEFAULT_MAX_PER_STORE as usize
    } else {
        max_per_store.clamp(1, MAX_ALLOWED_PER_STORE) as usize
    }
}

fn strip_bidi_controls(input: &str) -> String {
    input
        .chars()
        .filter(|c| {
            !matches!(
                *c,
                '\u{200b}' | '\u{200c}' | '\u{200d}' | '\u{200e}' | '\u{200f}' | '\u{feff}'
                    | '\u{202a}'..='\u{202e}'
                    | '\u{2066}'..='\u{2069}'
            )
        })
        .collect()
}

fn script_style_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?is)<(?:script|style)[^>]*>.*?</(?:script|style)>")
            .expect("valid script/style regex")
    })
}

fn block_break_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)<(?:br\s*/?|/p|/div|/li|/tr|/h[1-6])>")
            .expect("valid block break regex")
    })
}

fn html_tag_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r"(?s)<[^>]+>").expect("valid html tag regex"))
}

fn sanitize_text(raw: &str) -> String {
    let without_blocks = script_style_regex().replace_all(raw, " ");
    let with_breaks = block_break_regex().replace_all(&without_blocks, " ");
    let stripped = html_tag_regex().replace_all(&with_breaks, "");
    let unescaped = unescape_html_entities(&stripped);
    let cleaned = strip_bidi_controls(&unescaped);
    cleaned.split_whitespace().collect::<Vec<_>>().join(" ")
}

fn truncate_chars(s: &str, max_chars: usize) -> String {
    if s.chars().count() <= max_chars {
        return s.to_string();
    }
    let mut out: String = s.chars().take(max_chars.saturating_sub(1)).collect();
    if let Some(last_space) = out.rfind(' ') {
        if last_space > max_chars / 2 {
            out.truncate(last_space);
        }
    }
    out.push('…');
    out
}

fn normalize_colon_spacing(input: &str) -> String {
    let chars: Vec<char> = input.chars().collect();
    if chars.len() < 3 {
        return input.to_string();
    }
    let mut out = String::with_capacity(input.len() + 8);
    let mut word_start = 0usize;
    for i in 0..chars.len() {
        let ch = chars[i];
        out.push(ch);
        if ch.is_whitespace() || matches!(ch, ',' | ';' | '(' | '[' | '{' | '|' | '/') {
            word_start = i + 1;
            continue;
        }
        if ch == ':' && i > 0 && i + 1 < chars.len() {
            let prev = chars[i - 1];
            let next = chars[i + 1];
            // Only insert a space when preceded by a letter and followed by a letter/digit
            // (so URLs like "https://", times like "10:30", and ratios like "16:9" stay intact).
            if prev.is_alphabetic() && next.is_alphanumeric() {
                let before_word: String = chars[word_start..i].iter().collect();
                let before_lower = before_word.to_ascii_lowercase();
                if !matches!(before_lower.as_str(), "http" | "https" | "ftp" | "mailto" | "data") {
                    out.push(' ');
                }
            }
        }
    }
    out
}

fn capitalize_if_all_lowercase(title: &str) -> String {
    let has_alpha = title.chars().any(|c| c.is_alphabetic());
    let has_upper = title.chars().any(|c| c.is_uppercase());
    if !has_alpha || has_upper {
        return title.to_string();
    }
    let mut out = String::with_capacity(title.len());
    let mut capitalized = false;
    for ch in title.chars() {
        if !capitalized && ch.is_alphabetic() {
            for up in ch.to_uppercase() {
                out.push(up);
            }
            capitalized = true;
        } else {
            out.push(ch);
        }
    }
    out
}

fn is_placeholder_image_url(url: &str) -> bool {
    let lower = url.trim().to_ascii_lowercase();
    if lower.is_empty() || lower.starts_with("data:") {
        return true;
    }
    let placeholders = [
        "grey-pixel",
        "gray-pixel",
        "transparent-pixel",
        "sprite",
        "1x1.",
    ];
    placeholders.iter().any(|p| lower.contains(p))
}

fn srcset_entry_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)(https?://\S+|//\S+)(?:\s+(\d+(?:\.\d+)?[xw]))?")
            .expect("valid srcset entry regex")
    })
}

fn parse_best_srcset_url(base_url: &str, srcset: &str, store_key: &str) -> Option<String> {
    let mut best: Option<(u8, f32, String)> = None;
    let parsed_entries: Vec<(String, String)> = {
        let matches: Vec<_> = srcset_entry_regex().captures_iter(srcset).collect();
        if !matches.is_empty() {
            matches
                .into_iter()
                .filter_map(|caps| {
                    let raw = caps.get(1)?.as_str().trim_end_matches(',');
                    let desc = caps.get(2).map(|m| m.as_str()).unwrap_or("1x");
                    Some((raw.to_string(), desc.to_string()))
                })
                .collect()
        } else {
            srcset
                .split(',')
                .filter_map(|candidate| {
                    let mut parts = candidate.split_whitespace();
                    let raw = parts.next()?.trim_end_matches(',');
                    let desc = parts.next().unwrap_or("1x");
                    Some((raw.to_string(), desc.to_string()))
                })
                .collect()
        }
    };
    for (raw_url, descriptor_raw) in parsed_entries {
        if is_placeholder_image_url(&raw_url) {
            continue;
        }
        let Some(resolved) = resolve_product_image(base_url, &raw_url, store_key) else {
            continue;
        };
        let descriptor = descriptor_raw.trim().trim_end_matches(',').to_ascii_lowercase();
        let (rank, score) = if let Some(num) = descriptor.strip_suffix('x') {
            let density = num.parse::<f32>().unwrap_or(1.0);
            if (1.5..=2.5).contains(&density) {
                (3u8, density)
            } else if (1.0..1.5).contains(&density) {
                (2u8, density)
            } else {
                (1u8, density)
            }
        } else if let Some(num) = descriptor.strip_suffix('w') {
            let width = num.parse::<f32>().unwrap_or(0.0);
            // Prefer crisp thumbnail widths around 320..=800 without picking tiny icons
            if (320.0..=800.0).contains(&width) {
                (3u8, width)
            } else {
                (1u8, width)
            }
        } else {
            (2u8, 1.0)
        };
        let replace = best
            .as_ref()
            .is_none_or(|(br, bs, _)| rank > *br || (rank == *br && score > *bs));
        if replace {
            best = Some((rank, score, resolved));
        }
    }
    best.map(|(_, _, url)| url)
}

fn upgrade_and_resolve_url(base_url: &str, raw: &str) -> Option<String> {
    let unescaped = unescape_html_entities(raw);
    let trimmed = unescaped.trim();
    if trimmed.is_empty() || trimmed.starts_with("data:") {
        return None;
    }
    let mut parsed = if trimmed.starts_with("//") {
        Url::parse(&format!("https:{trimmed}")).ok()?
    } else if let Ok(base) = Url::parse(base_url) {
        base.join(trimmed).ok()?
    } else {
        Url::parse(trimmed).ok()?
    };
    let is_loopback = parsed
        .host_str()
        .map(|h| h.to_ascii_lowercase())
        .is_some_and(|h| h == "127.0.0.1" || h == "localhost" || h == "[::1]" || h == "::1");
    if parsed.scheme() == "http" && !is_loopback {
        let _ = parsed.set_scheme("https");
    }
    match parsed.scheme() {
        "http" | "https" => Some(parsed.to_string()),
        _ => None,
    }
}

fn resolve_product_image(base_url: &str, raw: &str, store_key: &str) -> Option<String> {
    if is_placeholder_image_url(raw) {
        return None;
    }
    let resolved = upgrade_and_resolve_url(base_url, raw)?;
    if is_placeholder_image_url(&resolved) || is_generic_store_image(&resolved, store_key) {
        return None;
    }
    Some(resolved)
}

fn fold_accents_lower(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for ch in input.chars() {
        match ch {
            'á' | 'à' | 'ã' | 'â' | 'ä' | 'Á' | 'À' | 'Ã' | 'Â' | 'Ä' => out.push('a'),
            'é' | 'è' | 'ê' | 'ë' | 'É' | 'È' | 'Ê' | 'Ë' => out.push('e'),
            'í' | 'ì' | 'î' | 'ï' | 'Í' | 'Ì' | 'Î' | 'Ï' => out.push('i'),
            'ó' | 'ò' | 'õ' | 'ô' | 'ö' | 'Ó' | 'Ò' | 'Õ' | 'Ô' | 'Ö' => out.push('o'),
            'ú' | 'ù' | 'û' | 'ü' | 'Ú' | 'Ù' | 'Û' | 'Ü' => out.push('u'),
            'ç' | 'Ç' => out.push('c'),
            'ñ' | 'Ñ' => out.push('n'),
            c => {
                for lc in c.to_lowercase() {
                    out.push(lc);
                }
            }
        }
    }
    out
}

fn slugify_store_key(name: &str) -> String {
    let folded = fold_accents_lower(name);
    let mut key = String::new();
    let mut last_underscore = false;
    for ch in folded.chars() {
        if ch.is_ascii_alphanumeric() {
            key.push(ch);
            last_underscore = false;
        } else if !last_underscore && !key.is_empty() {
            key.push('_');
            last_underscore = true;
        }
    }
    let trimmed = key.trim_matches('_');
    if trimmed.is_empty() {
        "buscape".to_string()
    } else {
        trimmed.to_string()
    }
}

fn format_brl_cents(cents: i64) -> String {
    let reais = cents / 100;
    let rem = (cents % 100).abs();
    let reais_str = reais.to_string();
    let mut with_sep = String::new();
    for (idx, ch) in reais_str.chars().rev().enumerate() {
        if idx > 0 && idx % 3 == 0 && ch != '-' {
            with_sep.push('.');
        }
        with_sep.push(ch);
    }
    let reais_fmt: String = with_sep.chars().rev().collect();
    format!("R$ {reais_fmt},{rem:02}")
}

fn money_f64_to_cents(val: f64) -> Option<i64> {
    if !val.is_finite() || val <= 0.0 || val > 50_000_000.0 {
        return None;
    }
    let cents = (val * 100.0).round() as i64;
    if cents > 0 {
        Some(cents)
    } else {
        None
    }
}

fn json_value_to_cents(val: &Value) -> Option<i64> {
    match val {
        Value::Number(n) => n.as_f64().and_then(money_f64_to_cents),
        Value::String(s) => parse_price_to_cents(s),
        _ => None,
    }
}

fn json_value_to_clean_string(val: &Value) -> Option<String> {
    match val {
        Value::String(s) => {
            let clean = sanitize_text(s);
            if clean.is_empty() {
                None
            } else {
                Some(clean)
            }
        }
        Value::Number(n) => Some(n.to_string()),
        Value::Bool(b) => Some(if *b { "Sim".to_string() } else { "Não".to_string() }),
        Value::Array(arr) => {
            let parts: Vec<String> = arr
                .iter()
                .filter_map(|item| match item {
                    Value::String(s) => {
                        let c = sanitize_text(s);
                        if c.is_empty() {
                            None
                        } else {
                            Some(c)
                        }
                    }
                    Value::Number(n) => Some(n.to_string()),
                    _ => None,
                })
                .collect();
            if parts.is_empty() {
                None
            } else {
                Some(parts.join(", "))
            }
        }
        _ => None,
    }
}

fn get_ci<'a>(map: &'a Map<String, Value>, key: &str) -> Option<&'a Value> {
    if let Some(exact) = map.get(key) {
        return Some(exact);
    }
    let mut fallback: Option<&'a Value> = None;
    for (k, v) in map {
        if k.eq_ignore_ascii_case(key) {
            let non_empty = match v {
                Value::Null => false,
                Value::String(s) => !s.trim().is_empty(),
                Value::Array(a) => !a.is_empty(),
                _ => true,
            };
            if non_empty {
                return Some(v);
            }
            if fallback.is_none() {
                fallback = Some(v);
            }
        }
    }
    fallback
}

fn get_string_ci(map: &Map<String, Value>, key: &str) -> Option<String> {
    get_ci(map, key).and_then(json_value_to_clean_string)
}

fn get_f64_ci(map: &Map<String, Value>, key: &str) -> Option<f64> {
    match get_ci(map, key)? {
        Value::Number(n) => n.as_f64(),
        Value::String(s) => s.trim().replace(',', ".").parse::<f64>().ok(),
        _ => None,
    }
}

fn get_bool_ci(map: &Map<String, Value>, key: &str) -> Option<bool> {
    match get_ci(map, key)? {
        Value::Bool(b) => Some(*b),
        Value::String(s) => match s.trim().to_ascii_lowercase().as_str() {
            "true" | "1" | "sim" | "yes" => Some(true),
            "false" | "0" | "nao" | "não" | "no" => Some(false),
            _ => None,
        },
        Value::Number(n) => n.as_i64().map(|v| v != 0),
        _ => None,
    }
}

fn is_antibot_html(html: &str) -> bool {
    let lower = html.to_ascii_lowercase();
    let markers = [
        "validatecaptcha",
        "opfcaptcha",
        "errors/validatecaptcha",
        "digite os caracteres que você vê abaixo",
        "digite os caracteres que voce ve abaixo",
        "enter the characters you see below",
        "sorry, we just need to make sure you're not a robot",
        "automated access to amazon data",
        "cf-challenge-running",
        "attention required! | cloudflare",
        "verify you are human",
        "verifique que você é humano",
        "verifique que voce e humano",
        "access to this page has been denied",
    ];
    if markers.iter().any(|m| lower.contains(m)) {
        return true;
    }
    if lower.len() < 12_000 && lower.contains("<title>robot check</title>") {
        return true;
    }
    if lower.len() < 12_000 && lower.contains("<title>just a moment...</title>") {
        return true;
    }
    false
}

fn canonicalize_variant_group(raw: &str) -> String {
    let clean = sanitize_text(raw);
    let folded = fold_accents_lower(&clean);
    match folded.as_str() {
        "tamanho" | "tamanhos" | "size" | "sizes" | "numeracao" | "numero" | "tam" => {
            "Tamanho".to_string()
        }
        "cor" | "cores" | "color" | "colors" | "colour" | "tonalidade" => "Cor".to_string(),
        "voltagem" | "tensao" | "voltage" | "volts" => "Voltagem".to_string(),
        "armazenamento" | "memoria interna" | "capacidade interna" | "storage" => {
            "Armazenamento".to_string()
        }
        "sabor" | "sabores" | "flavor" => "Sabor".to_string(),
        "peso" | "conteudo" => "Peso".to_string(),
        "modelo" => "Modelo".to_string(),
        _ => clean,
    }
}

fn size_sort_key(label: &str) -> (u8, i32, String) {
    let clean = label.trim();
    let folded = fold_accents_lower(clean).replace([' ', '.'], "");
    let letter_rank = match folded.as_str() {
        "rn" | "recemnascido" => Some(0),
        "pp" | "xs" | "2xs" | "xxs" => Some(1),
        "p" | "s" => Some(2),
        "m" => Some(3),
        "g" | "l" => Some(4),
        "gg" | "xl" => Some(5),
        "xg" | "xgg" | "2xl" | "xxl" => Some(6),
        "eg" | "egg" | "xxg" => Some(7),
        "3xl" | "xxxl" | "xxxg" => Some(8),
        "4xl" => Some(9),
        "g1" => Some(10),
        "g2" => Some(11),
        "g3" => Some(12),
        "g4" => Some(13),
        "u" | "unico" | "tamunico" | "tamanho unico" | "tamanhounico" => Some(20),
        _ => None,
    };
    if let Some(rank) = letter_rank {
        return (0, rank, folded);
    }

    // Numeric / shoe / kids sizes (e.g., "38", "39.5", "40/41", "42 BR")
    let num_token: String = clean
        .chars()
        .skip_while(|c| !c.is_ascii_digit())
        .take_while(|c| c.is_ascii_digit() || *c == '.' || *c == ',')
        .collect();
    if !num_token.is_empty() {
        if let Ok(parsed) = num_token.replace(',', ".").parse::<f32>() {
            let scaled = (parsed * 10.0).round() as i32;
            return (1, scaled, folded);
        }
    }

    (2, 0, folded)
}

fn extract_sorted_available_sizes(variants: &[ProductVariantOption]) -> Vec<String> {
    let mut seen = HashSet::new();
    let mut sizes = Vec::new();
    for v in variants {
        if !v.available {
            continue;
        }
        let group_folded = fold_accents_lower(&v.group);
        if group_folded != "tamanho" && group_folded != "numeracao" {
            continue;
        }
        let label = v.label.trim();
        if label.is_empty() {
            continue;
        }
        let norm = fold_accents_lower(label);
        if seen.insert(norm) {
            sizes.push(label.to_string());
        }
    }
    sizes.sort_by_key(|s| size_sort_key(s));
    sizes
}

fn is_size_variant_group(group: &str) -> bool {
    let g = fold_accents_lower(group);
    matches!(g.as_str(), "tamanho" | "tamanhos" | "size" | "sizes" | "numeracao" | "numero" | "tam")
}

fn sort_variants_in_place(variants: &mut [ProductVariantOption]) {
    let size_indices: Vec<usize> = variants
        .iter()
        .enumerate()
        .filter(|(_, v)| is_size_variant_group(&v.group))
        .map(|(idx, _)| idx)
        .collect();
    if size_indices.len() <= 1 {
        return;
    }
    let mut size_items: Vec<ProductVariantOption> = size_indices
        .iter()
        .map(|&idx| variants[idx].clone())
        .collect();
    size_items.sort_by_key(|v| size_sort_key(&v.label));
    for (idx, item) in size_indices.into_iter().zip(size_items) {
        variants[idx] = item;
    }
}

fn is_junk_spec_key(raw_key: &str) -> bool {
    let folded = fold_accents_lower(raw_key);
    let compact = folded.replace(['_', '-', ' ', '/'], "");
    if compact.is_empty() || raw_key.chars().count() > 48 {
        return true;
    }

    let exact_junk = [
        "idmodelo",
        "piramide",
        "mundo",
        "colecao",
        "collection",
        "clusterhighlights",
        "skuspecifications",
        "productclusters",
        "searchableclusters",
        "allspecifications",
        "allspecificationsgroups",
        "categoryid",
        "categoriesids",
        "productid",
        "productreference",
        "productreferencecode",
        "linktext",
        "releasedate",
        "metatagdescription",
        "description",
        "descricao",
        "brand",
        "marca",
        "seller",
        "vendedor",
        "asin",
        "ean",
        "gtin",
        "isbn",
        "ncm",
        "sku",
        "ref",
        "refid",
        "referencia",
        "cod",
        "codigo",
        "id",
        "hash",
        "guid",
        "uuid",
        "url",
        "link",
        "html",
        "json",
        "video",
        "imagem",
        "image",
        "banner",
        "badge",
        "selo",
        "flag",
        "tag",
        "filtro",
        "breadcrumb",
        "seo",
        "departamento",
        "department",
        "secao",
        "subsecao",
        "subcategoria",
        "hierarquia",
        "categoria",
        "linha",
        "sublinha",
        "fornecedor",
        "erp",
        "status",
        "ativo",
        "visivel",
        "destaque",
        "vitrine",
        "ordem",
        "ordenacao",
        "prioridade",
        "campanha",
        "promocao",
        "sort",
        "index",
        "internal",
        "aviso",
        "legal",
        "sac",
        "copyright",
        "rankingdemaisvendidos",
        "avaliacoesdeclientes",
        "datateste",
        "tamanhomanual",
        "tabelademedidas",
        "guiademedidas",
        "provadorvirtual",
        "tamanhosecores",
        "grupo",
    ];
    if exact_junk.contains(&compact.as_str()) {
        return true;
    }

    let junk_substrings = [
        "idmodelo",
        "cluster",
        "skuspec",
        "piramide",
        "mundovtex",
        "breadcrumb",
        "metatag",
        "provador",
        "tabelademedida",
        "guiademedida",
        "erp",
        "internal",
        "ranking de mais vendidos",
        "avaliacoes de clientes",
        "data de disponibilidade",
        "video ",
        "banner ",
        "selo ",
        "flag ",
        "filtro ",
        "codigo ",
        "id ",
    ];
    if junk_substrings.iter().any(|sub| folded.contains(sub) || compact.contains(sub)) {
        return true;
    }
    let raw_compact: String = raw_key
        .chars()
        .filter(|c| !matches!(c, '_' | '-' | ' ' | '/'))
        .collect();
    let raw_bytes = raw_compact.as_bytes();
    if raw_bytes.len() > 2
        && raw_bytes[0].eq_ignore_ascii_case(&b'i')
        && raw_bytes[1].eq_ignore_ascii_case(&b'd')
        && raw_bytes[2].is_ascii_uppercase()
    {
        return true;
    }
    if folded.starts_with("id_") || folded.ends_with("_id") || folded.starts_with("cod_") {
        return true;
    }
    false
}

fn spec_priority(key: &str) -> u8 {
    let f = fold_accents_lower(key);
    if f.contains("material") || f.contains("composicao") || f.contains("tecido") {
        0
    } else if f == "cor" || f.contains("cor predominante") || f.contains("color") {
        1
    } else if f.contains("voltagem") || f.contains("tensao") {
        2
    } else if f.contains("memoria ram") || f == "ram" {
        3
    } else if f.contains("armazenamento") || f.contains("memoria interna") {
        4
    } else if f.contains("tela") || f.contains("display") || f.contains("polegada") {
        5
    } else if f.contains("capacidade") || f.contains("potencia") {
        6
    } else if f.contains("principio ativo") || f.contains("dosagem") {
        7
    } else if f.contains("modelagem") || f.contains("ajuste") || f.contains("corte") {
        8
    } else if f.contains("genero") || f.contains("publico") {
        9
    } else if f.contains("tecnologia") || f.contains("indicado para") || f.contains("atividade") {
        10
    } else if f.contains("peso") || f.contains("dimens") || f.contains("conteudo") {
        11
    } else if f.contains("garantia") || f.contains("origem") {
        12
    } else if f.contains("bluetooth") || f.contains("conectividade") || f.contains("bateria") {
        13
    } else {
        20
    }
}

fn push_spec_if_valid(
    specs: &mut Vec<ProductSpec>,
    seen_keys: &mut HashSet<String>,
    raw_key: &str,
    raw_val: &str,
) {
    let key = sanitize_text(raw_key).trim_matches([':', '-', '•', ' ']).to_string();
    let val = normalize_colon_spacing(&sanitize_text(raw_val))
        .trim_matches([':', ' '])
        .to_string();
    if key.is_empty() || val.is_empty() || is_junk_spec_key(&key) {
        return;
    }
    let val_lower = val.to_ascii_lowercase();
    if val_lower.starts_with("http://")
        || val_lower.starts_with("https://")
        || val_lower.starts_with('{')
        || val_lower.starts_with('[')
        || val_lower == "null"
        || val_lower == "undefined"
        || val_lower == "n/a"
    {
        return;
    }
    let key_norm = fold_accents_lower(&key);
    if !seen_keys.insert(key_norm) {
        return;
    }
    specs.push(ProductSpec {
        key: truncate_chars(&key, 48),
        value: truncate_chars(&val, 160),
    });
}

fn finalize_specs(mut specs: Vec<ProductSpec>) -> Vec<ProductSpec> {
    specs.sort_by_key(|s| (spec_priority(&s.key), fold_accents_lower(&s.key)));
    specs.truncate(MAX_SPECS_PER_PRODUCT);
    specs
}

fn extract_material_summary(specs: &[ProductSpec]) -> Option<String> {
    let priority_keys = [
        "composicao",
        "composicao do tecido",
        "material",
        "material principal",
        "tecido",
    ];
    for target in priority_keys {
        if let Some(spec) = specs.iter().find(|s| fold_accents_lower(&s.key) == target) {
            return Some(truncate_chars(&normalize_colon_spacing(&spec.value), 120));
        }
    }
    specs
        .iter()
        .find(|s| {
            let f = fold_accents_lower(&s.key);
            f.contains("composicao") || f.contains("material") || f.contains("tecido")
        })
        .map(|s| truncate_chars(&normalize_colon_spacing(&s.value), 120))
}

fn format_vtex_installments(offer: &Map<String, Value>) -> Option<String> {
    let installments = get_ci(offer, "Installments")?.as_array()?;
    let mut best_no_interest: Option<(u32, i64)> = None;
    let mut best_any: Option<(u32, i64)> = None;

    for item in installments {
        let Some(obj) = item.as_object() else {
            continue;
        };
        let count = get_f64_ci(obj, "NumberOfInstallments")
            .map(|v| v.round() as u32)
            .unwrap_or(0);
        if count < 2 {
            continue;
        }
        let val_cents = get_ci(obj, "Value").and_then(json_value_to_cents);
        let Some(val_cents) = val_cents else {
            continue;
        };
        let interest_rate = get_f64_ci(obj, "InterestRate").unwrap_or(0.0);
        if interest_rate <= 0.0001 {
            if best_no_interest.is_none_or(|(c, _)| count > c) {
                best_no_interest = Some((count, val_cents));
            }
        }
        if best_any.is_none_or(|(c, _)| count > c) {
            best_any = Some((count, val_cents));
        }
    }

    if let Some((count, val_cents)) = best_no_interest {
        Some(format!("{count}x de {} sem juros", format_brl_cents(val_cents)))
    } else if let Some((count, val_cents)) = best_any {
        Some(format!("{count}x de {}", format_brl_cents(val_cents)))
    } else {
        None
    }
}

fn extract_vtex_specs(product: &Map<String, Value>) -> Vec<ProductSpec> {
    let mut specs = Vec::new();
    let mut seen_keys = HashSet::new();

    // 1. Intelligent Search `properties` array
    if let Some(Value::Array(props)) = get_ci(product, "properties") {
        for prop in props {
            if let Some(obj) = prop.as_object() {
                if let (Some(k), Some(v)) = (
                    get_string_ci(obj, "name"),
                    get_ci(obj, "values").and_then(json_value_to_clean_string),
                ) {
                    push_spec_if_valid(&mut specs, &mut seen_keys, &k, &v);
                }
            }
        }
    }

    // 2. Intelligent Search `specificationGroups`
    if let Some(Value::Array(groups)) = get_ci(product, "specificationGroups") {
        for group in groups {
            if let Some(g_obj) = group.as_object() {
                if let Some(Value::Array(items)) = get_ci(g_obj, "specifications") {
                    for item in items {
                        if let Some(obj) = item.as_object() {
                            if let (Some(k), Some(v)) = (
                                get_string_ci(obj, "name"),
                                get_ci(obj, "values").and_then(json_value_to_clean_string),
                            ) {
                                push_spec_if_valid(&mut specs, &mut seen_keys, &k, &v);
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Catalog API `allSpecifications`
    if let Some(Value::Array(spec_keys)) = get_ci(product, "allSpecifications") {
        for key_val in spec_keys {
            let Some(spec_key) = key_val.as_str() else {
                continue;
            };
            if let Some(raw_val) = get_ci(product, spec_key).and_then(json_value_to_clean_string) {
                push_spec_if_valid(&mut specs, &mut seen_keys, spec_key, &raw_val);
            }
        }
    }

    // 4. Direct useful keys fallback (covers Catalog API items where allSpecifications omits them)
    let fallback_keys = [
        "Material",
        "Composição",
        "Composicao",
        "Tecido",
        "Cor",
        "Modelagem",
        "Gênero",
        "Genero",
        "Tecnologia",
        "Indicado para",
        "Voltagem",
        "Tensão",
        "Memória RAM",
        "Armazenamento",
        "Tela",
        "Capacidade",
        "Potência",
        "Princípio Ativo",
        "Peso",
        "Dimensões",
        "Garantia",
    ];
    for key in fallback_keys {
        if let Some(raw_val) = get_ci(product, key).and_then(json_value_to_clean_string) {
            push_spec_if_valid(&mut specs, &mut seen_keys, key, &raw_val);
        }
    }

    finalize_specs(specs)
}

fn extract_vtex_category_hint(product: &Map<String, Value>) -> Option<String> {
    let categories = get_ci(product, "categories")?.as_array()?;
    let first = categories.first()?.as_str()?;
    let segments: Vec<&str> = first
        .split('/')
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .collect();
    segments.last().map(|s| sanitize_text(s)).filter(|s| !s.is_empty())
}

fn sku_offer_info(sku: &Map<String, Value>) -> (bool, Option<i64>, Option<i64>, Option<String>) {
    let Some(Value::Array(sellers)) = get_ci(sku, "sellers") else {
        return (false, None, None, None);
    };

    let mut best_available: Option<(i64, Option<i64>, Option<String>)> = None;
    let mut best_any: Option<(i64, Option<i64>, Option<String>)> = None;

    for seller in sellers {
        let Some(s_obj) = seller.as_object() else {
            continue;
        };
        let Some(offer) = get_ci(s_obj, "commertialOffer").and_then(|v| v.as_object()) else {
            continue;
        };
        let qty = get_f64_ci(offer, "AvailableQuantity").unwrap_or(0.0);
        let is_avail_flag = get_bool_ci(offer, "IsAvailable");
        let available = qty > 0.0 || is_avail_flag == Some(true);

        let price_cents = get_ci(offer, "Price")
            .and_then(json_value_to_cents)
            .or_else(|| get_ci(offer, "spotPrice").and_then(json_value_to_cents))
            .or_else(|| get_ci(offer, "PriceWithoutDiscount").and_then(json_value_to_cents));
        let raw_list_price = get_ci(offer, "ListPrice").and_then(json_value_to_cents);
        let list_price_cents = match (price_cents, raw_list_price) {
            (Some(p), Some(lp)) if lp > p => Some(lp),
            _ => None,
        };
        let installments = format_vtex_installments(offer);

        if let Some(p) = price_cents {
            if available && best_available.as_ref().is_none_or(|(bp, _, _)| p < *bp) {
                best_available = Some((p, list_price_cents, installments.clone()));
            }
            if best_any.as_ref().is_none_or(|(bp, _, _)| p < *bp) {
                best_any = Some((p, list_price_cents, installments));
            }
        }
    }

    if let Some((p, lp, inst)) = best_available {
        (true, Some(p), lp, inst)
    } else if let Some((p, lp, inst)) = best_any {
        (false, Some(p), lp, inst)
    } else {
        (false, None, None, None)
    }
}

fn extract_sku_variations(sku: &Map<String, Value>) -> Vec<(String, String)> {
    let mut pairs = Vec::new();
    let Some(Value::Array(variations)) = get_ci(sku, "variations") else {
        return pairs;
    };
    for var in variations {
        match var {
            // Catalog API: "variations": ["Tamanho", "Cor"], values live at sku["Tamanho"] = ["M"]
            Value::String(name) => {
                let group = canonicalize_variant_group(name);
                if group.is_empty() {
                    continue;
                }
                if let Some(val_str) = get_ci(sku, name).and_then(json_value_to_clean_string) {
                    if !val_str.is_empty() && val_str.chars().count() <= 48 {
                        pairs.push((group, val_str));
                    }
                }
            }
            // Intelligent Search: "variations": [{"name": "Tamanho", "values": ["M"]}]
            Value::Object(obj) => {
                if let (Some(name), Some(val_str)) = (
                    get_string_ci(obj, "name"),
                    get_ci(obj, "values").and_then(json_value_to_clean_string),
                ) {
                    let group = canonicalize_variant_group(&name);
                    if !group.is_empty() && !val_str.is_empty() && val_str.chars().count() <= 48 {
                        pairs.push((group, val_str));
                    }
                }
            }
            _ => {}
        }
    }
    pairs
}

fn parse_vtex_product(
    product: &Map<String, Value>,
    store: VtexStoreConfig,
) -> Option<SearchProductHit> {
    let title = get_string_ci(product, "productName")
        .or_else(|| get_string_ci(product, "productTitle"))?;
    if title.is_empty() {
        return None;
    }
    let title = capitalize_if_all_lowercase(&title);

    let raw_link = get_string_ci(product, "link")
        .or_else(|| {
            get_string_ci(product, "linkText").map(|slug| format!("/{slug}/p"))
        })?;
    let url = if raw_link.starts_with('/') && !raw_link.starts_with("//") {
        let base_path = Url::parse(store.base_url)
            .ok()
            .map(|u| u.path().trim_end_matches('/').to_string())
            .unwrap_or_default();
        if !base_path.is_empty() && !raw_link.starts_with(&format!("{base_path}/")) {
            let joined = format!("{}{raw_link}", store.base_url.trim_end_matches('/'));
            upgrade_and_resolve_url(store.base_url, &joined)?
        } else {
            upgrade_and_resolve_url(store.base_url, &raw_link)?
        }
    } else {
        upgrade_and_resolve_url(store.base_url, &raw_link)?
    };
    let normalized_url = normalize_product_url(&url).unwrap_or(url);

    let product_id = get_string_ci(product, "productId")
        .unwrap_or_else(|| normalized_url.clone());
    let brand = get_string_ci(product, "brand").filter(|b| !b.eq_ignore_ascii_case("null"));
    let category_hint = extract_vtex_category_hint(product);
    let specs = extract_vtex_specs(product);
    let material_summary = extract_material_summary(&specs);

    let mut chosen_price: Option<(i64, Option<i64>, Option<String>)> = None;
    let mut chosen_available_price: Option<(i64, Option<i64>, Option<String>)> = None;
    let mut first_sku_image: Option<String> = None;
    let mut first_avail_image: Option<String> = None;

    let mut variant_order: Vec<(String, String)> = Vec::new();
    let mut variant_map: HashMap<(String, String), ProductVariantOption> = HashMap::new();

    if let Some(Value::Array(items)) = get_ci(product, "items") {
        for item in items {
            let Some(sku) = item.as_object() else {
                continue;
            };
            let (available, price_cents, list_price_cents, installments) = sku_offer_info(sku);

            let sku_image = get_ci(sku, "images")
                .and_then(|v| v.as_array())
                .and_then(|arr| arr.first())
                .and_then(|img| img.as_object())
                .and_then(|img| get_string_ci(img, "imageUrl"))
                .and_then(|raw_img| resolve_product_image(store.base_url, &raw_img, store.key));

            if first_sku_image.is_none() {
                first_sku_image = sku_image.clone();
            }
            if available && first_avail_image.is_none() {
                first_avail_image = sku_image.clone();
            }

            if let Some(p) = price_cents {
                if chosen_price.is_none() {
                    chosen_price = Some((p, list_price_cents, installments.clone()));
                }
                if available && chosen_available_price.as_ref().is_none_or(|(bp, _, _)| p < *bp) {
                    chosen_available_price = Some((p, list_price_cents, installments.clone()));
                }
            }

            let sku_url = get_string_ci(sku, "link")
                .and_then(|l| upgrade_and_resolve_url(store.base_url, &l));

            for (group, label) in extract_sku_variations(sku) {
                let key = (fold_accents_lower(&group), fold_accents_lower(&label));
                if let Some(existing) = variant_map.get_mut(&key) {
                    let was_available = existing.available;
                    if available {
                        existing.available = true;
                    }
                    if let Some(p) = price_cents {
                        if existing
                            .price_cents
                            .is_none_or(|ep| (available && !was_available) || p < ep)
                        {
                            existing.price_cents = Some(p);
                        }
                    }
                    if existing.sku_url.is_none() {
                        existing.sku_url = sku_url.clone();
                    }
                } else {
                    variant_order.push(key.clone());
                    variant_map.insert(
                        key,
                        ProductVariantOption {
                            group,
                            label,
                            available,
                            price_cents,
                            sku_url: sku_url.clone(),
                        },
                    );
                }
            }
        }
    }

    let (price_cents, list_price_cents, installments_text) = match chosen_available_price.or(chosen_price) {
        Some((p, lp, inst)) => (Some(p), lp, inst),
        None => (None, None, None),
    };

    let image_url = first_avail_image.or(first_sku_image);

    let mut variants: Vec<ProductVariantOption> = variant_order
        .into_iter()
        .filter_map(|k| variant_map.remove(&k))
        .collect();
    sort_variants_in_place(&mut variants);
    let available_sizes = extract_sorted_available_sizes(&variants);

    Some(SearchProductHit {
        id: format!("{}:{product_id}", store.key),
        title,
        url: normalized_url,
        store_name: store.name.to_string(),
        store_key: store.key.to_string(),
        brand,
        image_url,
        price_cents,
        list_price_cents,
        currency: "BRL".to_string(),
        installments_text,
        rating: None,
        review_count: None,
        available_sizes,
        material_summary,
        variants,
        specs,
        category_hint,
        needs_detail_fetch: false,
    })
}

#[cfg(test)]
pub(crate) fn parse_vtex_json(
    json_str: &str,
    store_name: &'static str,
    store_key: &'static str,
    base_url: &'static str,
    is_intelligent_search: bool,
    max_items: usize,
) -> Result<Vec<SearchProductHit>, CoreError> {
    let parsed: Value = serde_json::from_str(json_str).map_err(|e| CoreError::Network {
        reason: format!("JSON VTEX inválido: {e}"),
    })?;
    let cfg = VtexStoreConfig {
        name: store_name,
        key: store_key,
        base_url,
        api_kind: if is_intelligent_search {
            VtexApiKind::IntelligentSearch
        } else {
            VtexApiKind::Catalog
        },
        segment: SearchSegment::All,
    };
    parse_vtex_value(&parsed, cfg, max_items)
}

fn parse_vtex_value(
    parsed: &Value,
    store: VtexStoreConfig,
    max_items: usize,
) -> Result<Vec<SearchProductHit>, CoreError> {
    let products: &[Value] = match parsed {
        Value::Array(arr) => arr.as_slice(),
        Value::Object(map) => match get_ci(map, "products") {
            Some(Value::Array(arr)) => arr.as_slice(),
            _ => &[],
        },
        _ => &[],
    };

    let mut hits = Vec::new();
    for item in products {
        if hits.len() >= max_items {
            break;
        }
        if let Some(obj) = item.as_object() {
            if let Some(hit) = parse_vtex_product(obj, store) {
                hits.push(hit);
            }
        }
    }
    Ok(hits)
}

fn search_vtex_store(
    client: &Client,
    store: VtexStoreConfig,
    query: &str,
    max_items: usize,
) -> (StoreSearchStatus, Vec<SearchProductHit>) {
    let encoded = percent_encode_query(query);
    let url = match store.api_kind {
        VtexApiKind::Catalog => {
            let to = max_items.saturating_sub(1);
            format!(
                "{}/api/catalog_system/pub/products/search?ft={encoded}&_from=0&_to={to}",
                store.base_url
            )
        }
        VtexApiKind::IntelligentSearch => {
            format!(
                "{}/api/io/_v/api/intelligent-search/product_search/?query={encoded}&count={max_items}",
                store.base_url
            )
        }
    };

    match fetch_text(client, &url, true) {
        Ok(body) => {
            if body.trim_start().starts_with('<') && is_antibot_html(&body) {
                return (
                    StoreSearchStatus {
                        store_name: store.name.to_string(),
                        store_key: store.key.to_string(),
                        hit_count: 0,
                        ok: false,
                        error_hint: Some("Bloqueio anti-bot".to_string()),
                    },
                    Vec::new(),
                );
            }
            match serde_json::from_str::<Value>(&body)
                .map_err(|_| CoreError::Network {
                    reason: "Resposta JSON inválida".to_string(),
                })
                .and_then(|val| parse_vtex_value(&val, store, max_items))
            {
                Ok(hits) => (
                    StoreSearchStatus {
                        store_name: store.name.to_string(),
                        store_key: store.key.to_string(),
                        hit_count: hits.len() as u32,
                        ok: true,
                        error_hint: None,
                    },
                    hits,
                ),
                Err(e) => (
                    StoreSearchStatus {
                        store_name: store.name.to_string(),
                        store_key: store.key.to_string(),
                        hit_count: 0,
                        ok: false,
                        error_hint: Some(match e {
                            CoreError::Network { reason } => reason,
                            _ => "Falha ao ler catálogo".to_string(),
                        }),
                    },
                    Vec::new(),
                ),
            }
        }
        Err(e) => (
            StoreSearchStatus {
                store_name: store.name.to_string(),
                store_key: store.key.to_string(),
                hit_count: 0,
                ok: false,
                error_hint: Some(match e {
                    CoreError::Network { reason } => reason,
                    _ => "Falha de rede".to_string(),
                }),
            },
            Vec::new(),
        ),
    }
}

fn installment_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)(\d{1,2}\s*x\s+de\s+R\$\s*[\d.,]+(?:\s+sem\s+juros)?)")
            .expect("valid installment regex")
    })
}

fn rating_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)(\d(?:[.,]\d)?)\s*(?:de|out of)\s*5").expect("valid rating regex")
    })
}

fn parse_rating_str(raw: &str) -> Option<f32> {
    let caps = rating_regex().captures(raw)?;
    let val = caps.get(1)?.as_str().replace(',', ".").parse::<f32>().ok()?;
    if (0.0..=5.0).contains(&val) {
        Some(val)
    } else {
        None
    }
}

fn parse_review_count_str(raw: &str) -> Option<u32> {
    let digits: String = raw.chars().filter(|c| c.is_ascii_digit()).collect();
    if digits.is_empty() {
        None
    } else {
        digits.parse::<u32>().ok()
    }
}

fn element_text(el: &scraper::ElementRef<'_>) -> String {
    sanitize_text(&el.text().collect::<Vec<_>>().join(" "))
}

fn is_amazon_sponsored_card(
    card: &scraper::ElementRef<'_>,
    sponsored_link_sel: &Selector,
    sponsored_label_sel: &Selector,
) -> bool {
    if card
        .value()
        .attr("class")
        .is_some_and(|cls| cls.to_ascii_lowercase().contains("adholder"))
    {
        return true;
    }
    if card.select(sponsored_link_sel).next().is_some() {
        return true;
    }
    for el in card.select(sponsored_label_sel) {
        let text_low = fold_accents_lower(&element_text(&el));
        let aria_low = el
            .value()
            .attr("aria-label")
            .map(fold_accents_lower)
            .unwrap_or_default();
        if text_low.contains("patrocinado")
            || text_low.contains("sponsored")
            || aria_low.contains("patrocinado")
            || aria_low.contains("sponsored")
        {
            return true;
        }
    }
    false
}

pub(crate) fn parse_amazon_search_html(
    html: &str,
    max_items: usize,
) -> Result<Vec<SearchProductHit>, CoreError> {
    if is_antibot_html(html) {
        return Err(CoreError::Network {
            reason: "Bloqueio anti-bot (CAPTCHA)".to_string(),
        });
    }

    let doc = Html::parse_document(html);
    let card_sel = Selector::parse(r#"div[data-component-type="s-search-result"][data-asin]"#)
        .expect("valid amazon card selector");
    let sponsored_link_sel =
        Selector::parse(r#"a[href*="/sspa/click"], a[href*="gp/slredirect"]"#)
            .expect("valid sponsored link selector");
    let sponsored_label_sel = Selector::parse(
        r#".puis-sponsored-label-text, .s-sponsored-label-text, [aria-label*="Patrocinado"], [aria-label*="Sponsored"]"#,
    )
    .expect("valid sponsored label selector");
    let h2_title_sel =
        Selector::parse("h2 a span, h2:not(.a-size-mini) span, h2:not(.a-size-mini)")
            .expect("valid h2 title selector");
    let h2_sel = Selector::parse("h2").expect("valid h2 selector");
    let brand_sel = Selector::parse("h2.a-size-mini span, .a-row.a-size-base.a-color-secondary span")
        .expect("valid brand selector");
    let prod_img_sel = Selector::parse(
        r#"img.s-image[data-puis-role="product-image"], img.s-image[data-image-latency="s-product-image"]"#,
    )
    .expect("valid amazon product img selector");
    let img_sel = Selector::parse("img.s-image").expect("valid img selector");
    let price_sel =
        Selector::parse(".a-price:not(.a-text-price) .a-offscreen").expect("valid price selector");
    let whole_sel =
        Selector::parse(".a-price:not(.a-text-price) .a-price-whole").expect("valid whole selector");
    let frac_sel = Selector::parse(".a-price:not(.a-text-price) .a-price-fraction")
        .expect("valid frac selector");
    let list_price_sel =
        Selector::parse(".a-price.a-text-price .a-offscreen").expect("valid list price selector");
    let rating_sel = Selector::parse(".a-icon-alt").expect("valid rating selector");
    let review_sel =
        Selector::parse(r##"a[href*="#customerReviews"] span, span.a-size-base.s-underline-text"##)
            .expect("valid review selector");

    let mut hits = Vec::new();
    let mut seen_asins = HashSet::new();

    for card in doc.select(&card_sel) {
        if hits.len() >= max_items {
            break;
        }
        if is_amazon_sponsored_card(&card, &sponsored_link_sel, &sponsored_label_sel) {
            continue;
        }
        let asin = card
            .value()
            .attr("data-asin")
            .unwrap_or("")
            .trim()
            .to_ascii_uppercase();
        if asin.len() < 8 || asin.len() > 14 || !asin.chars().all(|c| c.is_ascii_alphanumeric()) {
            continue;
        }
        if !seen_asins.insert(asin.clone()) {
            continue;
        }

        let title = card
            .select(&h2_title_sel)
            .map(|el| element_text(&el))
            .find(|s| s.chars().count() >= 4)
            .or_else(|| {
                card.select(&h2_sel)
                    .map(|el| element_text(&el))
                    .find(|s| s.chars().count() >= 4)
            });
        let Some(title) = title else {
            continue;
        };
        let title = capitalize_if_all_lowercase(&title);

        let url = format!("https://www.amazon.com.br/dp/{asin}");
        let brand = card
            .select(&brand_sel)
            .map(|el| element_text(&el))
            .find(|b| {
                !b.is_empty()
                    && b.chars().count() <= 32
                    && !b.eq_ignore_ascii_case(&title)
                    && !b.to_ascii_lowercase().contains("patrocinado")
                    && !b.to_ascii_lowercase().contains("sponsored")
                    && !b.to_ascii_lowercase().contains("compra")
                    && !b.to_ascii_lowercase().contains("frete")
            });

        let pick_amazon_img = |img: scraper::ElementRef<'_>| -> Option<String> {
            let attrs = img.value();
            // Skip tiny UI icons (e.g. "Mais semelhantes" 24x24px lazy SVG button)
            let is_tiny = ["width", "height"].iter().any(|dim_attr| {
                attrs.attr(dim_attr).is_some_and(|raw| {
                    let digits: String = raw.chars().take_while(|c| c.is_ascii_digit()).collect();
                    digits.parse::<u32>().is_ok_and(|px| px > 0 && px <= 48)
                })
            });
            if is_tiny {
                return None;
            }
            if let Some(alt) = attrs.attr("alt") {
                let alt_low = fold_accents_lower(alt);
                if alt_low.contains("mais semelhantes")
                    || alt_low.contains("more like this")
                    || alt_low.contains("see similar")
                {
                    return None;
                }
            }
            let is_raster = |u: &str| -> bool {
                let path = u.split('?').next().unwrap_or(u).to_ascii_lowercase();
                !path.ends_with(".svg") && !path.ends_with(".svgz")
            };
            if let Some(srcset) = attrs.attr("srcset").or_else(|| attrs.attr("data-srcset")) {
                if let Some(best) =
                    parse_best_srcset_url("https://www.amazon.com.br", srcset, "amazon_br")
                {
                    if is_raster(&best) {
                        return Some(best);
                    }
                }
            }
            for attr_name in ["src", "data-src", "data-old-hires"] {
                if let Some(candidate) = attrs.attr(attr_name) {
                    if let Some(resolved) =
                        resolve_product_image("https://www.amazon.com.br", candidate, "amazon_br")
                    {
                        if is_raster(&resolved) {
                            return Some(resolved);
                        }
                    }
                }
            }
            None
        };
        let image_url = card
            .select(&prod_img_sel)
            .find_map(pick_amazon_img)
            .or_else(|| card.select(&img_sel).find_map(pick_amazon_img));

        let price_cents = card
            .select(&price_sel)
            .next()
            .and_then(|el| parse_price_to_cents(&element_text(&el)))
            .or_else(|| {
                let whole = element_text(&card.select(&whole_sel).next()?);
                let frac = card
                    .select(&frac_sel)
                    .next()
                    .map(|el| element_text(&el))
                    .unwrap_or_else(|| "00".to_string());
                let whole_clean: String = whole.chars().filter(|c| c.is_ascii_digit()).collect();
                let frac_clean: String = frac.chars().filter(|c| c.is_ascii_digit()).collect();
                if whole_clean.is_empty() {
                    None
                } else {
                    parse_price_to_cents(&format!("R$ {whole_clean},{frac_clean}"))
                }
            });

        let list_price_cents = card
            .select(&list_price_sel)
            .next()
            .and_then(|el| parse_price_to_cents(&element_text(&el)))
            .filter(|lp| price_cents.is_some_and(|p| *lp > p));

        let card_text = element_text(&card);
        let installments_text = installment_regex()
            .captures(&card_text)
            .and_then(|c| c.get(1))
            .map(|m| m.as_str().split_whitespace().collect::<Vec<_>>().join(" "));

        let rating = card
            .select(&rating_sel)
            .find_map(|el| parse_rating_str(&element_text(&el)));

        let review_count = card
            .select(&review_sel)
            .find_map(|el| parse_review_count_str(&element_text(&el)));

        hits.push(SearchProductHit {
            id: format!("amazon_br:{asin}"),
            title,
            url,
            store_name: "Amazon".to_string(),
            store_key: "amazon_br".to_string(),
            brand,
            image_url,
            price_cents,
            list_price_cents,
            currency: "BRL".to_string(),
            installments_text,
            rating,
            review_count,
            available_sizes: Vec::new(),
            material_summary: None,
            variants: Vec::new(),
            specs: Vec::new(),
            category_hint: None,
            needs_detail_fetch: true,
        });
    }

    Ok(hits)
}

fn search_amazon_br(
    client: &Client,
    query: &str,
    max_items: usize,
) -> (StoreSearchStatus, Vec<SearchProductHit>) {
    let encoded = percent_encode_query(query);
    let url = format!("https://www.amazon.com.br/s?k={encoded}");
    let pool_items = (max_items * 2).min(24);
    match fetch_text(client, &url, false) {
        Ok(html) => match parse_amazon_search_html(&html, pool_items) {
            Ok(hits) => (
                StoreSearchStatus {
                    store_name: "Amazon".to_string(),
                    store_key: "amazon_br".to_string(),
                    hit_count: hits.len() as u32,
                    ok: true,
                    error_hint: None,
                },
                hits,
            ),
            Err(e) => (
                StoreSearchStatus {
                    store_name: "Amazon".to_string(),
                    store_key: "amazon_br".to_string(),
                    hit_count: 0,
                    ok: false,
                    error_hint: Some(match e {
                        CoreError::Network { reason } => reason,
                        _ => "Falha ao ler Amazon".to_string(),
                    }),
                },
                Vec::new(),
            ),
        },
        Err(e) => (
            StoreSearchStatus {
                store_name: "Amazon".to_string(),
                store_key: "amazon_br".to_string(),
                hit_count: 0,
                ok: false,
                error_hint: Some(match e {
                    CoreError::Network { reason } => reason,
                    _ => "Falha de rede".to_string(),
                }),
            },
            Vec::new(),
        ),
    }
}

fn extract_next_data_json(html: &str) -> Option<Value> {
    let doc = Html::parse_document(html);
    let sel = Selector::parse(r#"script#__NEXT_DATA__"#).ok()?;
    let script = doc.select(&sel).next()?;
    let raw = script.text().collect::<String>();
    serde_json::from_str::<Value>(raw.trim()).ok()
}

fn find_buscape_hits_array(root: &Value) -> Option<&Vec<Value>> {
    let known_paths: &[&[&str]] = &[
        &["props", "pageProps", "initialReduxState", "search", "hits", "hits"],
        &["props", "pageProps", "initialState", "search", "hits", "hits"],
        &["props", "pageProps", "searchData", "hits", "hits"],
        &["props", "pageProps", "hits", "hits"],
        &["hits", "hits"],
    ];
    for path in known_paths {
        let mut cursor = root;
        let mut found = true;
        for &seg in *path {
            if let Some(next) = cursor.as_object().and_then(|m| get_ci(m, seg)) {
                cursor = next;
            } else {
                found = false;
                break;
            }
        }
        if found {
            if let Some(arr) = cursor.as_array() {
                if !arr.is_empty() {
                    return Some(arr);
                }
            }
        }
    }

    fn search_rec<'a>(val: &'a Value, depth: u8) -> Option<&'a Vec<Value>> {
        if depth > 7 {
            return None;
        }
        match val {
            Value::Object(map) => {
                if let Some(Value::Object(hits_obj)) = map.get("hits") {
                    if let Some(Value::Array(arr)) = hits_obj.get("hits") {
                        if !arr.is_empty() {
                            return Some(arr);
                        }
                    }
                }
                for child in map.values() {
                    if let Some(found) = search_rec(child, depth + 1) {
                        return Some(found);
                    }
                }
                None
            }
            Value::Array(arr) => {
                for child in arr.iter().take(4) {
                    if let Some(found) = search_rec(child, depth + 1) {
                        return Some(found);
                    }
                }
                None
            }
            _ => None,
        }
    }

    search_rec(root, 0)
}

fn format_buscape_installments(obj: &Map<String, Value>) -> Option<String> {
    if let Some(s) = get_string_ci(obj, "installmentText")
        .or_else(|| get_string_ci(obj, "installmentsText"))
    {
        return Some(s);
    }
    match get_ci(obj, "installments") {
        Some(Value::String(s)) => {
            let clean = sanitize_text(s);
            if clean.is_empty() { None } else { Some(clean) }
        }
        Some(Value::Object(inst)) => {
            let count = get_f64_ci(inst, "numberOfInstallments")
                .or_else(|| get_f64_ci(inst, "quantity"))
                .or_else(|| get_f64_ci(inst, "count"))
                .map(|v| v.round() as u32)?;
            if count < 2 {
                return None;
            }
            let val_cents = get_ci(inst, "value")
                .or_else(|| get_ci(inst, "installmentValue"))
                .and_then(json_value_to_cents)?;
            let free = get_bool_ci(inst, "interestFree")
                .or_else(|| get_f64_ci(inst, "interestRate").map(|r| r <= 0.0001))
                .unwrap_or(false);
            if free {
                Some(format!("{count}x de {} sem juros", format_brl_cents(val_cents)))
            } else {
                Some(format!("{count}x de {}", format_brl_cents(val_cents)))
            }
        }
        Some(Value::Array(arr)) => arr.iter().find_map(|item| {
            let inst = item.as_object()?;
            let count = get_f64_ci(inst, "numberOfInstallments")
                .or_else(|| get_f64_ci(inst, "quantity"))
                .map(|v| v.round() as u32)?;
            if count < 2 {
                return None;
            }
            let val_cents = get_ci(inst, "value").and_then(json_value_to_cents)?;
            let free = get_bool_ci(inst, "interestFree").unwrap_or(false);
            if free {
                Some(format!("{count}x de {} sem juros", format_brl_cents(val_cents)))
            } else {
                Some(format!("{count}x de {}", format_brl_cents(val_cents)))
            }
        }),
        _ => None,
    }
}

fn resolve_merchant_store(name: String) -> (String, String) {
    let detected = detect_store(&format!(
        "https://www.{}.com.br",
        fold_accents_lower(&name).replace([' ', '!', '&'], "")
    ));
    let key = if detected.key != "generic" {
        detected.key
    } else {
        match fold_accents_lower(&name).as_str() {
            s if s.contains("magazine luiza") || s.contains("magalu") => {
                "magazineluiza".to_string()
            }
            s if s.contains("mercado livre") => "mercado_livre".to_string(),
            s if s.contains("casas bahia") => "casas_bahia".to_string(),
            s if s.contains("fast shop") => "fast_shop".to_string(),
            s if s.contains("kabum") => "kabum".to_string(),
            s if s.contains("netshoes") => "netshoes".to_string(),
            s if s.contains("centauro") => "centauro".to_string(),
            s if s.contains("amazon") => "amazon_br".to_string(),
            s if s.contains("shopee") => "shopee".to_string(),
            s if s.contains("decathlon") => "decathlon".to_string(),
            s if s.contains("drogaria sao paulo") => "drogaria_sp".to_string(),
            s if s.contains("pague menos") => "pague_menos".to_string(),
            _ => slugify_store_key(&name),
        }
    };
    (name, key)
}

fn parse_buscape_next_data(root: &Value, max_items: usize) -> Vec<SearchProductHit> {
    let Some(items) = find_buscape_hits_array(root) else {
        return Vec::new();
    };
    let mut hits = Vec::new();

    for raw_item in items {
        if hits.len() >= max_items {
            break;
        }
        let Some(outer) = raw_item.as_object() else {
            continue;
        };
        let obj = get_ci(outer, "_source")
            .and_then(|v| v.as_object())
            .or_else(|| get_ci(outer, "product").and_then(|v| v.as_object()))
            .unwrap_or(outer);

        let title = get_string_ci(obj, "name")
            .or_else(|| get_string_ci(obj, "title"))
            .or_else(|| get_string_ci(outer, "name"));
        let Some(title) = title else {
            continue;
        };
        let title = capitalize_if_all_lowercase(&title);

        let raw_link = get_string_ci(obj, "url")
            .or_else(|| get_string_ci(obj, "link"))
            .or_else(|| get_string_ci(outer, "url"))
            .or_else(|| get_string_ci(outer, "link"));
        let Some(raw_link) = raw_link else {
            continue;
        };
        let Some(url) = upgrade_and_resolve_url("https://www.buscape.com.br", &raw_link) else {
            continue;
        };
        let normalized_url = normalize_product_url(&url).unwrap_or(url);

        let best_offer = get_ci(obj, "bestOffer")
            .or_else(|| get_ci(obj, "cheapestOffer"))
            .or_else(|| get_ci(outer, "bestOffer"))
            .and_then(|v| v.as_object());

        let merchant_name = best_offer
            .and_then(|o| {
                get_string_ci(o, "merchantName")
                    .or_else(|| get_string_ci(o, "storeName"))
                    .or_else(|| {
                        get_ci(o, "merchant")
                            .and_then(|m| m.as_object())
                            .and_then(|m| get_string_ci(m, "name"))
                    })
            })
            .or_else(|| get_string_ci(obj, "merchantName"))
            .or_else(|| get_string_ci(outer, "merchantName"))
            .or_else(|| {
                get_ci(obj, "merchant")
                    .and_then(|m| m.as_object())
                    .and_then(|m| get_string_ci(m, "name"))
            })
            .filter(|s| !s.is_empty());

        let (store_name, store_key) = match merchant_name {
            Some(name) => resolve_merchant_store(name),
            None => ("Buscapé".to_string(), "buscape".to_string()),
        };

        let price_cents = best_offer
            .and_then(|o| {
                get_ci(o, "price")
                    .or_else(|| get_ci(o, "priceValue"))
                    .and_then(json_value_to_cents)
            })
            .or_else(|| get_ci(obj, "price").and_then(json_value_to_cents))
            .or_else(|| get_ci(obj, "minPrice").and_then(json_value_to_cents))
            .or_else(|| get_ci(obj, "priceValue").and_then(json_value_to_cents));

        let list_price_cents = best_offer
            .and_then(|o| {
                get_ci(o, "oldPrice")
                    .or_else(|| get_ci(o, "listPrice"))
                    .and_then(json_value_to_cents)
            })
            .or_else(|| {
                get_ci(obj, "oldPrice")
                    .or_else(|| get_ci(obj, "listPrice"))
                    .and_then(json_value_to_cents)
            })
            .filter(|lp| price_cents.is_some_and(|p| *lp > p));

        let raw_image = get_string_ci(obj, "thumbnail")
            .or_else(|| get_string_ci(obj, "imageUrl"))
            .or_else(|| get_string_ci(obj, "image"))
            .or_else(|| {
                get_ci(obj, "images")
                    .and_then(|v| v.as_array())
                    .and_then(|arr| arr.first())
                    .and_then(|v| match v {
                        Value::String(s) => Some(s.clone()),
                        Value::Object(m) => get_string_ci(m, "url"),
                        _ => None,
                    })
            });
        let image_url = raw_image
            .and_then(|raw| resolve_product_image("https://www.buscape.com.br", &raw, "buscape"));

        let installments_text = best_offer
            .and_then(format_buscape_installments)
            .or_else(|| format_buscape_installments(obj));

        let rating = get_f64_ci(obj, "rating")
            .or_else(|| {
                get_ci(obj, "rating")
                    .and_then(|r| r.as_object())
                    .and_then(|r| get_f64_ci(r, "average"))
            })
            .map(|r| r as f32)
            .filter(|r| (0.0..=5.0).contains(r));

        let review_count = get_f64_ci(obj, "reviewCount")
            .or_else(|| get_f64_ci(obj, "reviewsCount"))
            .or_else(|| {
                get_ci(obj, "rating")
                    .and_then(|r| r.as_object())
                    .and_then(|r| get_f64_ci(r, "count"))
            })
            .map(|c| c.round() as u32)
            .filter(|c| *c > 0);

        let brand = get_string_ci(obj, "brand").or_else(|| {
            get_ci(obj, "brand")
                .and_then(|b| b.as_object())
                .and_then(|b| get_string_ci(b, "name"))
        });

        let category_hint = get_string_ci(obj, "categoryName").or_else(|| {
            get_ci(obj, "category")
                .and_then(|c| c.as_object())
                .and_then(|c| get_string_ci(c, "name"))
        });

        let raw_id = get_string_ci(obj, "id")
            .or_else(|| get_string_ci(outer, "id"))
            .unwrap_or_else(|| normalized_url.clone());

        hits.push(SearchProductHit {
            id: format!("buscape:{raw_id}"),
            title,
            url: normalized_url,
            store_name,
            store_key,
            brand,
            image_url,
            price_cents,
            list_price_cents,
            currency: "BRL".to_string(),
            installments_text,
            rating,
            review_count,
            available_sizes: Vec::new(),
            material_summary: None,
            variants: Vec::new(),
            specs: Vec::new(),
            category_hint,
            needs_detail_fetch: true,
        });
    }

    hits
}

fn parse_buscape_html_cards(html: &str, max_items: usize) -> Vec<SearchProductHit> {
    let doc = Html::parse_document(html);
    let card_sel = Selector::parse(r#"[data-testid="product-card::card"]"#)
        .expect("valid buscape card selector");
    let link_sel = Selector::parse("a[href]").expect("valid link selector");
    let name_sel =
        Selector::parse(r#"[data-testid="product-card::name"], h2"#).expect("valid name selector");
    let price_sel = Selector::parse(r#"[data-testid="product-card::price"]"#)
        .expect("valid price selector");
    let inst_sel = Selector::parse(r#"[data-testid="product-card::installment"]"#)
        .expect("valid inst selector");
    let merchant_sel = Selector::parse(r#"[data-testid="product-card::merchant"]"#)
        .expect("valid merchant selector");
    let img_sel = Selector::parse("img").expect("valid img selector");

    let mut hits = Vec::new();
    for (idx, card) in doc.select(&card_sel).enumerate() {
        if hits.len() >= max_items {
            break;
        }
        let title = card
            .select(&name_sel)
            .map(|el| element_text(&el))
            .find(|s| !s.is_empty());
        let Some(title) = title else {
            continue;
        };
        let title = capitalize_if_all_lowercase(&title);

        let raw_href = card
            .value()
            .attr("href")
            .or_else(|| card.select(&link_sel).next().and_then(|a| a.value().attr("href")));
        let Some(raw_href) = raw_href else {
            continue;
        };
        let Some(url) = upgrade_and_resolve_url("https://www.buscape.com.br", raw_href) else {
            continue;
        };
        let normalized_url = normalize_product_url(&url).unwrap_or(url);

        let price_cents = card
            .select(&price_sel)
            .next()
            .and_then(|el| parse_price_to_cents(&element_text(&el)));

        let installments_text = card
            .select(&inst_sel)
            .next()
            .map(|el| element_text(&el))
            .filter(|s| !s.is_empty());

        let merchant_raw = card
            .select(&merchant_sel)
            .next()
            .map(|el| {
                element_text(&el)
                    .trim_start_matches("Via ")
                    .trim_start_matches("via ")
                    .trim()
                    .to_string()
            })
            .filter(|s| !s.is_empty());

        let (store_name, store_key) = match merchant_raw {
            Some(name) => resolve_merchant_store(name),
            None => ("Buscapé".to_string(), "buscape".to_string()),
        };

        let image_url = card
            .select(&img_sel)
            .next()
            .and_then(|img| img.value().attr("src").or_else(|| img.value().attr("data-src")))
            .and_then(|src| resolve_product_image("https://www.buscape.com.br", src, "buscape"));

        hits.push(SearchProductHit {
            id: format!("buscape:ssr-{idx}"),
            title,
            url: normalized_url,
            store_name,
            store_key,
            brand: None,
            image_url,
            price_cents,
            list_price_cents: None,
            currency: "BRL".to_string(),
            installments_text,
            rating: None,
            review_count: None,
            available_sizes: Vec::new(),
            material_summary: None,
            variants: Vec::new(),
            specs: Vec::new(),
            category_hint: None,
            needs_detail_fetch: true,
        });
    }
    hits
}

pub(crate) fn parse_buscape_search_html(
    html: &str,
    max_items: usize,
) -> Result<Vec<SearchProductHit>, CoreError> {
    if is_antibot_html(html) {
        return Err(CoreError::Network {
            reason: "Bloqueio anti-bot (CAPTCHA)".to_string(),
        });
    }
    if let Some(next_data) = extract_next_data_json(html) {
        let hits = parse_buscape_next_data(&next_data, max_items);
        if !hits.is_empty() {
            return Ok(hits);
        }
    }
    Ok(parse_buscape_html_cards(html, max_items))
}

fn search_buscape(
    client: &Client,
    query: &str,
    max_items: usize,
) -> (StoreSearchStatus, Vec<SearchProductHit>) {
    let encoded = percent_encode_query(query);
    let url = format!("https://www.buscape.com.br/search?q={encoded}");
    let pool_items = (max_items * 2).min(24);
    match fetch_text(client, &url, false) {
        Ok(html) => match parse_buscape_search_html(&html, pool_items) {
            Ok(hits) => (
                StoreSearchStatus {
                    store_name: "Buscapé".to_string(),
                    store_key: "buscape".to_string(),
                    hit_count: hits.len() as u32,
                    ok: true,
                    error_hint: None,
                },
                hits,
            ),
            Err(e) => (
                StoreSearchStatus {
                    store_name: "Buscapé".to_string(),
                    store_key: "buscape".to_string(),
                    hit_count: 0,
                    ok: false,
                    error_hint: Some(match e {
                        CoreError::Network { reason } => reason,
                        _ => "Falha ao ler Buscapé".to_string(),
                    }),
                },
                Vec::new(),
            ),
        },
        Err(e) => (
            StoreSearchStatus {
                store_name: "Buscapé".to_string(),
                store_key: "buscape".to_string(),
                hit_count: 0,
                ok: false,
                error_hint: Some(match e {
                    CoreError::Network { reason } => reason,
                    _ => "Falha de rede".to_string(),
                }),
            },
            Vec::new(),
        ),
    }
}

fn find_vtex_store(key: &str) -> Option<VtexStoreConfig> {
    VTEX_STORES.iter().copied().find(|s| s.key == key)
}

pub(crate) fn classify_query_segment(query: &str) -> SearchSegment {
    let folded = fold_accents_lower(query);

    let fashion_kw = [
        "short", "shorts", "bermuda", "camiseta", "camisa", "calca", "jaqueta", "moletom",
        "tenis", "chuteira", "academia", "treino", "corrida", "running", "fitness", "legging",
        "top ", "vestido", "blusa", "cueca", "meia", "bone", "polo", "jeans", "sapato",
        "chinelo", "sandalia", "mochila", "esport", "dry fit", "dryfit", "regata", "sueter",
        "casaco", "saia", "bikini", "biquini", "sunga", "maio", "pijama", "roupa",
    ];
    let tech_kw = [
        "fone", "headphone", "earbud", "bluetooth", "celular", "smartphone", "samsung",
        "iphone", "galaxy", "tv ", "smart tv", "televisao", "notebook", "laptop", "tablet",
        "monitor", "teclado", "mouse", "geladeira", "fogao", "microondas", "micro-ondas",
        "airfryer", "air fryer", "fritadeira", "cafeteira", "aspirador", "liquidificador",
        "batedeira", "maquina de lavar", "lava e seca", "ar condicionado", "smartwatch",
        "caixa de som", "soundbar", "ssd", "memoria ram", "placa de video", "console",
        "playstation", "xbox", "carregador", "cabo usb", "eletro", "impressora",
        "camera", "roteador", "wifi", "wi-fi", "panela eletrica", "ventilador",
    ];
    let health_kw = [
        "creatina", "whey", "proteina", "vitamina", "suplemento", "omega", "colageno",
        "shampoo", "condicionador", "sabonete", "protetor solar", "hidratante", "perfume",
        "desodorante", "remedio", "medicamento", "dipirona", "ibuprofeno", "fralda",
        "escova de dente", "pasta de dente", "creme dental", "serum", "maquiagem", "skincare",
        "farmacia", "drogaria", "pre treino", "pre-treino", "bcaa", "glutamina", "melatonina",
        "magnesio", "zinco", "ferro", "termogenico", "hipercalorico", "albumina", "cafeina",
        "barrinha", "escova dental", "lenco", "absorvente",
    ];

    let padded = format!(" {folded} ");
    let count_matches = |kws: &[&str]| -> usize {
        kws.iter().filter(|kw| padded.contains(*kw)).count()
    };

    let f_score = count_matches(&fashion_kw);
    let t_score = count_matches(&tech_kw);
    let h_score = count_matches(&health_kw);

    if f_score == 0 && t_score == 0 && h_score == 0 {
        SearchSegment::All
    } else if f_score >= t_score && f_score >= h_score {
        SearchSegment::FashionSports
    } else if t_score >= h_score {
        SearchSegment::TechHome
    } else {
        SearchSegment::HealthGrocery
    }
}

fn select_providers_for_query(
    query: &str,
    segment: SearchSegment,
) -> Vec<SearchProvider> {
    let mut providers = vec![SearchProvider::AmazonBr, SearchProvider::Buscape];

    match segment {
        SearchSegment::FashionSports => {
            for s in VTEX_STORES
                .iter()
                .filter(|s| s.segment == SearchSegment::FashionSports)
            {
                providers.push(SearchProvider::Vtex(*s));
            }
        }
        SearchSegment::TechHome => {
            for s in VTEX_STORES
                .iter()
                .filter(|s| s.segment == SearchSegment::TechHome)
            {
                providers.push(SearchProvider::Vtex(*s));
            }
        }
        SearchSegment::HealthGrocery => {
            for s in VTEX_STORES
                .iter()
                .filter(|s| s.segment == SearchSegment::HealthGrocery)
            {
                providers.push(SearchProvider::Vtex(*s));
            }
        }
        SearchSegment::All => {
            let folded = fold_accents_lower(query);
            let detected = classify_query_segment(query);
            let keys: Vec<&str> = match detected {
                SearchSegment::FashionSports => {
                    let is_casual = ["polo", "jeans", "vestido", "camisa social", "basica", "linho", "blusa"]
                        .iter()
                        .any(|kw| folded.contains(kw));
                    if is_casual {
                        vec!["cea", "hering", "reserva", "track_field", "under_armour"]
                    } else {
                        vec!["cea", "under_armour", "olympikus", "mizuno", "track_field"]
                    }
                }
                SearchSegment::TechHome => {
                    if folded.contains("smartwatch") || folded.contains("relogio") {
                        vec!["fast_shop", "samsung", "electrolux", "under_armour"]
                    } else {
                        vec!["fast_shop", "samsung", "electrolux", "cea"]
                    }
                }
                SearchSegment::HealthGrocery => {
                    if folded.contains("creatina")
                        || folded.contains("whey")
                        || folded.contains("pre treino")
                        || folded.contains("pre-treino")
                        || folded.contains("suplemento")
                    {
                        vec!["drogaria_sp", "pague_menos", "under_armour", "track_field"]
                    } else {
                        vec!["drogaria_sp", "pague_menos", "cea", "fast_shop"]
                    }
                }
                SearchSegment::All => {
                    vec!["cea", "olympikus", "fast_shop", "samsung", "drogaria_sp"]
                }
            };
            for key in keys {
                if let Some(store) = find_vtex_store(key) {
                    providers.push(SearchProvider::Vtex(store));
                }
            }
        }
    }

    providers
}

const GENERIC_MODIFIERS: &[&str] = &[
    "masculino", "feminino", "infantil", "unissex", "adulto", "juvenil",
    "preto", "preta", "branco", "branca", "azul", "vermelho", "vermelha",
    "verde", "cinza", "rosa", "amarelo", "bege", "marrom", "roxo",
    "grande", "pequeno", "medio", "original", "oficial", "novo", "nova",
    "kit", "combo", "pack", "barato", "promocao", "oferta",
];

const INDIRECT_QUALIFIER_SUFFIXES: &[&str] = &[
    "p/ carrinho",
    "p/ carrinhos",
    "para carrinho",
    "para carrinhos",
    "p/ pista",
    "para pista",
    "similar a",
    "igual a",
    "inspirado em",
    "compativel com",
    "estilo",
    "tipo",
    "similar",
    "igual",
    "inspirado",
    "compativel",
    "para",
    "p/",
    "pra",
];

fn query_tokens(query: &str) -> Vec<String> {
    let stopwords = [
        "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos", "para", "por", "com",
        "sem", "um", "uma", "os", "as", "e", "ou", "a", "o",
    ];
    fold_accents_lower(query)
        .split(|c: char| !c.is_alphanumeric())
        .filter(|tok| tok.len() >= 2 && !stopwords.contains(tok))
        .map(str::to_string)
        .collect()
}

fn compact_alnum(s: &str) -> String {
    fold_accents_lower(s)
        .chars()
        .filter(|c| c.is_alphanumeric())
        .collect()
}

fn normalize_pt_stem(tok: &str) -> &str {
    if tok.len() >= 4
        && tok.ends_with('s')
        && !tok.ends_with("ss")
        && !tok.ends_with("is")
        && !tok.ends_with("us")
        && tok != "wheels"
    {
        &tok[..tok.len() - 1]
    } else {
        tok
    }
}

fn alnum_word_spans(folded: &str) -> Vec<(usize, usize, &str)> {
    let mut spans = Vec::new();
    let mut start: Option<usize> = None;
    for (idx, ch) in folded.char_indices() {
        if ch.is_alphanumeric() {
            if start.is_none() {
                start = Some(idx);
            }
        } else if let Some(s) = start.take() {
            spans.push((s, idx, &folded[s..idx]));
        }
    }
    if let Some(s) = start {
        spans.push((s, folded.len(), &folded[s..]));
    }
    spans
}

fn alnum_words(folded: &str) -> Vec<&str> {
    folded
        .split(|c: char| !c.is_alphanumeric())
        .filter(|w| !w.is_empty())
        .collect()
}

fn adjacent_words_match_compact_span(
    words: &[&str],
    compact_target: &str,
    max_window: usize,
) -> bool {
    if compact_target.len() < 4 || words.is_empty() {
        return false;
    }
    let target_stem = normalize_pt_stem(compact_target);
    let max_win = max_window.max(1);
    let mut buf_exact = String::new();
    let mut buf_stem = String::new();
    for start in 0..words.len() {
        buf_exact.clear();
        buf_stem.clear();
        let max_end = (start + max_win).min(words.len());
        for w in &words[start..max_end] {
            buf_exact.push_str(w);
            buf_stem.push_str(normalize_pt_stem(w));
            if buf_exact.len() > compact_target.len() + 2
                && buf_stem.len() > compact_target.len() + 2
            {
                break;
            }
            if buf_exact == compact_target
                || buf_exact == target_stem
                || buf_stem == compact_target
                || buf_stem == target_stem
            {
                return true;
            }
        }
    }
    false
}

fn adjacent_words_match_compact(words: &[&str], compact_target: &str) -> bool {
    adjacent_words_match_compact_span(words, compact_target, 3)
}

fn find_compact_match_starts(
    word_spans: &[(usize, usize, &str)],
    compact_target: &str,
    max_window: usize,
) -> Vec<usize> {
    let mut starts = Vec::new();
    if compact_target.len() < 2 || word_spans.is_empty() {
        return starts;
    }
    let target_stem = normalize_pt_stem(compact_target);
    let max_win = max_window.max(1);
    let mut buf_exact = String::new();
    let mut buf_stem = String::new();
    for start in 0..word_spans.len() {
        buf_exact.clear();
        buf_stem.clear();
        let max_end = (start + max_win).min(word_spans.len());
        for &(_, _, w) in &word_spans[start..max_end] {
            buf_exact.push_str(w);
            buf_stem.push_str(normalize_pt_stem(w));
            if buf_exact.len() > compact_target.len() + 2
                && buf_stem.len() > compact_target.len() + 2
            {
                break;
            }
            if buf_exact == compact_target
                || buf_exact == target_stem
                || buf_stem == compact_target
                || buf_stem == target_stem
            {
                starts.push(word_spans[start].0);
                break;
            }
        }
    }
    starts
}

fn word_matches_token(words: &[&str], token: &str) -> bool {
    let tok_stem = normalize_pt_stem(token);
    let allow_prefix = token.len() >= 4;
    for &word in words {
        let w_stem = normalize_pt_stem(word);
        if word == token || w_stem == tok_stem {
            return true;
        }
        if allow_prefix && (word.starts_with(token) || word.starts_with(tok_stem)) {
            return true;
        }
    }
    if token.len() >= 5 {
        return adjacent_words_match_compact(words, token);
    }
    false
}

fn core_query_tokens(tokens: &[String]) -> Vec<String> {
    let core: Vec<String> = tokens
        .iter()
        .filter(|tok| {
            !GENERIC_MODIFIERS.contains(&tok.as_str())
                && !GENERIC_MODIFIERS.contains(&normalize_pt_stem(tok))
        })
        .cloned()
        .collect();
    if core.is_empty() {
        tokens.to_vec()
    } else {
        core
    }
}

fn prefix_ends_with_word_bound(prefix: &str, suffix: &str) -> bool {
    if prefix == suffix {
        return true;
    }
    if let Some(rest) = prefix.strip_suffix(suffix) {
        return rest
            .chars()
            .next_back()
            .is_some_and(|ch| !ch.is_alphanumeric());
    }
    false
}

fn brand_matches_query(
    query_folded: &str,
    compact_query: &str,
    core_tokens: &[String],
    brand_words: &[&str],
    compact_brand: &str,
) -> bool {
    if brand_words.is_empty() {
        return false;
    }
    let is_hotwheels_query = compact_query.contains("hotwheels")
        || query_folded.contains("hot wheels")
        || query_folded.contains("hotwheels");
    if is_hotwheels_query && compact_brand.contains("mattel") {
        return true;
    }
    if compact_query.len() >= 5
        && (adjacent_words_match_compact(brand_words, compact_query)
            || compact_brand.contains(compact_query))
    {
        return true;
    }
    !core_tokens.is_empty()
        && core_tokens
            .iter()
            .all(|tok| word_matches_token(brand_words, tok) || (tok.len() >= 5 && compact_brand.contains(tok)))
}

fn is_indirect_or_knockoff_hit(
    query_folded: &str,
    compact_query: &str,
    core_tokens: &[String],
    title_f: &str,
    title_spans: &[(usize, usize, &str)],
    brand_words: &[&str],
    compact_brand: &str,
    max_phrase_span: usize,
) -> bool {
    if brand_matches_query(query_folded, compact_query, core_tokens, brand_words, compact_brand) {
        return false;
    }

    let mut match_starts = Vec::new();
    if compact_query.len() >= 4 {
        match_starts = find_compact_match_starts(title_spans, compact_query, max_phrase_span);
    }
    if match_starts.is_empty() {
        for tok in core_tokens {
            match_starts.extend(find_compact_match_starts(title_spans, tok, 3));
        }
    }
    if match_starts.is_empty() {
        return false;
    }

    let is_preceded_by_qualifier = |byte_start: usize| -> bool {
        let prefix = title_f[..byte_start].trim_end();
        if prefix.is_empty() {
            return false;
        }
        INDIRECT_QUALIFIER_SUFFIXES.iter().any(|suffix| {
            // Skip qualifier if the user explicitly searched for it (e.g., "estilo", "compativel", "para").
            let suffix_head = suffix.split_whitespace().next().unwrap_or(suffix);
            if query_folded == *suffix
                || query_folded.starts_with(&format!("{suffix_head} "))
                || query_folded.contains(&format!(" {suffix_head} "))
                || query_folded.ends_with(&format!(" {suffix_head}"))
            {
                return false;
            }
            prefix_ends_with_word_bound(prefix, suffix)
        })
    };

    match_starts.iter().all(|&s| is_preceded_by_qualifier(s))
}

struct HitEvaluation {
    tier: u8,
    score: f32,
}

fn evaluate_hit_relevance(
    hit: &SearchProductHit,
    query_folded: &str,
    compact_query: &str,
    tokens: &[String],
    core_tokens: &[String],
    raw_word_span: usize,
) -> HitEvaluation {
    if tokens.is_empty() {
        return HitEvaluation {
            tier: 3,
            score: 0.0,
        };
    }

    let title_f = fold_accents_lower(&hit.title);
    let title_spans = alnum_word_spans(&title_f);
    let title_words: Vec<&str> = title_spans.iter().map(|&(_, _, w)| w).collect();
    let brand_f = hit
        .brand
        .as_deref()
        .map(fold_accents_lower)
        .unwrap_or_default();
    let brand_words = alnum_words(&brand_f);
    let compact_brand = compact_alnum(&brand_f);

    let brand_official =
        brand_matches_query(query_folded, compact_query, core_tokens, &brand_words, &compact_brand);

    let phrase_in_title = compact_query.len() >= 5
        && adjacent_words_match_compact_span(&title_words, compact_query, raw_word_span);
    let phrase_in_brand = compact_query.len() >= 5
        && (adjacent_words_match_compact_span(&brand_words, compact_query, raw_word_span)
            || compact_brand.contains(compact_query));
    let phrase_match = phrase_in_title || phrase_in_brand;

    let token_hits_title_or_brand = |tok: &str| -> (bool, bool) {
        let in_title = word_matches_token(&title_words, tok);
        let in_brand = word_matches_token(&brand_words, tok)
            || (tok.len() >= 5 && compact_brand.contains(tok));
        (in_title, in_brand)
    };

    let mut matched_total = 0usize;
    let mut matched_weight = 0.0_f32;
    for tok in tokens {
        let (in_title, in_brand) = token_hits_title_or_brand(tok);
        if in_title {
            matched_total += 1;
            matched_weight += 1.0;
        } else if in_brand {
            matched_total += 1;
            matched_weight += 0.75;
        }
    }

    let mut matched_core = 0usize;
    for tok in core_tokens {
        let (in_title, in_brand) = token_hits_title_or_brand(tok);
        if in_title || in_brand {
            matched_core += 1;
        }
    }

    if phrase_match {
        matched_total = tokens.len();
        matched_core = core_tokens.len();
        matched_weight = matched_weight.max(tokens.len() as f32 * if phrase_in_title { 1.0 } else { 0.8 });
    }

    let is_indirect = if matched_core == 0 {
        false
    } else {
        is_indirect_or_knockoff_hit(
            query_folded,
            compact_query,
            core_tokens,
            &title_f,
            &title_spans,
            &brand_words,
            &compact_brand,
            raw_word_span,
        )
    };

    let ratio = matched_total as f32 / tokens.len() as f32;
    let tier = if matched_total == 0 || (!core_tokens.is_empty() && matched_core == 0) {
        0
    } else if !is_indirect
        && (phrase_match || (matched_core == core_tokens.len() && ratio >= 0.75))
    {
        3
    } else if !is_indirect && matched_core >= 1 && ratio >= 0.5 {
        2
    } else {
        1
    };

    let mut score = (matched_weight / tokens.len() as f32) * 100.0;
    if phrase_in_title {
        score += 18.0;
    }
    if brand_official {
        score += 25.0;
    }
    let title_starts_with_query = if compact_query.len() >= 4 {
        let starts_compact = find_compact_match_starts(&title_spans, compact_query, raw_word_span);
        starts_compact.first().is_some_and(|&pos| pos == title_spans[0].0)
    } else {
        title_words
            .first()
            .is_some_and(|w| word_matches_token(&[*w], &tokens[0]))
    };
    if title_starts_with_query {
        score += 14.0;
    }
    if is_indirect {
        score -= 40.0;
    }
    if hit.price_cents.is_some() {
        score += 6.0;
    }
    if hit.image_url.is_some() {
        score += 4.0;
    }
    if !hit.available_sizes.is_empty() {
        score += 2.0;
    }
    if !hit.specs.is_empty() {
        score += 2.0;
    }

    HitEvaluation { tier, score }
}

fn hit_completeness_score(hit: &SearchProductHit) -> u8 {
    let mut score = 0u8;
    if hit.image_url.is_some() {
        score += 2;
    }
    if !hit.available_sizes.is_empty() {
        score += 2;
    }
    if hit.material_summary.is_some() {
        score += 1;
    }
    if !hit.specs.is_empty() {
        score += 1;
    }
    if !hit.variants.is_empty() {
        score += 1;
    }
    if hit.rating.is_some() {
        score += 1;
    }
    if hit.installments_text.is_some() {
        score += 1;
    }
    score
}

fn is_better_duplicate(candidate: &SearchProductHit, existing: &SearchProductHit) -> bool {
    match (candidate.price_cents, existing.price_cents) {
        (Some(_), None) => true,
        (None, Some(_)) => false,
        (Some(cp), Some(ep)) if cp != ep => cp < ep,
        _ => hit_completeness_score(candidate) > hit_completeness_score(existing),
    }
}

fn interleave_tier_buckets(
    buckets_map: BTreeMap<String, Vec<(f32, SearchProductHit)>>,
) -> Vec<SearchProductHit> {
    if buckets_map.is_empty() {
        return Vec::new();
    }
    let mut buckets: Vec<(f32, String, std::collections::VecDeque<SearchProductHit>)> =
        buckets_map
            .into_iter()
            .map(|(store_name, mut items)| {
                items.sort_by(|(sa, a), (sb, b)| {
                    sb.partial_cmp(sa)
                        .unwrap_or(std::cmp::Ordering::Equal)
                        .then_with(|| b.price_cents.is_some().cmp(&a.price_cents.is_some()))
                        .then_with(|| b.image_url.is_some().cmp(&a.image_url.is_some()))
                        .then_with(|| {
                            a.price_cents
                                .unwrap_or(i64::MAX)
                                .cmp(&b.price_cents.unwrap_or(i64::MAX))
                        })
                });
                let top_score = items.first().map(|(s, _)| *s).unwrap_or(0.0);
                let queue = items.into_iter().map(|(_, h)| h).collect();
                (top_score, store_name, queue)
            })
            .collect();

    buckets.sort_by(|(sa, na, _), (sb, nb, _)| {
        sb.partial_cmp(sa)
            .unwrap_or(std::cmp::Ordering::Equal)
            .then_with(|| na.cmp(nb))
    });

    let mut out = Vec::new();
    loop {
        let mut progressed = false;
        for (_, _, queue) in &mut buckets {
            if let Some(hit) = queue.pop_front() {
                out.push(hit);
                progressed = true;
            }
        }
        if !progressed {
            break;
        }
    }
    out
}

pub(crate) fn rank_dedup_and_interleave(
    query: &str,
    raw_hits: Vec<SearchProductHit>,
) -> Vec<SearchProductHit> {
    let query_folded = fold_accents_lower(query);
    let compact_query = compact_alnum(query);
    let tokens = query_tokens(query);
    let core_tokens = core_query_tokens(&tokens);
    let raw_word_span = alnum_words(&query_folded).len().max(3);

    let mut seen_urls = HashSet::new();
    let mut best_by_fp: HashMap<(String, String), usize> = HashMap::new();
    let mut deduped: Vec<SearchProductHit> = Vec::with_capacity(raw_hits.len());

    for hit in raw_hits {
        let url_key = hit
            .url
            .trim_end_matches('/')
            .to_ascii_lowercase();
        if !seen_urls.insert(url_key) {
            continue;
        }
        let fp = (hit.store_key.clone(), fold_accents_lower(&hit.title));
        if let Some(&existing_idx) = best_by_fp.get(&fp) {
            if is_better_duplicate(&hit, &deduped[existing_idx]) {
                deduped[existing_idx] = hit;
            }
            continue;
        }
        let idx = deduped.len();
        best_by_fp.insert(fp, idx);
        deduped.push(hit);
    }

    // Tiers: 3 = high-precision authentic, 2 = good relevance, 1 = weak/indirect, 0 = discarded.
    let mut tiered: [BTreeMap<String, Vec<(f32, SearchProductHit)>>; 4] = [
        BTreeMap::new(),
        BTreeMap::new(),
        BTreeMap::new(),
        BTreeMap::new(),
    ];

    for hit in deduped {
        let eval = evaluate_hit_relevance(
            &hit,
            &query_folded,
            &compact_query,
            &tokens,
            &core_tokens,
            raw_word_span,
        );
        if eval.tier == 0 {
            continue;
        }
        tiered[eval.tier as usize]
            .entry(hit.store_name.clone())
            .or_default()
            .push((eval.score, hit));
    }

    let tier3 = interleave_tier_buckets(std::mem::take(&mut tiered[3]));
    let tier2 = interleave_tier_buckets(std::mem::take(&mut tiered[2]));
    let tier1 = interleave_tier_buckets(std::mem::take(&mut tiered[1]));

    if tier3.len() >= 3 {
        let mut result = tier3;
        if result.len() < 8 {
            result.extend(tier2);
        }
        result
    } else if !tier3.is_empty() || !tier2.is_empty() {
        let mut result = tier3;
        result.extend(tier2);
        result
    } else {
        tier1
    }
}

fn recompute_store_status_counts(
    statuses: &mut [StoreSearchStatus],
    provider_urls: &[HashSet<String>],
    surviving_hits: &[SearchProductHit],
) {
    let surviving_urls: HashSet<String> = surviving_hits
        .iter()
        .map(|h| h.url.trim_end_matches('/').to_ascii_lowercase())
        .collect();
    for (status, urls) in statuses.iter_mut().zip(provider_urls.iter()) {
        if status.ok {
            status.hit_count = urls
                .iter()
                .filter(|u| surviving_urls.contains(u.as_str()))
                .count() as u32;
        }
    }
}

pub fn search_products_multi_store(
    query: String,
    segment: SearchSegment,
    max_per_store: u32,
) -> Result<MultiStoreSearchResponse, CoreError> {
    let clean_query = validate_search_query(&query)?;
    let max_items = clamp_max_per_store(max_per_store);
    let client = search_client()?;
    let providers = select_providers_for_query(&clean_query, segment);

    let mut statuses = Vec::with_capacity(providers.len());
    let mut provider_urls: Vec<HashSet<String>> = Vec::with_capacity(providers.len());
    let mut all_hits = Vec::new();

    std::thread::scope(|scope| {
        let handles: Vec<_> = providers
            .into_iter()
            .map(|provider| {
                let q = clean_query.as_str();
                scope.spawn(move || match provider {
                    SearchProvider::Vtex(store) => search_vtex_store(client, store, q, max_items),
                    SearchProvider::AmazonBr => search_amazon_br(client, q, max_items),
                    SearchProvider::Buscape => search_buscape(client, q, max_items),
                })
            })
            .collect();

        for handle in handles {
            if let Ok((status, hits)) = handle.join() {
                let urls = hits
                    .iter()
                    .map(|h| h.url.trim_end_matches('/').to_ascii_lowercase())
                    .collect();
                provider_urls.push(urls);
                statuses.push(status);
                all_hits.extend(hits);
            }
        }
    });

    let mut hits = rank_dedup_and_interleave(&clean_query, all_hits);
    let mut counts_by_store: HashMap<String, usize> = HashMap::new();
    hits.retain(|hit| {
        let count = counts_by_store.entry(hit.store_key.clone()).or_insert(0);
        if *count >= max_items {
            return false;
        }
        *count += 1;
        true
    });
    recompute_store_status_counts(&mut statuses, &provider_urls, &hits);

    Ok(MultiStoreSearchResponse {
        query: clean_query,
        hits,
        store_statuses: statuses,
    })
}

fn clean_amazon_brand(raw: &str) -> Option<String> {
    let clean = sanitize_text(raw);
    let trimmed = clean
        .trim_start_matches("Visite a loja ")
        .trim_start_matches("Marca: ")
        .trim_start_matches("Brand: ")
        .trim();
    if trimmed.is_empty() {
        None
    } else {
        Some(truncate_chars(trimmed, 60))
    }
}

fn parse_amazon_details_html(url: &str, html: &str) -> Result<ProductDetailsResult, CoreError> {
    if is_antibot_html(html) {
        return Err(CoreError::Network {
            reason: "Bloqueio anti-bot (CAPTCHA)".to_string(),
        });
    }

    let doc = Html::parse_document(html);
    let mut specs = Vec::new();
    let mut seen_keys = HashSet::new();
    let mut variants = Vec::new();
    let mut seen_variants = HashSet::new();

    let byline_sel = Selector::parse("#bylineInfo").expect("valid byline selector");
    let mut brand = doc
        .select(&byline_sel)
        .next()
        .and_then(|el| clean_amazon_brand(&element_text(&el)));

    let tr_sel = Selector::parse(
        "#productDetails_techSpec_section_1 tr, #productDetails_detailBullets_sections1 tr, #productOverview_feature_div tr",
    )
    .expect("valid amazon tr selector");
    let th_sel = Selector::parse("th").expect("valid th selector");
    let td_sel = Selector::parse("td").expect("valid td selector");

    for row in doc.select(&tr_sel) {
        let key = row.select(&th_sel).next().map(|el| element_text(&el));
        let val = row.select(&td_sel).next().map(|el| element_text(&el));
        let (k, v) = match (key, val) {
            (Some(k), Some(v)) => (k, v),
            _ => {
                let tds: Vec<_> = row.select(&td_sel).collect();
                if tds.len() >= 2 {
                    (element_text(&tds[0]), element_text(&tds[1]))
                } else {
                    continue;
                }
            }
        };
        if brand.is_none() && fold_accents_lower(&k) == "marca" {
            brand = Some(truncate_chars(&v, 60));
        }
        push_spec_if_valid(&mut specs, &mut seen_keys, &k, &v);
    }

    let bullet_sel =
        Selector::parse("#detailBullets_feature_div li").expect("valid amazon bullets selector");
    for li in doc.select(&bullet_sel) {
        let txt = element_text(&li);
        if let Some((k, v)) = txt.split_once(':') {
            let k_clean = k.trim();
            let v_clean = v.trim();
            if brand.is_none() && fold_accents_lower(k_clean) == "marca" {
                brand = Some(truncate_chars(v_clean, 60));
            }
            push_spec_if_valid(&mut specs, &mut seen_keys, k_clean, v_clean);
        }
    }

    let size_li_sel =
        Selector::parse("#variation_size_name li").expect("valid amazon size li selector");
    let size_text_sel = Selector::parse(".swatch-title-text-display, .a-size-base, button")
        .expect("valid size text selector");
    for li in doc.select(&size_li_sel) {
        let class_attr = li.value().attr("class").unwrap_or("").to_ascii_lowercase();
        if class_attr.contains("swatch-hidden") {
            continue;
        }
        let available = !class_attr.contains("swatchunavailable")
            && !class_attr.contains("unavailable");
        let label = li
            .select(&size_text_sel)
            .map(|el| element_text(&el))
            .find(|s| !s.is_empty())
            .or_else(|| {
                li.value().attr("title").map(|t| {
                    t.trim_start_matches("Clique para selecionar ")
                        .trim_start_matches("Click to select ")
                        .trim()
                        .to_string()
                })
            })
            .unwrap_or_default();
        let label = sanitize_text(&label);
        if label.is_empty() || label.chars().count() > 28 {
            continue;
        }
        let key = ("tamanho".to_string(), fold_accents_lower(&label));
        if seen_variants.insert(key) {
            variants.push(ProductVariantOption {
                group: "Tamanho".to_string(),
                label,
                available,
                price_cents: None,
                sku_url: None,
            });
        }
    }

    let size_opt_sel = Selector::parse("#native_dropdown_selected_size_name option")
        .expect("valid size option selector");
    for opt in doc.select(&size_opt_sel) {
        let val = opt.value().attr("value").unwrap_or("").trim();
        let label = element_text(&opt);
        if label.is_empty()
            || val.is_empty()
            || val == "-1"
            || fold_accents_lower(&label).starts_with("selecionar")
        {
            continue;
        }
        let class_attr = opt.value().attr("class").unwrap_or("").to_ascii_lowercase();
        let disabled = opt.value().attr("disabled").is_some();
        let available = !disabled && !class_attr.contains("dropdownunavailable");
        let key = ("tamanho".to_string(), fold_accents_lower(&label));
        if seen_variants.insert(key) {
            variants.push(ProductVariantOption {
                group: "Tamanho".to_string(),
                label,
                available,
                price_cents: None,
                sku_url: None,
            });
        }
    }

    let color_li_sel =
        Selector::parse("#variation_color_name li").expect("valid amazon color li selector");
    let img_sel = Selector::parse("img[alt]").expect("valid img alt selector");
    for li in doc.select(&color_li_sel) {
        let class_attr = li.value().attr("class").unwrap_or("").to_ascii_lowercase();
        let available = !class_attr.contains("swatchunavailable")
            && !class_attr.contains("unavailable");
        let label = li
            .select(&img_sel)
            .next()
            .and_then(|img| img.value().attr("alt"))
            .map(sanitize_text)
            .or_else(|| {
                li.value().attr("title").map(|t| {
                    sanitize_text(
                        t.trim_start_matches("Clique para selecionar ")
                            .trim_start_matches("Click to select "),
                    )
                })
            })
            .unwrap_or_default();
        if label.is_empty() || label.chars().count() > 36 {
            continue;
        }
        let key = ("cor".to_string(), fold_accents_lower(&label));
        if seen_variants.insert(key) {
            variants.push(ProductVariantOption {
                group: "Cor".to_string(),
                label,
                available,
                price_cents: None,
                sku_url: None,
            });
        }
    }

    let desc_sel = Selector::parse("#feature-bullets ul li span.a-list-item, #productDescription")
        .expect("valid desc selector");
    let desc_parts: Vec<String> = doc
        .select(&desc_sel)
        .map(|el| element_text(&el))
        .filter(|s| s.chars().count() >= 12)
        .take(3)
        .collect();
    let description_snippet = if desc_parts.is_empty() {
        None
    } else {
        Some(truncate_chars(&desc_parts.join(" • "), 280))
    };

    let specs = finalize_specs(specs);
    let material_summary = extract_material_summary(&specs);
    sort_variants_in_place(&mut variants);
    let available_sizes = extract_sorted_available_sizes(&variants);

    Ok(ProductDetailsResult {
        url: url.to_string(),
        brand,
        material_summary,
        available_sizes,
        variants,
        specs,
        description_snippet,
    })
}

fn find_buscape_attributes(val: &Value, depth: u8, specs: &mut Vec<ProductSpec>, seen: &mut HashSet<String>) {
    if depth > 7 {
        return;
    }
    match val {
        Value::Object(map) => {
            for attr_key in ["attributes", "highlightedFeatures", "specifications", "technicalSheet"] {
                if let Some(Value::Array(arr)) = map.get(attr_key) {
                    for item in arr {
                        match item {
                            Value::Object(m) => {
                                let k = get_string_ci(m, "name")
                                    .or_else(|| get_string_ci(m, "title"))
                                    .or_else(|| get_string_ci(m, "label"));
                                let v = get_ci(m, "value")
                                    .or_else(|| get_ci(m, "values"))
                                    .and_then(json_value_to_clean_string);
                                if let (Some(k), Some(v)) = (k, v) {
                                    push_spec_if_valid(specs, seen, &k, &v);
                                }
                            }
                            Value::String(s) => {
                                if let Some((k, v)) = s.split_once(':') {
                                    push_spec_if_valid(specs, seen, k, v);
                                }
                            }
                            _ => {}
                        }
                    }
                }
            }
            for child in map.values() {
                find_buscape_attributes(child, depth + 1, specs, seen);
            }
        }
        Value::Array(arr) => {
            for child in arr.iter().take(6) {
                find_buscape_attributes(child, depth + 1, specs, seen);
            }
        }
        _ => {}
    }
}

fn find_json_string_by_keys(val: &Value, target_keys: &[&str], depth: u8) -> Option<String> {
    if depth > 7 {
        return None;
    }
    match val {
        Value::Object(map) => {
            for key in target_keys {
                if let Some(found) = get_string_ci(map, key) {
                    if found.chars().count() >= 2 && found.chars().count() <= 600 {
                        return Some(found);
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_string_by_keys(child, target_keys, depth + 1) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => {
            for child in arr.iter().take(4) {
                if let Some(found) = find_json_string_by_keys(child, target_keys, depth + 1) {
                    return Some(found);
                }
            }
            None
        }
        _ => None,
    }
}

fn parse_buscape_details_html(url: &str, html: &str) -> Result<ProductDetailsResult, CoreError> {
    if is_antibot_html(html) {
        return Err(CoreError::Network {
            reason: "Bloqueio anti-bot (CAPTCHA)".to_string(),
        });
    }

    let mut specs = Vec::new();
    let mut seen_keys = HashSet::new();
    let mut brand = None;
    let mut description_snippet = None;

    if let Some(next_data) = extract_next_data_json(html) {
        find_buscape_attributes(&next_data, 0, &mut specs, &mut seen_keys);
        brand = find_json_string_by_keys(&next_data, &["brandName", "brand"], 0)
            .map(|b| truncate_chars(&b, 60));
        description_snippet =
            find_json_string_by_keys(&next_data, &["shortDescription", "description"], 0)
                .map(|d| truncate_chars(&d, 280));
    }

    if specs.is_empty() {
        let generic = parse_generic_details_html(url, html)?;
        return Ok(ProductDetailsResult {
            url: url.to_string(),
            brand: brand.or(generic.brand),
            material_summary: generic.material_summary,
            available_sizes: generic.available_sizes,
            variants: generic.variants,
            specs: generic.specs,
            description_snippet: description_snippet.or(generic.description_snippet),
        });
    }

    let specs = finalize_specs(specs);
    let material_summary = extract_material_summary(&specs);

    Ok(ProductDetailsResult {
        url: url.to_string(),
        brand,
        material_summary,
        available_sizes: Vec::new(),
        variants: Vec::new(),
        specs,
        description_snippet,
    })
}

fn collect_jsonld_details(
    val: &Value,
    brand: &mut Option<String>,
    material: &mut Option<String>,
    description: &mut Option<String>,
    specs: &mut Vec<ProductSpec>,
    seen_keys: &mut HashSet<String>,
) {
    match val {
        Value::Object(map) => {
            let is_prod = get_ci(map, "@type").is_some_and(|t| match t {
                Value::String(s) => s.to_ascii_lowercase().ends_with("product"),
                Value::Array(arr) => arr
                    .iter()
                    .any(|x| x.as_str().is_some_and(|s| s.to_ascii_lowercase().ends_with("product"))),
                _ => false,
            });
            if is_prod {
                if brand.is_none() {
                    *brand = get_ci(map, "brand").and_then(|b| match b {
                        Value::String(s) => {
                            let c = sanitize_text(s);
                            if c.is_empty() { None } else { Some(c) }
                        }
                        Value::Object(bm) => get_string_ci(bm, "name"),
                        _ => None,
                    });
                }
                if material.is_none() {
                    *material = get_string_ci(map, "material");
                    if let Some(ref mat) = material {
                        push_spec_if_valid(specs, seen_keys, "Material", mat);
                    }
                }
                if let Some(color) = get_string_ci(map, "color") {
                    push_spec_if_valid(specs, seen_keys, "Cor", &color);
                }
                if description.is_none() {
                    *description = get_string_ci(map, "description").map(|d| truncate_chars(&d, 280));
                }
                if let Some(Value::Array(props)) = get_ci(map, "additionalProperty") {
                    for p in props {
                        if let Some(pm) = p.as_object() {
                            if let (Some(k), Some(v)) = (
                                get_string_ci(pm, "name"),
                                get_ci(pm, "value").and_then(json_value_to_clean_string),
                            ) {
                                push_spec_if_valid(specs, seen_keys, &k, &v);
                            }
                        }
                    }
                }
            }
            if let Some(graph) = get_ci(map, "@graph") {
                collect_jsonld_details(graph, brand, material, description, specs, seen_keys);
            }
        }
        Value::Array(arr) => {
            for item in arr {
                collect_jsonld_details(item, brand, material, description, specs, seen_keys);
            }
        }
        _ => {}
    }
}

fn parse_generic_details_html(url: &str, html: &str) -> Result<ProductDetailsResult, CoreError> {
    if is_antibot_html(html) {
        return Err(CoreError::Network {
            reason: "Bloqueio anti-bot (CAPTCHA)".to_string(),
        });
    }

    let doc = Html::parse_document(html);
    let mut brand = None;
    let mut material = None;
    let mut description_snippet = None;
    let mut specs = Vec::new();
    let mut seen_keys = HashSet::new();

    let ld_sel = Selector::parse(r#"script[type="application/ld+json"]"#).expect("valid ld selector");
    for script in doc.select(&ld_sel) {
        let raw = script.text().collect::<String>();
        if let Ok(val) = serde_json::from_str::<Value>(raw.trim()) {
            collect_jsonld_details(
                &val,
                &mut brand,
                &mut material,
                &mut description_snippet,
                &mut specs,
                &mut seen_keys,
            );
        }
    }

    let tr_sel = Selector::parse("table tr").expect("valid tr selector");
    let th_sel = Selector::parse("th").expect("valid th selector");
    let td_sel = Selector::parse("td").expect("valid td selector");
    for row in doc.select(&tr_sel) {
        let (k, v) = if let (Some(th), Some(td)) = (row.select(&th_sel).next(), row.select(&td_sel).next()) {
            (element_text(&th), element_text(&td))
        } else {
            let tds: Vec<_> = row.select(&td_sel).collect();
            if tds.len() == 2 {
                (element_text(&tds[0]), element_text(&tds[1]))
            } else {
                continue;
            }
        };
        if k.chars().count() <= 40 && v.chars().count() <= 160 {
            push_spec_if_valid(&mut specs, &mut seen_keys, &k, &v);
        }
    }

    let dl_sel = Selector::parse("dl").expect("valid dl selector");
    let dt_sel = Selector::parse("dt").expect("valid dt selector");
    let dd_sel = Selector::parse("dd").expect("valid dd selector");
    for dl in doc.select(&dl_sel) {
        let dts: Vec<_> = dl.select(&dt_sel).collect();
        let dds: Vec<_> = dl.select(&dd_sel).collect();
        for (dt, dd) in dts.into_iter().zip(dds.into_iter()) {
            push_spec_if_valid(&mut specs, &mut seen_keys, &element_text(&dt), &element_text(&dd));
        }
    }

    let specs = finalize_specs(specs);
    let material_summary = material
        .map(|m| truncate_chars(&normalize_colon_spacing(&m), 120))
        .or_else(|| extract_material_summary(&specs));

    Ok(ProductDetailsResult {
        url: url.to_string(),
        brand,
        material_summary,
        available_sizes: Vec::new(),
        variants: Vec::new(),
        specs,
        description_snippet,
    })
}

pub(crate) fn parse_product_details_html(
    url: &str,
    html: &str,
) -> Result<ProductDetailsResult, CoreError> {
    let host = Url::parse(url)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .unwrap_or_default();

    if host.ends_with("amazon.com.br") {
        parse_amazon_details_html(url, html)
    } else if host.ends_with("buscape.com.br") {
        parse_buscape_details_html(url, html)
    } else {
        parse_generic_details_html(url, html)
    }
}

pub fn fetch_product_details(url: String) -> Result<ProductDetailsResult, CoreError> {
    let normalized = normalize_product_url(&url)?;
    let bypass_proxy = is_loopback_url(&normalized);
    let client = details_client(bypass_proxy)?;
    let html = fetch_text(client, &normalized, false)?;
    parse_product_details_html(&normalized, &html)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_search_query_bounds() {
        assert!(validate_search_query("   ").is_err());
        assert!(validate_search_query("").is_err());
        assert_eq!(
            validate_search_query("  short   masculino  ").unwrap(),
            "short masculino"
        );
        let too_long = "a".repeat(121);
        assert!(validate_search_query(&too_long).is_err());
        let ok_boundary = "a".repeat(120);
        assert!(validate_search_query(&ok_boundary).is_ok());
    }

    #[test]
    fn parses_vtex_fashion_sizes_stock_material_and_filters_junk_specs() {
        let fixture = r#"[
          {
            "productId": "1001",
            "productName": "Short Masculino Treino Dry Fit",
            "brand": "Under Armour",
            "link": "https://www.underarmour.com.br/short-treino/p",
            "categories": ["/Masculino/Roupas/Shorts/"],
            "allSpecifications": ["Material", "Modelagem", "Gênero", "IdModelo", "Pirâmide", "Mundo", "Coleção", "Cor"],
            "Material": ["92% Poliéster, 8% Elastano"],
            "Modelagem": ["Solta"],
            "Gênero": ["Masculino"],
            "Cor": ["Preto"],
            "IdModelo": ["998877"],
            "Pirâmide": ["Core"],
            "Mundo": ["Performance"],
            "Coleção": ["SS26"],
            "items": [
              {
                "variations": ["Tamanho", "Cor"],
                "Tamanho": ["GG"],
                "Cor": ["Preto"],
                "images": [{"imageUrl": "http://cdn.underarmour.com.br/short-preto.jpg"}],
                "sellers": [{"commertialOffer": {"Price": 149.9, "ListPrice": 199.9, "AvailableQuantity": 5, "Installments": [{"NumberOfInstallments": 3, "Value": 49.97, "InterestRate": 0}]}}]
              },
              {
                "variations": ["Tamanho", "Cor"],
                "Tamanho": ["M"],
                "Cor": ["Preto"],
                "images": [{"imageUrl": "http://cdn.underarmour.com.br/short-preto.jpg"}],
                "sellers": [{"commertialOffer": {"Price": 139.9, "ListPrice": 199.9, "AvailableQuantity": 2}}]
              },
              {
                "variations": ["Tamanho", "Cor"],
                "Tamanho": ["P"],
                "Cor": ["Preto"],
                "sellers": [{"commertialOffer": {"Price": 129.9, "AvailableQuantity": 0}}]
              },
              {
                "variations": ["Tamanho", "Cor"],
                "Tamanho": ["G"],
                "Cor": ["Preto"],
                "sellers": [{"commertialOffer": {"Price": 149.9, "AvailableQuantity": 3}}]
              }
            ]
          }
        ]"#;

        let hits = parse_vtex_json(
            fixture,
            "Under Armour",
            "under_armour",
            "https://www.underarmour.com.br",
            false,
            8,
        )
        .unwrap();

        assert_eq!(hits.len(), 1);
        let h = &hits[0];
        assert_eq!(h.title, "Short Masculino Treino Dry Fit");
        assert_eq!(h.brand.as_deref(), Some("Under Armour"));
        assert_eq!(
            h.image_url.as_deref(),
            Some("https://cdn.underarmour.com.br/short-preto.jpg")
        );
        // Lowest AVAILABLE SKU price is M (139.90), NOT out-of-stock P (129.90)
        assert_eq!(h.price_cents, Some(13990));
        assert_eq!(h.list_price_cents, Some(19990));
        assert_eq!(h.available_sizes, vec!["M", "G", "GG"]);
        assert_eq!(
            h.material_summary.as_deref(),
            Some("92% Poliéster, 8% Elastano")
        );
        assert!(!h.needs_detail_fetch);

        let p_var = h
            .variants
            .iter()
            .find(|v| v.group == "Tamanho" && v.label == "P")
            .unwrap();
        assert!(!p_var.available);

        let spec_keys: Vec<&str> = h.specs.iter().map(|s| s.key.as_str()).collect();
        assert!(spec_keys.contains(&"Material"));
        assert!(spec_keys.contains(&"Modelagem"));
        assert!(!spec_keys.contains(&"IdModelo"));
        assert!(!spec_keys.contains(&"Pirâmide"));
        assert!(!spec_keys.contains(&"Mundo"));
        assert!(!spec_keys.contains(&"Coleção"));
        assert_eq!(h.category_hint.as_deref(), Some("Shorts"));
    }

    #[test]
    fn parses_vtex_tech_duplicate_case_keys_html_strip_and_intelligent_search() {
        let catalog_fixture = r#"[
          {
            "productId": "sam-1",
            "productName": "Smart TV Samsung 55\" <b>4K</b>",
            "brand": "Samsung",
            "BRAND": "SAMSUNG",
            "link": "/smart-tv-55/p",
            "categories": ["/TV e Audio/Smart TV/"],
            "allSpecifications": ["Voltagem", "Tela", "clusterHighlights"],
            "Voltagem": ["<span>Bivolt</span><br/>110V &amp; 220V"],
            "Tela": ["55&quot; LED 4K"],
            "clusterHighlights": ["internal-flag"],
            "items": [
              {
                "variations": ["Voltagem"],
                "Voltagem": ["Bivolt"],
                "images": [{"imageUrl": "http://samsung.com/tv.jpg"}],
                "sellers": [{"commertialOffer": {"Price": 2499.9, "ListPrice": 2999.0, "AvailableQuantity": 4}}]
              }
            ]
          }
        ]"#;

        let cat_hits = parse_vtex_json(
            catalog_fixture,
            "Samsung Brasil",
            "samsung",
            "https://shop.samsung.com/br",
            false,
            8,
        )
        .unwrap();
        assert_eq!(cat_hits.len(), 1);
        assert_eq!(cat_hits[0].title, "Smart TV Samsung 55\" 4K");
        assert_eq!(cat_hits[0].brand.as_deref(), Some("Samsung"));
        assert_eq!(
            cat_hits[0].url,
            "https://shop.samsung.com/br/smart-tv-55/p"
        );
        let volt = cat_hits[0]
            .specs
            .iter()
            .find(|s| s.key == "Voltagem")
            .unwrap();
        assert_eq!(volt.value, "Bivolt 110V & 220V");
        let tela = cat_hits[0].specs.iter().find(|s| s.key == "Tela").unwrap();
        assert_eq!(tela.value, "55\" LED 4K");
        assert!(!cat_hits[0]
            .specs
            .iter()
            .any(|s| s.key == "clusterHighlights"));

        // Intelligent Search format (Fast Shop)
        let is_fixture = r#"{
          "products": [
            {
              "productId": "fs-9",
              "productName": "Air Fryer Philips Walita",
              "brand": "Philips Walita",
              "link": "https://site.fastshop.com.br/air-fryer-philips/p",
              "properties": [
                {"name": "Voltagem", "values": ["127V"]},
                {"name": "Capacidade", "values": ["4,1 L"]},
                {"name": "skuSpecifications", "values": ["ignore"]}
              ],
              "items": [
                {
                  "variations": [{"name": "Voltagem", "values": ["127V"]}],
                  "images": [{"imageUrl": "https://cdn.fastshop.com.br/af.jpg"}],
                  "sellers": [{"commertialOffer": {"Price": 449.9, "ListPrice": 599.9, "IsAvailable": true, "Installments": [{"NumberOfInstallments": 10, "Value": 44.99, "InterestRate": 0}]}}]
                }
              ]
            }
          ]
        }"#;

        let is_hits = parse_vtex_json(
            is_fixture,
            "Fast Shop",
            "fast_shop",
            "https://site.fastshop.com.br",
            true,
            8,
        )
        .unwrap();
        assert_eq!(is_hits.len(), 1);
        assert_eq!(is_hits[0].price_cents, Some(44990));
        assert_eq!(
            is_hits[0].installments_text.as_deref(),
            Some("10x de R$ 44,99 sem juros")
        );
        assert!(is_hits[0].specs.iter().any(|s| s.key == "Capacidade" && s.value == "4,1 L"));
        assert!(is_hits[0].variants.iter().any(|v| v.group == "Voltagem" && v.label == "127V" && v.available));
    }

    #[test]
    fn parses_amazon_search_details_and_aborts_cleanly_on_captcha() {
        let search_html = r#"
        <html><body>
          <div data-component-type="s-search-result" data-asin="B09XYZ1234">
            <h2 class="a-size-mini"><span>Under Armour</span></h2>
            <h2><a href="/dp/B09XYZ1234/ref=sr_1_1"><span>Short Masculino Launch 7</span></a></h2>
            <img class="s-image" src="http://m.media-amazon.com/images/I/short.jpg" />
            <span class="a-price"><span class="a-offscreen">R$ 159,90</span></span>
            <span class="a-price a-text-price"><span class="a-offscreen">R$ 199,90</span></span>
            <span>em até 3x de R$ 53,30 sem juros</span>
            <span class="a-icon-alt">4,7 de 5 estrelas</span>
            <a href="/dp/B09XYZ1234#customerReviews"><span class="a-size-base s-underline-text">1.234</span></a>
          </div>
        </body></html>
        "#;
        let hits = parse_amazon_search_html(search_html, 8).unwrap();
        assert_eq!(hits.len(), 1);
        let h = &hits[0];
        assert_eq!(h.url, "https://www.amazon.com.br/dp/B09XYZ1234");
        assert_eq!(h.title, "Short Masculino Launch 7");
        assert_eq!(h.price_cents, Some(15990));
        assert_eq!(h.list_price_cents, Some(19990));
        assert_eq!(
            h.image_url.as_deref(),
            Some("https://m.media-amazon.com/images/I/short.jpg")
        );
        assert_eq!(h.rating, Some(4.7));
        assert_eq!(h.review_count, Some(1234));
        assert_eq!(
            h.installments_text.as_deref(),
            Some("3x de R$ 53,30 sem juros")
        );
        assert!(h.needs_detail_fetch);

        let details_html = r#"
        <html><body>
          <a id="bylineInfo">Visite a loja Under Armour</a>
          <div id="variation_size_name">
            <ul>
              <li class="swatchAvailable"><span class="swatch-title-text-display">M</span></li>
              <li class="swatchUnavailable"><span class="swatch-title-text-display">P</span></li>
              <li class="swatchAvailable"><span class="swatch-title-text-display">G</span></li>
            </ul>
          </div>
          <div id="variation_color_name">
            <ul>
              <li class="swatchAvailable"><img alt="Preto" /></li>
            </ul>
          </div>
          <table id="productDetails_techSpec_section_1">
            <tr><th>Material</th><td>100% Poliéster</td></tr>
            <tr><th>Gênero</th><td>Masculino</td></tr>
          </table>
          <div id="detailBullets_feature_div">
            <ul>
              <li><span>ASIN ‏ : ‎ B09XYZ1234</span></li>
              <li><span>Origem ‏ : ‎ Importado</span></li>
            </ul>
          </div>
        </body></html>
        "#;
        let details =
            parse_product_details_html("https://www.amazon.com.br/dp/B09XYZ1234", details_html)
                .unwrap();
        assert_eq!(details.brand.as_deref(), Some("Under Armour"));
        assert_eq!(details.material_summary.as_deref(), Some("100% Poliéster"));
        assert_eq!(details.available_sizes, vec!["M", "G"]);
        assert!(details.variants.iter().any(|v| v.group == "Tamanho" && v.label == "P" && !v.available));
        assert!(details.variants.iter().any(|v| v.group == "Cor" && v.label == "Preto" && v.available));
        assert!(details.specs.iter().any(|s| s.key == "Origem" && s.value == "Importado"));
        assert!(!details.specs.iter().any(|s| s.key == "ASIN"));

        let captcha_html = r#"<html><head><title>Robot Check</title></head><body>Digite os caracteres que você vê abaixo</body></html>"#;
        assert!(parse_amazon_search_html(captcha_html, 8).is_err());
        assert!(
            parse_product_details_html("https://www.amazon.com.br/dp/B09XYZ1234", captcha_html)
                .is_err()
        );
    }

    #[test]
    fn parses_buscape_next_data_and_html_fallback() {
        let next_html = r#"
        <html><body>
          <script id="__NEXT_DATA__" type="application/json">
          {
            "props": {
              "pageProps": {
                "initialReduxState": {
                  "search": {
                    "hits": {
                      "hits": [
                        {
                          "id": "bp-1",
                          "name": "Tênis Olympikus Corre 3",
                          "url": "/tenis/tenis-olympikus-corre-3",
                          "thumbnail": "http://i.zst.com.br/corre3.jpg",
                          "categoryName": "Tênis de Corrida",
                          "bestOffer": {
                            "merchantName": "Netshoes",
                            "price": 399.90,
                            "oldPrice": 499.90,
                            "installments": {"numberOfInstallments": 8, "value": 49.99, "interestFree": true}
                          }
                        },
                        {
                          "id": "bp-2",
                          "name": "Fone JBL Tune 520BT",
                          "url": "/fone-de-ouvido/jbl-520bt",
                          "thumbnail": "https://i.zst.com.br/jbl.jpg",
                          "bestOffer": {
                            "merchantName": "Magazine Luiza",
                            "price": 249.00
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
          }
          </script>
        </body></html>
        "#;
        let hits = parse_buscape_search_html(next_html, 8).unwrap();
        assert_eq!(hits.len(), 2);
        assert_eq!(hits[0].store_name, "Netshoes");
        assert_eq!(hits[0].store_key, "netshoes");
        assert_eq!(hits[0].price_cents, Some(39990));
        assert_eq!(hits[0].list_price_cents, Some(49990));
        assert_eq!(
            hits[0].url,
            "https://www.buscape.com.br/tenis/tenis-olympikus-corre-3"
        );
        assert_eq!(
            hits[0].image_url.as_deref(),
            Some("https://i.zst.com.br/corre3.jpg")
        );
        assert_eq!(
            hits[0].installments_text.as_deref(),
            Some("8x de R$ 49,99 sem juros")
        );
        assert!(hits[0].needs_detail_fetch);
        assert_eq!(hits[1].store_name, "Magazine Luiza");
        assert_eq!(hits[1].store_key, "magazineluiza");

        // HTML SSR fallback
        let ssr_html = r#"
        <html><body>
          <a data-testid="product-card::card" href="/celular/galaxy-s24">
            <img src="https://i.zst.com.br/s24.jpg" />
            <h2 data-testid="product-card::name">Samsung Galaxy S24</h2>
            <p data-testid="product-card::price">R$ 3.499,00</p>
            <span data-testid="product-card::installment">10x de R$ 349,90</span>
            <span data-testid="product-card::merchant">Via KaBuM!</span>
          </a>
        </body></html>
        "#;
        let ssr_hits = parse_buscape_search_html(ssr_html, 8).unwrap();
        assert_eq!(ssr_hits.len(), 1);
        assert_eq!(ssr_hits[0].store_name, "KaBuM!");
        assert_eq!(ssr_hits[0].store_key, "kabum");
        assert_eq!(ssr_hits[0].price_cents, Some(349900));
        assert_eq!(
            ssr_hits[0].url,
            "https://www.buscape.com.br/celular/galaxy-s24"
        );
    }

    #[test]
    fn routes_segments_and_interleaves_multiple_stores() {
        let fashion_providers = select_providers_for_query("short masculino academia", SearchSegment::All);
        assert!(fashion_providers.len() >= 6);
        assert!(fashion_providers.iter().any(|p| matches!(p, SearchProvider::AmazonBr)));
        assert!(fashion_providers.iter().any(|p| matches!(p, SearchProvider::Buscape)));
        assert!(fashion_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "under_armour")));

        let tech_providers = select_providers_for_query("fone bluetooth samsung", SearchSegment::All);
        assert!(tech_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "fast_shop")));
        assert!(tech_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "samsung")));

        let health_providers = select_providers_for_query("creatina monohidratada", SearchSegment::All);
        assert!(health_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "drogaria_sp")));
        assert!(health_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "pague_menos")));

        let neutral_providers = select_providers_for_query("presente", SearchSegment::All);
        assert!(neutral_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "cea")));
        assert!(neutral_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "fast_shop")));
        assert!(neutral_providers.iter().any(|p| matches!(p, SearchProvider::Vtex(s) if s.key == "drogaria_sp")));

        // Interleaving verification
        let mk = |id: &str, store: &str, title: &str, price: i64| SearchProductHit {
            id: id.to_string(),
            title: title.to_string(),
            url: format!("https://example.com/{id}"),
            store_name: store.to_string(),
            store_key: store.to_ascii_lowercase(),
            brand: None,
            image_url: None,
            price_cents: Some(price),
            list_price_cents: None,
            currency: "BRL".to_string(),
            installments_text: None,
            rating: None,
            review_count: None,
            available_sizes: Vec::new(),
            material_summary: None,
            variants: Vec::new(),
            specs: Vec::new(),
            category_hint: None,
            needs_detail_fetch: false,
        };
        let input = vec![
            mk("1", "C&A", "Short Academia A", 5990),
            mk("2", "C&A", "Short Academia B", 6990),
            mk("3", "Amazon", "Short Academia C", 7990),
            mk("4", "Amazon", "Short Academia D", 8990),
            mk("5", "Olympikus", "Short Academia E", 9990),
        ];
        let ranked = rank_dedup_and_interleave("short academia", input);
        assert_eq!(ranked.len(), 5);
        let top3_stores: HashSet<&str> = ranked.iter().take(3).map(|h| h.store_name.as_str()).collect();
        assert_eq!(top3_stores.len(), 3, "first 3 results must span 3 different stores");
    }

    #[test]
    fn parses_generic_jsonld_details_and_buscape_attributes() {
        let buscape_detail = r#"
        <html><body>
          <script id="__NEXT_DATA__" type="application/json">
          {
            "props": {
              "pageProps": {
                "product": {
                  "brand": "Nike",
                  "description": "Tênis leve para corrida diária",
                  "attributes": [
                    {"name": "Indicado para", "value": "Corrida"},
                    {"name": "Material", "value": "Mesh respirável"}
                  ]
                }
              }
            }
          }
          </script>
        </body></html>
        "#;
        let bp = parse_product_details_html("https://www.buscape.com.br/tenis/nike", buscape_detail).unwrap();
        assert_eq!(bp.brand.as_deref(), Some("Nike"));
        assert_eq!(bp.material_summary.as_deref(), Some("Mesh respirável"));
        assert!(bp.specs.iter().any(|s| s.key == "Indicado para" && s.value == "Corrida"));

        let generic_html = r#"
        <html><head>
          <script type="application/ld+json">
          {"@type":"Product","brand":{"name":"Sony"},"material":"Alumínio","color":"Prata","additionalProperty":[{"name":"Bluetooth","value":"5.2"}]}
          </script>
        </head><body></body></html>
        "#;
        let gen = parse_product_details_html("https://www.lojaexemplo.com.br/p/1", generic_html).unwrap();
        assert_eq!(gen.brand.as_deref(), Some("Sony"));
        assert_eq!(gen.material_summary.as_deref(), Some("Alumínio"));
        assert!(gen.specs.iter().any(|s| s.key == "Bluetooth" && s.value == "5.2"));
        assert!(gen.specs.iter().any(|s| s.key == "Cor" && s.value == "Prata"));
    }

    #[test]
    fn sorts_size_variants_logically_for_vtex_and_amazon() {
        let vtex_fixture = r#"[
          {
            "productId": "cea-1",
            "productName": "short esportivo masculino dry",
            "brand": "C&A",
            "link": "https://www.cea.com.br/short-esportivo/p",
            "allSpecifications": ["Composição"],
            "Composição": ["Corpo:92% Poliéster, Forro:100% Poliamida"],
            "items": [
              {"variations": ["Tamanho"], "Tamanho": ["G"], "sellers": [{"commertialOffer": {"Price": 89.9, "AvailableQuantity": 2}}]},
              {"variations": ["Tamanho"], "Tamanho": ["M"], "sellers": [{"commertialOffer": {"Price": 89.9, "AvailableQuantity": 2}}]},
              {"variations": ["Tamanho"], "Tamanho": ["GG"], "sellers": [{"commertialOffer": {"Price": 89.9, "AvailableQuantity": 2}}]},
              {"variations": ["Tamanho"], "Tamanho": ["P"], "sellers": [{"commertialOffer": {"Price": 89.9, "AvailableQuantity": 0}}]}
            ]
          }
        ]"#;
        let hits = parse_vtex_json(
            vtex_fixture,
            "C&A",
            "cea",
            "https://www.cea.com.br",
            false,
            8,
        )
        .unwrap();
        assert_eq!(hits.len(), 1);
        assert_eq!(hits[0].title, "Short esportivo masculino dry");
        let variant_sizes: Vec<&str> = hits[0]
            .variants
            .iter()
            .filter(|v| v.group == "Tamanho")
            .map(|v| v.label.as_str())
            .collect();
        assert_eq!(variant_sizes, vec!["P", "M", "G", "GG"]);
        assert_eq!(
            hits[0].material_summary.as_deref(),
            Some("Corpo: 92% Poliéster, Forro: 100% Poliamida")
        );

        let amazon_details = r#"
        <html><body>
          <div id="variation_size_name">
            <ul>
              <li class="swatchAvailable"><span class="swatch-title-text-display">GG</span></li>
              <li class="swatchAvailable"><span class="swatch-title-text-display">G</span></li>
              <li class="swatchAvailable"><span class="swatch-title-text-display">P</span></li>
              <li class="swatchAvailable"><span class="swatch-title-text-display">M</span></li>
              <li class="swatchAvailable"><span class="swatch-title-text-display">PP</span></li>
            </ul>
          </div>
        </body></html>
        "#;
        let details =
            parse_product_details_html("https://www.amazon.com.br/dp/B0SIZE1234", amazon_details)
                .unwrap();
        let amz_sizes: Vec<&str> = details
            .variants
            .iter()
            .filter(|v| v.group == "Tamanho")
            .map(|v| v.label.as_str())
            .collect();
        assert_eq!(amz_sizes, vec!["PP", "P", "M", "G", "GG"]);
    }

    #[test]
    fn dedups_same_store_and_title_keeping_lowest_price() {
        let mk = |id: &str, url: &str, store: &str, key: &str, title: &str, price: Option<i64>| {
            SearchProductHit {
                id: id.to_string(),
                title: title.to_string(),
                url: url.to_string(),
                store_name: store.to_string(),
                store_key: key.to_string(),
                brand: None,
                image_url: None,
                price_cents: price,
                list_price_cents: None,
                currency: "BRL".to_string(),
                installments_text: None,
                rating: None,
                review_count: None,
                available_sizes: Vec::new(),
                material_summary: None,
                variants: Vec::new(),
                specs: Vec::new(),
                category_hint: None,
                needs_detail_fetch: false,
            }
        };
        let input = vec![
            mk(
                "1",
                "https://www.buscape.com.br/short-a",
                "Magazine Luiza",
                "magazineluiza",
                "Short Academia Dry Fit",
                Some(9450),
            ),
            mk(
                "2",
                "https://www.buscape.com.br/short-b",
                "Magazine Luiza",
                "magazineluiza",
                "short academia dry fit",
                Some(8925),
            ),
            mk(
                "3",
                "https://www.buscape.com.br/short-c",
                "Magazine Luiza",
                "magazineluiza",
                "Short Academia Dry Fit",
                None,
            ),
            mk(
                "4",
                "https://www.cea.com.br/short-d",
                "C&A",
                "cea",
                "Short Academia Dry Fit",
                Some(7990),
            ),
        ];
        let ranked = rank_dedup_and_interleave("short academia", input);
        assert_eq!(ranked.len(), 2);
        let magalu = ranked
            .iter()
            .find(|h| h.store_key == "magazineluiza")
            .expect("magalu kept");
        assert_eq!(magalu.price_cents, Some(8925));
    }

    #[test]
    fn filters_amazon_placeholder_images_and_prefers_clean_srcset() {
        let html = r#"
        <html><body>
          <div data-component-type="s-search-result" data-asin="B0IMG11111">
            <h2><span>fone bluetooth sport</span></h2>
            <img alt="Mais semelhantes" class="s-image a-lazy-loaded" height="24px" width="24px"
                 src="https://images-na.ssl-images-amazon.com/images/G/01/x-locale/common/grey-pixel.gif"
                 data-src="https://m.media-amazon.com/images/I/01rrzVoKd5L.svg" />
            <img class="s-image" data-puis-role="product-image"
                 src="https://m.media-amazon.com/images/G/01/grey-pixel.gif"
                 srcset="https://m.media-amazon.com/images/G/01/grey-pixel.gif 1x, http://m.media-amazon.com/images/I/fone_AC_SR263,395_QL65_.jpg 1.5x, http://m.media-amazon.com/images/I/fone_AC_SR350,526_QL65_.jpg 2x" />
            <span class="a-price"><span class="a-offscreen">R$ 129,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0IMG22222">
            <h2><span>Fone Bluetooth Studio</span></h2>
            <img class="s-image"
                 src="https://m.media-amazon.com/images/G/01/transparent-pixel.png"
                 data-src="http://m.media-amazon.com/images/I/studio.jpg" />
            <span class="a-price"><span class="a-offscreen">R$ 229,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0IMG33333">
            <h2><span>Fone Sem Foto</span></h2>
            <img class="s-image" src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" />
            <span class="a-price"><span class="a-offscreen">R$ 79,90</span></span>
          </div>
        </body></html>
        "#;
        let hits = parse_amazon_search_html(html, 8).unwrap();
        assert_eq!(hits.len(), 3);
        assert_eq!(hits[0].title, "Fone bluetooth sport");
        assert_eq!(
            hits[0].image_url.as_deref(),
            Some("https://m.media-amazon.com/images/I/fone_AC_SR350,526_QL65_.jpg")
        );
        assert_eq!(
            hits[1].image_url.as_deref(),
            Some("https://m.media-amazon.com/images/I/studio.jpg")
        );
        assert_eq!(hits[2].image_url, None);
    }

    #[test]
    fn normalizes_colon_spacing_without_breaking_urls_or_times() {
        assert_eq!(
            normalize_colon_spacing("Forro:100% Poliamida"),
            "Forro: 100% Poliamida"
        );
        assert_eq!(
            normalize_colon_spacing("Corpo:92% Poliéster, Forro:8% Elastano"),
            "Corpo: 92% Poliéster, Forro: 8% Elastano"
        );
        assert_eq!(
            normalize_colon_spacing("https://example.com/a:b"),
            "https://example.com/a: b"
        );
        assert_eq!(
            normalize_colon_spacing("https://example.com"),
            "https://example.com"
        );
        assert_eq!(normalize_colon_spacing("Tela 16:9 às 10:30"), "Tela 16:9 às 10:30");
    }

    fn make_test_hit(
        id: &str,
        store: &str,
        store_key: &str,
        title: &str,
        brand: Option<&str>,
        category_hint: Option<&str>,
        price: i64,
    ) -> SearchProductHit {
        SearchProductHit {
            id: id.to_string(),
            title: title.to_string(),
            url: format!("https://{store_key}.example.com/{id}"),
            store_name: store.to_string(),
            store_key: store_key.to_string(),
            brand: brand.map(str::to_string),
            image_url: None,
            price_cents: Some(price),
            list_price_cents: None,
            currency: "BRL".to_string(),
            installments_text: None,
            rating: None,
            review_count: None,
            available_sizes: Vec::new(),
            material_summary: None,
            variants: Vec::new(),
            specs: Vec::new(),
            category_hint: category_hint.map(str::to_string),
            needs_detail_fetch: false,
        }
    }

    #[test]
    fn hotwheels_search_filters_sponsored_irrelevant_and_knockoff_hits() {
        // 1. Amazon HTML skips sponsored cards (AdHolder, /sspa/click, gp/slredirect, Patrocinado label)
        // before counting toward max_items.
        let amazon_html = r#"
        <html><body>
          <div class="s-result-item AdHolder" data-component-type="s-search-result" data-asin="B0ADHOLDER">
            <h2><span>Carrinho Genérico Anúncio</span></h2>
            <span class="a-price"><span class="a-offscreen">R$ 29,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0SSPACLIC">
            <h2><a href="/sspa/click?ie=UTF8&sp_csd=d2lkZ2V0"><span>Carrinho Patrocinado Link</span></a></h2>
            <span class="a-price"><span class="a-offscreen">R$ 39,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0SLREDIR1">
            <h2><a href="/gp/slredirect/picassoRedirect.html?url=abc"><span>Carrinho Redirect</span></a></h2>
            <span class="a-price"><span class="a-offscreen">R$ 49,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0PATROCLB">
            <span class="puis-sponsored-label-text">Patrocinado</span>
            <h2><span>Pista Patrocinada</span></h2>
            <span class="a-price"><span class="a-offscreen">R$ 59,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0ARIAATTR">
            <span aria-label="Patrocinado - deixe seu feedback"></span>
            <h2><span>Carrinho Aria Patrocinado</span></h2>
            <span class="a-price"><span class="a-offscreen">R$ 69,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0REALHW01">
            <h2 class="a-size-mini"><span>Mattel</span></h2>
            <h2><span>Carro RC Hot Wheels 1:24</span></h2>
            <span class="a-price"><span class="a-offscreen">R$ 129,90</span></span>
          </div>
          <div data-component-type="s-search-result" data-asin="B0REALHW02">
            <h2 class="a-size-mini"><span>Hot Wheels</span></h2>
            <h2><span>Pista Hot Wheels - Garagem Mega Loop - MATTEL</span></h2>
            <span class="a-price"><span class="a-offscreen">R$ 249,90</span></span>
          </div>
        </body></html>
        "#;
        let amz_hits = parse_amazon_search_html(amazon_html, 2).unwrap();
        assert_eq!(amz_hits.len(), 2);
        assert_eq!(amz_hits[0].id, "amazon_br:B0REALHW01");
        assert_eq!(amz_hits[1].id, "amazon_br:B0REALHW02");

        // 2. Ranking discards unrelated VTEX items (even with category_hint) and drops indirect/knockoff
        // Tier 1 items when authentic Tier 3 hits exist.
        let mut mixed = amz_hits;
        mixed.push(make_test_hit(
            "vtex-soap",
            "Drogaria SP",
            "drogaria_sp",
            "Kit Sabonete Alma de Flores",
            Some("Memphis"),
            Some("hotwheels promo"),
            1990,
        ));
        mixed.push(make_test_hit(
            "generic-car",
            "Amazon",
            "amazon_br",
            "Carrinho Polibrinq",
            Some("Polibrinq"),
            None,
            4990,
        ));
        mixed.push(make_test_hit(
            "knockoff-1",
            "Magalu",
            "magazineluiza",
            "Kit 6 Carrinhos De Fricção Racing Estilo Hotwheels",
            Some("Generic"),
            None,
            5990,
        ));
        mixed.push(make_test_hit(
            "indirect-1",
            "Plimshop",
            "plimshop",
            "Pista P/ Carrinho Hotwheels Grande Cidade - Plimshop",
            Some("Plimshop"),
            None,
            8990,
        ));
        mixed.push(make_test_hit(
            "indirect-2",
            "Plimshop",
            "plimshop",
            "Pista P/ Carrinho Hot Wheels Grande Cidade - Plimshop",
            Some("Plimshop"),
            None,
            9990,
        ));
        mixed.push(make_test_hit(
            "real-hw-3",
            "RiHappy",
            "rihappy",
            "Hot Wheels Pack 5 Carrinhos Sortidos",
            Some("Mattel"),
            None,
            7990,
        ));
        mixed.push(make_test_hit(
            "case-legit",
            "Expositor",
            "expositor",
            "Case Expositor Miniatura 1/64 The King Of Boxes Hotwheels",
            Some("The King Of Boxes"),
            None,
            14990,
        ));

        let ranked = rank_dedup_and_interleave("hotwheels", mixed);
        let titles: Vec<&str> = ranked.iter().map(|h| h.title.as_str()).collect();
        assert!(titles.contains(&"Carro RC Hot Wheels 1:24"));
        assert!(titles.contains(&"Pista Hot Wheels - Garagem Mega Loop - MATTEL"));
        assert!(titles.contains(&"Hot Wheels Pack 5 Carrinhos Sortidos"));
        assert!(!titles.contains(&"Kit Sabonete Alma de Flores"));
        assert!(!titles.contains(&"Carrinho Polibrinq"));
        assert!(!titles.contains(&"Kit 6 Carrinhos De Fricção Racing Estilo Hotwheels"));
        assert!(!titles.contains(&"Pista P/ Carrinho Hotwheels Grande Cidade - Plimshop"));
        assert!(!titles.contains(&"Pista P/ Carrinho Hot Wheels Grande Cidade - Plimshop"));
        // Official Hot Wheels / Mattel hits outrank third-party expositor cases.
        assert_ne!(
            ranked.first().map(|h| h.title.as_str()),
            Some("Case Expositor Miniatura 1/64 The King Of Boxes Hotwheels")
        );
    }

    #[test]
    fn matches_joined_and_separated_compounds_bidirectionally() {
        let airfryer = rank_dedup_and_interleave(
            "airfryer",
            vec![
                make_test_hit("af-1", "Fast Shop", "fast_shop", "Air Fryer Mondial 4L", Some("Mondial"), None, 39990),
                make_test_hit("af-bad", "Fast Shop", "fast_shop", "Ar Condicionado Split", Some("LG"), None, 199990),
            ],
        );
        assert_eq!(airfryer.len(), 1);
        assert_eq!(airfryer[0].title, "Air Fryer Mondial 4L");

        let air_fryer_sep = rank_dedup_and_interleave(
            "air fryer",
            vec![make_test_hit("af-2", "Fast Shop", "fast_shop", "AirFryer Oster Compacta", Some("Oster"), None, 34990)],
        );
        assert_eq!(air_fryer_sep.len(), 1);

        let dryfit = rank_dedup_and_interleave(
            "dryfit",
            vec![
                make_test_hit("df-1", "Nike", "nike", "Camiseta Dry-Fit Nike", Some("Nike"), None, 12990),
                make_test_hit("df-bad", "Nike", "nike", "Meia Algodão Casual", Some("Nike"), None, 2990),
            ],
        );
        assert_eq!(dryfit.len(), 1);
        assert_eq!(dryfit[0].title, "Camiseta Dry-Fit Nike");

        let ua = rank_dedup_and_interleave(
            "underarmour",
            vec![
                make_test_hit("ua-1", "Under Armour", "under_armour", "Short Under Armour Launch", Some("Under Armour"), None, 14990),
                make_test_hit("ua-bad", "C&A", "cea", "Jaqueta Jeans Masculina", Some("C&A"), None, 19990),
            ],
        );
        assert_eq!(ua.len(), 1);
        assert_eq!(ua[0].title, "Short Under Armour Launch");

        let hw_sep = rank_dedup_and_interleave(
            "hot wheels",
            vec![make_test_hit("hw-c", "Amazon", "amazon_br", "Carro RC HotWheels 1:18", None, None, 18990)],
        );
        assert_eq!(hw_sep.len(), 1);
    }

    #[test]
    fn enforces_word_boundaries_pt_br_plurals_and_core_tokens() {
        assert_eq!(normalize_pt_stem("shorts"), "short");
        assert_eq!(normalize_pt_stem("carrinhos"), "carrinho");
        assert_eq!(normalize_pt_stem("fones"), "fone");
        assert_eq!(normalize_pt_stem("camisetas"), "camiseta");
        assert_eq!(normalize_pt_stem("tenis"), "tenis");
        assert_eq!(normalize_pt_stem("gratis"), "gratis");
        assert_eq!(normalize_pt_stem("lapis"), "lapis");
        assert_eq!(normalize_pt_stem("pais"), "pais");
        assert_eq!(normalize_pt_stem("wheels"), "wheels");

        let short_hits = rank_dedup_and_interleave(
            "short masculino academia",
            vec![
                make_test_hit("s-ok", "Under Armour", "under_armour", "Shorts Masculino Esportivo Academia", Some("Under Armour"), None, 11990),
                make_test_hit("s-bad", "C&A", "cea", "Boné Masculino Preto", Some("C&A"), None, 4990),
            ],
        );
        assert_eq!(short_hits.len(), 1);
        assert_eq!(short_hits[0].title, "Shorts Masculino Esportivo Academia");

        let sol_hits = rank_dedup_and_interleave(
            "sol",
            vec![
                make_test_hit("sol-bad", "Fast Shop", "fast_shop", "Console PS5 Slim", Some("Sony"), None, 379900),
                make_test_hit("sol-ok", "Drogaria SP", "drogaria_sp", "Protetor Sol FPS 50", Some("La Roche"), None, 8990),
            ],
        );
        assert_eq!(sol_hits.len(), 1);
        assert_eq!(sol_hits[0].title, "Protetor Sol FPS 50");
    }

    #[test]
    fn recomputes_store_statuses_hit_count_after_filtering() {
        let surviving = vec![
            make_test_hit("amz-1", "Amazon", "amazon_br", "Carro RC Hot Wheels", Some("Mattel"), None, 12990),
            make_test_hit("bp-1", "Netshoes", "netshoes", "Tênis Hot Wheels Infantil", Some("Mattel"), None, 15990),
        ];
        let mut statuses = vec![
            StoreSearchStatus {
                store_name: "Amazon".to_string(),
                store_key: "amazon_br".to_string(),
                hit_count: 5,
                ok: true,
                error_hint: None,
            },
            StoreSearchStatus {
                store_name: "Buscapé".to_string(),
                store_key: "buscape".to_string(),
                hit_count: 4,
                ok: true,
                error_hint: None,
            },
            StoreSearchStatus {
                store_name: "Drogaria SP".to_string(),
                store_key: "drogaria_sp".to_string(),
                hit_count: 3,
                ok: true,
                error_hint: None,
            },
            StoreSearchStatus {
                store_name: "Samsung".to_string(),
                store_key: "samsung".to_string(),
                hit_count: 0,
                ok: false,
                error_hint: Some("Timeout".to_string()),
            },
        ];
        let provider_urls = vec![
            [
                "https://amazon_br.example.com/amz-1",
                "https://amazon_br.example.com/dropped-1",
            ]
            .into_iter()
            .map(str::to_string)
            .collect(),
            [
                "https://netshoes.example.com/bp-1",
                "https://plimshop.example.com/knockoff",
            ]
            .into_iter()
            .map(str::to_string)
            .collect(),
            ["https://drogaria_sp.example.com/soap"]
                .into_iter()
                .map(str::to_string)
                .collect(),
            HashSet::new(),
        ];

        recompute_store_status_counts(&mut statuses, &provider_urls, &surviving);
        assert_eq!(statuses[0].hit_count, 1);
        assert_eq!(statuses[1].hit_count, 1);
        assert_eq!(statuses[2].hit_count, 0);
        assert_eq!(statuses[3].hit_count, 0);
        assert!(!statuses[3].ok);
    }
}
