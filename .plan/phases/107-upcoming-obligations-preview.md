# Phase 107 - Upcoming Obligations Preview

**Target release:** `v0.7.0`  
**Expected effort:** 5 focused hours  
**Previous:** Phase 106 - Account Summary Analytics  
**Next:** Phase 108 - Analytics Experience and Accessibility Gate  
**Risk:** High - future intent must not become financial truth  
**Runtime behavior change:** Yes - Statistics exposes a bounded upcoming obligations preview  
**Schema/persistence change:** No new financial rows; read/projection only

## 1. Outcome

Create a read-only upcoming obligations preview so the user can answer:

```text
What known financial obligations are approaching?
When are they due?
How much is known exactly?
Which ones require my attention?
```

This is a projection over existing intent/derived state. It is **not** future-transaction persistence.

## 2. Initial obligation sources

M6 B1 includes only obligations already justified by previous milestones:

1. **Credit-card payable** with remaining statement due and due date;
2. **Installment occurrence** scheduled in the future and not materialized/cancelled;
3. **Automation** next scheduled occurrence or persisted pending-confirmation occurrence.

Budget remaining amount is not a dated obligation and is excluded.

Do not invent bills/loans/reminders not yet modeled.

## 3. Typed identity

```kotlin
sealed interface UpcomingObligationId {
    data class CardDue(val statementKey: CardStatementKey) : UpcomingObligationId
    data class Installment(
        val planId: InstallmentPlanId,
        val ordinal: Int,
    ) : UpcomingObligationId
    data class Automation(
        val ruleId: AutomationRuleId,
        val scheduledKey: AutomationScheduledKey,
    ) : UpcomingObligationId
}
```

Identity must be stable enough for row selection/navigation. Do not identify an obligation by label/date/amount tuple.

## 4. Result model

```kotlin
data class UpcomingObligation(
    val id: UpcomingObligationId,
    val kind: UpcomingObligationKind,
    val dueDate: LocalDate,
    val title: String,
    val amount: ObligationAmount,
    val attention: ObligationAttention,
    val destination: ObligationDestination,
)
```

`ObligationAmount` is typed:

```text
Exact(MoneyAmount)
MultipleCurrencyFacts(...)
RequiresConfirmation(reason)
Unknown(reason)
```

Never display `0` when the amount is actually unknown.

## 5. Card obligation rule

Include a card statement when:

```text
remainingStatementDue > 0
and dueDate is inside requested preview horizon
```

Use Phase-056/058 payable/settlement truth. Do not infer due from current outstanding alone.

Partial settlements reduce the obligation. Overpaid/settled statements are absent.

## 6. Installment obligation rule

Use Phase-065/066 schedule identity and exact allocation.

Include future `SCHEDULED` occurrences within horizon. Already `MATERIALIZED`/`CANCELLED` occurrences are excluded.

The preview may derive future occurrences from the plan schedule if they are not persisted yet, but doing so must not insert them into `household.db` merely for display.

## 7. Automation obligation rule

Use the Phase-077 recurrence engine and Phase-078 occurrence state.

Priority:

- existing persisted `PENDING_CONFIRMATION` occurrence is shown as attention-required;
- existing due/retryable occurrence is shown with its real state;
- otherwise derive the next scheduled occurrence within the horizon without persisting it.

For cross-currency recurring transfer where an exact future rate is not available, amount/state must say confirmation is required rather than guessing an FX rate.

## 8. Preview horizon

Default horizon: **30 days from explicit `today` supplied by application edge**.

Allow bounded selection:

```text
7 days
30 days
90 days
```

Do not create an unbounded “all future obligations” query in M6.

## 9. Sorting

Stable order:

```text
dueDate ASC
attention severity DESC
kind stable order
stable obligation ID
```

Overdue pending confirmations/card dues may appear before future items with an `OVERDUE` attention state even if the preview start is today.

## 10. Navigation

Row destinations reuse existing ownership:

- CardDue -> manual/card settlement/detail experience from M3;
- Installment -> installment plan experience from M3;
- Automation -> automation attention/history/editor from M4.

No duplicate editors are created in Analytics.

## 11. UI

Minimum:

```text
Upcoming                    Next 30 days ▾

Dec 10  HDFC card payment      ₹...
Dec 15  Laptop installment     ₹...
Dec 18  Rent automation        ₹...
        Needs confirmation
```

The section may live in Statistics or a dedicated analytics subdestination, but it must retain analytical/read-only framing.

## 12. Accessibility

Each row announces due/overdue state, obligation type, title, amount state and attention requirement. Color alone never represents overdue/attention.

## 13. Determinism

All date calculations accept explicit `today`. No shared/domain call to `LocalDate.now()`.

Repeated query with same canonical state + same today/horizon yields identical obligations and identities.

## 14. Required tests

```text
card_due_uses_remaining_statement_due_not_outstanding
partial_card_payment_reduces_obligation
settled_card_is_excluded
future_installment_is_previewed_without_transaction_insert
materialized_installment_is_excluded
cancelled_installment_is_excluded
pending_confirmation_automation_requires_attention
future_automation_preview_does_not_persist_occurrence
unknown_future_fx_is_not_zero_or_guessed
seven_thirty_ninety_day_horizons_are_bounded
overdues_sort_before_future_items
same_state_same_today_same_result
```

## 15. Failure behavior

If one source fails to resolve because required data is corrupt, do not silently omit it while claiming the preview is complete. Return partial-result/error metadata or fail explicitly according to established repository error patterns.

## 16. Performance

The 90-day preview must remain bounded by number of active card profiles, installment plans and automation rules, not transaction-history size.

Do not scan the full ledger to derive automation/installment futures.

## 17. Non-goals

No notification scheduling, bill reminders, calendar sync, cash-flow forecast, AI prediction, user-authored obligation type or future ledger row creation.

## 18. Completion checklist

- [ ] Only card/installment/automation sources are included.
- [ ] Future intent remains non-financial until canonical materialization.
- [ ] Unknown amounts are explicit, never zero-filled.
- [ ] Identity/date/sort rules are deterministic.
- [ ] Existing feature destinations own actions/editing.
- [ ] 90-day query is bounded.

## 19. Commit

`feat(analytics): add upcoming obligations preview`

## 20. Handoff to Phase 108

Phase 108 must certify M6 as one coherent analytical experience and prove that every analytical number can be reconciled to canonical truth or the explicitly reused Budget/obligation policy engine.
