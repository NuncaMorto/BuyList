use crate::{CoreError, ItemKind, ItemStatus, RecurrenceMode, RecurrenceTransition};

pub const MS_PER_DAY: i64 = 86_400_000;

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
            if days < 1 {
                return Err(CoreError::InvalidInput {
                    reason: "interval_days deve ser maior ou igual a 1".to_string(),
                });
            }
            let delta_ms = (days as i64)
                .checked_mul(MS_PER_DAY)
                .ok_or_else(|| CoreError::InvalidInput {
                    reason: "interval_days excede o limite suportado".to_string(),
                })?;
            let due = now_epoch_ms
                .checked_add(delta_ms)
                .ok_or_else(|| CoreError::InvalidInput {
                    reason: "Overflow ao calcular next_due_at_ms".to_string(),
                })?;
            Some(due)
        }
        _ => None,
    };

    Ok(RecurrenceTransition {
        next_status: ItemStatus::Bought,
        last_bought_at_ms: Some(now_epoch_ms),
        next_due_at_ms,
    })
}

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

pub fn is_recurring_due(
    status: ItemStatus,
    recurrence_mode: RecurrenceMode,
    next_due_at_ms: Option<i64>,
    now_epoch_ms: i64,
) -> bool {
    status == ItemStatus::Bought
        && recurrence_mode == RecurrenceMode::IntervalDays
        && matches!(next_due_at_ms, Some(due) if due <= now_epoch_ms)
}
