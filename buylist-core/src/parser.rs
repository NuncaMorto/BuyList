use std::sync::OnceLock;

use regex::Regex;
use scraper::{Html, Selector};
use serde_json::Value;
use url::Url;

use crate::adapters::{extract_store_adapter, parse_json_price, select_text, ExtractedFields};
use crate::price::{detect_currency_from_text, parse_price_to_cents};
use crate::stores::detect_store;
use crate::url_cleaner::normalize_product_url;
use crate::{CoreError, ProductPreview};

const NOISY_TITLE_SUFFIXES: &[&str] = &[
    " | amazon.com.br",
    " - amazon.com.br",
    " : amazon.com.br",
    " | amazon",
    " - amazon",
    " | mercado livre",
    " - mercado livre",
    " | mercadolivre",
    " - mercadolivre",
    " | shopee brasil",
    " - shopee brasil",
    " | shopee",
    " - shopee",
    " - aliexpress",
    " | aliexpress",
    " - aliexpress.com",
    " | drogaria araujo",
    " - drogaria araujo",
    " | araujo",
    " - araujo",
    " | c&a",
    " - c&a",
    " | lojas renner",
    " - lojas renner",
    " | renner",
    " - renner",
    " | riachuelo",
    " - riachuelo",
    " | nike.com.br",
    " - nike.com.br",
    " | nike",
    " - nike",
    " | adidas brasil",
    " - adidas brasil",
    " | adidas",
    " - adidas",
    " | terabyteshop",
    " - terabyteshop",
    " | terabyte",
    " - terabyte",
    " | pichau",
    " - pichau",
];

const ANTIBOT_TITLES: &[&str] = &[
    "just a moment...",
    "access denied",
    "attention required! | cloudflare",
    "robot check",
    "captcha",
    "verify you are human",
    "verify",
    "security check",
    "slide to verify",
    "page not found",
    "página não encontrada",
    "pagina nao encontrada",
    "404",
    "login",
    "entrar",
    "sign in",
    "fazer login",
    "amazon",
    "amazon.com.br",
    "mercado livre",
    "mercadolivre",
    "shopee",
    "shopee brasil",
    "shopee br",
    "aliexpress",
    "aliexpress brasil",
    "aliexpress.com",
    "aliexpress - compras online",
];

fn is_generic_or_blocked_title(cleaned: &str, store_key: &str) -> bool {
    let lower = cleaned.to_ascii_lowercase();
    if ANTIBOT_TITLES.contains(&lower.as_str()) {
        return true;
    }

    if lower.contains("verify you are human")
        || lower.contains("verifique que você é humano")
        || lower.contains("verifique que voce e humano")
        || lower.contains("faça login para continuar")
        || lower.contains("faca login para continuar")
        || lower.contains("sign in to continue")
        || lower.contains("slide to complete")
        || lower.contains("access to this page has been denied")
    {
        return true;
    }

    match store_key {
        "shopee" => {
            lower.starts_with("shopee brasil")
                || lower.starts_with("shopee |")
                || lower.starts_with("shopee -")
                || lower.starts_with("compre online na shopee")
                || lower.starts_with("faça login na shopee")
                || lower.starts_with("faca login na shopee")
                || lower.starts_with("login na shopee")
                || lower.contains("ofertas incríveis. melhore suas compras")
                || lower.contains("ofertas incriveis. melhore suas compras")
                || lower.contains("frete grátis no app")
                || lower.contains("melhores ofertas na shopee")
        }
        "aliexpress" => {
            lower.starts_with("aliexpress")
                || lower.contains("smarter shopping, better living")
                || lower.contains("buy products online from china")
                || lower.contains("online shopping for popular electronics")
                || (lower.contains("aliexpress") && lower.contains("compras online"))
        }
        _ => false,
    }
}

pub fn is_generic_store_image(image_url: &str, store_key: &str) -> bool {
    let lower = image_url.to_ascii_lowercase();

    let generic_patterns = [
        "favicon",
        "apple-touch-icon",
        "/logo.",
        "/logo_",
        "/logo-",
        "_logo.",
        "-logo.",
        "brand-logo",
        "brand_logo",
        "site-logo",
        "site_logo",
        "share-logo",
        "share_logo",
        "og-default",
        "og_default",
        "default-og",
        "default_og",
        "placeholder",
        "/sprite",
        "blank.gif",
        "spacer.gif",
        "1x1.",
    ];
    if generic_patterns.iter().any(|p| lower.contains(p)) {
        return true;
    }

    match store_key {
        "shopee" => {
            // Shopee SPA shell serves institutional logos/banners from deo.shopeemobile.com or /assets/
            // Real product photos live under .../file/... on susercontent.com or cf.shopee.*
            let is_real_product_cdn = (lower.contains("susercontent.com/file/")
                || lower.contains("cf.shopee") && lower.contains("/file/"))
                && !lower.contains("logo");
            if is_real_product_cdn {
                return false;
            }
            lower.contains("deo.shopeemobile.com")
                || lower.contains("shopee-pcmall-live")
                || lower.contains("shopee_logo")
                || lower.contains("shopee-logo")
                || lower.contains("seo_logo")
                || lower.contains("/assets/")
        }
        "aliexpress" => {
            let is_real_product_cdn = (lower.contains("alicdn.com/kf/")
                || lower.contains("aliexpress-media.com/kf/"))
                && !lower.contains("logo");
            if is_real_product_cdn {
                return false;
            }
            lower.contains("alicdn.com/tfs/")
                || lower.contains("alicdn.com/tps/")
                || lower.contains("assets.alicdn.com")
                || lower.contains("ae01.alicdn.com/images/")
                || lower.contains("aliexpress-logo")
                || lower.contains("aliexpress_logo")
                || lower.contains("ae-header-logo")
        }
        _ => false,
    }
}

fn numeric_entity_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r"&#(?:x([0-9a-fA-F]+)|([0-9]+));").expect("valid entity regex"))
}

fn money_heuristic_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)(R\$|US\$|€|£)\s*(\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)")
            .expect("valid money regex")
    })
}

pub fn unescape_html_entities(input: &str) -> String {
    let mut out = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ");

    out = numeric_entity_regex()
        .replace_all(&out, |caps: &regex::Captures<'_>| {
            let code = if let Some(hex) = caps.get(1) {
                u32::from_str_radix(hex.as_str(), 16).ok()
            } else if let Some(dec) = caps.get(2) {
                dec.as_str().parse::<u32>().ok()
            } else {
                None
            };
            code.and_then(char::from_u32)
                .map(|c| c.to_string())
                .unwrap_or_else(|| caps[0].to_string())
        })
        .into_owned();

    out
}

fn clean_title(raw: &str, store_key: &str) -> Option<String> {
    let unescaped = unescape_html_entities(raw);
    let mut cleaned: String = unescaped.split_whitespace().collect::<Vec<_>>().join(" ");
    if cleaned.is_empty() {
        return None;
    }

    loop {
        let lower = cleaned.to_ascii_lowercase();
        let mut stripped = false;
        for suffix in NOISY_TITLE_SUFFIXES {
            if lower.ends_with(suffix) {
                let new_len = cleaned.len() - suffix.len();
                cleaned = cleaned[..new_len].trim().to_string();
                stripped = true;
                break;
            }
        }
        if !stripped {
            break;
        }
    }

    let cleaned = cleaned.trim().to_string();
    if cleaned.is_empty() {
        return None;
    }

    if is_generic_or_blocked_title(&cleaned, store_key) {
        return None;
    }

    Some(cleaned)
}

fn resolve_image_url(base_url: &Url, raw_img: &str, store_key: &str) -> Option<String> {
    let unescaped = unescape_html_entities(raw_img);
    let trimmed = unescaped.trim();
    if trimmed.is_empty() || trimmed.starts_with("data:") {
        return None;
    }
    let mut resolved = if trimmed.starts_with("//") {
        Url::parse(&format!("https:{trimmed}")).ok()?
    } else {
        base_url.join(trimmed).ok()?
    };
    let is_loopback = resolved
        .host_str()
        .map(|h| h.to_ascii_lowercase())
        .is_some_and(|h| h == "127.0.0.1" || h == "localhost" || h == "[::1]" || h == "::1");
    if resolved.scheme() == "http" && !is_loopback {
        let _ = resolved.set_scheme("https");
    }
    let resolved_str = match resolved.scheme() {
        "http" | "https" => resolved.to_string(),
        _ => return None,
    };
    if is_generic_store_image(&resolved_str, store_key) {
        return None;
    }
    Some(resolved_str)
}

fn is_product_type(type_val: &Value) -> bool {
    let matches_str = |s: &str| {
        let tail = s
            .rsplit(['/', ':'])
            .next()
            .unwrap_or(s)
            .to_ascii_lowercase();
        matches!(tail.as_str(), "product" | "productgroup" | "individualproduct")
    };
    match type_val {
        Value::String(s) => matches_str(s),
        Value::Array(arr) => arr.iter().any(|v| v.as_str().is_some_and(matches_str)),
        _ => false,
    }
}

fn extract_jsonld_image(val: &Value) -> Option<String> {
    match val {
        Value::String(s) if !s.trim().is_empty() => Some(s.trim().to_string()),
        Value::Array(arr) => arr.iter().find_map(extract_jsonld_image),
        Value::Object(map) => map
            .get("url")
            .or_else(|| map.get("contentUrl"))
            .and_then(extract_jsonld_image),
        _ => None,
    }
}

fn extract_jsonld_offer_price(val: &Value) -> (Option<i64>, Option<String>) {
    match val {
        Value::Object(map) => {
            let mut currency = map
                .get("priceCurrency")
                .and_then(|v| v.as_str())
                .map(|s| s.trim().to_ascii_uppercase())
                .filter(|s| !s.is_empty());

            for key in ["lowPrice", "price", "highPrice"] {
                if let Some(v) = map.get(key) {
                    if let Some(cents) = parse_json_price(v) {
                        if currency.is_none() {
                            if let Some(s) = v.as_str() {
                                currency = detect_currency_from_text(s).map(str::to_string);
                            }
                        }
                        return (Some(cents), currency);
                    }
                }
            }

            if let Some(spec) = map.get("priceSpecification") {
                let (p, c) = extract_jsonld_offer_price(spec);
                if p.is_some() {
                    return (p, c.or(currency));
                }
            }

            if let Some(nested) = map.get("offers") {
                let (p, c) = extract_jsonld_offer_price(nested);
                if p.is_some() {
                    return (p, c.or(currency));
                }
            }

            (None, currency)
        }
        Value::Array(arr) => {
            for item in arr {
                let (p, c) = extract_jsonld_offer_price(item);
                if p.is_some() {
                    return (p, c);
                }
            }
            (None, None)
        }
        _ => (None, None),
    }
}

fn parse_availability_out_of_stock(raw: &str) -> Option<bool> {
    let lower = raw.trim().to_ascii_lowercase();
    if lower.is_empty() {
        return None;
    }
    if lower.contains("outofstock")
        || lower.contains("out_of_stock")
        || lower.contains("out of stock")
        || lower.contains("soldout")
        || lower.contains("sold_out")
        || lower.contains("sold out")
        || lower.contains("discontinued")
        || lower == "oos"
        || lower.contains("unavailable")
        || lower.contains("esgotado")
        || lower.contains("indisponível")
        || lower.contains("indisponivel")
    {
        return Some(true);
    }
    if lower.contains("instock")
        || lower.contains("in_stock")
        || lower.contains("in stock")
        || lower.contains("preorder")
        || lower.contains("limitedavailability")
        || lower.contains("onlineonly")
        || lower == "available"
    {
        return Some(false);
    }
    None
}

fn extract_jsonld_availability(val: &Value) -> Option<bool> {
    match val {
        Value::Object(map) => {
            if let Some(avail) = map.get("availability").and_then(|v| v.as_str()) {
                if let Some(oos) = parse_availability_out_of_stock(avail) {
                    return Some(oos);
                }
            }
            if let Some(nested) = map.get("offers") {
                if let Some(oos) = extract_jsonld_availability(nested) {
                    return Some(oos);
                }
            }
            None
        }
        Value::Array(arr) => {
            let mut saw_oos = false;
            for item in arr {
                match extract_jsonld_availability(item) {
                    Some(false) => return Some(false),
                    Some(true) => saw_oos = true,
                    None => {}
                }
            }
            if saw_oos {
                Some(true)
            } else {
                None
            }
        }
        _ => None,
    }
}

fn collect_jsonld_products(val: &Value, out: &mut ExtractedFields) {
    match val {
        Value::Object(map) => {
            if map.get("@type").is_some_and(is_product_type) {
                let title = map
                    .get("name")
                    .and_then(|v| v.as_str())
                    .map(str::trim)
                    .filter(|s| !s.is_empty())
                    .map(str::to_string);

                let image_url = map.get("image").and_then(extract_jsonld_image);

                let (mut price_cents, mut currency) = map
                    .get("offers")
                    .map(extract_jsonld_offer_price)
                    .unwrap_or((None, None));

                let is_out_of_stock = map
                    .get("offers")
                    .and_then(extract_jsonld_availability)
                    .or_else(|| map.get("hasVariant").and_then(extract_jsonld_availability));

                if price_cents.is_none() {
                    if let Some(variants) = map.get("hasVariant") {
                        let (vp, vc) = extract_jsonld_offer_price(variants);
                        if vp.is_some() {
                            price_cents = vp;
                            if currency.is_none() {
                                currency = vc;
                            }
                        }
                    }
                }

                out.merge(ExtractedFields {
                    title,
                    image_url,
                    price_cents,
                    currency,
                    is_out_of_stock,
                });
            }

            if let Some(graph) = map.get("@graph") {
                collect_jsonld_products(graph, out);
            }
            if let Some(main_entity) = map.get("mainEntity") {
                collect_jsonld_products(main_entity, out);
            }
        }
        Value::Array(arr) => {
            for item in arr {
                collect_jsonld_products(item, out);
            }
        }
        _ => {}
    }
}

fn extract_layer_jsonld(document: &Html) -> ExtractedFields {
    let mut fields = ExtractedFields::default();
    let Ok(selector) = Selector::parse("script") else {
        return fields;
    };

    for script in document.select(&selector) {
        let Some(script_type) = script.value().attr("type") else {
            continue;
        };
        if !script_type
            .trim()
            .to_ascii_lowercase()
            .starts_with("application/ld+json")
        {
            continue;
        }
        let raw_text: String = script.text().collect();
        let trimmed = raw_text.trim();
        if trimmed.is_empty() {
            continue;
        }
        let parsed = serde_json::from_str::<Value>(trimmed).or_else(|_| {
            let sanitized: String = trimmed
                .chars()
                .map(|c| if c.is_control() && c != '\n' && c != '\r' && c != '\t' { ' ' } else { c })
                .collect();
            serde_json::from_str::<Value>(&sanitized)
        });
        if let Ok(val) = parsed {
            collect_jsonld_products(&val, &mut fields);
        }
    }

    fields
}

fn extract_layer_open_graph(document: &Html) -> ExtractedFields {
    let Ok(selector) = Selector::parse("meta") else {
        return ExtractedFields::default();
    };

    let mut og_title: Option<String> = None;
    let mut twitter_title: Option<String> = None;
    let mut buylist_image: Option<String> = None;
    let mut og_image_secure: Option<String> = None;
    let mut og_image: Option<String> = None;
    let mut twitter_image: Option<String> = None;
    let mut itemprop_image: Option<String> = None;
    let mut og_description: Option<String> = None;
    let mut twitter_description: Option<String> = None;
    let mut meta_description: Option<String> = None;
    let mut price_cents: Option<i64> = None;
    let mut currency: Option<String> = None;
    let mut is_out_of_stock: Option<bool> = None;

    for meta in document.select(&selector) {
        let Some(content) = meta.value().attr("content") else {
            continue;
        };
        let content = content.trim();
        if content.is_empty() {
            continue;
        }

        let key = meta
            .value()
            .attr("property")
            .or_else(|| meta.value().attr("name"))
            .or_else(|| meta.value().attr("itemprop"))
            .map(|k| k.trim().to_ascii_lowercase());

        let Some(key) = key else {
            continue;
        };

        match key.as_str() {
            "buylist:image" if buylist_image.is_none() => buylist_image = Some(content.to_string()),
            "og:title" if og_title.is_none() => og_title = Some(content.to_string()),
            "twitter:title" if twitter_title.is_none() => twitter_title = Some(content.to_string()),
            "og:image:secure_url" if og_image_secure.is_none() => {
                og_image_secure = Some(content.to_string())
            }
            "og:image" | "og:image:url" if og_image.is_none() => {
                og_image = Some(content.to_string())
            }
            "twitter:image" | "twitter:image:src" if twitter_image.is_none() => {
                twitter_image = Some(content.to_string())
            }
            "image" if itemprop_image.is_none() => {
                itemprop_image = Some(content.to_string())
            }
            "og:description" if og_description.is_none() => {
                og_description = Some(content.to_string())
            }
            "twitter:description" if twitter_description.is_none() => {
                twitter_description = Some(content.to_string())
            }
            "description" if meta_description.is_none() => {
                meta_description = Some(content.to_string())
            }
            "product:price:amount" | "og:price:amount" if price_cents.is_none() => {
                price_cents = parse_price_to_cents(content);
                if currency.is_none() {
                    currency = detect_currency_from_text(content).map(str::to_string);
                }
            }
            "product:price:currency" | "og:price:currency" if currency.is_none() => {
                currency = Some(content.to_ascii_uppercase());
            }
            "product:availability" | "og:availability" | "availability"
                if is_out_of_stock.is_none() =>
            {
                is_out_of_stock = parse_availability_out_of_stock(content);
            }
            _ => {}
        }
    }

    let mut link_image: Option<String> = None;
    if buylist_image.is_none()
        && og_image_secure.is_none()
        && og_image.is_none()
        && twitter_image.is_none()
        && itemprop_image.is_none()
    {
        if let Ok(link_sel) = Selector::parse("link") {
            for link in document.select(&link_sel) {
                let rel = link
                    .value()
                    .attr("rel")
                    .map(|r| r.trim().to_ascii_lowercase())
                    .unwrap_or_default();
                let as_attr = link
                    .value()
                    .attr("as")
                    .map(|a| a.trim().to_ascii_lowercase())
                    .unwrap_or_default();
                if rel == "image_src" || (rel == "preload" && as_attr == "image") {
                    if let Some(href) = link.value().attr("href").map(str::trim).filter(|s| !s.is_empty()) {
                        link_image = Some(href.to_string());
                        break;
                    }
                }
            }
        }
    }

    if price_cents.is_none() {
        for desc in [og_description, twitter_description, meta_description]
            .into_iter()
            .flatten()
        {
            if let Some(caps) = money_heuristic_regex().captures(&desc) {
                let symbol = caps.get(1).map(|m| m.as_str()).unwrap_or("");
                let amount = caps.get(2).map(|m| m.as_str()).unwrap_or("");
                if let Some(cents) = parse_price_to_cents(amount) {
                    price_cents = Some(cents);
                    if currency.is_none() {
                        currency = detect_currency_from_text(symbol).map(str::to_string);
                    }
                    break;
                }
            }
        }
    }

    ExtractedFields {
        title: og_title.or(twitter_title),
        image_url: buylist_image
            .or(og_image_secure)
            .or(og_image)
            .or(twitter_image)
            .or(itemprop_image)
            .or(link_image),
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn extract_layer_heuristic(document: &Html) -> ExtractedFields {
    let title = select_text(document, "title").or_else(|| select_text(document, "h1"));

    let mut price_cents: Option<i64> = None;
    let mut currency: Option<String> = None;
    let mut is_out_of_stock: Option<bool> = None;

    if let Ok(body_sel) = Selector::parse("body") {
        if let Some(body) = document.select(&body_sel).next() {
            let visible_text: String = body.text().collect::<Vec<_>>().join(" ");
            if let Some(caps) = money_heuristic_regex().captures(&visible_text) {
                let symbol = caps.get(1).map(|m| m.as_str()).unwrap_or("");
                let amount = caps.get(2).map(|m| m.as_str()).unwrap_or("");
                if let Some(cents) = parse_price_to_cents(amount) {
                    price_cents = Some(cents);
                    currency = detect_currency_from_text(symbol).map(str::to_string);
                }
            }
            let sample = visible_text.chars().take(6000).collect::<String>().to_ascii_lowercase();
            if sample.contains("produto esgotado")
                || sample.contains("produto indisponível")
                || sample.contains("produto indisponivel")
                || sample.contains("temporariamente fora de estoque")
                || sample.contains("avise-me quando chegar")
                || sample.contains("este produto não está mais disponível")
                || sample.contains("este produto nao esta mais disponivel")
                || sample.contains("anúncio pausado")
                || sample.contains("anuncio pausado")
                || sample.contains("publicação pausada")
                || sample.contains("publicacao pausada")
                || sample.contains("currently unavailable")
                || sample.contains("sorry, this item is no longer available")
            {
                is_out_of_stock = Some(true);
            }
        }
    }

    ExtractedFields {
        title,
        image_url: None,
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn percent_decode_utf8(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let (Some(hi), Some(lo)) = (
                (bytes[i + 1] as char).to_digit(16),
                (bytes[i + 2] as char).to_digit(16),
            ) {
                out.push(((hi << 4) | lo) as u8);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn shopee_slug_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r"(?i)-i\.\d+\.\d+$").expect("valid shopee slug regex"))
}

pub fn extract_title_from_url_slug(url: &Url, store_key: &str) -> Option<String> {
    if store_key != "shopee" {
        return None;
    }

    let first_seg = url.path_segments()?.next()?.trim();
    if first_seg.is_empty() || !shopee_slug_regex().is_match(first_seg) {
        return None;
    }

    let without_id = shopee_slug_regex().replace(first_seg, "");
    let decoded = percent_decode_utf8(&without_id);
    let spaced = decoded.replace(['-', '_'], " ");
    let candidate = clean_title(&spaced, store_key)?;
    if candidate.split_whitespace().count() < 2 && candidate.len() < 8 {
        return None;
    }
    Some(candidate)
}

fn sanitize_fields(
    mut fields: ExtractedFields,
    base_url: &Url,
    store_key: &str,
) -> ExtractedFields {
    fields.title = fields.title.and_then(|t| clean_title(&t, store_key));
    fields.image_url = fields
        .image_url
        .and_then(|img| resolve_image_url(base_url, &img, store_key));
    fields.currency = fields
        .currency
        .map(|c| c.trim().to_ascii_uppercase())
        .filter(|c| !c.is_empty());
    fields
}

pub fn parse_product_html(raw_url: &str, html: &str) -> Result<ProductPreview, CoreError> {
    let normalized_url = normalize_product_url(raw_url)?;
    let base_url = Url::parse(&normalized_url).map_err(|e| CoreError::InvalidUrl {
        reason: e.to_string(),
    })?;
    let store = detect_store(&normalized_url);

    if html.trim().is_empty() {
        let slug_title = extract_title_from_url_slug(&base_url, &store.key);
        return Ok(ProductPreview {
            normalized_url,
            store_name: store.name,
            store_key: store.key,
            title: slug_title,
            image_url: None,
            price_cents: None,
            currency: "BRL".to_string(),
            extraction_source: "url_only".to_string(),
            is_partial: true,
            is_out_of_stock: false,
        });
    }

    let document = Html::parse_document(html);

    let layer_a = sanitize_fields(extract_layer_jsonld(&document), &base_url, &store.key);
    let layer_b = sanitize_fields(extract_layer_open_graph(&document), &base_url, &store.key);
    let layer_c = sanitize_fields(
        extract_store_adapter(&store.key, &document, html),
        &base_url,
        &store.key,
    );
    let layer_d = sanitize_fields(extract_layer_heuristic(&document), &base_url, &store.key);

    let layers: [(&str, ExtractedFields); 4] = [
        ("json_ld", layer_a),
        ("open_graph", layer_b),
        ("store_adapter", layer_c),
        ("heuristic", layer_d),
    ];

    let mut merged = ExtractedFields::default();
    let mut primary_source: Option<&str> = None;
    let mut any_source: Option<&str> = None;

    for (source_name, layer) in layers {
        if primary_source.is_none() && layer.has_primary() {
            primary_source = Some(source_name);
        }
        if any_source.is_none() && layer.has_any() {
            any_source = Some(source_name);
        }
        merged.merge(layer);
    }

    if merged.title.is_none() {
        merged.title = extract_title_from_url_slug(&base_url, &store.key);
    }

    let extraction_source = primary_source.or(any_source).unwrap_or("url_only").to_string();
    let is_partial = merged.title.is_none() || merged.price_cents.is_none();
    let currency = merged.currency.unwrap_or_else(|| "BRL".to_string());
    let is_out_of_stock = merged.is_out_of_stock.unwrap_or(false);

    Ok(ProductPreview {
        normalized_url,
        store_name: store.name,
        store_key: store.key,
        title: merged.title,
        image_url: merged.image_url,
        price_cents: merged.price_cents,
        currency,
        extraction_source,
        is_partial,
        is_out_of_stock,
    })
}
