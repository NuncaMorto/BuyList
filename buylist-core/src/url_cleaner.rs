use std::sync::OnceLock;

use regex::Regex;
use url::Url;

use crate::CoreError;

const TRACKING_PARAM_PREFIXES: &[&str] = &[
    "utm_",
    "pf_rd_",
    "pd_rd_",
    "aff_",
    "matt_",
    "gad_",
    "hsa_",
    "mc_",
];

const TRACKING_PARAM_EXACT: &[&str] = &[
    "ref",
    "ref_",
    "tag",
    "psc",
    "mkcid",
    "mkrid",
    "campid",
    "fbclid",
    "gclid",
    "dclid",
    "msclkid",
    "yclid",
    "twclid",
    "gbraid",
    "wbraid",
    "spm",
    "scm",
    "pvid",
    "algo_pvid",
    "algo_exp_id",
    "srsltid",
    "qid",
    "sr",
    "sprefix",
    "crid",
    "dib",
    "dib_tag",
    "linkcode",
    "linkid",
    "ascsubtag",
    "sp_atk",
    "xptdk",
    "tracking_id",
    "polycard_client",
    "fb_action_ids",
    "fb_action_types",
    "fb_source",
    "igshid",
    "ttclid",
    "irclickid",
    "cjevent",
    "si",
    "smid",
    "_hsenc",
    "_hsmi",
    "mkt_tok",
];

fn url_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r#"https?://[^\s"'<>]+"#).expect("valid url regex"))
}

fn trim_trailing_punctuation(raw: &str) -> &str {
    let mut s = raw;
    loop {
        let Some(last) = s.chars().last() else {
            break;
        };
        let should_trim = match last {
            '.' | ',' | ';' | ':' | '!' | '?' => true,
            ')' => {
                let opens = s.matches('(').count();
                let closes = s.matches(')').count();
                closes > opens
            }
            ']' => {
                let opens = s.matches('[').count();
                let closes = s.matches(']').count();
                closes > opens
            }
            '}' => {
                let opens = s.matches('{').count();
                let closes = s.matches('}').count();
                closes > opens
            }
            _ => false,
        };
        if should_trim {
            s = &s[..s.len() - last.len_utf8()];
        } else {
            break;
        }
    }
    s
}

pub fn extract_url_from_shared_text(shared_text: &str) -> Option<String> {
    let mat = url_regex().find(shared_text)?;
    let cleaned = trim_trailing_punctuation(mat.as_str());
    if cleaned.is_empty() {
        None
    } else {
        Some(cleaned.to_string())
    }
}

pub fn extract_all_urls_from_text(raw_text: &str) -> Vec<String> {
    let mut results = Vec::new();
    let mut seen = std::collections::HashSet::new();
    for mat in url_regex().find_iter(raw_text) {
        let cleaned = trim_trailing_punctuation(mat.as_str());
        if cleaned.is_empty() {
            continue;
        }
        let normalized = normalize_product_url(cleaned).unwrap_or_else(|_| cleaned.to_string());
        if seen.insert(normalized.clone()) {
            results.push(normalized);
        }
    }
    results
}

fn is_tracking_param(key: &str) -> bool {
    let lower = key.to_ascii_lowercase();
    if TRACKING_PARAM_PREFIXES
        .iter()
        .any(|prefix| lower.starts_with(prefix))
    {
        return true;
    }
    TRACKING_PARAM_EXACT.contains(&lower.as_str())
}

pub fn normalize_product_url(raw_input: &str) -> Result<String, CoreError> {
    let trimmed = raw_input.trim();
    if trimmed.is_empty() {
        return Err(CoreError::InvalidUrl {
            reason: "URL vazia".to_string(),
        });
    }

    let candidate = extract_url_from_shared_text(trimmed).unwrap_or_else(|| trimmed.to_string());

    let mut parsed = Url::parse(&candidate).map_err(|e| CoreError::InvalidUrl {
        reason: e.to_string(),
    })?;

    match parsed.scheme() {
        "http" | "https" => {}
        scheme => {
            return Err(CoreError::InvalidUrl {
                reason: format!("Esquema não suportado: {scheme}"),
            });
        }
    }

    if parsed.host_str().is_none() {
        return Err(CoreError::InvalidUrl {
            reason: "URL sem host válido".to_string(),
        });
    }

    parsed.set_fragment(None);

    let kept_pairs: Vec<(String, String)> = parsed
        .query_pairs()
        .filter(|(k, _)| !is_tracking_param(k))
        .map(|(k, v)| (k.into_owned(), v.into_owned()))
        .collect();

    if kept_pairs.is_empty() {
        parsed.set_query(None);
    } else {
        let mut serializer = parsed.query_pairs_mut();
        serializer.clear();
        for (k, v) in kept_pairs {
            serializer.append_pair(&k, &v);
        }
    }

    Ok(parsed.to_string())
}
