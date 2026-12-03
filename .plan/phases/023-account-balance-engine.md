# Phase 023 - Account Balance Engine

**Target release:** `v0.2.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 022 - Opening Balance Persistence and Semantics  
**Next:** Phase 024 - Income Category Tree  
**Risk:** Critical  
**Runtime behavior change:** Introduces authoritative current/as-of Account balance and position projections  
**Schema/persistence change:** No new table expected; aggregate queries/indexes allowed

## 1. Outcome

Create the authoritative Account balance read engine from canonical ledger deltas.

At phase end there is exactly one balance formula:

```text
rawBalanceMinor(account, asOf)
= SUM(transaction_record.account_delta_minor)
  for financially active records of that account
  where financial_date <= asOf when asOf is supplied
```

No mutable Account balance column, trigger-maintained total, shadow cache or classification-specific re-summing is allowed.

## 2. Why this phase is the financial foundation gate

Later phases will add:

```text
INCOME
EXPENSE
TRANSFER_OUT
TRANSFER_IN
credit-card purchases
rebates
settlements
installments
automation
```

The balance engine must not be rewritten for each kind.

Each creation service owns the correct signed `account_delta_minor`; this engine only sums those persisted deltas.

## 3. Canonical raw-balance contract

For one Account:

```kotlin
data class AccountRawBalance(
    val accountId: AccountId,
    val amount: MoneyAmount,
    val asOfDate: LocalDate?,
)
```

`MoneyAmount.currency` is the Account's denomination CurrencyCode.

Account with no ledger rows returns exact zero in Account currency.

## 4. Account position projection

Add a classification-aware **read projection**, not a second stored balance:

```kotlin
data class AccountPosition(
    val accountId: AccountId,
    val classification: AccountClassification,
    val rawBalance: MoneyAmount,
    val classificationAmount: MoneyAmount,
    val netWorthContribution: MoneyAmount,
    val asOfDate: LocalDate?,
)
```

Formula:

```text
if ASSET:
    classificationAmount = rawBalance

if LIABILITY:
    classificationAmount = -rawBalance

netWorthContribution = rawBalance  // both classifications
```

For LIABILITY, `classificationAmount` is a **signed outstanding projection**:

```text
positive -> amount owed
negative -> credit/overpayment
```

Do not clamp or absolute-value it.

## 5. Worked invariants

These examples are mandatory executable tests.

### Asset

```text
opening +10_000
expense -2_000
income +500

raw balance = +8_500
classification amount = +8_500
net-worth contribution = +8_500
```

### Liability

```text
opening debt -5_000
purchase -2_000
payment +3_000
rebate +500

raw balance = -3_500
signed outstanding = +3_500
net-worth contribution = -3_500
```

### Liability credit balance

```text
raw balance = +300
signed outstanding = -300
net-worth contribution = +300
```

The engine must represent this without special cases.

## 6. SQLDelight queries

Required canonical queries:

```text
selectRawBalanceForAccount(accountId)
selectRawBalanceForAccountAsOf(accountId, financialDate)
selectRawBalancesForAccounts(accountIds or all)
selectRawBalancesForAccountsAsOf(financialDate)
```

If SQLDelight cannot bind a dynamic ID list cleanly, provide separate “all accounts” and bounded requested-account strategy. Avoid N+1 SQL from application loops for overview use.

Aggregate SQL concept:

```sql
SELECT
    account_id,
    COALESCE(SUM(account_delta_minor), 0) AS raw_balance_minor
FROM transaction_record
WHERE ...
GROUP BY account_id;
```

At current phase all records are active; if later transaction lifecycle is added, the owning phase must extend the predicate while preserving this engine contract.

## 7. Deterministic as-of semantics

`financial_date` is authoritative for as-of balance.

```text
financial_date < asOf  -> included
financial_date = asOf  -> included
financial_date > asOf  -> excluded
```

Event timestamp/created timestamp does not change historical period membership.

Timezone changes must not move a historical LocalDate across as-of boundaries.

## 8. Index/query-plan contract

Candidate index:

```text
transaction_record(account_id, financial_date)
```

Do not add it blindly. Use representative synthetic history and `EXPLAIN QUERY PLAN`/SQLDelight-compatible inspection to prove whether the index is used/helpful.

Document the final plan in tests/comments where repository convention supports it.

## 9. Overflow handling

Canonical stored deltas are Kotlin/SQLite 64-bit integers.

SQLite aggregate behavior must be understood and tested. Do not map an overflowing aggregate into wrapped Kotlin `Long` silently.

At minimum:

- test near-supported bounds;
- ensure database reports overflow visibly if SUM exceeds integer range;
- map DB failure to explicit repository/application error, not zero/default.

## 10. Application read service

Create one read service/port conceptually:

```text
getRawBalance(accountId, asOf?)
getPosition(accountId, asOf?)
getPositionsForAccounts(..., asOf?)
```

Responsibilities:

1. load account classification/currency metadata;
2. execute aggregate query;
3. construct `MoneyAmount`;
4. apply exactly one classification projection;
5. return domain/read model.

It does not format currency or combine unlike currencies.

## 11. Policy interactions

### `visibleInSelectors`

No effect on individual balance or position.

### `includeInTotals`

No effect on individual balance or position. Future Account-overview total query chooses membership before aggregation/conversion.

### `ARCHIVED`

Archived Accounts remain balance-queryable because history is still truth.

### Group

No effect.

### Behavior

No effect on sum formula. CREDIT_CARD/DEBIT_CARD behavior influences creation/profile workflows later, never basic delta summation.

## 12. Cross-currency boundary

This phase **never** sums Accounts of unlike currencies.

Batch API returns per-account MoneyAmount.

Future net-worth/account-overview aggregation must choose:

- which accounts belong;
- which as-of date;
- which exchange-rate facts;
- which target/base currency.

Do not smuggle FX into AccountBalanceService.

## 13. No cached balance

Explicitly prohibit:

```text
account.balance_minor
account_balance table
SQLite trigger maintaining balance
DataStore cached financial total
Compose mutable balance as source of truth
```

Performance optimization may be reconsidered only after measured evidence in a later phase and must preserve ledger as authority.

## 14. Files and symbols in scope

### Create

- AccountRawBalance / AccountPosition read models;
- AccountBalanceService/read port;
- SQL aggregate queries;
- query/index tests;
- algebra/as-of/policy tests.

### Modify

- transaction SQL file for aggregate queries/index if justified;
- Account repository/read mapper as needed for batch metadata;
- composition roots.

### Explicitly do not modify

- transaction creation semantics;
- account classification formula from Phase 020;
- AccountGroup;
- currency conversion service except using existing types;
- Android screens;
- analytics/net-worth total engine.

## 15. Implementation sequence

1. Write executable asset/liability algebra tests from Section 5.
2. Add single-account current/as-of aggregate queries.
3. Add batch/all-account aggregate query avoiding N+1.
4. Implement raw-balance mapping to Account currency.
5. Implement classification projection exactly once in AccountPosition construction.
6. Add lifecycle/visibility/totals independence tests.
7. Add archived-account balance tests.
8. Add query-plan/index investigation with large synthetic ledger fixture.
9. Add overflow/failure behavior test.
10. Run migration/integrity/architecture verification.

## 16. Required tests

```text
no_transactions_returns_zero_in_account_currency
asset_opening_balance_raw_equals_delta
liability_opening_debt_raw_is_negative
liability_outstanding_is_negative_raw_balance
liability_credit_balance_projects_negative_outstanding
net_worth_contribution_equals_raw_for_asset
net_worth_contribution_equals_raw_for_liability
as_of_before_opening_returns_zero
as_of_on_opening_includes_delta
future_transaction_excluded_from_as_of
hidden_account_balance_unchanged
include_in_totals_false_balance_unchanged
archived_account_balance_queryable
group_change_balance_unchanged
behavior_does_not_change_sum_formula
batch_query_avoids_per_account_sql_loop
cross_currency_total_not_offered
aggregate_overflow_fails_visibly
no_mutable_balance_column_or_cache_exists
```

## 17. Manual financial proof

Create synthetic accounts:

```text
Cash      ASSET
Bank      ASSET
Card      LIABILITY + CREDIT_CARD behavior (profile not yet implemented)
Loan      LIABILITY + STANDARD
```

Persist only opening-balance rows allowed by current phase, then optionally inject synthetic transaction deltas directly in test fixture (not production service) to prove future compatibility.

For Card fixture:

```text
opening debt -5000
synthetic purchase -2000
synthetic payment +3000
synthetic rebate +500
```

Prove:

```text
raw = -3500
signed outstanding = +3500
net-worth contribution = -3500
```

Then toggle visibility/include-in-totals/archive and prove all three numbers remain unchanged.

## 18. Architecture guards

Add tests/static checks where practical proving:

- Account table has no mutable balance field;
- balance read service does not branch by TransactionKind;
- AccountGroup is not imported into balance arithmetic;
- no `abs()` is used to derive liability outstanding;
- no cross-currency aggregation occurs inside AccountBalanceService.

## 19. Non-goals

No Accounts overview UI, total assets/liabilities across accounts, net-worth aggregation, base-currency conversion, income/expense persistence, transfer persistence, card billing, budget, analytics or performance cache.

## 20. Completion checklist

- [ ] Raw balance is only SUM of persisted `account_delta_minor`.
- [ ] Single and batch current/as-of queries exist.
- [ ] ASSET classification amount equals raw balance.
- [ ] LIABILITY signed outstanding equals negative raw balance.
- [ ] Net-worth contribution equals raw balance for both classifications.
- [ ] Liability credit balances remain representable.
- [ ] Visibility/totals/lifecycle/group/behavior do not mutate individual balance.
- [ ] Unlike currencies are never summed here.
- [ ] No mutable/cache balance source exists.
- [ ] Query plan and overflow behavior are understood/tested.
- [ ] Financial proof fixture passes exactly.

## 21. Commit boundary

```text
feat(accounts): derive canonical balances and liability positions
```

## 22. Handoff to Phase 024

M1 financial foundations through Account balance are now mathematically frozen. Phase 024 may introduce the Income Category tree without redefining money, FX, Account identity, classification/behavior, lifecycle policy, opening-balance sign or balance algebra. Later transaction kinds must persist deltas compatible with the same raw-balance engine.
