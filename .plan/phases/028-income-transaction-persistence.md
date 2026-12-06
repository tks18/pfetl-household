# Phase 028 — Income Transaction Persistence

**Target release:** `v0.3.0`
**Expected effort:** 3–4 focused hours
**Previous:** Phase 027 — Canonical Transaction Sign and Validation Model
**Next:** Phase 029 — Income Entry Experience
**Risk:** Medium–High
**Runtime behavior change:** First user-created canonical financial transaction write path
**Schema/persistence change:** Uses/evolves canonical transaction queries; no income-specific table

## 1. Outcome

Implement the first production application write path for a user-created transaction: INCOME.

A successful command must resolve current Account/Category state, derive semantics through Phase-027 `TransactionPolicy`, persist one POSTED canonical row atomically, and become visible to the Phase-023 balance engine immediately.

## 2. Why income comes first

Income is the simplest strict category-bearing transaction:

```text
one account
one INCOME category
non-zero signed entered amount
account delta equal to the signed entered amount
no transfer pair
no rebate exception
```

It is therefore the correct vertical slice for proving application service -> repository -> SQLDelight -> balance behavior before EXPENSE extends the same architecture.

## 3. Command contract

Conceptually:

```kotlin
data class CreateIncomeCommand(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amount: MoneyAmount,
    val financialDate: LocalDate,
    val occurredAt: LocalDateTime?,
)
```

No description/payee/memo/tags in this phase unless fields already exist as harmless optional persistence from approved earlier work. Those richer entry fields belong to later phases.

Application returns a stable result such as:

```kotlin
data class CreatedTransaction(
    val transactionId: TransactionId,
)
```

## 4. Application service responsibilities

`CreateIncome` must:

1. load Account by ID;
2. reject missing Account;
3. enforce account lifecycle/selector eligibility for a new user entry;
4. verify `amount.currency == account.currency`;
5. load Category;
6. require ACTIVE + selectable CategoryKind.INCOME;
7. call Phase-027 TransactionPolicy with `INCOME`;
8. generate TransactionId through injected `IdGenerator`;
9. obtain timestamps through injected clock;
10. create one POSTED TransactionRecord;
11. persist atomically;
12. return the ID only after commit.

Repository adapters do not duplicate business validation.

## 5. Eligibility nuance

For **new user entry**:

```text
account.lifecycle = ACTIVE
account.visibleInSelectors = true
category.lifecycle = ACTIVE
category.visibleInSelectors = true
```

`includeInTotals` does not determine whether the Account can receive a transaction.

Do not reject an account merely because it is `includeInTotals=false`.

## 6. Currency and amount

Money is exact minor-unit data from Phase 016.

Required:

```text
amount.minorUnits != 0
amount.currency == account.currency
```

No FX conversion inside income creation. A transaction is denominated in its Account currency.

Negative INCOME is a supported correction/deduction, not an EXPENSE conversion. `CreateIncome` must persist the signed entered amount and derive `accountDeltaMinor` with the Phase-027 INCOME rule. Add a specific persistence test for a negative INCOME against an INCOME category.

Cross-currency reporting happens elsewhere using Phase-017 facts.

## 7. Repository contract

Use one canonical repository:

```kotlin
interface TransactionRepository {
    suspend fun get(id: TransactionId): TransactionRecord?
    suspend fun insert(record: TransactionRecord)
    suspend fun update(record: TransactionRecord)
    suspend fun void(id: TransactionId, voidedAt: Instant)
}
```

Names may differ, but there must not be:

```text
IncomeRepository
ExpenseRepository
CardTransactionRepository
```

SQLDelight owns persistence translation only.

## 8. Atomicity

One income transaction is one SQLite write transaction.

If any future relation included in the command is added before commit, the transaction row and relation rows must commit or roll back together.

Failures after ID generation but before commit must not produce a phantom row.

## 9. SQL/query responsibilities

Add/verify:

```text
insertTransaction(...)
getTransactionById(...)
updateTransaction(...)  # if repository contract requires it now
voidTransaction(...)
```

No income-specific table/query set.

The balance engine does not need a callback. Its aggregate query sees the newly committed POSTED row naturally.

## 10. Files in scope

### Create

```text
CreateIncomeCommand
CreateIncome use case/service
TransactionRepository if not finalized in 027
SqlDelightTransactionRepository
focused application/integration tests
```

### Modify

- composition root;
- Transaction.sq query definitions;
- database integration fixtures.

### Do not modify

- Android UI;
- EXPENSE creation path;
- transfer pairing;
- account balance algebra;
- Category hierarchy;
- card/installment behavior.

## 11. Failure behavior

Return typed/domain-appropriate failures for at least:

```text
AccountNotFound
AccountNotEligible
CategoryNotFound
CategoryNotEligible
CategoryKindMismatch
CurrencyMismatch
InvalidAmount
PersistenceFailure
```

Do not convert validation failure into zero amount or default category/account.

## 12. Implementation sequence

1. Write application tests around fake repositories/clock/ID generator.
2. Implement CreateIncome orchestration.
3. Add canonical SQL insert/read query.
4. Wire SQLDelight repository.
5. Add real DB integration test proving balance impact.
6. Add rollback/failure test.
7. Wire composition root.
8. Run full Phase-016–028 financial regression suite.

## 13. Required tests

```text
create_income_persists_one_posted_row
income_uses_injected_transaction_id
income_uses_injected_clock
income_account_delta_equals_signed_entered_amount
income_immediately_increases_account_balance
inactive_account_rejected
hidden_account_rejected_for_new_entry
include_in_totals_false_account_still_allowed
expense_category_rejected
archived_income_category_rejected
hidden_income_category_rejected
currency_mismatch_rejected
zero_income_rejected
persistence_failure_leaves_no_row
```

## 14. Manual persisted-state proof

With synthetic Account/Category:

1. note starting raw balance;
2. create +₹1,000 equivalent income;
3. query transaction row;
4. verify kind=INCOME, status=POSTED, entered=1000, delta=1000;
5. query balance and verify exact +1000 change;
6. retry a validation-invalid command and verify row count/balance unchanged.

## 15. Compatibility and migration

No Money Manager import in this phase.

The physical nullable `category_id` migration seam remains, but CreateIncome itself never creates a row with null category.

## 16. Non-goals

- income editor UI;
- edit/delete UX;
- tags;
- description/payee;
- recurring income;
- analytics.

## 17. Completion checklist

- [ ] One canonical TransactionRepository exists.
- [ ] CreateIncome resolves Account/Category before writing.
- [ ] Phase-027 policy is the only delta derivation authority.
- [ ] Currency and selector eligibility are enforced.
- [ ] Persistence is atomic.
- [ ] Balance changes only after successful commit.
- [ ] No income-specific persistence table exists.
- [ ] All focused/integration tests are green.

## 18. Handoff to Phase 029

Phase 029 may build Android income entry against this application use case. Compose/ViewModel code must never construct TransactionRecord or calculate account deltas directly.

## 19. Consolidated M2 amendment — Cross-currency Income (2026-12-06)

Following Phase 035 (`Cross-Currency Transfer Facts`), `CreateIncomeCommand` was generalized to use `CategorizedAmountSpec` (`AccountCurrency`, `ForeignCurrencyAmounts`, `ForeignCurrencyByRate`). Canonical `TransactionRecord` accounting remains strictly in the owning account's currency (`currencyId`, `enteredMinorUnits`, `accountDeltaMinor`), while cross-currency income persists an owned one-to-one `TransactionExchangeFact` (`transaction_exchange_fact`, Schema v15) atomically via `TransactionRepository.insertWithExchangeFact` / `updateWithExchangeFact` / `getWithExchangeFact`. Negative income corrections remain signed `INCOME` across both currencies.
