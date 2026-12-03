# Phase 111 - Account Detail Shell and Scoped Query Contract

**Target release:** `v0.8.0`  
**Expected effort:** 6-7 focused hours  
**Previous:** Phase 110 - Accounts Overview Experience  
**Next:** Phase 112 - Account Daily Workspace  
**Risk:** Critical - defines all account-workspace semantics  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Create the shared Account detail shell and one canonical account-scoped query vocabulary used by Daily, Monthly, Annual, specialized card/debit workspaces, and account analytics.

This phase is the semantic firewall between **household analytics** and **account ledger activity**.

## 2. Critical distinction from M6

M6 asks:

```text
When should this financial fact be recognized as household income/expense?
```

M7 asks:

```text
What actually moved this Account's ledger balance, and what was its balance after that movement?
```

Therefore account workspace flow is based on `account_delta_minor`, not Phase-099 `AnalyticsContribution`.

Examples:

- ordinary transfer is excluded from household expense analytics but is genuine Account outflow/inflow;
- card settlement is not expense but is genuine movement in the payment Account and card liability Account;
- opening balance affects balance but is not operating inflow/outflow summary;
- deferred card recognition never moves the card transaction to another ledger date.

No M7 phase may reuse M6 contribution dates/amounts for ledger movement.

## 3. Detail shell contract

```kotlin
data class AccountDetailHeader(
    val accountId: AccountId,
    val name: String,
    val groupName: String?,
    val currency: CurrencyCode,
    val classification: AccountClassification,
    val behavior: AccountBehavior,
    val lifecycle: LifecycleState,
    val position: AccountDetailPosition?,
    val debitInstrumentLink: DebitInstrumentHeader?,
)
```

For balance-bearing Accounts:

```kotlin
data class AccountDetailPosition(
    val rawBalance: MoneyAmount,
    val classificationAmount: MoneyAmount,
    val netWorthContribution: MoneyAmount,
)
```

For debit instruments, `position=null`; use the dedicated linked-funding state.

## 4. Account-facing logical identity

An account workspace displays one row **per financial event affecting the scoped Account**.

```kotlin
sealed interface AccountLedgerItemId {
    data class Transaction(val transactionId: TransactionId) : AccountLedgerItemId
    data class Transfer(
        val transferPairId: TransferPairId,
        val scopedAccountId: AccountId,
    ) : AccountLedgerItemId
}
```

A transfer is one row in one Account's history, but the same `TransferPairId` may appear once in the source Account and once in the destination Account workspaces because it affects both ledgers.

Do not globally collapse the pair to a single cross-account row when querying one Account.

## 5. Account movement model

```kotlin
data class AccountLedgerItem(
    val id: AccountLedgerItemId,
    val detailRef: TransactionDetailRef,
    val financialDate: LocalDate,
    val occurredAt: Instant?,
    val accountDelta: MoneyAmount,
    val enteredMeaning: MoneyAmount?,
    val counterpartAccount: AccountSummary?,
    val category: HistoricalCategoryLabel?,
    val description: String?,
    val payee: String?,
    val badges: Set<AccountLedgerBadge>,
    val runningRawBalanceAfter: MoneyAmount,
)
```

`accountDelta` is authoritative for account movement. `enteredMeaning` is optional display context and must not replace delta in summary math.

## 6. Inflow/outflow equations

For operating flow summaries:

```text
inflow
= SUM(account_delta_minor where delta > 0 AND kind != OPENING_BALANCE)

outflow
= SUM(-account_delta_minor where delta < 0 AND kind != OPENING_BALANCE)

netMovement
= inflow - outflow
```

Opening balance:

- appears as a labeled ledger event where it falls in history;
- affects running/ending balance;
- does not inflate inflow/outflow operating totals.

`VOIDED` rows are excluded from financial movement/running balance, while historical detail may expose them through a separate optional history mode later.

## 7. Running-balance contract

For each POSTED ledger event in chronological order:

```text
runningRawBalanceAfter(event_n)
= SUM(account_delta_minor)
  for scoped Account
  through event_n
```

For a liability, specialized presentation may display `-runningRawBalanceAfter` as outstanding. The stored/read running value remains raw balance.

Tie ordering must be deterministic and consistent with Phase 085 transaction ordering. If multiple rows share date/time, stable persisted identity breaks ties.

## 8. Scoped period contracts

Create explicit period specs:

```kotlin
sealed interface AccountWorkspacePeriod {
    data class CalendarMonth(val year: Int, val month: Int) : AccountWorkspacePeriod
    data class CalendarYear(val year: Int) : AccountWorkspacePeriod
    data object AllYears : AccountWorkspacePeriod
}
```

The Money Manager account workspaces use calendar month/year semantics. Do not substitute HouseholdMonth from Phase 069.

## 9. Query repository

```kotlin
interface AccountWorkspaceRepository {
    suspend fun header(accountId: AccountId, asOf: LocalDate): AccountDetailHeader
    suspend fun dailyPage(accountId: AccountId, month: YearMonth, after: AccountLedgerCursor?, limit: Int): AccountLedgerPage
    suspend fun monthBuckets(accountId: AccountId, year: Int): List<AccountMonthBucket>
    suspend fun yearBuckets(accountId: AccountId): List<AccountYearBucket>
}
```

Specialized debit instrument usage queries are added in Phase 115 because debit-card Account itself has no ledger deltas.

## 10. Monthly/annual bucket base contract

```kotlin
data class AccountPeriodBucket(
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
    val inflow: MoneyAmount,
    val outflow: MoneyAmount,
    val netMovement: MoneyAmount,
    val endingRawBalance: MoneyAmount,
    val eventCount: Int,
)
```

Equation:

```text
endingRawBalance(end)
= rawBalance(asOf=end)
```

and for contiguous buckets:

```text
endingBalance(previous) + netMovement(current)
+ openingBalanceEventsIfAny?  // see below
= endingBalance(current)
```

Because opening-balance events are excluded from operating `netMovement`, reconciliation must account for any opening-balance delta whose financialDate falls inside the bucket. Expose `openingBalanceDelta` separately if required by query/read model so equations remain explainable.

Preferred bucket model therefore includes:

```kotlin
val openingBalanceDelta: MoneyAmount
```

and exact reconciliation:

```text
priorEnding + openingBalanceDelta + netMovement = ending
```

## 11. Transfer/card/installment/automation semantics

Account workspace uses physical ledger impact:

- transfer OUT is outflow on source;
- transfer IN is inflow on destination;
- linked transfer fee is its own expense movement on its posting Account;
- card purchase is negative movement on card liability;
- card settlement is positive movement on card liability and negative movement on payment Account;
- debit-card purchase appears on funding Account because that owns the delta;
- installment/automation rows appear exactly where their materialized canonical transaction posted.

No special reinterpretation by recognition policy.

## 12. Query strategy and running balance

Avoid one balance query per visible row.

Preferred implementation options:

1. SQL window function over the scoped Account after obtaining an opening balance before the requested page/window; or
2. bounded page query plus a single anchor balance and deterministic cumulative arithmetic in shared application code.

Whichever is chosen must prove:

- page boundaries preserve running balance;
- repeated cursor traversal has no gaps/duplicates;
- no `OFFSET` dependence for long account histories;
- arithmetic uses checked `Long`/MoneyAmount operations.

Document the chosen algorithm in this phase's implementation notes/tests.

## 13. Cursor

Cursor contains the complete scoped event sort tuple, including enough transfer identity to remain deterministic. It must survive equal date/time rows.

Do not use UI list index.

## 14. Detail shell navigation

Routes:

```text
AccountDetail(accountId)
  ├ Daily
  ├ Monthly
  └ Annually
```

Behavior-specific content (credit/debit) is a typed extension in Phase 115, not separate unrelated navigation stacks.

The shell owns AccountId and selected workspace tab/period. Child screens receive typed state, not raw route strings.

## 15. Files/symbols in scope

### Create

- account-detail header/read models;
- account-scoped ledger IDs/items/cursors/buckets;
- shared repository port and SQLDelight queries;
- detail route/shell state contract;
- query-plan and reconciliation tests.

### Modify

- navigation destination from Phase 110;
- transaction-detail routing only to accept existing `TransactionDetailRef` from account rows.

### Do not modify

- M6 `AnalyticsContribution`;
- account raw-balance equation;
- card statement methodology;
- debit-card posting model;
- transaction lifecycle/sign semantics.

## 16. Required tests

```text
ordinary_transfer_is_outflow_on_source_and_inflow_on_destination
card_settlement_moves_both_account_ledgers_without_becoming_expense
opening_balance_affects_running_balance_but_not_operating_flow
rebate_positive_delta_is_account_inflow
running_balance_reconciles_across_page_boundaries
month_bucket_ending_balance_equals_phase023_as_of_balance
year_bucket_ending_balance_equals_phase023_as_of_balance
voided_rows_do_not_affect_flow_or_running_balance
same_time_rows_have_stable_order
recognition_policy_does_not_move_account_ledger_date
debit_instrument_is_rejected_from_balance_scoped_query_and_routed_to_specialized_path
```

## 17. Performance gate

On one Account with at least 20k ledger-affecting events:

- first Daily page uses bounded indexed work;
- next cursor page does not degrade linearly with history offset;
- month buckets are one/few aggregate queries, not twelve full history scans;
- year buckets are grouped SQL/bounded aggregation;
- no main-thread DB work.

Inspect query plans.

## 18. Non-goals

No detailed Daily/Monthly/Annual UI yet, no charting, no debit-instrument usage UI, no settlement buttons, no account mutation/settings.

## 19. Completion checklist

- [ ] M7 ledger movement is formally distinct from M6 recognition analytics.
- [ ] Account-facing transfer identity is explicit.
- [ ] Inflow/outflow/net/opening equations are frozen.
- [ ] Running balance is deterministic and page-safe.
- [ ] Calendar month/year period semantics are frozen.
- [ ] Scoped query repository is bounded and indexed.
- [ ] Detail shell route/state is stable.

## 20. Handoff

Phases 112-114 may render Daily/Monthly/Annual using this contract. They may not derive their own period or movement formulas from visible rows.
