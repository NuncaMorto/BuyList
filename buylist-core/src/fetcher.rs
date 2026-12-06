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
const LINK_PREVIEW_USER_AGENT: &str = "WhatsApp/2.24.20.78 A";

static RUSTLS_INIT: Once = Once::new();
static STANDARD_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_CLIENT: OnceLock<Client> = OnceLock::new();
static PREVIEW_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_PREVIEW_CLIENT: OnceLock<Client> = OnceLock::new();

#[allow(deprecated)]
fn ensure_rustls_provider() {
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

fn build_http_client(user_agent: &'static str, bypass_proxy: bool) -> Result<Client, CoreError> {
    ensure_rustls_provider();

    let mut headers = HeaderMap::new();
    headers.insert(USER_AGENT, HeaderValue::from_static(user_agent));
    headers.insert(
        ACCEPT,
        HeaderValue::from_static(
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
        ),
    );
    headers.insert(
        ACCEPT_LANGUAGE,
        HeaderValue::from_static("pt-BR,pt;q=0.9,en-US;q=0.8"),
    );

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

fn http_client(preview_mode: bool, bypass_proxy: bool) -> Result<&'static Client, CoreError> {
    let (cell, ua) = match (preview_mode, bypass_proxy) {
        (false, false) => (&STANDARD_CLIENT, BROWSER_USER_AGENT),
        (false, true) => (&LOOPBACK_CLIENT, BROWSER_USER_AGENT),
        (true, false) => (&PREVIEW_CLIENT, LINK_PREVIEW_USER_AGENT),
        (true, true) => (&LOOPBACK_PREVIEW_CLIENT, LINK_PREVIEW_USER_AGENT),
    };
    if let Some(client) = cell.get() {
        return Ok(client);
    }
    let built = build_http_client(ua, bypass_proxy)?;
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

fn url_only_preview(normalized_url: String) -> ProductPreview {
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
    }
}

fn needs_enrichment(preview: &ProductPreview) -> bool {
    preview.title.is_none() || preview.image_url.is_none() || preview.price_cents.is_none()
}

fn merge_previews(primary: ProductPreview, secondary: ProductPreview) -> ProductPreview {
    let primary_is_short = is_shortener_url(&primary.normalized_url);
    let secondary_is_short = is_shortener_url(&secondary.normalized_url);

    let (normalized_url, store_name, store_key) = if primary_is_short && !secondary_is_short {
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

fn fetch_once(url: &str, preview_mode: bool, bypass_proxy: bool) -> Result<ProductPreview, CoreError> {
    let client = http_client(preview_mode, bypass_proxy)?;
    let mut current_url = url.to_string();

    for hop in 0..=2 {
        let response = client
            .get(&current_url)
            .send()
            .map_err(|e| CoreError::Network {
                reason: e.to_string(),
            })?;

        let final_url = normalize_product_url(response.url().as_str())
            .unwrap_or_else(|_| current_url.clone());

        let status = response.status();
        if !status.is_success() {
            return Ok(url_only_preview(final_url));
        }

        let html = response.text().map_err(|e| CoreError::Network {
            reason: e.to_string(),
        })?;

        if hop < 2 {
            if let Some(refresh_target) = extract_meta_refresh_url(&final_url, &html) {
                if refresh_target != final_url {
                    current_url = refresh_target;
                    continue;
                }
            }
        }

        return parse_product_html(&final_url, &html);
    }

    Ok(url_only_preview(current_url))
}

pub fn fetch_product_preview(raw_url_or_text: &str) -> Result<ProductPreview, CoreError> {
    let normalized_input_url = normalize_product_url(raw_url_or_text)?;
    let bypass_proxy = is_loopback_url(&normalized_input_url);

    let primary = fetch_once(&normalized_input_url, false, bypass_proxy)?;
    if !needs_enrichment(&primary) {
        return Ok(primary);
    }

    // Secondary attempt with a link-preview User-Agent: SPAs like Shopee and AliExpress
    // often serve lightweight SSR Open Graph metadata (product title, photo, price in description)
    // to social preview crawlers while returning a generic SPA shell to standard mobile browsers.
    let secondary_url = if !is_shortener_url(&primary.normalized_url) {
        primary.normalized_url.as_str()
    } else {
        normalized_input_url.as_str()
    };

    match fetch_once(secondary_url, true, bypass_proxy) {
        Ok(secondary) => Ok(merge_previews(primary, secondary)),
        Err(_) => Ok(primary),
    }
}
