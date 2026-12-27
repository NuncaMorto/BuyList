use std::sync::{Once, OnceLock};
use std::time::Duration;

use regex::Regex;
use reqwest::blocking::Client;
use reqwest::header::{HeaderMap, HeaderValue, ACCEPT, ACCEPT_LANGUAGE, USER_AGENT};
use reqwest::redirect::Policy;
use url::Url;

use crate::parser::parse_product_html;
use crate::stores::detect_store;
use crate::url_cleaner::normalize_product_url;
use crate::{CoreError, ProductPreview};

const BROWSER_USER_AGENT: &str = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";
const WHATSAPP_PREVIEW_USER_AGENT: &str = "WhatsApp/2.24.20.78 A";
const META_CRAWLER_USER_AGENT: &str = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum FetchProfile {
    Browser,
    WhatsApp,
    MetaCrawler,
}

static RUSTLS_INIT: Once = Once::new();
static STANDARD_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_CLIENT: OnceLock<Client> = OnceLock::new();
static WHATSAPP_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_WHATSAPP_CLIENT: OnceLock<Client> = OnceLock::new();
static META_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_META_CLIENT: OnceLock<Client> = OnceLock::new();

#[allow(deprecated)]
pub(crate) fn ensure_rustls_provider() {
    RUSTLS_INIT.call_once(|| {
        let _ = rustls::crypto::ring::default_provider().install_default();
    });
}

fn is_loopback_url(url_str: &str) -> bool {
    Url::parse(url_str)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .is_some_and(|h| h == "127.0.0.1" || h == "localhost" || h == "[::1]" || h == "::1")
}

fn is_blocked_or_login_url(url_str: &str) -> bool {
    let lower = url_str.to_ascii_lowercase();
    lower.contains("/buyer/login")
        || lower.contains("/verify/")
        || lower.contains("sec.aliexpress")
        || lower.contains("/punish")
        || lower.contains("captcha")
        || lower.contains("/ap/signin")
}

fn build_http_client(profile: FetchProfile, bypass_proxy: bool) -> Result<Client, CoreError> {
    ensure_rustls_provider();

    let (user_agent, accept, accept_lang) = match profile {
        FetchProfile::Browser => (
            BROWSER_USER_AGENT,
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            "pt-BR,pt;q=0.9,en-US;q=0.8",
        ),
        FetchProfile::WhatsApp => (
            WHATSAPP_PREVIEW_USER_AGENT,
            "text/html,application/xhtml+xml,*/*;q=0.8",
            "pt-BR,pt;q=0.9",
        ),
        FetchProfile::MetaCrawler => (
            META_CRAWLER_USER_AGENT,
            "text/html,application/xhtml+xml,*/*;q=0.8",
            "pt-BR,pt;q=0.9",
        ),
    };

    let mut headers = HeaderMap::new();
    headers.insert(USER_AGENT, HeaderValue::from_static(user_agent));
    headers.insert(ACCEPT, HeaderValue::from_static(accept));
    headers.insert(ACCEPT_LANGUAGE, HeaderValue::from_static(accept_lang));

    let mut builder = Client::builder()
        .timeout(Duration::from_secs(12))
        .redirect(Policy::limited(10))
        .default_headers(headers);

    if bypass_proxy {
        builder = builder.no_proxy();
    }

    builder.build().map_err(|e| CoreError::Network {
        reason: format!("Falha ao inicializar cliente HTTP: {e}"),
    })
}

fn http_client(profile: FetchProfile, bypass_proxy: bool) -> Result<&'static Client, CoreError> {
    let cell = match (profile, bypass_proxy) {
        (FetchProfile::Browser, false) => &STANDARD_CLIENT,
        (FetchProfile::Browser, true) => &LOOPBACK_CLIENT,
        (FetchProfile::WhatsApp, false) => &WHATSAPP_CLIENT,
        (FetchProfile::WhatsApp, true) => &LOOPBACK_WHATSAPP_CLIENT,
        (FetchProfile::MetaCrawler, false) => &META_CLIENT,
        (FetchProfile::MetaCrawler, true) => &LOOPBACK_META_CLIENT,
    };
    if let Some(client) = cell.get() {
        return Ok(client);
    }
    let built = build_http_client(profile, bypass_proxy)?;
    let _ = cell.set(built);
    Ok(cell.get().expect("OnceLock initialized"))
}

fn meta_refresh_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#"(?is)<meta[^>]+http-equiv\s*=\s*["']?refresh["']?[^>]+content\s*=\s*["'][^"']*url\s*=\s*([^"'\s>]+)["']"#)
            .expect("valid meta refresh regex")
    })
}

fn extract_meta_refresh_url(base_url: &str, html: &str) -> Option<String> {
    let caps = meta_refresh_regex().captures(html)?;
    let raw_target = caps.get(1)?.as_str().trim().trim_matches(['"', '\'']);
    if raw_target.is_empty() {
        return None;
    }
    let base = Url::parse(base_url).ok()?;
    let resolved = base.join(raw_target).ok()?;
    match resolved.scheme() {
        "http" | "https" => Some(resolved.to_string()),
        _ => None,
    }
}

fn url_only_preview(normalized_url: String, is_out_of_stock: bool) -> ProductPreview {
    let store = detect_store(&normalized_url);
    let title = Url::parse(&normalized_url)
        .ok()
        .and_then(|u| crate::parser::extract_title_from_url_slug(&u, &store.key));
    ProductPreview {
        normalized_url,
        store_name: store.name,
        store_key: store.key,
        title,
        image_url: None,
        price_cents: None,
        currency: "BRL".to_string(),
        extraction_source: "url_only".to_string(),
        is_partial: true,
        is_out_of_stock,
    }
}

fn needs_enrichment(preview: &ProductPreview) -> bool {
    preview.title.is_none() || preview.image_url.is_none() || preview.price_cents.is_none()
}

fn merge_previews(primary: ProductPreview, secondary: ProductPreview) -> ProductPreview {
    let primary_is_bad =
        is_shortener_url(&primary.normalized_url) || is_blocked_or_login_url(&primary.normalized_url);
    let secondary_is_bad = is_shortener_url(&secondary.normalized_url)
        || is_blocked_or_login_url(&secondary.normalized_url);

    let (normalized_url, store_name, store_key) = if primary_is_bad && !secondary_is_bad {
        (
            secondary.normalized_url,
            secondary.store_name,
            secondary.store_key,
        )
    } else {
        (primary.normalized_url, primary.store_name, primary.store_key)
    };

    let title = primary.title.or(secondary.title);
    let image_url = primary.image_url.or(secondary.image_url);
    let (price_cents, currency) = if primary.price_cents.is_some() {
        (primary.price_cents, primary.currency)
    } else if secondary.price_cents.is_some() {
        (secondary.price_cents, secondary.currency)
    } else {
        (None, primary.currency)
    };

    let extraction_source = if primary.extraction_source != "url_only" {
        primary.extraction_source
    } else {
        secondary.extraction_source
    };
    let is_partial = title.is_none() || price_cents.is_none();
    let is_out_of_stock = primary.is_out_of_stock || secondary.is_out_of_stock;

    ProductPreview {
        normalized_url,
        store_name,
        store_key,
        title,
        image_url,
        price_cents,
        currency,
        extraction_source,
        is_partial,
        is_out_of_stock,
    }
}

fn is_shortener_url(url_str: &str) -> bool {
    Url::parse(url_str)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .is_some_and(|h| {
            h == "s.shopee.com.br"
                || h == "shp.ee"
                || h.ends_with(".shp.ee")
                || h == "a.aliexpress.com"
                || h == "s.click.aliexpress.com"
                || h == "amzn.to"
                || h == "a.co"
                || h == "meli.la"
        })
}

fn fetch_once(
    url: &str,
    profile: FetchProfile,
    bypass_proxy: bool,
) -> Result<ProductPreview, CoreError> {
    let client = http_client(profile, bypass_proxy)?;
    let mut current_url = url.to_string();

    for hop in 0..=2 {
        let response = client
            .get(&current_url)
            .send()
            .map_err(|e| CoreError::Network {
                reason: e.to_string(),
            })?;

        let raw_final_url = response.url().as_str().to_string();
        let final_url = if is_blocked_or_login_url(&raw_final_url) {
            current_url.clone()
        } else {
            normalize_product_url(&raw_final_url).unwrap_or_else(|_| current_url.clone())
        };

        let status = response.status();
        if !status.is_success() {
            let store = detect_store(&final_url);
            let gone_or_missing =
                (status.as_u16() == 404 || status.as_u16() == 410) && store.key != "generic";
            return Ok(url_only_preview(final_url, gone_or_missing));
        }

        let html = response.text().map_err(|e| CoreError::Network {
            reason: e.to_string(),
        })?;

        if hop < 2 {
            if let Some(refresh_target) = extract_meta_refresh_url(&final_url, &html) {
                if refresh_target != final_url && !is_blocked_or_login_url(&refresh_target) {
                    current_url = refresh_target;
                    continue;
                }
            }
        }

        return parse_product_html(&final_url, &html);
    }

    Ok(url_only_preview(current_url, false))
}

pub fn fetch_product_preview(raw_url_or_text: &str) -> Result<ProductPreview, CoreError> {
    let normalized_input_url = normalize_product_url(raw_url_or_text)?;
    let bypass_proxy = is_loopback_url(&normalized_input_url);
    let store = detect_store(&normalized_input_url);

    // Shopee and AliExpress often serve SSR Open Graph metadata (including real product og:image)
    // directly to WhatsApp/Meta link-preview crawlers, whereas Chrome Mobile UA frequently hits
    // an empty SPA shell or a login redirect.
    let profiles: [FetchProfile; 3] = match store.key.as_str() {
        "shopee" | "aliexpress" => [
            FetchProfile::WhatsApp,
            FetchProfile::MetaCrawler,
            FetchProfile::Browser,
        ],
        _ => [
            FetchProfile::Browser,
            FetchProfile::WhatsApp,
            FetchProfile::MetaCrawler,
        ],
    };

    let mut current = fetch_once(&normalized_input_url, profiles[0], bypass_proxy)?;
    if !needs_enrichment(&current) {
        return Ok(current);
    }

    for &profile in &profiles[1..] {
        let target_url = if !is_shortener_url(&current.normalized_url)
            && !is_blocked_or_login_url(&current.normalized_url)
        {
            current.normalized_url.as_str()
        } else {
            normalized_input_url.as_str()
        };

        if let Ok(next) = fetch_once(target_url, profile, bypass_proxy) {
            current = merge_previews(current, next);
            if !needs_enrichment(&current) {
                break;
            }
        }
    }

    Ok(current)
}
