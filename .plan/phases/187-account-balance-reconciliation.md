# Phase 187 - Account Balance Reconciliation

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 186 - Structural Reconciliation  
**Next:** Phase 188 - Income and Expense Reconciliation  
**Risk:** Critical - core financial truth  
**Release result:** Every migrated Account can be reconciled from source/provenance-backed movements to PFETL's canonical raw ledger balance with zero unexplained monetary delta, while liability/card presentation remains a derived view rather than a sign rewrite.

## 1. Outcome

Prove the most important financial invariant in PFETL Household:

```text
rawAccountBalanceMinor
= SUM(accountDeltaMinor)
  for financially active canonical rows
```

for every migrated Account in the certified candidate state.

The phase is complete only when every Account has either:

```text
zero monetary delta
```

or a typed, previously authorized explanation that does not change canonical financial truth.

For the Money Manager replacement gate, unexplained balance delta is always blocking.

## 2. Inherited authority

This phase inherits:

- Phase 023 Account Balance Engine;
- Phase 027 canonical sign algebra;
- Phase 033-039 transfer semantics;
- card/liability semantics from M3/M7;
- M14 source provenance and migration maps;
- Phase 186 reconciliation run/state identity.

Do not create a parallel "reconciliation balance formula".

The same canonical Account delta algebra used by the application must be the actual side of reconciliation.

## 3. Reconciliation levels

Balance certification has three layers:

```text
A. per-transaction delta agreement
B. per-Account cumulative balance agreement
C. portfolio/account-overview aggregate agreement
```

Layer A diagnoses errors.
Layer B certifies Account truth.
Layer C proves the read-model surfaces do not distort that truth.

Do not jump directly to a grand total, because equal and opposite Account errors could cancel.

## 4. Source-side expected ledger

Expected balance is derived only from M14-confirmed source semantics and provenance.

For each mapped source transaction row, use the committed migration evidence to identify its canonical semantic kind and expected signed Account effect.

Conceptually:

```text
INCOME           expected delta = signed entered amount
EXPENSE          expected delta = -signed entered amount
TRANSFER_OUT     expected delta = -positive entered amount
TRANSFER_IN      expected delta = +positive entered amount
OPENING_BALANCE  expected delta = signed entered amount
```

Use exact minor-unit/decimal conversion rules frozen by M1/M14. Never use floating-point arithmetic in reconciliation.

## 5. Do not reconcile display signs

Account classification never changes raw ledger truth.

For an asset:

```text
raw +10,000 -> displayed balance +10,000
```

For a liability/card:

```text
raw -10,000
liabilityOutstanding = 10,000
```

Reconcile the raw `-10,000` first.

A presentation layer that applies `abs()` may display an outstanding amount, but reconciliation must never compare `abs(raw)` to source truth and call that canonical parity.

## 6. Exact money representation

All expected/actual/delta values use the canonical exact-money type.

If Money Manager source stores decimal values, M14's established currency/scale conversion is the authority. Phase 187 consumes the mapped exact amount rather than independently parsing `REAL` into a new money representation.

Prohibited:

```text
Double equality with epsilon
round(expected - actual, 2) == 0
format strings used as numbers
```

## 7. Per-Account reconciliation record

Create conceptually:

```kotlin
data class AccountBalanceReconciliation(
    val accountId: AccountId,
    val sourceAccountRef: ReconciliationEvidenceRef,
    val currency: CurrencyCode,
    val expectedRawBalance: MoneyAmount,
    val actualRawBalance: MoneyAmount,
    val delta: MoneyAmount,
    val movementCountExpected: Long,
    val movementCountActual: Long,
    val result: ReconciliationStatus,
)
```

For private UI/reporting, expose Account display label only when needed; persistence should prefer IDs/provenance refs.

## 8. Cumulative checkpoint diagnostics

When an Account delta is non-zero, generate deterministic checkpoints to localize the first divergence.

Order by canonical financial ordering contract, for example:

```text
financialDate
occurredAt / stable secondary ordering
TransactionId
```

Report:

```text
last matching checkpoint
first mismatching source/canonical mapped transaction
expected cumulative balance
actual cumulative balance
```

Do not dump full account history into logs.

## 9. Opening balance treatment

Opening balance is a normal canonical ledger movement with a distinct kind.

It is not an Account column or hidden seed value.

For the later private fixture:

```text
49 source opening-balance rows
```

must contribute exactly once to Account raw balance.

Detect:

- missing opening row;
- duplicated opening row;
- opening row incorrectly classified as Income;
- opening amount normalized to positive;
- opening row excluded by the AccountBalance query.

## 10. Signed Income corrections

The later fixture contains 23 negative source Income rows.

Each must contribute a negative Account delta while remaining `INCOME`.

Example:

```text
INCOME entered -25
expected Account delta -25
```

A balance can still accidentally reconcile if an Income correction is misclassified and another sign bug cancels it. Therefore Phase 187 consumes the Phase-186 kind check and retains per-kind diagnostic subtotals.

## 11. Expense rebates

The later fixture contains one negative Expense row.

Canonical rule:

```text
EXPENSE entered -2
account delta +2
```

Explicitly test this case so an implementation does not use `-abs(expense)`.

## 12. Transfer neutrality at household level, movement at Account level

For a same-currency transfer:

```text
source Account A  -X
source Account B  +X
```

Per-Account reconciliation MUST include both movements.

The combined Household economic Income/Expense contribution may be zero, but that is Phase 188/189 analytics semantics, not an excuse to omit Account movement.

## 13. Transfer-pair amount checks

For every same-currency reference transfer:

```text
abs(out delta) == in delta
```

using exact money and compatible currency.

The approved fixture's observed transfer groups are same-currency. Do not use this fact to prohibit future canonical cross-currency transfers; only the Money Manager migration interpretation remains bounded to proven source semantics.

## 14. Transfer fee impact

A transfer fee represented as canonical EXPENSE affects the fee Account exactly once.

Reconciliation must prevent:

```text
fee counted in transfer-out amount
+ fee Expense counted again
```

unless source semantics explicitly encode both separate movements as such.

The M14 mapper owns interpretation; Phase 187 certifies resulting account deltas.

## 15. Voided/inactive canonical rows

Phase 023/027 balance truth includes financially active rows only.

Reconciliation checks must use the same status filter.

A migrated source row should not silently arrive `VOIDED` unless M14 explicitly mapped such lifecycle semantics.

If expected movement count includes a mapped source row but the balance query excludes it because of status, the Account fails.

## 16. Archived/hidden Accounts

`ARCHIVED`, selector visibility and `includeInTotals` do not erase individual Account history.

Every migrated Account remains individually balance-reconcilable.

An Account excluded from overview totals may still PASS its own balance check.

## 17. Currency boundary

Reconcile each Account in its own currency.

Do not sum unlike currencies simply to produce one replacement number.

Portfolio/base-currency totals, where present, require the canonical exchange-rate read model and as-of semantics. Those derived totals are secondary checks after per-Account raw parity.

## 18. Account overview parity

Once every Account passes individually, verify the Account overview read model:

- grouping does not change balances;
- hidden/archived policy is applied according to settings;
- `includeInTotals` changes aggregate membership only;
- asset/liability projection is correct;
- credit-card outstanding derives from raw liability balance;
- no cached/stale balance differs from the canonical query.

## 19. Card statement numbers are not raw balance

Do not conflate:

```text
current outstanding
statement balance
remaining statement due
```

Only current Account raw balance belongs to the base Account reconciliation.

Statement-cycle fields are reconciled in Phase 190.

## 20. Reconciliation report integration

Append typed checks to the current M15 run:

```text
ACCOUNT_BALANCE/<AccountId>
ACCOUNT_MOVEMENT_COUNT/<AccountId>
ACCOUNT_OVERVIEW_TOTAL/<currency/policy>
```

Phase 194 must be able to require all migrated Accounts PASS without parsing human text.

## 21. Diagnostics without privacy leakage

On failure, store/show:

```text
AccountId / migration source ref
currency
expected amount
actual amount
delta
movement count delta
first divergent mapped transaction ref
```

Do not persist descriptions/payees/notes unless the user explicitly opens a private local diagnostic view.

No transaction descriptions in crash reporting.

## 22. Stable read snapshot

All per-Account checks for one run must observe the same candidate state.

Use the Phase-186 state reference/read transaction strategy.

If a financial write occurs during certification and snapshot isolation cannot guarantee one state, invalidate the run and restart.

## 23. Performance

The implementation must not execute one full transaction scan per Account.

Prefer set-based aggregation:

```sql
GROUP BY account_id, currency
```

plus targeted per-Account diagnostics only for failures.

For 100k transactions, normal PASS reconciliation should stay bounded by a handful of set-based queries and indexed provenance joins.

## 24. Automated tests

Required tests:

- asset positive balance;
- liability negative raw balance;
- negative Income correction;
- negative Expense rebate;
- positive and negative opening balance;
- transfer source/destination movement;
- fee counted once;
- archived Account still individually reconciles;
- include-in-totals does not affect raw Account balance;
- wrong status exclusion causes failure;
- duplicate mapped transaction causes failure;
- missing mapped transaction causes failure;
- equal-and-opposite errors cannot hide because per-Account checks run;
- cross-currency Accounts are not naively aggregated;
- stale candidate run is rejected;
- overflow/aggregate failure never becomes zero.

## 25. Private-fixture certification

Against the migrated later fixture:

- reconcile all 75 source Accounts mapped into PFETL;
- prove all 1,355 source financial rows contribute according to their canonical semantic role;
- prove 49 opening-balance rows contribute exactly once;
- prove 23 negative Income rows preserve negative Account movement;
- prove the single negative Expense produces positive Account movement;
- prove all 161 transfer pairs create the expected two-sided Account movement;
- obtain zero unexplained per-Account monetary delta.

Do not write the user's private Account names or balances into committed repository fixtures.

## 26. Manual QA

In the Android Accounts surfaces:

1. select representative asset, liability and card Accounts;
2. compare displayed current raw/derived position against reconciliation report;
3. drill into Daily/Monthly/Annual account views;
4. verify deposits/withdrawals/net totals tie back to the same canonical movements;
5. toggle visibility/include-in-totals settings and verify individual balance does not change;
6. verify a card outstanding presentation never mutates the raw signed ledger truth.

## 27. Failure gate

Any migrated Account with:

```text
delta != 0
```

is BLOCKING unless the difference is an explicitly designed non-financial presentation projection outside raw balance.

There is no tolerance band for money.

No "99.9% matched" release criterion.

## 28. Completion checklist

- [ ] Every migrated Account reconciles individually.
- [ ] Exact-money comparison is used end to end.
- [ ] Raw balance is reconciled before display projection.
- [ ] Opening balances contribute exactly once.
- [ ] Signed Income corrections are preserved.
- [ ] Expense rebate sign is preserved.
- [ ] Transfers move both Accounts correctly.
- [ ] Transfer fees are counted once.
- [ ] Overview/grouping policy cannot hide Account-level errors.
- [ ] Report is tied to the Phase-186 candidate state.
- [ ] Private fixture reaches zero unexplained monetary delta.

## 29. Handoff

Phase 188 uses the same reconciled candidate to prove **Household Income and Expense semantics**. It must not reuse Account-movement totals as household analytics truth; instead it validates the canonical analytics contribution contract, signed Income corrections, Expense rebates, category attribution and period totals.
