# Phase 055 - Card Expense Recognition Policies

**Target release:** `v0.4.0`  
**Expected effort:** 3 focused hours  
**Previous:** Phase 054 - Credit Card Billing-Cycle Engine  
**Next:** Phase 056 - Card Outstanding and Payable Engine  
**Risk:** High  
**Runtime behavior change:** Reporting can intentionally choose transaction-time or settlement-time expense recognition  
**Schema/persistence change:** Yes - persist explicit recognition policy on the card profile or a 1:1 policy extension

## 1. Outcome

Define the only supported credit-card **expense recognition** policies while freezing the crucial invariant that recognition affects reporting only. It must never change canonical transaction kind, account delta, raw liability balance, statement membership or settlement mechanics.

Initial policies:

```text
TRANSACTION_TIME
LUMP_SUM_AT_SETTLEMENT
```

## 2. Why this phase exists

The Money Manager source exposes `IS_TRANS_EXPENSE`, and the UI exposes a “transfer expense setting”. Those are evidence that reporting treatment can differ from ledger movement. Copying that source flag directly would be ambiguous.

PFETL therefore names the business policy explicitly and keeps it out of ledger truth.

## 3. Ledger invariants remain frozen

A card purchase is always a canonical `EXPENSE` against the card Account.

For purchase magnitude `100`:

```text
enteredAmountMinor = +100
accountDeltaMinor  = -100
```

Since the card is a liability:

```text
rawBalance         decreases by 100
signedOutstanding  increases by 100
netWorth           decreases by 100
```

None of those values depend on recognition policy.

## 4. Policy semantics

### `TRANSACTION_TIME`

Expense analytics recognize each card expense on its own `financialDate` and category.

### `LUMP_SUM_AT_SETTLEMENT`

Ledger still records each purchase on purchase date. Expense-reporting surfaces may defer recognition and recognize the settled statement amount at settlement time according to the reporting contract defined by downstream analytics.

The policy is **not** permission to create a duplicate EXPENSE on settlement date.

Settlement remains a transfer-like balance movement.

## 5. Domain contract

```kotlin
enum class CardExpenseRecognitionPolicy {
    TRANSACTION_TIME,
    LUMP_SUM_AT_SETTLEMENT,
}
```

Persist the selected policy with the profile using a schema migration. Default new profiles to `TRANSACTION_TIME` unless migration evidence explicitly chooses otherwise.

Do not use booleans such as `isTransferExpense` in canonical code.

## 6. Reporting contract

Create a pure typed policy service/read-model contract that can answer how a canonical card expense contributes to reporting.

Conceptually:

```kotlin
sealed interface ExpenseRecognitionFact {
    data class OnTransactionDate(...): ExpenseRecognitionFact
    data class DeferredToSettlement(...): ExpenseRecognitionFact
}
```

Do not persist recognition facts per transaction. They are derived from:

```text
canonical transaction
+ card profile policy
+ statement/settlement context
```

## 7. Policy changes and history

Changing the profile policy changes **reporting interpretation**, not historical ledger rows.

B1 policy changes are prospective for user-facing analytics only if the downstream analytics contract supports effective dating. If effective dating is not yet implemented, the UI must disclose that changing policy reinterprets historical reporting rather than pretending history is immutable.

Do not invent per-transaction policy snapshots in this phase merely to avoid making that product decision visible.

Implementation must choose and document one of:

```text
A. profile policy currently reinterprets all history
B. effective-dated policy history is introduced explicitly
```

Preferred B1: **A**, because it is simpler and no source evidence requires historical policy changes. Make this explicit in tests/UI copy.

## 8. Settlement is never an expense row

Even under `LUMP_SUM_AT_SETTLEMENT`:

```text
Payment account TRANSFER_OUT
Card account    TRANSFER_IN
```

remain transfer legs.

No settlement EXPENSE is created.

The analytics layer may recognize an expense amount on settlement date as a derived reporting fact only.

## 9. Rebate behavior

A negative card EXPENSE remains a rebate/correction under Phase 031:

```text
enteredAmountMinor < 0
accountDeltaMinor  > 0
```

Under transaction-time policy it reduces recognized expense on rebate date.

Under settlement-time policy it reduces the statement amount ultimately recognized. Do not turn it into INCOME.

## 10. Files/symbols in scope

### Create/modify

- recognition policy enum/value type;
- profile migration/repository mapping;
- pure recognition policy service contract;
- tests for reporting facts.

### Explicitly do not modify

- `TransactionKind`;
- transaction sign policy;
- Account balance engine;
- billing-cycle arithmetic;
- transfer service;
- card statement persistence (none exists);
- category identities.

## 11. Required tests

```text
policy_round_trip_is_exact
new_profile_defaults_to_transaction_time
transaction_time_does_not_change_card_ledger_delta
settlement_time_does_not_change_card_ledger_delta
settlement_time_does_not_create_expense_transaction
rebate_remains_expense_under_both_policies
policy_change_does_not_mutate_transaction_rows
policy_change_does_not_mutate_transfer_rows
```

Add a ledger-equivalence test:

```text
same financial evidence
+ different recognition policy
=> identical transaction_record rows
=> identical Account raw balances
=> different reporting recognition facts only
```

## 12. Manual proof

Create one card purchase and switch recognition policy. Verify database transaction rows and raw balance are byte-for-byte/field-for-field unchanged while the derived reporting preview changes.

## 13. Non-goals

No statement totals, payment execution, effective-dated policy history, tax methodology, rewards, interest or card-specific categories.

## 14. Completion checklist

- [ ] Recognition policy is typed, not boolean/stringly.
- [ ] Policy affects reporting only.
- [ ] Purchases remain canonical EXPENSE rows.
- [ ] Settlements remain transfer-like movements.
- [ ] Rebate remains EXPENSE.
- [ ] Policy change never rewrites ledger truth.
- [ ] Historical reinterpretation behavior is documented explicitly.

## 15. Handoff to Phase 056

Phase 056 may use billing cycles and canonical Account balances to compute current outstanding, statement balance and remaining payable. It must not depend on recognition policy for any balance calculation.
