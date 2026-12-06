use buylist_core::{
    compute_on_depleted, compute_on_mark_bought, is_recurring_due, parse_price_to_cents,
    CoreError, ItemKind, ItemStatus, RecurrenceMode,
};

const DAY_MS: i64 = 86_400_000;

#[test]
fn parses_brazilian_and_international_prices_to_cents() {
    assert_eq!(parse_price_to_cents("R$ 1.299,90".to_string()), Some(129990));
    assert_eq!(parse_price_to_cents("1299.90".to_string()), Some(129990));
    assert_eq!(parse_price_to_cents("US$ 49.99".to_string()), Some(4999));
    assert_eq!(parse_price_to_cents("89,90".to_string()), Some(8990));
    assert_eq!(parse_price_to_cents("R$ 2.500".to_string()), Some(250000));
    assert_eq!(parse_price_to_cents("1,299.50".to_string()), Some(129950));
    assert_eq!(
        parse_price_to_cents("R$\u{00a0}349,90".to_string()),
        Some(34990)
    );
    assert_eq!(parse_price_to_cents("R$ 150".to_string()), Some(15000));
    assert_eq!(parse_price_to_cents("79,5".to_string()), Some(7950));
}

#[test]
fn rejects_invalid_zero_and_negative_prices() {
    for raw in [
        "",
        "   ",
        "grátis",
        "0",
        "0,00",
        "0.00",
        "-10,00",
        "R$ -29,90",
        "-R$ 29,90",
        "12.34.56",
    ] {
        assert_eq!(
            parse_price_to_cents(raw.to_string()),
            None,
            "expected None for {raw:?}"
        );
    }
}

#[test]
fn computes_mark_bought_for_all_item_kinds_and_recurrence_modes() {
    let now = 1_700_000_000_000i64;

    let need = compute_on_mark_bought(ItemKind::Need, RecurrenceMode::None, None, now)
        .expect("need transition");
    assert_eq!(need.next_status, ItemStatus::Bought);
    assert_eq!(need.last_bought_at_ms, Some(now));
    assert_eq!(need.next_due_at_ms, None);

    let want = compute_on_mark_bought(ItemKind::Want, RecurrenceMode::None, Some(15), now)
        .expect("want transition");
    assert_eq!(want.next_status, ItemStatus::Bought);
    assert_eq!(want.last_bought_at_ms, Some(now));
    assert_eq!(want.next_due_at_ms, None);

    let rec_interval =
        compute_on_mark_bought(ItemKind::Recurring, RecurrenceMode::IntervalDays, Some(30), now)
            .expect("recurring interval transition");
    assert_eq!(rec_interval.next_status, ItemStatus::Bought);
    assert_eq!(rec_interval.last_bought_at_ms, Some(now));
    assert_eq!(rec_interval.next_due_at_ms, Some(now + 30 * DAY_MS));

    let rec_depletion =
        compute_on_mark_bought(ItemKind::Recurring, RecurrenceMode::OnDepletion, None, now)
            .expect("recurring depletion transition");
    assert_eq!(rec_depletion.next_status, ItemStatus::Bought);
    assert_eq!(rec_depletion.last_bought_at_ms, Some(now));
    assert_eq!(rec_depletion.next_due_at_ms, None);

    let missing_days =
        compute_on_mark_bought(ItemKind::Recurring, RecurrenceMode::IntervalDays, None, now)
            .unwrap_err();
    assert!(matches!(missing_days, CoreError::InvalidInput { .. }));

    let zero_days =
        compute_on_mark_bought(ItemKind::Recurring, RecurrenceMode::IntervalDays, Some(0), now)
            .unwrap_err();
    assert!(matches!(zero_days, CoreError::InvalidInput { .. }));
}

#[test]
fn computes_on_depleted_only_for_recurring_items() {
    let now = 1_700_000_000_000i64;

    let ok = compute_on_depleted(ItemKind::Recurring, RecurrenceMode::OnDepletion, now)
        .expect("recurring depleted");
    assert_eq!(ok.next_status, ItemStatus::Active);
    assert_eq!(ok.last_bought_at_ms, None);
    assert_eq!(ok.next_due_at_ms, None);

    let err_need = compute_on_depleted(ItemKind::Need, RecurrenceMode::None, now).unwrap_err();
    assert!(matches!(err_need, CoreError::InvalidInput { .. }));

    let err_want = compute_on_depleted(ItemKind::Want, RecurrenceMode::None, now).unwrap_err();
    assert!(matches!(err_want, CoreError::InvalidInput { .. }));
}

#[test]
fn checks_is_recurring_due_accurately() {
    let now = 1_700_000_000_000i64;

    assert!(is_recurring_due(
        ItemStatus::Bought,
        RecurrenceMode::IntervalDays,
        Some(now),
        now
    ));
    assert!(is_recurring_due(
        ItemStatus::Bought,
        RecurrenceMode::IntervalDays,
        Some(now - 1),
        now
    ));
    assert!(!is_recurring_due(
        ItemStatus::Bought,
        RecurrenceMode::IntervalDays,
        Some(now + 1),
        now
    ));
    assert!(!is_recurring_due(
        ItemStatus::Active,
        RecurrenceMode::IntervalDays,
        Some(now - 1000),
        now
    ));
    assert!(!is_recurring_due(
        ItemStatus::Bought,
        RecurrenceMode::OnDepletion,
        Some(now - 1000),
        now
    ));
    assert!(!is_recurring_due(
        ItemStatus::Bought,
        RecurrenceMode::IntervalDays,
        None,
        now
    ));
}
