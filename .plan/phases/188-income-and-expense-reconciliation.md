# Phase 188 - Income and Expense Reconciliation

**Target release:** `v1.0.0-beta.1`
**Expected effort:** 10-14 focused hours
**Previous:** Phase 187 - Account Balance Reconciliation
**Next:** Phase 189 - Transfer, Fee and Opening-Balance Reconciliation
**Risk:** Critical - semantic analytics parity
**Release result:** PFETL proves that migrated Income and Expense history, signed corrections, category attribution, period totals and analytics contribution semantics reproduce the intended Money Manager financial truth with zero unexplained delta.

## 1. Outcome

Certify household Income/Expense truth independently from Account movement.

This phase exists because:

```text
Account delta truth != Household analytics contribution truth
```

A transfer can move Account balances without being Household Income or Expense. A card payment can settle a liability without becoming new Expense. Phase 188 therefore reconciles the analytics/household semantic layer deliberately.

## 2. Inherited semantic firewall

M6 analytics owns household contribution semantics.
M7 Account workspaces own account-relative movement.

Never certify Income/Expense by simply grouping every positive Account delta as Income and every negative Account delta as Expense.

Canonical source:

```text
TransactionKind
+ signed entered amount
+ status
+ CategoryKind
+ analytics contribution policy
```

## 3. Reference population

Later private fixture source rows:

```text
Income rows   180
Expense rows  804
```

Within those:

```text
negative Income rows  23
negative Expense rows  1
```

The source totals observed during archaeology are private execution evidence. Committed repository tests should use sanitized amounts/fixtures while preserving the same sign classes and cardinality cases.

## 4. Canonical signed Income rule

Income is signed.

```text
INCOME +100
household Income contribution +100
account delta +100

INCOME -25
household Income contribution -25
account delta -25
```

Negative Income remains an Income-category transaction.

It is not:

- Expense;
- rebate;
- transfer;
- absolute-value-normalized Income.

## 5. Canonical signed Expense rule

Expense is also signed at entry but its Account delta has opposite sign.

Analytics contribution remains Expense-side signed semantic value.

Conceptually:

```text
EXPENSE +100
expense contribution +100
account delta -100

EXPENSE -25
expense contribution -25
account delta +25
```

A negative Expense is a rebate/correction and reduces total Expense.

Do not report it as positive Income unless a separate explicit business rule says so. None exists here.

## 6. Reconciliation dimensions

Reconcile Income and Expense across multiple independent cuts:

```text
kind
sign class
financial period
Category
Account
currency
status
```

A grand-total match alone is insufficient.

At minimum prove:

- row/count parity;
- signed amount parity;
- Category attribution parity;
- monthly/annual period parity;
- drill-down transaction membership parity;
- analytics summary parity.

## 7. Exact contribution model

Use the production `AnalyticsContribution` or equivalent canonical methodology established by M6.

Do not implement a special source-only aggregation engine whose formula differs from the application.

Expected values should be constructed from M14-provenanced mapped source facts; actual values must come from the same analytics query/services users see.

## 8. Category-kind certification

For every mapped Income/Expense transaction:

```text
INCOME  -> CategoryKind.INCOME
EXPENSE -> CategoryKind.EXPENSE
```

Negative sign does not change CategoryKind.

The reference later fixture has zero physically unresolved transaction-category UIDs when historical source Categories are included. Therefore every mapped reference Income/Expense should resolve to a canonical historical/live Category.

## 9. Category tree behavior

Certify both leaf attribution and parent roll-up.

If a transaction belongs to a child Category:

```text
leaf detail
-> child receives contribution

parent roll-up
-> parent aggregate includes descendant contribution according to M6 query contract
```

Do not double-count the same transaction as both an independent parent transaction and child transaction.

## 10. Deleted/historical Categories

A historical Category needed by migrated financial history remains queryable for historical analytics even if it is not selectable for new transaction entry.

Certification must prove:

- transaction remains attributed;
- category drill-down can represent historical data;
- archived/deleted presentation does not silently drop the contribution;
- normal new-entry selectors still follow active-category policy.

## 11. Period semantics

Use canonical financial date/time semantics, not source raw timestamp parsing in this phase.

Reconcile:

```text
weekly where supported
monthly
annual
custom period
```

against canonical financial dates produced by M14.

Boundary tests include:

- first/last day of month;
- year boundary;
- configured week start where relevant;
- transaction with optional time;
- timezone-independent financial-date behavior.

## 12. Currency boundary

Income/Expense analytics cannot add unlike currencies without an explicit conversion policy.

Certify per-currency truth first. For PFETL-native cross-currency `INCOME` / `EXPENSE` rows carrying an owned `TransactionExchangeFact`, verify that `TransactionRecord.enteredMinorUnits` / `accountAmount` reconciles in the owning account's `CurrencyId` without consulting mutable global rate tables, while `foreignAmount` and `exactRate` remain intact for drill-down provenance.

Where M6 presents base/main-currency converted analytics, use the existing exact exchange-rate fact contract and period/as-of semantics. Do not introduce a reconciliation-only FX rate.

## 13. Transfers excluded from ordinary Income/Expense

Ordinary transfers are Account movements, not household economic Income/Expense.

Verify that mapped:

```text
TRANSFER_OUT
TRANSFER_IN
```

do not leak into Income/Expense totals unless an explicit transfer-as-expense policy creates a separate canonical Expense contribution. Phase 189 certifies that specialized case.

## 14. Opening balance excluded from ordinary Income/Expense

`OPENING_BALANCE` establishes starting Account position.

It does not inflate ordinary Income/Expense analytics.

The later fixture has 49 opening rows. All 49 must be absent from normal Income/Expense totals while remaining present in Account balance truth.

## 15. Card payment firewall

Credit-card settlement is not new Expense merely because money leaves a funding Account.

Reconcile analytics contribution using the transaction/card semantics frozen earlier.

Phase 190 certifies statement/card-cycle projections, but Phase 188 must prove card settlement does not duplicate purchase Expense in Household analytics.

## 16. Counts and signed subtotals

Create typed checks such as:

```text
INCOME_ROW_COUNT
INCOME_POSITIVE_COUNT
INCOME_NEGATIVE_COUNT
INCOME_SIGNED_TOTAL
EXPENSE_ROW_COUNT
EXPENSE_POSITIVE_COUNT
EXPENSE_NEGATIVE_COUNT
EXPENSE_SIGNED_TOTAL
```

Then the same by period/category where required.

For the later private fixture:

```text
INCOME_NEGATIVE_COUNT = 23
EXPENSE_NEGATIVE_COUNT = 1
```

Any other count after migration is blocking unless proven by an explicit source-lifecycle rule.

## 17. Drill-down set equality

For each tested Category/period summary, verify the set of canonical TransactionIds returned by drill-down matches the contribution set used by the aggregate.

The summary must not say one number while the detail screen sums to another.

Use IDs and exact amounts for automated comparison, not formatted strings.

## 18. Summary surfaces

Certify at least:

- Income analytics total;
- Expense analytics total;
- category distribution;
- ranked Categories;
- Category detail;
- Category trend;
- total/monthly summary read models that expose Income/Expense;
- any Account-summary analytics field that intentionally mirrors household contribution semantics.

Do not certify only repository queries while leaving UI read-model composition untested.

## 19. Reconciliation record

Conceptually:

```kotlin
data class ContributionReconciliation(
    val metric: ContributionMetric,
    val dimension: ReconciliationDimension,
    val expected: MoneyAmount,
    val actual: MoneyAmount,
    val delta: MoneyAmount,
    val expectedCount: Long,
    val actualCount: Long,
    val status: ReconciliationStatus,
)
```

Bind every check to the current M15 run and Household state reference.

## 20. Mismatch localization

When a Category/period subtotal fails:

1. compare transaction-ID sets;
2. identify missing/extra IDs;
3. compare signed contribution per common ID;
4. report the first bounded set of mismatches;
5. retain total mismatch count.

Never log all descriptions/payees.

## 21. No hidden tolerance

Money reconciliation is exact.

```text
expected == actual
```

in canonical exact-money units.

No percentage tolerance, epsilon or rounded display comparison.

## 22. UI parity versus modernization

The Money Manager screenshot corpus proves the presence of Income/Expense statistics, category distribution/ranking, category detail and trend workflows.

This phase certifies **financial behavior**, not pixel layout.

Phase 193 will decide whether PFETL's visual/interaction design is at least equivalent and preferably better.

## 23. Automated tests

Required tests:

- positive Income contribution;
- negative Income correction remains Income;
- positive Expense;
- negative Expense rebate reduces Expense;
- opening balance excluded;
- ordinary transfer excluded;
- transfer fee separate Expense included exactly once;
- card settlement does not duplicate Expense;
- historical Category remains in historical analytics;
- child-to-parent Category roll-up no double count;
- monthly/year boundary;
- custom period;
- per-currency separation;
- summary-to-drill-down set equality;
- stale M15 run rejected;
- wrong Category kind fails;
- missing transaction fails;
- duplicate contribution fails.

## 24. Private-fixture gate

Using the later migrated candidate:

- 180 source Income rows reconcile as canonical INCOME;
- 23 negative Income rows remain negative Income contributions;
- 804 source Expense rows reconcile as canonical EXPENSE;
- the single negative Expense remains an Expense rebate/correction;
- 49 opening-balance rows contribute zero ordinary Income/Expense;
- 161 transfer pairs do not pollute ordinary Income/Expense;
- Category attribution resolves for all reference Income/Expense transactions;
- monthly/annual/category totals reach zero unexplained monetary delta.

## 25. Manual QA

Select representative periods including one containing:

- positive Income;
- negative Income correction;
- ordinary Expense;
- Expense rebate;
- transfer;
- opening balance if visible in ledger;
- card activity.

Verify:

1. Income/Expense summary numbers;
2. Category distribution;
3. Category drill-down membership;
4. trend values;
5. transaction detail kind/category/sign;
6. Account movement remains consistent with Phase 187 while Household analytics follows the semantic firewall.

## 26. Failure semantics

Any unexplained Income/Expense monetary delta is BLOCKING.

Any reference transaction with wrong kind or CategoryKind is BLOCKING even if totals coincidentally cancel.

A summary/detail membership disagreement is BLOCKING because it means the product presents internally inconsistent financial truth.

## 27. Completion checklist

- [ ] Production analytics contribution logic is the actual side of reconciliation.
- [ ] Income is signed and 23 reference corrections remain Income.
- [ ] Expense rebate remains signed Expense.
- [ ] Category-kind and historical attribution are correct.
- [ ] Opening balances are excluded from ordinary Income/Expense.
- [ ] Transfers are excluded unless a separate Expense policy applies.
- [ ] Card settlement cannot duplicate purchase Expense.
- [ ] Period/category summary equals drill-down membership.
- [ ] Exact-money zero-delta gate passes.
- [ ] Report remains bound to the Phase-186 candidate state.

## 28. Handoff

Phase 189 certifies the specialized movement semantics that ordinary Income/Expense intentionally excludes: paired transfers, transfer fees and opening balances. It must prove both Account movement and Household-contribution behavior without collapsing those distinct truth surfaces.
