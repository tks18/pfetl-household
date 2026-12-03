# Phase 189 - Transfer, Fee and Opening-Balance Reconciliation

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 188 - Income and Expense Reconciliation  
**Next:** Phase 190 - Cards, Debit Cards, Installments, Budgets and Currency Reconciliation  
**Risk:** Critical - aggregate movement integrity  
**Release result:** Every migrated Money Manager transfer group, transfer fee and opening balance is proven to preserve PFETL's paired-leg identity, exact Account movement and Household contribution semantics with no heuristic pairing and zero unexplained monetary delta.

## 1. Outcome

Certify the transaction classes that are easiest to get superficially right while still corrupting financial meaning:

```text
paired transfers
transfer fees
opening balances
```

Phase 187 proved Account balances and Phase 188 proved ordinary Income/Expense. Phase 189 now proves that these specialized movements explain themselves exactly and do not leak into the wrong semantic surface.

## 2. Inherited authority

The phase consumes:

- Phase 033 paired transfer persistence;
- Phase 034 transfer creation validation;
- Phase 035 cross-currency transfer facts;
- Phase 037/038 transfer editing/deletion historical integrity;
- Phase 039 transfer fee and transfer-as-expense policy;
- Phase 022 opening-balance semantics;
- Phase 179/180 M14 transfer migration;
- Phase 186-188 reconciliation run and candidate state.

M14 remains the authority for source interpretation. M15 validates the canonical consequence.

## 3. Reference transfer oracle

The approved later MMBAK fixture contains:

```text
161 txUidTrans groups
161 DO_TYPE 3 rows
161 DO_TYPE 4 rows
```

Every observed group contains exactly:

```text
one transfer-out row
+ one transfer-in row
```

The reference groups are same-currency.

Expected canonical result:

```text
161 TransferPairIds
161 TRANSFER_OUT Transactions
161 TRANSFER_IN Transactions
```

No heuristic pairing by date, amount, account names or adjacency is permitted.

## 4. Transfer identity reconciliation

For each migrated `txUidTrans` provenance group, certify:

```text
source transfer group
-> one canonical TransferPairId
-> exactly two canonical TransactionIds
-> one TRANSFER_OUT
-> one TRANSFER_IN
```

The canonical pair identity must be stable across reruns and earlier->later longitudinal migration.

## 5. Account ownership

Each pair must reference distinct source/destination Account roles according to M14 mapping.

Reject:

- same canonical TransactionId used for both legs;
- two OUT legs;
- two IN legs;
- missing Account;
- source/destination Account reversal relative to the proven source mapping;
- a third transfer leg.

## 6. Same-currency amount invariant

For the approved fixture:

```text
TRANSFER_OUT entered amount = X > 0
TRANSFER_OUT account delta   = -X
TRANSFER_IN entered amount   = X > 0
TRANSFER_IN account delta    = +X
```

Therefore:

```text
out entered == in entered
out delta + in delta == 0
```

using exact money in the same currency.

This is a reference-fixture certification rule, not a universal ban on PFETL cross-currency transfers.

## 7. Cross-currency boundary

PFETL canonical architecture may support cross-currency transfer facts.

Money Manager migration does **not** guess source cross-currency semantics unless proven.

If a future MMBAK contains a transfer whose source encoding cannot be proven:

```text
M14 -> BLOCKING unsupported source encoding
M15 -> cannot certify that aggregate
```

Phase 189 must not invent an FX interpretation to get a green report.

## 8. Household contribution rule

A normal transfer changes Accounts but is not new Household Income or Expense.

Reconcile both truths simultaneously:

```text
Account A delta -X
Account B delta +X
Household Income contribution  0
Household Expense contribution 0
```

A check suite that only confirms net zero is insufficient because two incorrect legs could still cancel. Pair-level leg amounts and Account identities must also pass.

## 9. Transfer-as-expense policy

Where PFETL has a setting/policy that intentionally treats a transfer component as Expense, use the exact earlier-phase semantics.

Do not reinterpret every transfer as Expense merely because Money Manager exposes a transfer-expense configuration option.

Certification must distinguish:

```text
ordinary transfer
explicit transfer fee / expense component
configured presentation/policy behavior
```

## 10. Transfer fee reconstruction

M14 established that a source transfer-fee aggregate may contain:

```text
transfer out
transfer in
expense fee
```

Canonical shape:

```text
TransferPair
+ one canonical EXPENSE fee
```

The fee is **not** a third transfer leg.

## 11. Fee identity and linkage

For every mapped fee case, certify:

- fee source identity/provenance resolves to one canonical Expense TransactionId;
- Expense Category is valid;
- fee Account is valid;
- linked TransferPair exists;
- fee link is not duplicated on rerun;
- fee transaction is included exactly once in Account movement;
- fee transaction is included exactly once in Household Expense analytics.

## 12. Fee monetary invariant

For a same-currency transfer with fee `F` charged to source Account:

```text
transfer out Account delta = -X
transfer in Account delta  = +X
fee Expense Account delta  = -F   (for positive fee Expense)
```

Household contribution:

```text
transfer pair = 0 Income / 0 Expense
fee           = +F Expense contribution
```

Do not subtract `F` from the transfer leg and also create a fee Expense unless M14's source evidence explicitly requires that exact source representation.

## 13. Opening-balance oracle

The approved later fixture contains:

```text
49 DO_TYPE 7 rows
```

Expected canonical result:

```text
49 OPENING_BALANCE transactions
```

subject only to M14's proven source lifecycle rules.

Opening balance is not ordinary Income or Expense.

## 14. Opening-balance sign semantics

Opening balance amount is signed:

```text
OPENING_BALANCE entered = signed source amount
account delta            = entered
```

Do not use absolute value for liabilities or negative opening positions.

Liability/card display projection happens later.

## 15. Opening-balance uniqueness

Certify each mapped source opening row contributes once.

Detect:

- duplicate canonical opening row;
- missing row;
- source opening row imported as Income;
- hidden Account seed value plus explicit opening transaction causing double count;
- Account initialization logic that adds a second starting balance outside the ledger.

## 16. Opening balance and analytics

Opening balances must:

```text
count in Account raw balance
not count in ordinary Household Income
not count in ordinary Household Expense
```

Verify those conditions against both production Account queries and production analytics queries.

## 17. Longitudinal transfer continuity

Earlier fixture:

```text
146 transfer groups
```

Later fixture:

```text
161 transfer groups
```

Expected continuation:

```text
all 146 existing TransferPairIds reused
+ 15 new TransferPairIds
```

No existing pair should be replaced simply because the later source snapshot is imported.

## 18. Longitudinal opening-balance continuity

The reference pair has:

```text
49 -> 49 opening rows
```

No new opening-balance rows are expected in the later snapshot.

Existing canonical TransactionIds must remain stable.

## 19. Pair-level reconciliation model

Conceptually:

```kotlin
data class TransferReconciliation(
    val transferPairId: TransferPairId,
    val sourceGroupRef: ReconciliationEvidenceRef,
    val outTransactionId: TransactionId,
    val inTransactionId: TransactionId,
    val expectedOut: MoneyAmount,
    val actualOut: MoneyAmount,
    val expectedIn: MoneyAmount,
    val actualIn: MoneyAmount,
    val feeTransactionId: TransactionId?,
    val result: ReconciliationStatus,
)
```

Avoid storing private descriptions.

## 20. Opening reconciliation model

Conceptually:

```kotlin
data class OpeningBalanceReconciliation(
    val transactionId: TransactionId,
    val sourceRef: ReconciliationEvidenceRef,
    val accountId: AccountId,
    val expectedDelta: MoneyAmount,
    val actualDelta: MoneyAmount,
    val includedInIncomeExpense: Boolean,
    val result: ReconciliationStatus,
)
```

`includedInIncomeExpense` must be false.

## 21. Aggregate checks

Add M15 checks:

```text
TRANSFER_PAIR_COUNT
TRANSFER_LEG_COUNT_OUT
TRANSFER_LEG_COUNT_IN
TRANSFER_PAIR_AMOUNT_EQUALITY
TRANSFER_HOUSEHOLD_CONTRIBUTION_ZERO
TRANSFER_FEE_COUNT
TRANSFER_FEE_EXPENSE_CONTRIBUTION
OPENING_BALANCE_COUNT
OPENING_BALANCE_ACCOUNT_DELTA
OPENING_BALANCE_ANALYTICS_EXCLUSION
```

All checks bind to the current candidate state.

## 22. Mismatch localization

If a transfer aggregate fails, report:

```text
source group ref
TransferPairId
expected/actual leg IDs
expected/actual account IDs
expected/actual exact amounts
fee relationship summary
```

If opening balance fails, report source/canonical IDs and exact delta.

Never dump the surrounding transaction history by default.

## 23. Read-only certification

Phase 189 cannot repair a pair or opening balance.

A failed transfer means:

```text
FAIL
-> fix owning canonical/migration defect
-> recreate/reconcile candidate
```

No "pair missing, create it now" behavior is allowed in M15.

## 24. Automated tests

Required tests:

- one correct same-currency pair;
- missing OUT leg;
- missing IN leg;
- duplicate OUT leg;
- third leg;
- source/destination reversal;
- unequal same-currency amounts;
- transfer counted as Income;
- transfer counted as Expense;
- correct fee as separate Expense;
- fee double-counted;
- fee incorrectly third transfer leg;
- positive opening balance;
- negative opening balance;
- opening balance duplicated;
- opening balance misclassified Income;
- opening balance leaked into analytics;
- earlier->later 146->161 pair continuity;
- 49->49 opening continuity;
- stale candidate rejection.

## 25. Private-fixture gate

Against the later candidate:

- 161 source groups reconcile to 161 TransferPairs;
- every pair has exactly one OUT + one IN canonical leg;
- every reference pair is same-currency and exact amounts match;
- transfer Household contribution is zero unless a separately mapped fee Expense applies;
- the observed fee case maps once and only once;
- 49 opening-balance rows map to 49 canonical OPENING_BALANCE transactions;
- opening balances contribute to Account truth and zero ordinary Income/Expense;
- zero unexplained monetary delta remains.

Against earlier->later continuation:

- first 146 TransferPairIds are stable;
- 15 new pair IDs are added;
- all existing opening TransactionIds remain stable.

## 26. Manual QA

Using Android ledger/account surfaces:

1. open a representative transfer from the global ledger and confirm it appears logically as one transfer;
2. open each Account side and confirm account-relative movement is correct;
3. inspect a transfer with fee and verify fee Expense is separately intelligible;
4. inspect an Account with opening balance and verify running balance starts correctly;
5. confirm Income/Expense analytics excludes ordinary transfer and opening-balance movement;
6. confirm transfer fee appears once in Expense analytics where applicable.

## 27. Failure gate

Blocking failures include:

- any heuristic transfer pairing;
- any orphan/multi-leg pair;
- any unexplained transfer amount mismatch;
- any fee double count;
- any opening-balance duplication/misclassification;
- any ordinary transfer/opening leakage into Income/Expense;
- any unstable prior pair identity on longitudinal import.

## 28. Completion checklist

- [ ] 161 later reference groups reconcile to valid pairs.
- [ ] Same-currency pair amounts are exact.
- [ ] Account movement and Household contribution are both correct.
- [ ] Transfer fees are separate canonical Expenses, never third legs.
- [ ] 49 opening balances contribute exactly once.
- [ ] Opening balances remain outside ordinary Income/Expense.
- [ ] Earlier transfer IDs remain stable after later import.
- [ ] Certification performs no repair/mutation.
- [ ] Zero unexplained monetary delta gate passes.

## 29. Handoff

Phase 190 certifies the remaining specialized financial state: credit cards, debit-card funding links, installment/card-cycle semantics, budgets and currency configuration. It inherits the already proven base transaction, Account and transfer truth and must not redefine those models.
