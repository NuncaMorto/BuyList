use std::sync::OnceLock;

use regex::Regex;
use scraper::{Html, Selector};
use serde_json::Value;

use crate::price::{detect_currency_from_text, parse_price_to_cents};

#[derive(Debug, Default, Clone)]
pub struct ExtractedFields {
    pub title: Option<String>,
    pub image_url: Option<String>,
    pub price_cents: Option<i64>,
    pub currency: Option<String>,
    pub is_out_of_stock: Option<bool>,
}

impl ExtractedFields {
    pub fn merge(&mut self, other: ExtractedFields) {
        if self.title.is_none() {
            self.title = other.title;
        }
        if self.image_url.is_none() {
            self.image_url = other.image_url;
        }
        if self.price_cents.is_none() {
            self.price_cents = other.price_cents;
            if self.currency.is_none() {
                self.currency = other.currency;
            }
        } else if self.currency.is_none() {
            self.currency = other.currency;
        }
        if self.is_out_of_stock.is_none() {
            self.is_out_of_stock = other.is_out_of_stock;
        }
    }

    pub fn has_primary(&self) -> bool {
        self.title.is_some() || self.price_cents.is_some()
    }

    pub fn has_any(&self) -> bool {
        self.title.is_some() || self.image_url.is_some() || self.price_cents.is_some()
    }
}

pub fn select_text(document: &Html, css: &str) -> Option<String> {
    let selector = Selector::parse(css).ok()?;
    for el in document.select(&selector) {
        let text: String = el.text().collect::<Vec<_>>().join(" ");
        let collapsed = collapse_ws(&text);
        if !collapsed.is_empty() {
            return Some(collapsed);
        }
    }
    None
}

pub fn select_attr(document: &Html, css: &str, attr: &str) -> Option<String> {
    let selector = Selector::parse(css).ok()?;
    for el in document.select(&selector) {
        if let Some(val) = el.value().attr(attr) {
            let trimmed = val.trim();
            if !trimmed.is_empty() {
                return Some(trimmed.to_string());
            }
        }
    }
    None
}

fn select_first_text(document: &Html, selectors: &[&str]) -> Option<String> {
    selectors.iter().find_map(|s| select_text(document, s))
}

fn select_first_price(document: &Html, selectors: &[&str]) -> (Option<i64>, Option<String>) {
    for css in selectors {
        if let Some(text) = select_text(document, css) {
            if let Some(cents) = parse_price_to_cents(&text) {
                let currency = detect_currency_from_text(&text).map(str::to_string);
                return (Some(cents), currency);
            }
        }
    }
    (None, None)
}

fn first_url_from_srcset(raw: &str) -> Option<String> {
    raw.split(',')
        .filter_map(|part| part.trim().split_whitespace().next())
        .map(str::trim)
        .find(|u| !u.is_empty() && !u.starts_with("data:"))
        .map(str::to_string)
}

fn select_first_image(document: &Html, selectors: &[(&str, &str)]) -> Option<String> {
    for (css, attr) in selectors {
        if let Some(val) = select_attr(document, css, attr) {
            if *attr == "srcset" {
                if let Some(first) = first_url_from_srcset(&val) {
                    return Some(first);
                }
            } else if !val.starts_with("data:") {
                return Some(val);
            }
        }
    }
    None
}

fn find_json_bool_by_keys(val: &Value, keys: &[&str]) -> Option<bool> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(Value::Bool(b)) = map.get(*key) {
                    return Some(*b);
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_bool_by_keys(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr.iter().find_map(|item| find_json_bool_by_keys(item, keys)),
        _ => None,
    }
}

fn find_json_i64_by_keys(val: &Value, keys: &[&str]) -> Option<i64> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(v) = map.get(*key) {
                    if let Some(i) = v.as_i64() {
                        return Some(i);
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_i64_by_keys(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr.iter().find_map(|item| find_json_i64_by_keys(item, keys)),
        _ => None,
    }
}

fn shopee_cdn_url_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#"(?i)https?://(?:[a-z0-9-]+\.)*(?:susercontent\.com|cf\.shopee\.[a-z.]+)/file/[A-Za-z0-9_.-]{10,}"#)
            .expect("valid shopee cdn url regex")
    })
}

fn shopee_media_hash_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#""(?:image|cover|images)"\s*:\s*(?:\[\s*)?"((?:[a-z]{2}-\d+-[A-Za-z0-9_-]{8,}|[a-f0-9]{32})(?:\.[a-z0-9]{2,5})?)""#)
            .expect("valid shopee hash regex")
    })
}

fn aliexpress_cdn_url_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#"(?i)(?:https?:)?//(?:[a-z0-9-]+\.)*(?:alicdn\.com|aliexpress-media\.com)/kf/[A-Za-z0-9_.-]{12,}\.(?:jpg|jpeg|png|webp)"#)
            .expect("valid aliexpress cdn url regex")
    })
}

fn extract_shopee_image_from_raw_html(raw_html: &str) -> Option<String> {
    for m in shopee_cdn_url_regex().find_iter(raw_html) {
        let candidate = m.as_str();
        let lower = candidate.to_ascii_lowercase();
        if !lower.contains("logo") && !lower.contains("_tn") {
            return Some(candidate.to_string());
        }
    }
    if let Some(m) = shopee_cdn_url_regex().find(raw_html) {
        let candidate = m.as_str();
        if !candidate.to_ascii_lowercase().contains("logo") {
            return Some(candidate.to_string());
        }
    }
    if let Some(caps) = shopee_media_hash_regex().captures(raw_html) {
        if let Some(hash) = caps.get(1).map(|m| m.as_str()) {
            return Some(normalize_shopee_image(hash.to_string()));
        }
    }
    None
}

fn extract_aliexpress_image_from_raw_html(raw_html: &str) -> Option<String> {
    for m in aliexpress_cdn_url_regex().find_iter(raw_html) {
        let candidate = m.as_str();
        let lower = candidate.to_ascii_lowercase();
        if !lower.contains("logo")
            && !lower.contains("_50x50")
            && !lower.contains("_80x80")
            && !lower.contains("48x48")
        {
            return Some(candidate.to_string());
        }
    }
    None
}

fn collapse_ws(input: &str) -> String {
    input.split_whitespace().collect::<Vec<_>>().join(" ")
}

fn extract_next_data(document: &Html) -> Option<Value> {
    let selector = Selector::parse("script#__NEXT_DATA__").ok()?;
    let el = document.select(&selector).next()?;
    let text: String = el.text().collect();
    serde_json::from_str(text.trim()).ok()
}

pub fn parse_json_price(val: &Value) -> Option<i64> {
    match val {
        Value::Number(n) => {
            let f = n.as_f64()?;
            if f.is_finite() && f > 0.0 {
                let cents = (f * 100.0).round() as i64;
                if cents > 0 {
                    Some(cents)
                } else {
                    None
                }
            } else {
                None
            }
        }
        Value::String(s) => parse_price_to_cents(s),
        _ => None,
    }
}

fn find_json_string_by_keys(val: &Value, keys: &[&str]) -> Option<String> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(Value::String(s)) = map.get(*key) {
                    let trimmed = collapse_ws(s);
                    if !trimmed.is_empty() {
                        return Some(trimmed);
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_string_by_keys(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr
            .iter()
            .find_map(|item| find_json_string_by_keys(item, keys)),
        _ => None,
    }
}

fn find_json_image_by_keys(val: &Value, keys: &[&str]) -> Option<String> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(v) = map.get(*key) {
                    match v {
                        Value::String(s) if !s.trim().is_empty() && !s.starts_with("data:") => {
                            return Some(s.trim().to_string());
                        }
                        Value::Array(arr) => {
                            for item in arr {
                                if let Some(s) = item.as_str() {
                                    let trimmed = s.trim();
                                    if !trimmed.is_empty() && !trimmed.starts_with("data:") {
                                        return Some(trimmed.to_string());
                                    }
                                } else if let Some(obj) = item.as_object() {
                                    for subkey in ["url", "imageUrl", "image_url", "src"] {
                                        if let Some(s) = obj.get(subkey).and_then(|x| x.as_str()) {
                                            let trimmed = s.trim();
                                            if !trimmed.is_empty() && !trimmed.starts_with("data:") {
                                                return Some(trimmed.to_string());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        _ => {}
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_image_by_keys(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr
            .iter()
            .find_map(|item| find_json_image_by_keys(item, keys)),
        _ => None,
    }
}

fn find_json_price_by_keys(val: &Value, keys: &[&str]) -> Option<i64> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(v) = map.get(*key) {
                    if let Some(cents) = parse_json_price(v) {
                        return Some(cents);
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_json_price_by_keys(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr
            .iter()
            .find_map(|item| find_json_price_by_keys(item, keys)),
        _ => None,
    }
}

fn extract_balanced_json_object(source: &str, marker: &str) -> Option<String> {
    let mut search_from = 0usize;
    while let Some(rel_idx) = source[search_from..].find(marker) {
        let after_marker = search_from + rel_idx + marker.len();
        let rest = &source[after_marker..];
        let Some(brace_rel) = rest.find('{') else {
            return None;
        };
        // Limit gap between marker and `{` so we don't jump into an unrelated script block.
        if brace_rel > 80 {
            search_from = after_marker;
            continue;
        }
        let start = after_marker + brace_rel;
        let bytes = source.as_bytes();
        let mut depth = 0i32;
        let mut in_string = false;
        let mut escaped = false;
        let mut idx = start;
        while idx < bytes.len() {
            let b = bytes[idx];
            if in_string {
                if escaped {
                    escaped = false;
                } else if b == b'\\' {
                    escaped = true;
                } else if b == b'"' {
                    in_string = false;
                }
            } else {
                match b {
                    b'"' => in_string = true,
                    b'{' => depth += 1,
                    b'}' => {
                        depth -= 1;
                        if depth == 0 {
                            return Some(source[start..=idx].to_string());
                        }
                    }
                    _ => {}
                }
            }
            idx += 1;
        }
        search_from = after_marker;
    }
    None
}

fn parse_embedded_json_markers(raw_html: &str, markers: &[&str]) -> Vec<Value> {
    let mut values = Vec::new();
    for marker in markers {
        if let Some(json_str) = extract_balanced_json_object(raw_html, marker) {
            if let Ok(val) = serde_json::from_str::<Value>(&json_str) {
                values.push(val);
            }
        }
    }
    values
}

pub fn extract_store_adapter(store_key: &str, document: &Html, raw_html: &str) -> ExtractedFields {
    match store_key {
        "amazon_br" => extract_amazon_br(document),
        "mercado_livre" => extract_mercado_livre(document),
        "shopee" => extract_shopee(document, raw_html),
        "aliexpress" => extract_aliexpress(document, raw_html),
        "drogaria_araujo" | "cea" | "renner" | "riachuelo" => {
            extract_vtex_retail(document, raw_html)
        }
        "nike" => extract_nike(document),
        "adidas" => extract_adidas(document),
        "terabyteshop" => extract_terabyteshop(document),
        "pichau" => extract_pichau(document),
        _ => ExtractedFields::default(),
    }
}

fn extract_amazon_br(document: &Html) -> ExtractedFields {
    let title = select_first_text(document, &["#productTitle", "#title"]);

    let mut image_url = select_first_image(
        document,
        &[
            ("#landingImage", "data-old-hires"),
            ("#landingImage", "src"),
            ("#imgBlkFront", "src"),
            ("#ebooksImgBlkFront", "src"),
        ],
    );
    if image_url.is_none() {
        if let Some(dyn_json) = select_attr(document, "#landingImage", "data-a-dynamic-image")
            .or_else(|| select_attr(document, "#imgBlkFront", "data-a-dynamic-image"))
        {
            if let Ok(Value::Object(map)) = serde_json::from_str::<Value>(&dyn_json) {
                image_url = map.keys().next().cloned();
            }
        }
    }

    let (mut price_cents, mut currency) = select_first_price(
        document,
        &[
            "#corePriceDisplay_desktop_feature_div .a-price .a-offscreen",
            "#corePrice_feature_div .a-price .a-offscreen",
            ".apexPriceToPay .a-offscreen",
            ".a-price .a-offscreen",
            "#priceblock_ourprice",
            "#priceblock_dealprice",
            "#price_inside_buybox",
        ],
    );

    if price_cents.is_none() {
        if let Some(whole) = select_text(document, ".a-price-whole") {
            let clean_whole = whole.trim_end_matches([',', '.']);
            let frac = select_text(document, ".a-price-fraction").unwrap_or_else(|| "00".to_string());
            let combined = format!("{clean_whole},{frac}");
            price_cents = parse_price_to_cents(&combined);
            if price_cents.is_some() && currency.is_none() {
                currency = Some("BRL".to_string());
            }
        }
    }

    let is_out_of_stock = select_first_text(document, &["#availability", "#outOfStock"]).and_then(|t| {
        let lower = t.to_ascii_lowercase();
        if lower.contains("não disponível")
            || lower.contains("nao disponivel")
            || lower.contains("indisponível")
            || lower.contains("indisponivel")
            || lower.contains("fora de estoque")
            || lower.contains("currently unavailable")
            || lower.contains("out of stock")
        {
            Some(true)
        } else if lower.contains("em estoque") || lower.contains("in stock") {
            Some(false)
        } else {
            None
        }
    });

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn extract_mercado_livre(document: &Html) -> ExtractedFields {
    let title = select_first_text(document, &["h1.ui-pdp-title", ".ui-pdp-title"]);
    let image_url = select_first_image(
        document,
        &[
            ("figure.ui-pdp-gallery__figure img", "data-zoom"),
            ("figure.ui-pdp-gallery__figure img", "src"),
            (".ui-pdp-gallery__figure img", "src"),
            ("img.ui-pdp-image", "src"),
        ],
    );

    let mut currency = select_attr(document, r#"meta[itemprop="priceCurrency"]"#, "content")
        .map(|s| s.to_ascii_uppercase());

    let mut price_cents = select_attr(document, r#"meta[itemprop="price"]"#, "content")
        .and_then(|v| parse_price_to_cents(&v));

    if price_cents.is_none() {
        for container_css in [
            ".ui-pdp-price__second-line .andes-money-amount",
            ".andes-money-amount",
        ] {
            if let Ok(container_sel) = Selector::parse(container_css) {
                if let Some(container) = document.select(&container_sel).next() {
                    let frac_sel = Selector::parse(".andes-money-amount__fraction").ok();
                    let cents_sel = Selector::parse(".andes-money-amount__cents").ok();
                    let sym_sel = Selector::parse(".andes-money-amount__currency-symbol").ok();
                    if let Some(frac_el) = frac_sel.and_then(|s| container.select(&s).next()) {
                        let frac: String = frac_el.text().collect();
                        let frac = frac.trim();
                        let cents_str: String = cents_sel
                            .and_then(|s| container.select(&s).next())
                            .map(|el| el.text().collect::<String>())
                            .unwrap_or_default();
                        let cents_str = cents_str.trim();
                        let combined = if cents_str.is_empty() {
                            frac.to_string()
                        } else {
                            format!("{frac},{cents_str}")
                        };
                        if let Some(parsed) = parse_price_to_cents(&combined) {
                            price_cents = Some(parsed);
                            if currency.is_none() {
                                if let Some(sym_el) = sym_sel.and_then(|s| container.select(&s).next()) {
                                    let sym: String = sym_el.text().collect();
                                    currency = detect_currency_from_text(&sym).map(str::to_string);
                                }
                            }
                            break;
                        }
                    }
                }
            }
        }
    }

    let is_out_of_stock = select_first_text(
        document,
        &[
            ".ui-pdp-message",
            ".andes-message__text",
            ".ui-pdp-buybox__quantity__available",
            ".ui-pdp-stock-information__title",
        ],
    )
    .and_then(|t| {
        let lower = t.to_ascii_lowercase();
        if lower.contains("anúncio pausado")
            || lower.contains("anuncio pausado")
            || lower.contains("publicação pausada")
            || lower.contains("publicacao pausada")
            || lower.contains("sem estoque")
            || lower.contains("produto indisponível")
            || lower.contains("produto indisponivel")
            || lower.contains("esgotado")
        {
            Some(true)
        } else if lower.contains("estoque disponível") || lower.contains("disponível") {
            Some(false)
        } else {
            None
        }
    });

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn parse_shopee_price(val: &Value) -> Option<i64> {
    match val {
        Value::Number(n) => {
            if let Some(i) = n.as_i64() {
                if i >= 100_000 {
                    let cents = (i + 500) / 1000;
                    if cents > 0 {
                        return Some(cents);
                    }
                }
            }
            parse_json_price(val)
        }
        Value::String(s) => parse_price_to_cents(s),
        _ => None,
    }
}

fn normalize_shopee_image(raw: String) -> String {
    let trimmed = raw.trim();
    if trimmed.starts_with("http://")
        || trimmed.starts_with("https://")
        || trimmed.starts_with("//")
        || trimmed.starts_with('/')
    {
        return trimmed.to_string();
    }
    // Shopee JSON payloads often return bare media hashes like "br-11134207-7qukw-..." or 32-char hex IDs.
    let looks_like_media_hash = trimmed.len() >= 16
        && trimmed
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_' || b == b'.')
        && !trimmed.contains("logo");
    if looks_like_media_hash {
        format!("https://down-br.img.susercontent.com/file/{trimmed}")
    } else {
        trimmed.to_string()
    }
}

fn find_shopee_price(val: &Value, keys: &[&str]) -> Option<i64> {
    match val {
        Value::Object(map) => {
            for key in keys {
                if let Some(v) = map.get(*key) {
                    if let Some(cents) = parse_shopee_price(v) {
                        return Some(cents);
                    }
                }
            }
            for child in map.values() {
                if let Some(found) = find_shopee_price(child, keys) {
                    return Some(found);
                }
            }
            None
        }
        Value::Array(arr) => arr.iter().find_map(|item| find_shopee_price(item, keys)),
        _ => None,
    }
}

fn extract_shopee_from_json(val: &Value) -> ExtractedFields {
    let mut is_out_of_stock = find_json_bool_by_keys(val, &["is_sold_out", "soldOut"])
        .filter(|&b| b);
    if is_out_of_stock.is_none() {
        if let Some(status) = find_json_string_by_keys(val, &["item_status", "itemStatus"]) {
            let up = status.to_ascii_uppercase();
            if up == "SOLD_OUT" || up == "BANNED" || up == "DELETED" || up == "UNLIST" {
                is_out_of_stock = Some(true);
            }
        }
    }
    if is_out_of_stock.is_none() {
        if let Some(stock) = find_json_i64_by_keys(val, &["normal_stock", "stock"]) {
            is_out_of_stock = Some(stock <= 0);
        }
    }

    ExtractedFields {
        title: find_json_string_by_keys(val, &["name", "title", "productName", "item_name"]),
        price_cents: find_shopee_price(
            val,
            &[
                "price_min",
                "price",
                "price_max",
                "salePrice",
                "currentPrice",
            ],
        ),
        image_url: find_json_image_by_keys(val, &["image", "images", "imageUrl", "cover"])
            .map(normalize_shopee_image),
        currency: find_json_string_by_keys(val, &["currency"]).map(|c| c.to_ascii_uppercase()),
        is_out_of_stock,
    }
}

fn extract_shopee(document: &Html, raw_html: &str) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.merge(extract_shopee_from_json(&next_data));
    }

    for embedded in parse_embedded_json_markers(
        raw_html,
        &[
            "window.__INITIAL_STATE__",
            "window.__PRELOADED_STATE__",
            "__INITIAL_STATE__ =",
        ],
    ) {
        fields.merge(extract_shopee_from_json(&embedded));
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[
                r#"[data-testid="pdp-product-title"]"#,
                r#"[data-sqe="name"]"#,
                ".WBVL_7",
                ".attM6y",
                "h1",
            ],
        );
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                r#"[data-testid="pdp-price"]"#,
                ".IZPeQz",
                ".pqTWkA",
                ".G27FPf",
                ".product-price",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (r#"meta[name="buylist:image"]"#, "content"),
                (r#"img[src*="susercontent.com/file/"]"#, "src"),
                (r#"img[data-src*="susercontent.com/file/"]"#, "data-src"),
                (r#"img[srcset*="susercontent.com/file/"]"#, "srcset"),
                (r#"picture source[srcset*="susercontent.com/file/"]"#, "srcset"),
                (r#"img[src*="cf.shopee"]"#, "src"),
                (r#"img[data-src*="cf.shopee"]"#, "data-src"),
                (".product-image img", "src"),
            ],
        )
        .or_else(|| extract_shopee_image_from_raw_html(raw_html))
        .map(normalize_shopee_image);
    }
    if fields.is_out_of_stock.is_none() {
        if let Some(status_text) = select_first_text(
            document,
            &[
                r#"[data-testid="pdp-sold-out"]"#,
                ".product-not-exist__text",
                ".shopee-button-solid--disabled",
            ],
        ) {
            let lower = status_text.to_ascii_lowercase();
            if lower.contains("esgotado")
                || lower.contains("sold out")
                || lower.contains("indisponível")
                || lower.contains("indisponivel")
                || lower.contains("não existe")
            {
                fields.is_out_of_stock = Some(true);
            }
        }
    }

    fields
}

fn extract_aliexpress_from_json(val: &Value) -> ExtractedFields {
    let title = find_json_string_by_keys(val, &["subject", "productTitle", "origTitle", "title"]);
    let image_url = find_json_image_by_keys(
        val,
        &[
            "imagePathList",
            "summImagePathList",
            "skuPropertyImagePath",
            "skuPropertyImageSummPath",
            "mainImage",
            "picUrl",
            "coverUrl",
            "imageUrl",
            "imgUrl",
            "image",
        ],
    );

    let mut price_cents = None;
    let mut currency = None;

    if let Some(formatted) = find_json_string_by_keys(
        val,
        &[
            "formatedActivityPrice",
            "formatedPrice",
            "formattedPrice",
            "discountPrice",
        ],
    ) {
        price_cents = parse_price_to_cents(&formatted);
        currency = detect_currency_from_text(&formatted).map(str::to_string);
    }

    if price_cents.is_none() {
        price_cents = find_json_price_by_keys(
            val,
            &[
                "minActivityAmount",
                "activityAmount",
                "minAmount",
                "skuAmount",
                "salePrice",
                "value",
                "price",
            ],
        );
    }

    if currency.is_none() {
        currency = find_json_string_by_keys(val, &["currencyCode", "currency"])
            .map(|c| c.to_ascii_uppercase());
    }

    let mut is_out_of_stock = find_json_i64_by_keys(val, &["totalAvailQuantity", "availQuantity"])
        .map(|qty| qty <= 0);
    if is_out_of_stock.is_none() {
        if let Some(status) = find_json_string_by_keys(val, &["status", "itemStatus"]) {
            let lower = status.to_ascii_lowercase();
            if lower == "offline" || lower == "sold_out" || lower == "soldout" {
                is_out_of_stock = Some(true);
            }
        }
    }

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn extract_aliexpress(document: &Html, raw_html: &str) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    for embedded in parse_embedded_json_markers(
        raw_html,
        &[
            "window.runParams",
            "_init_data_",
            "window._dida_config_",
            "window.__INIT_DATA__",
        ],
    ) {
        fields.merge(extract_aliexpress_from_json(&embedded));
    }

    if let Some(next_data) = extract_next_data(document) {
        fields.merge(extract_aliexpress_from_json(&next_data));
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[
                r#"h1[data-pl="product-title"]"#,
                r#"[class*="title--wrap"] h1"#,
                ".product-title-text",
                "h1",
            ],
        );
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (r#"meta[name="buylist:image"]"#, "content"),
                (r#"img[src*="alicdn.com/kf/"]"#, "src"),
                (r#"img[data-src*="alicdn.com/kf/"]"#, "data-src"),
                (r#"img[data-original*="alicdn.com/kf/"]"#, "data-original"),
                (r#"img[srcset*="alicdn.com/kf/"]"#, "srcset"),
                (r#"img[src*="aliexpress-media.com/kf/"]"#, "src"),
                (r#"img[data-src*="aliexpress-media.com/kf/"]"#, "data-src"),
                (r#"img[srcset*="aliexpress-media.com/kf/"]"#, "srcset"),
                (r#"[class*="image-view"] img"#, "src"),
                (r#"[class*="slider--img"] img"#, "src"),
            ],
        )
        .or_else(|| extract_aliexpress_image_from_raw_html(raw_html));
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                r#"[class*="price--currentPriceText"]"#,
                ".price--currentPriceText--V8_y_b5",
                r#"[class*="es--wrap"]"#,
                ".product-price-value",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }

    fields
}

fn vtex_state_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#"__STATE__\s*=\s*(\{[\s\S]*?\})\s*;?\s*</script>"#)
            .expect("valid vtex state regex")
    })
}

fn extract_vtex_retail(document: &Html, raw_html: &str) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.title = find_json_string_by_keys(&next_data, &["productName", "name", "title"]);
        fields.price_cents = find_json_price_by_keys(
            &next_data,
            &["spotPrice", "sellingPrice", "Price", "lowPrice", "highPrice", "price"],
        );
        fields.image_url =
            find_json_image_by_keys(&next_data, &["imageUrl", "image", "images", "thumbnail"]);
        fields.is_out_of_stock = find_json_bool_by_keys(&next_data, &["IsAvailable", "isAvailable"])
            .map(|avail| !avail)
            .or_else(|| {
                find_json_i64_by_keys(&next_data, &["AvailableQuantity", "availableQuantity"])
                    .map(|q| q <= 0)
            });
    }

    if !fields.has_primary() || fields.image_url.is_none() {
        if let Some(caps) = vtex_state_regex().captures(raw_html) {
            if let Some(json_str) = caps.get(1).map(|m| m.as_str()) {
                if let Ok(val) = serde_json::from_str::<Value>(json_str) {
                    let state_fields = ExtractedFields {
                        title: find_json_string_by_keys(&val, &["productName", "name"]),
                        image_url: find_json_image_by_keys(&val, &["imageUrl", "image"]),
                        price_cents: find_json_price_by_keys(
                            &val,
                            &["spotPrice", "sellingPrice", "Price", "lowPrice", "highPrice"],
                        ),
                        currency: Some("BRL".to_string()),
                        is_out_of_stock: find_json_bool_by_keys(&val, &["IsAvailable", "isAvailable"])
                            .map(|avail| !avail)
                            .or_else(|| {
                                find_json_i64_by_keys(&val, &["AvailableQuantity", "availableQuantity"])
                                    .map(|q| q <= 0)
                            }),
                    };
                    fields.merge(state_fields);
                }
            }
        }
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[
                ".vtex-store-components-3-x-productBrand",
                "h1.vtex-store-components-3-x-productNameContainer",
                ".product-name h1",
                "h1.product_name",
                "h1",
            ],
        );
    }

    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (".vtex-store-components-3-x-productImageTag--main", "src"),
                (".vtex-store-components-3-x-productImageTag", "src"),
                (".product-image img", "src"),
                (r#"img[itemprop="image"]"#, "src"),
            ],
        );
    }

    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                ".vtex-product-price-1-x-spotPriceValue",
                ".vtex-product-price-1-x-sellingPriceValue",
                ".vtex-product-price-1-x-currencyContainer",
                ".skuBestPrice",
                ".best-price",
                r#"[data-testid="price-value"]"#,
                ".product-price",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }

    fields
}

fn extract_nike(document: &Html) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.title = find_json_string_by_keys(&next_data, &["name", "title", "fullTitle"]);
        fields.price_cents =
            find_json_price_by_keys(&next_data, &["currentPrice", "salePrice", "fullPrice", "price"]);
        fields.image_url =
            find_json_image_by_keys(&next_data, &["imageUrl", "images", "squarishURL", "portraitURL", "image"]);
        fields.currency = find_json_string_by_keys(&next_data, &["currency"])
            .map(|c| c.to_ascii_uppercase());
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[
                "h1#pdp_product_title",
                r#"h1[data-testid="product_title"]"#,
                "h1",
            ],
        );
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (r#"img[data-testid="HeroImg"]"#, "src"),
                (".product-gallery img", "src"),
            ],
        );
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                r#"[data-testid="currentPrice-container"]"#,
                r#"[data-testid="product-price"]"#,
                ".product-price",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }

    fields
}

fn extract_adidas(document: &Html) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.title = find_json_string_by_keys(&next_data, &["name", "title"]);
        fields.price_cents =
            find_json_price_by_keys(&next_data, &["sale_price", "standard_price", "currentPrice", "price"]);
        fields.image_url =
            find_json_image_by_keys(&next_data, &["image_url", "view_list", "imageUrl", "image"]);
        fields.currency = find_json_string_by_keys(&next_data, &["currency"])
            .map(|c| c.to_ascii_uppercase());
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[r#"h1[data-testid="product-title"]"#, "h1.name___120FN", "h1"],
        );
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (r#"[data-testid="pdp-gallery"] img"#, "src"),
                (".view___2g0pM img", "src"),
            ],
        );
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                ".gl-price-item--sale",
                r#"[data-testid="main-price"]"#,
                ".gl-price-item",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }

    fields
}

fn extract_terabyteshop(document: &Html) -> ExtractedFields {
    let title = select_first_text(document, &["h1.tit-prod", "h1"]);
    let image_url = select_first_image(
        document,
        &[
            ("#imgPrincipal", "src"),
            ("#imgPrincipal", "data-src"),
            (".zoom-img img", "src"),
            (".img-prod img", "src"),
        ],
    );
    let (price_cents, currency) = select_first_price(
        document,
        &["#valVista", ".val-prod", "#valParc", ".prod-new-price"],
    );
    let is_out_of_stock = select_first_text(document, &["#indisponivel", ".prod-indisponivel", ".avise-me"])
        .map(|_| true);

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
        is_out_of_stock,
    }
}

fn extract_pichau(document: &Html) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.title = find_json_string_by_keys(&next_data, &["name", "title"]);
        fields.price_cents =
            find_json_price_by_keys(&next_data, &["avista", "pix_price", "final_price", "price"]);
        fields.image_url =
            find_json_image_by_keys(&next_data, &["image", "thumbnail", "imageUrl", "images"]);
    }

    if fields.title.is_none() {
        fields.title = select_first_text(document, &[r#"h1[data-cy="product-page-title"]"#, "h1"]);
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(
            document,
            &[
                (r#"[data-cy="product-gallery"] img"#, "src"),
                (".product-image img", "src"),
            ],
        );
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[
                r#"[data-cy="product-page-price-avista"]"#,
                ".jss-price-avista",
                ".price-pix",
                ".price-avista",
            ],
        );
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }

    fields
}
