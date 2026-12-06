use std::sync::{Once, OnceLock};
use std::time::Duration;

use reqwest::blocking::Client;
use reqwest::header::{HeaderMap, HeaderValue, ACCEPT, ACCEPT_LANGUAGE, USER_AGENT};
use reqwest::redirect::Policy;

use crate::parser::parse_product_html;
use crate::stores::detect_store;
use crate::url_cleaner::normalize_product_url;
use crate::{CoreError, ProductPreview};

static RUSTLS_INIT: Once = Once::new();
static STANDARD_CLIENT: OnceLock<Client> = OnceLock::new();
static LOOPBACK_CLIENT: OnceLock<Client> = OnceLock::new();

#[allow(deprecated)]
fn ensure_rustls_provider() {
    RUSTLS_INIT.call_once(|| {
        let _ = rustls::crypto::ring::default_provider().install_default();
    });
}

fn is_loopback_url(url_str: &str) -> bool {
    url::Url::parse(url_str)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .is_some_and(|h| h == "127.0.0.1" || h == "localhost" || h == "[::1]" || h == "::1")
}

fn build_http_client(bypass_proxy: bool) -> Result<Client, CoreError> {
    ensure_rustls_provider();

    let mut headers = HeaderMap::new();
    headers.insert(
        USER_AGENT,
        HeaderValue::from_static(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
        ),
    );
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
        .redirect(Policy::limited(8))
        .default_headers(headers);

    if bypass_proxy {
        builder = builder.no_proxy();
    }

    builder.build().map_err(|e| CoreError::Network {
        reason: format!("Falha ao inicializar cliente HTTP: {e}"),
    })
}

fn http_client(bypass_proxy: bool) -> Result<&'static Client, CoreError> {
    let cell = if bypass_proxy {
        &LOOPBACK_CLIENT
    } else {
        &STANDARD_CLIENT
    };
    if let Some(client) = cell.get() {
        return Ok(client);
    }
    let built = build_http_client(bypass_proxy)?;
    let _ = cell.set(built);
    Ok(cell.get().expect("OnceLock initialized"))
}

fn url_only_preview(normalized_url: String) -> ProductPreview {
    let store = detect_store(&normalized_url);
    ProductPreview {
        normalized_url,
        store_name: store.name,
        store_key: store.key,
        title: None,
        image_url: None,
        price_cents: None,
        currency: "BRL".to_string(),
        extraction_source: "url_only".to_string(),
        is_partial: true,
    }
}

pub fn fetch_product_preview(raw_url_or_text: &str) -> Result<ProductPreview, CoreError> {
    let normalized_input_url = normalize_product_url(raw_url_or_text)?;
    let client = http_client(is_loopback_url(&normalized_input_url))?;

    let response = client
        .get(&normalized_input_url)
        .send()
        .map_err(|e| CoreError::Network {
            reason: e.to_string(),
        })?;

    let final_url = normalize_product_url(response.url().as_str())
        .unwrap_or_else(|_| normalized_input_url.clone());

    let status = response.status();
    if !status.is_success() {
        return Ok(url_only_preview(final_url));
    }

    let html = response.text().map_err(|e| CoreError::Network {
        reason: e.to_string(),
    })?;

    parse_product_html(&final_url, &html)
}
