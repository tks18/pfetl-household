# Phase 112 - Account Daily Workspace

**Target release:** `v0.8.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 111 - Account Detail Shell and Scoped Query Contract  
**Next:** Phase 113 - Account Monthly Workspace  
**Risk:** High - running-balance and dense ledger UX  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Build the account-centric Daily workspace for one selected **calendar month**, grouped by day, with exact account inflow/outflow summaries and running balance after each event.

This is not the global Transactions > Daily screen. It is the selected Account's ledger history.

## 2. Period semantics

`Daily` in the Account workspace means:

```text
selected calendar month
→ rows grouped by financialDate
```

Default selected month is the month containing the injected/current date when opening a current Account, or the most recent month with activity for an archived historical Account if product policy chooses that behavior. The choice must be deterministic and tested.

Month navigation uses previous/next calendar month and a date/month picker. Do not use HouseholdMonth.

## 3. Header summary

For the selected month show:

```text
Inflow
Outflow
Net movement
Ending balance / position
```

All values are in the Account's single denomination currency.

Opening-balance event is excluded from Inflow/Outflow/Net Movement but included in Ending Balance. If an opening-balance event occurs in the selected month, show it as a separately labeled adjustment in the ledger and optionally an `Opening balance` summary line so reconciliation remains understandable.

## 4. Day groups

Each date header may show:

```text
daily inflow
daily outflow
```

computed from the Phase-111 account movements for that date. Do not infer income/expense colors from TransactionKind alone; positive/negative **Account delta** owns account flow direction.

A transfer IN is daily inflow even though it is not income.

## 5. Row presentation

Rows show enough context to explain movement:

- description/payee;
- category when relevant;
- counterpart Account for transfers;
- badges for opening balance/card/installment/automation/fee where useful;
- inflow/outflow amount according to scoped delta;
- running balance after the event.

For ASSET Account, running position may display raw balance naturally.

For LIABILITY Account in the generic workspace, prefer a classification-aware label such as `Outstanding after` rather than exposing raw negative balance. Phase 115 further specializes credit cards.

## 6. Transfer row

For source Account:

```text
Transfer to SBI Bank      Outflow ₹X
Balance after ...
```

For destination Account:

```text
Transfer from HDFC Bank   Inflow ₹X
Balance after ...
```

Both navigate using the same `TransferPairId` detail identity from earlier phases.

## 7. UI state/actions

```kotlin
data class AccountDailyUiState(
    val accountId: AccountId,
    val month: YearMonth,
    val header: AccountDetailHeader,
    val summary: AccountPeriodSummary,
    val dayGroups: List<AccountDayGroup>,
    val nextCursor: AccountLedgerCursor?,
    val loading: Boolean,
    val loadingMore: Boolean,
    val error: AccountWorkspaceError?,
)
```

Actions:

```text
PreviousMonth
NextMonth
ChooseMonth
OpenLedgerItem(AccountLedgerItemId)
LoadNextPage
Retry
AddTransactionForAccount (optional prefilled route only)
```

## 8. Add transaction seam

If the floating action button is retained for parity, it may navigate into the existing transaction editor with Account selection prefilled. It must not create a second Account-specific transaction editor.

For debit-card instrument Account, Phase 115 decides whether add routes with instrument preselection. Phase 112 covers balance-bearing Accounts only.

## 9. Stale request protection

Rapidly changing month must not allow an older query to overwrite the new month state. Use request generation/cancellation as in Phase 087.

Pagination responses also carry the AccountId/month/request generation so results from a prior scope cannot append to the new scope.

## 10. Scroll/paging behavior

Use lazy grouped rendering and Phase-111 keyset pagination. Do not load full multi-year history for one month.

When paging splits a day group, merge by LocalDate without reordering events or duplicating daily summaries.

## 11. Accessibility

TalkBack row semantics include:

```text
date
movement direction
amount
description/counterpart
running position
```

Do not announce raw `-5000` to mean ₹5,000 owed unless the label explicitly explains it.

At 200% font, running balance may move to a second line rather than clipping.

## 12. Goldens

Cover:

- asset month with income/expense/transfer;
- liability month with purchase/settlement/rebate;
- month containing opening balance;
- empty month;
- same-day dense activity;
- archived Account;
- light/dark and compact/wide.

## 13. Files/symbols in scope

Create Daily screen/ViewModel/state/actions/presentation models and UI tests. Reuse Phase-111 repository; no new financial query should be necessary except a presentationally useful bounded day summary if already absent.

## 14. Required tests

```text
month_header_reconciles_to_account_period_query
transfer_in_is_inflow_not_income
transfer_out_is_outflow_not_expense
opening_balance_not_in_operating_flow
running_balance_matches_query_item_after_each_row
month_change_rejects_stale_result
pagination_merge_preserves_day_order
row_opens_same_transaction_or_transfer_detail_identity
```

## 15. Manual acceptance

Use a physical device with a dense Account:

1. switch months rapidly;
2. fling long month history;
3. inspect transfer/card/rebate rows;
4. open detail and back;
5. verify TalkBack/200% font;
6. verify current summary against a trusted Account balance calculation.

## 16. Non-goals

No yearly/month buckets, account charting, card statement controls, debit-instrument usage mode, account editing.

## 17. Completion checklist

- [ ] Calendar-month Daily semantics are explicit.
- [ ] Account flow direction comes from account delta.
- [ ] Running balance is rendered from Phase-111 truth.
- [ ] Stale/paged state is safe.
- [ ] Detail identity and add-route seams reuse existing services.

## 18. Handoff

Phase 113 may aggregate the same scoped ledger into month buckets for one calendar year. It cannot sum Daily UI rows as its methodology.
