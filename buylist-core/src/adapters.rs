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

fn select_first_image(document: &Html, selectors: &[(&str, &str)]) -> Option<String> {
    for (css, attr) in selectors {
        if let Some(val) = select_attr(document, css, attr) {
            if !val.starts_with("data:") {
                return Some(val);
            }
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

pub fn extract_store_adapter(store_key: &str, document: &Html, raw_html: &str) -> ExtractedFields {
    match store_key {
        "amazon_br" => extract_amazon_br(document),
        "mercado_livre" => extract_mercado_livre(document),
        "shopee" => extract_shopee(document),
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

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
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

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
    }
}

fn parse_shopee_price(val: &Value) -> Option<i64> {
    match val {
        Value::Number(n) => {
            if let Some(i) = n.as_i64() {
                if i >= 100_000 && i % 1000 == 0 {
                    return Some(i / 1000);
                }
            }
            parse_json_price(val)
        }
        Value::String(s) => parse_price_to_cents(s),
        _ => None,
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

fn extract_shopee(document: &Html) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(next_data) = extract_next_data(document) {
        fields.title = find_json_string_by_keys(&next_data, &["name", "title", "productName"]);
        fields.price_cents = find_shopee_price(
            &next_data,
            &["price_min", "price", "salePrice", "currentPrice"],
        );
        fields.image_url =
            find_json_image_by_keys(&next_data, &["image", "images", "imageUrl", "cover"]);
        fields.currency = find_json_string_by_keys(&next_data, &["currency"])
            .map(|c| c.to_ascii_uppercase());
    }

    if fields.title.is_none() {
        fields.title = select_first_text(document, &[r#"[data-sqe="name"]"#, "h1"]);
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(document, &[".pqTWkA", ".G27FPf", ".product-price"]);
        fields.price_cents = p;
        if fields.currency.is_none() {
            fields.currency = c;
        }
    }
    if fields.image_url.is_none() {
        fields.image_url = select_first_image(document, &[(".product-image img", "src")]);
    }

    fields
}

fn run_params_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r#"window\.runParams\s*=\s*(\{[\s\S]*?\});"#).expect("valid runParams regex")
    })
}

fn extract_aliexpress(document: &Html, raw_html: &str) -> ExtractedFields {
    let mut fields = ExtractedFields::default();

    if let Some(caps) = run_params_regex().captures(raw_html) {
        if let Some(json_str) = caps.get(1).map(|m| m.as_str()) {
            if let Ok(val) = serde_json::from_str::<Value>(json_str) {
                fields.title = find_json_string_by_keys(&val, &["subject", "title", "productTitle"]);
                fields.image_url =
                    find_json_image_by_keys(&val, &["imagePathList", "imageUrl", "image"]);
                if let Some(formatted) = find_json_string_by_keys(
                    &val,
                    &["formatedActivityPrice", "formatedPrice", "formattedPrice"],
                ) {
                    fields.price_cents = parse_price_to_cents(&formatted);
                    fields.currency = detect_currency_from_text(&formatted).map(str::to_string);
                }
                if fields.price_cents.is_none() {
                    fields.price_cents =
                        find_json_price_by_keys(&val, &["minActivityAmount", "minAmount", "value", "price"]);
                }
                if fields.currency.is_none() {
                    fields.currency = find_json_string_by_keys(&val, &["currencyCode", "currency"])
                        .map(|c| c.to_ascii_uppercase());
                }
            }
        }
    }

    if let Some(next_data) = extract_next_data(document) {
        let next_fields = ExtractedFields {
            title: find_json_string_by_keys(&next_data, &["subject", "title", "name"]),
            image_url: find_json_image_by_keys(&next_data, &["imagePathList", "imageUrl", "image"]),
            price_cents: find_json_price_by_keys(
                &next_data,
                &["formatedActivityPrice", "salePrice", "price"],
            ),
            currency: find_json_string_by_keys(&next_data, &["currencyCode", "currency"])
                .map(|c| c.to_ascii_uppercase()),
        };
        fields.merge(next_fields);
    }

    if fields.title.is_none() {
        fields.title = select_first_text(
            document,
            &[r#"h1[data-pl="product-title"]"#, ".product-title-text", "h1"],
        );
    }
    if fields.price_cents.is_none() {
        let (p, c) = select_first_price(
            document,
            &[".product-price-value", ".price--currentPriceText--V8_y_b5"],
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

    ExtractedFields {
        title,
        image_url,
        price_cents,
        currency,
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
