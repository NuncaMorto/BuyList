uniffi::setup_scaffolding!();

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum ItemKind {
    Recurring,
    Need,
    Want,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum ItemStatus {
    Active,
    Bought,
    Archived,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum RecurrenceMode {
    None,
    IntervalDays,
    OnDepletion,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProductPreview {
    pub normalized_url: String,
    pub store_name: String,
    pub store_key: String,
    pub title: Option<String>,
    pub image_url: Option<String>,
    pub price_cents: Option<i64>,
    pub currency: String,
    pub extraction_source: String,
    pub is_partial: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RecurrenceTransition {
    pub next_status: ItemStatus,
    pub last_bought_at_ms: Option<i64>,
    pub next_due_at_ms: Option<i64>,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("URL inválida: {reason}")]
    InvalidUrl { reason: String },
    #[error("Falha de rede: {reason}")]
    Network { reason: String },
    #[error("Entrada inválida: {reason}")]
    InvalidInput { reason: String },
}

#[uniffi::export]
pub fn extract_url_from_shared_text(shared_text: String) -> Option<String> {
    shared_text
        .split_whitespace()
        .find(|token| token.starts_with("http://") || token.starts_with("https://"))
        .map(|s| s.to_string())
}

#[uniffi::export]
pub fn normalize_product_url(raw_input: String) -> Result<String, CoreError> {
    let trimmed = raw_input.trim();
    if trimmed.is_empty() {
        return Err(CoreError::InvalidUrl {
            reason: "URL vazia".to_string(),
        });
    }
    let parsed = url::Url::parse(trimmed).map_err(|e| CoreError::InvalidUrl {
        reason: e.to_string(),
    })?;
    Ok(parsed.to_string())
}

#[uniffi::export]
pub fn detect_store_name(url: String) -> String {
    if url.to_lowercase().contains("amazon.com.br") {
        "Amazon".to_string()
    } else {
        "Loja".to_string()
    }
}

#[uniffi::export]
pub fn parse_price_to_cents(_raw_price: String) -> Option<i64> {
    None
}

#[uniffi::export]
pub fn parse_product_html(url: String, _html: String) -> Result<ProductPreview, CoreError> {
    let normalized_url = normalize_product_url(url)?;
    let store_name = detect_store_name(normalized_url.clone());
    Ok(ProductPreview {
        normalized_url,
        store_name: store_name.clone(),
        store_key: store_name.to_lowercase(),
        title: None,
        image_url: None,
        price_cents: None,
        currency: "BRL".to_string(),
        extraction_source: "url_only".to_string(),
        is_partial: true,
    })
}

#[uniffi::export]
pub fn fetch_product_preview(raw_url_or_text: String) -> Result<ProductPreview, CoreError> {
    let candidate = extract_url_from_shared_text(raw_url_or_text.clone()).unwrap_or(raw_url_or_text);
    parse_product_html(candidate, String::new())
}

#[uniffi::export]
pub fn compute_on_mark_bought(
    kind: ItemKind,
    recurrence_mode: RecurrenceMode,
    interval_days: Option<u32>,
    now_epoch_ms: i64,
) -> Result<RecurrenceTransition, CoreError> {
    let next_due_at_ms = match (kind, recurrence_mode) {
        (ItemKind::Recurring, RecurrenceMode::IntervalDays) => {
            let days = interval_days.ok_or_else(|| CoreError::InvalidInput {
                reason: "interval_days é obrigatório para IntervalDays".to_string(),
            })?;
            if days == 0 {
                return Err(CoreError::InvalidInput {
                    reason: "interval_days deve ser maior que zero".to_string(),
                });
            }
            Some(now_epoch_ms + (days as i64) * 86_400_000)
        }
        _ => None,
    };

    Ok(RecurrenceTransition {
        next_status: ItemStatus::Bought,
        last_bought_at_ms: Some(now_epoch_ms),
        next_due_at_ms,
    })
}

#[uniffi::export]
pub fn compute_on_depleted(
    kind: ItemKind,
    _recurrence_mode: RecurrenceMode,
    _now_epoch_ms: i64,
) -> Result<RecurrenceTransition, CoreError> {
    if kind != ItemKind::Recurring {
        return Err(CoreError::InvalidInput {
            reason: "Apenas itens recorrentes podem ser marcados como esgotados".to_string(),
        });
    }
    Ok(RecurrenceTransition {
        next_status: ItemStatus::Active,
        last_bought_at_ms: None,
        next_due_at_ms: None,
    })
}

#[uniffi::export]
pub fn is_recurring_due(
    status: ItemStatus,
    recurrence_mode: RecurrenceMode,
    next_due_at_ms: Option<i64>,
    now_epoch_ms: i64,
) -> bool {
    if status != ItemStatus::Bought || recurrence_mode != RecurrenceMode::IntervalDays {
        return false;
    }
    matches!(next_due_at_ms, Some(due) if due <= now_epoch_ms)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_amazon_store_name() {
        assert_eq!(
            detect_store_name("https://www.amazon.com.br/dp/B09".to_string()),
            "Amazon"
        );
        assert_eq!(detect_store_name("https://example.com".to_string()), "Loja");
    }
}
