# Phase 115 - Credit and Debit Specialized Account Workspaces

**Target release:** `v0.8.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 114 - Account Annual Workspace  
**Next:** Phase 116 - Account Analytics and Drill-Down  
**Risk:** High - specialized semantics must not fork ledger truth  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Add behavior-specific account-detail experiences for `CREDIT_CARD` and `DEBIT_CARD` without creating new financial truth.

Credit card enriches a balance-bearing liability Account with statement/payable/settlement context.

Debit card is an instrument workspace over payment-instrument provenance and its linked funding Account, because the debit-card Account itself is not balance-bearing.

## 2. Credit-card workspace architecture

The existing shell identifies:

```text
Account.behavior == CREDIT_CARD
Account.classification == LIABILITY
```

and attaches `CreditCardWorkspaceState` sourced from Phase 053-061 services.

It must preserve Daily/Monthly/Annual **ledger** tabs from Phases 112-114. Card specialization adds a card-summary surface/header and actions; it does not replace the Account ledger with statement math.

## 3. Credit-card header

Display separately:

```text
Current outstanding
Current/most recent statement balance
Remaining statement due
Statement close date
Due date
Payment status
```

Only show values supported by Phase 056/058. Never compute payable from visible ledger rows.

Important:

```text
current outstanding != statement balance != remaining due
```

These labels remain distinct in UI semantics and tests.

## 4. Credit-card actions

Allowed routes:

```text
Pay / Settle statement -> Phase 059 manual settlement flow
View statement detail  -> derived statement read model
Review settlement history
```

Editing/voiding a settlement routes to Phase 061 services. No direct transfer-leg mutation from the card screen.

Auto-pay status may be displayed from Phase 060; toggling configuration belongs to the appropriate settings/profile edit path if already available, otherwise remains read-only until settings work.

## 5. Statement history read model

Add a bounded statement-list projection if Phase 056 does not already expose it:

```kotlin
data class CardStatementWorkspaceRow(
    val statementKey: CardStatementKey,
    val closeDate: LocalDate,
    val dueDate: LocalDate,
    val statementBalance: MoneyAmount,
    val appliedSettlements: MoneyAmount,
    val remainingDue: MoneyAmount,
    val status: CardStatementStatus,
)
```

The row is derived from canonical transactions + settlement provenance. No persisted statement balance cache is introduced merely for UI convenience.

## 6. Credit-card Daily/Monthly/Annual semantics

These remain account movement views:

- purchase/rebate moves card raw balance on purchase date;
- settlement moves card raw balance on settlement date;
- expense-recognition policy does not move ledger rows;
- annual/monthly ending outstanding comes from raw balance projection;
- statement membership remains an optional badge/context, not the period engine for M7 tabs.

## 7. Debit-card specialized identity

For:

```text
Account.behavior == DEBIT_CARD
```

load `DebitCardProfile` from Phase 062.

The instrument workspace header contains:

```text
Debit card name
Linked funding Account
Funding Account lifecycle/status
Optional funding Account current position (clearly labeled as linked Account balance)
```

Do not present that funding balance as the debit card's own balance.

## 8. Debit-card usage query

Use `TransactionPaymentInstrument` provenance from Phase 063 to query transactions made **with this debit-card instrument**.

```kotlin
interface DebitCardUsageRepository {
    suspend fun usagePage(
        instrumentAccountId: AccountId,
        period: DateRange,
        cursor: UsageCursor?,
        limit: Int,
    ): DebitCardUsagePage
}
```

A transaction remains financially owned by its historical funding Account. The usage workspace is a provenance filter only.

If the debit card is relinked later, historical usage stays attached to the instrument and original posted funding Account.

## 9. Debit-card Daily/Monthly/Annual adaptation

For debit instrument:

- `Daily` means usage rows in selected calendar month, grouped by day;
- `Monthly` means monthly **usage**, not funding Account balance;
- `Annually` means annual usage;
- summaries use expense/rebate usage amounts/deltas attributable to this instrument, clearly labeled `Spent`, `Rebates`, `Net usage` rather than Deposit/Withdrawal/Balance.

There is no running debit-card balance.

Tapping linked funding Account navigates to its own balance-bearing workspace.

## 10. Broken profile behavior

If funding Account is archived/missing/ineligible:

- historical debit-card usage remains readable;
- new transaction action is disabled or routed to repair configuration;
- UI shows `Linked account unavailable`/archived state;
- never silently substitute another Account.

## 11. Cross-currency boundary

V1 debit profile requires funding/display currency match from Phase 062, so usage is one currency.

Credit-card workspace remains card Account currency. Cross-currency settlement details may show source payment amount separately using TransferPair facts; do not add them into card-currency totals without the persisted conversion fact.

## 12. UI/accessibility

Credit card:

- due date/status has textual cue, not color-only urgency;
- outstanding and due labels are separate TalkBack nodes or clear combined sentence;
- payment CTA announces exact statement/due context.

Debit card:

- explicitly announce `Debit card linked to HDFC Bank`;
- funding balance, when shown, is labeled `Linked account balance`;
- usage rows do not announce a fake running card balance.

## 13. Files/symbols in scope

Create behavior-specific header/sections/ViewModel adapters, statement-history query if absent, debit usage repository/query, UI states/goldens/tests.

Modify account shell dispatch by `AccountBehavior` only.

Do not create new TransactionKinds, card balance tables, debit balances, or settlement math.

## 14. Required tests

```text
credit_card_header_uses_phase056_values
outstanding_statement_due_and_remaining_due_are_not_conflated
card_purchase_and_settlement_remain_on_ledger_dates
manual_settlement_action_uses_phase059_service
settlement_edit_uses_phase061_service
debit_usage_filters_by_instrument_provenance
debit_relink_does_not_rewrite_historical_usage_or_funding_owner
debit_workspace_has_no_running_balance
broken_debit_profile_keeps_history_readable
funding_account_navigation_uses_stable_account_id
```

## 15. Manual acceptance

Exercise:

- card with partial settlement;
- overpaid/credit card;
- card with no current statement due but nonzero current outstanding;
- debit card with long usage history;
- debit card relinked to another funding Account;
- archived funding Account;
- light/dark, TalkBack, 200% font.

## 16. Non-goals

No new card financial methodology, rewards/points, card limit engine, bank statement import, debit-card independent balance, or settings overhaul.

## 17. Completion checklist

- [ ] Credit-card specialization enriches, never forks, ledger truth.
- [ ] Statement/payment concepts remain distinct.
- [ ] Debit instrument history is provenance-based and balance-free.
- [ ] Historical relink behavior is preserved.
- [ ] Specialized actions reuse certified services.

## 18. Handoff

Phase 116 may add account-centric analytical trends/drill-down. It must use account ledger movement and specialized projections without replacing the Daily/Monthly/Annual workspaces.
