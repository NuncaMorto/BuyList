use std::sync::OnceLock;

use regex::Regex;

fn number_token_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r"-?\s*\d[\d.,]*").expect("valid price number regex"))
}

pub fn detect_currency_from_text(raw: &str) -> Option<&'static str> {
    let upper = raw.to_ascii_uppercase();
    if upper.contains("US$") || upper.contains("USD") {
        Some("USD")
    } else if upper.contains("R$") || upper.contains("BRL") {
        Some("BRL")
    } else if raw.contains('€') || upper.contains("EUR") {
        Some("EUR")
    } else if raw.contains('£') || upper.contains("GBP") {
        Some("GBP")
    } else if raw.contains('$') {
        Some("USD")
    } else {
        None
    }
}

fn parse_thousands_only(parts: &[&str]) -> Option<i64> {
    if parts.is_empty() || parts[0].is_empty() || parts[0].len() > 3 {
        return None;
    }
    if !parts[0].chars().all(|c| c.is_ascii_digit()) {
        return None;
    }
    for part in &parts[1..] {
        if part.len() != 3 || !part.chars().all(|c| c.is_ascii_digit()) {
            return None;
        }
    }
    let joined: String = parts.concat();
    let units: i64 = joined.parse().ok()?;
    units.checked_mul(100)
}

fn parse_decimal_fraction_to_cents(frac: &str) -> Option<i64> {
    if frac.is_empty() || !frac.chars().all(|c| c.is_ascii_digit()) {
        return None;
    }
    let bytes = frac.as_bytes();
    match bytes.len() {
        1 => Some(((bytes[0] - b'0') as i64) * 10),
        2 => Some(((bytes[0] - b'0') as i64) * 10 + ((bytes[1] - b'0') as i64)),
        _ => {
            let base = ((bytes[0] - b'0') as i64) * 10 + ((bytes[1] - b'0') as i64);
            let round_up = if (bytes[2] - b'0') >= 5 { 1 } else { 0 };
            Some(base + round_up)
        }
    }
}

fn parse_with_decimal_and_thousands(num: &str, decimal_sep: char, thousands_sep: char) -> Option<i64> {
    let mut split = num.split(decimal_sep);
    let int_part = split.next()?;
    let frac_part = split.next()?;
    if split.next().is_some() || int_part.is_empty() || frac_part.is_empty() {
        return None;
    }
    if frac_part.contains(thousands_sep) {
        return None;
    }

    let units: i64 = if int_part.contains(thousands_sep) {
        let parts: Vec<&str> = int_part.split(thousands_sep).collect();
        if parts[0].is_empty() || parts[0].len() > 3 || !parts[0].chars().all(|c| c.is_ascii_digit()) {
            return None;
        }
        for part in &parts[1..] {
            if part.len() != 3 || !part.chars().all(|c| c.is_ascii_digit()) {
                return None;
            }
        }
        parts.concat().parse().ok()?
    } else {
        if !int_part.chars().all(|c| c.is_ascii_digit()) {
            return None;
        }
        int_part.parse().ok()?
    };

    let frac_cents = parse_decimal_fraction_to_cents(frac_part)?;
    units.checked_mul(100)?.checked_add(frac_cents)
}

fn parse_single_separator_type(num: &str, sep: char) -> Option<i64> {
    let parts: Vec<&str> = num.split(sep).collect();
    if parts.len() > 2 {
        return parse_thousands_only(&parts);
    }
    let int_part = parts[0];
    let tail_part = parts[1];
    if int_part.is_empty() || tail_part.is_empty() {
        return None;
    }
    if !int_part.chars().all(|c| c.is_ascii_digit()) || !tail_part.chars().all(|c| c.is_ascii_digit()) {
        return None;
    }

    if tail_part.len() == 3 && int_part != "0" && int_part.len() <= 3 {
        return parse_thousands_only(&parts);
    }

    let units: i64 = int_part.parse().ok()?;
    let frac_cents = parse_decimal_fraction_to_cents(tail_part)?;
    units.checked_mul(100)?.checked_add(frac_cents)
}

pub fn parse_price_to_cents(raw_price: &str) -> Option<i64> {
    let normalized = raw_price
        .replace(['\u{00a0}', '\u{202f}', '\u{2009}'], " ")
        .trim()
        .to_string();
    if normalized.is_empty() {
        return None;
    }

    let mat = number_token_regex().find(&normalized)?;
    let prefix = &normalized[..mat.start()];
    if prefix.contains('-') {
        return None;
    }

    let token = mat.as_str().trim();
    if token.starts_with('-') {
        return None;
    }

    let token = token.trim_end_matches(['.', ',']);
    if token.is_empty() {
        return None;
    }

    let has_dot = token.contains('.');
    let has_comma = token.contains(',');

    let cents = match (has_dot, has_comma) {
        (false, false) => {
            if !token.chars().all(|c| c.is_ascii_digit()) {
                return None;
            }
            let units: i64 = token.parse().ok()?;
            units.checked_mul(100)?
        }
        (true, false) => parse_single_separator_type(token, '.')?,
        (false, true) => parse_single_separator_type(token, ',')?,
        (true, true) => {
            let last_dot = token.rfind('.')?;
            let last_comma = token.rfind(',')?;
            if last_comma > last_dot {
                parse_with_decimal_and_thousands(token, ',', '.')?
            } else {
                parse_with_decimal_and_thousands(token, '.', ',')?
            }
        }
    };

    if cents > 0 {
        Some(cents)
    } else {
        None
    }
}
