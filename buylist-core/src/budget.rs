use crate::ItemKind;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum BudgetStrategy {
    PriorityOrder,
    EssentialsFirst,
    MaxItems,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct BudgetItemInput {
    pub id: i64,
    pub total_price_cents: i64,
    pub kind: ItemKind,
    pub priority_rank: i32,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct BudgetSimulationResult {
    pub included_ids: Vec<i64>,
    pub excluded_ids: Vec<i64>,
    pub spent_cents: i64,
    pub remaining_cents: i64,
    pub utilization_ratio: f32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RecurringCostInput {
    pub unit_price_cents: i64,
    pub quantity: i32,
    pub interval_days: u32,
}

fn kind_priority_weight(kind: ItemKind) -> u8 {
    match kind {
        ItemKind::Recurring => 0,
        ItemKind::Need => 1,
        ItemKind::Want => 2,
    }
}

pub fn simulate_budget(
    budget_cents: i64,
    strategy: BudgetStrategy,
    items: Vec<BudgetItemInput>,
) -> BudgetSimulationResult {
    if budget_cents <= 0 {
        return BudgetSimulationResult {
            included_ids: Vec::new(),
            excluded_ids: items.into_iter().map(|i| i.id).collect(),
            spent_cents: 0,
            remaining_cents: 0,
            utilization_ratio: 0.0,
        };
    }

    let mut indexed: Vec<(usize, BudgetItemInput)> = items.into_iter().enumerate().collect();

    match strategy {
        BudgetStrategy::PriorityOrder => {
            indexed.sort_by_key(|(idx, item)| (item.priority_rank, *idx));
        }
        BudgetStrategy::EssentialsFirst => {
            indexed.sort_by_key(|(idx, item)| {
                (kind_priority_weight(item.kind), item.priority_rank, *idx)
            });
        }
        BudgetStrategy::MaxItems => {
            indexed.sort_by_key(|(idx, item)| {
                let effective_price = item.total_price_cents.max(0);
                (effective_price, item.priority_rank, *idx)
            });
        }
    }

    let mut spent: i64 = 0;
    let mut included_ids = Vec::new();
    let mut excluded_ids = Vec::new();

    for (_, item) in indexed {
        let price = item.total_price_cents.max(0);
        if price == 0 {
            // Unpriced items are excluded from budget fit so the user knows they lack a price.
            excluded_ids.push(item.id);
            continue;
        }
        if let Some(next_spent) = spent.checked_add(price) {
            if next_spent <= budget_cents {
                spent = next_spent;
                included_ids.push(item.id);
                continue;
            }
        }
        excluded_ids.push(item.id);
    }

    let remaining = (budget_cents - spent).max(0);
    let ratio = (spent as f64 / budget_cents as f64).clamp(0.0, 1.0) as f32;

    BudgetSimulationResult {
        included_ids,
        excluded_ids,
        spent_cents: spent,
        remaining_cents: remaining,
        utilization_ratio: ratio,
    }
}

pub fn compute_monthly_recurring_cost_cents(items: Vec<RecurringCostInput>) -> i64 {
    let mut total: i128 = 0;
    for item in items {
        if item.unit_price_cents <= 0 || item.quantity <= 0 || item.interval_days == 0 {
            continue;
        }
        let line_total = (item.unit_price_cents as i128) * (item.quantity as i128);
        let monthly = (line_total * 30) / (item.interval_days as i128);
        total = total.saturating_add(monthly);
    }
    total.clamp(0, i64::MAX as i128) as i64
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_items() -> Vec<BudgetItemInput> {
        vec![
            BudgetItemInput {
                id: 1,
                total_price_cents: 30_000,
                kind: ItemKind::Want,
                priority_rank: 0,
            },
            BudgetItemInput {
                id: 2,
                total_price_cents: 15_000,
                kind: ItemKind::Need,
                priority_rank: 1,
            },
            BudgetItemInput {
                id: 3,
                total_price_cents: 10_000,
                kind: ItemKind::Recurring,
                priority_rank: 2,
            },
            BudgetItemInput {
                id: 4,
                total_price_cents: 8_000,
                kind: ItemKind::Want,
                priority_rank: 3,
            },
        ]
    }

    #[test]
    fn priority_order_respects_rank_and_fills_remaining_space() {
        let res = simulate_budget(40_000, BudgetStrategy::PriorityOrder, sample_items());
        assert_eq!(res.included_ids, vec![1, 3]);
        assert_eq!(res.excluded_ids, vec![2, 4]);
        assert_eq!(res.spent_cents, 40_000);
        assert_eq!(res.remaining_cents, 0);
        assert!((res.utilization_ratio - 1.0).abs() < 0.001);
    }

    #[test]
    fn essentials_first_picks_recurring_then_need_then_want() {
        let res = simulate_budget(35_000, BudgetStrategy::EssentialsFirst, sample_items());
        assert_eq!(res.included_ids, vec![3, 2, 4]);
        assert_eq!(res.excluded_ids, vec![1]);
        assert_eq!(res.spent_cents, 33_000);
        assert_eq!(res.remaining_cents, 2_000);
    }

    #[test]
    fn max_items_maximizes_item_count() {
        let res = simulate_budget(35_000, BudgetStrategy::MaxItems, sample_items());
        assert_eq!(res.included_ids, vec![4, 3, 2]);
        assert_eq!(res.excluded_ids, vec![1]);
        assert_eq!(res.spent_cents, 33_000);
    }

    #[test]
    fn zero_budget_excludes_all_items() {
        let res = simulate_budget(0, BudgetStrategy::PriorityOrder, sample_items());
        assert!(res.included_ids.is_empty());
        assert_eq!(res.excluded_ids.len(), 4);
        assert_eq!(res.spent_cents, 0);
    }

    #[test]
    fn unpriced_items_are_excluded_from_budget() {
        let items = vec![
            BudgetItemInput {
                id: 10,
                total_price_cents: 0,
                kind: ItemKind::Need,
                priority_rank: 0,
            },
            BudgetItemInput {
                id: 11,
                total_price_cents: 5_000,
                kind: ItemKind::Need,
                priority_rank: 1,
            },
        ];
        let res = simulate_budget(10_000, BudgetStrategy::PriorityOrder, items);
        assert_eq!(res.included_ids, vec![11]);
        assert_eq!(res.excluded_ids, vec![10]);
        assert_eq!(res.spent_cents, 5_000);
    }

    #[test]
    fn monthly_recurring_cost_normalizes_to_30_days() {
        let items = vec![
            // R$ 60 every 30 days -> R$ 60/month
            RecurringCostInput {
                unit_price_cents: 6_000,
                quantity: 1,
                interval_days: 30,
            },
            // R$ 20 x 2 every 15 days -> R$ 80/month
            RecurringCostInput {
                unit_price_cents: 2_000,
                quantity: 2,
                interval_days: 15,
            },
            // Invalid interval ignored
            RecurringCostInput {
                unit_price_cents: 9_999,
                quantity: 1,
                interval_days: 0,
            },
        ];
        assert_eq!(compute_monthly_recurring_cost_cents(items), 14_000);
    }
}
