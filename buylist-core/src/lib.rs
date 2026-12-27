pub mod adapters;
pub mod budget;
pub mod domain;
pub mod fetcher;
pub mod parser;
pub mod price;
pub mod search;
pub mod stores;
pub mod url_cleaner;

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
    pub is_out_of_stock: bool,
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
    url_cleaner::extract_url_from_shared_text(&shared_text)
}

#[uniffi::export]
pub fn extract_all_urls_from_text(raw_text: String) -> Vec<String> {
    url_cleaner::extract_all_urls_from_text(&raw_text)
}

#[uniffi::export]
pub fn normalize_product_url(raw_input: String) -> Result<String, CoreError> {
    url_cleaner::normalize_product_url(&raw_input)
}

#[uniffi::export]
pub fn detect_store_name(url: String) -> String {
    stores::detect_store_name(&url)
}

#[uniffi::export]
pub fn parse_price_to_cents(raw_price: String) -> Option<i64> {
    price::parse_price_to_cents(&raw_price)
}

#[uniffi::export]
pub fn parse_product_html(url: String, html: String) -> Result<ProductPreview, CoreError> {
    parser::parse_product_html(&url, &html)
}

#[uniffi::export]
pub fn fetch_product_preview(raw_url_or_text: String) -> Result<ProductPreview, CoreError> {
    fetcher::fetch_product_preview(&raw_url_or_text)
}

#[uniffi::export]
pub fn compute_on_mark_bought(
    kind: ItemKind,
    recurrence_mode: RecurrenceMode,
    interval_days: Option<u32>,
    now_epoch_ms: i64,
) -> Result<RecurrenceTransition, CoreError> {
    domain::compute_on_mark_bought(kind, recurrence_mode, interval_days, now_epoch_ms)
}

#[uniffi::export]
pub fn compute_on_depleted(
    kind: ItemKind,
    recurrence_mode: RecurrenceMode,
    now_epoch_ms: i64,
) -> Result<RecurrenceTransition, CoreError> {
    domain::compute_on_depleted(kind, recurrence_mode, now_epoch_ms)
}

#[uniffi::export]
pub fn is_recurring_due(
    status: ItemStatus,
    recurrence_mode: RecurrenceMode,
    next_due_at_ms: Option<i64>,
    now_epoch_ms: i64,
) -> bool {
    domain::is_recurring_due(status, recurrence_mode, next_due_at_ms, now_epoch_ms)
}

pub use budget::{
    BudgetItemInput, BudgetSimulationResult, BudgetStrategy, RecurringCostInput,
};

#[uniffi::export]
pub fn simulate_budget(
    budget_cents: i64,
    strategy: BudgetStrategy,
    items: Vec<BudgetItemInput>,
) -> BudgetSimulationResult {
    budget::simulate_budget(budget_cents, strategy, items)
}

#[uniffi::export]
pub fn compute_monthly_recurring_cost_cents(items: Vec<RecurringCostInput>) -> i64 {
    budget::compute_monthly_recurring_cost_cents(items)
}

pub use search::{
    MultiStoreSearchResponse, ProductDetailsResult, ProductSpec, ProductVariantOption,
    SearchProductHit, SearchSegment, StoreSearchStatus,
};

#[uniffi::export]
pub fn search_products_multi_store(
    query: String,
    segment: SearchSegment,
    max_per_store: u32,
) -> Result<MultiStoreSearchResponse, CoreError> {
    search::search_products_multi_store(query, segment, max_per_store)
}

#[uniffi::export]
pub fn fetch_product_details(url: String) -> Result<ProductDetailsResult, CoreError> {
    search::fetch_product_details(url)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_amazon_and_generic_store_name() {
        assert_eq!(
            detect_store_name("https://www.amazon.com.br/dp/B09".to_string()),
            "Amazon"
        );
        assert_eq!(
            detect_store_name("https://www.kabum.com.br/produto/123".to_string()),
            "KaBuM!"
        );
        assert_eq!(
            detect_store_name("https://www.lojinhaexemplo.com.br/produto/123".to_string()),
            "lojinhaexemplo.com.br"
        );
    }
}
