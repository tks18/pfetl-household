# Phase 030 — Expense Transaction Persistence

**Target release:** `v0.3.0`
**Expected effort:** 3–4 focused hours
**Previous:** Phase 029 — Income Entry Experience
**Next:** Phase 031 — Expense Rebate and Correction Semantics
**Risk:** High — second financial write path and liability compatibility
**Runtime behavior change:** Enables ordinary POSTED EXPENSE persistence
**Schema/persistence change:** No parallel schema; extends canonical transaction application/query path

## 1. Outcome

Add ordinary positive EXPENSE creation through the same TransactionRecord/Repository/Policy architecture proven by INCOME.

A normal expense must reduce the raw ledger balance by its entered amount regardless of whether the Account is an asset or a liability.

This phase exposes only positive expense creation. Phase 031 deliberately enables negative entered amounts as rebates/corrections.

## 2. Financial invariant

For ordinary expense:

```text
enteredAmountMinor > 0
accountDeltaMinor = checkedNegate(enteredAmountMinor)
```

Examples:

```text
Cash asset:
  entered +1000 -> delta -1000 -> cash decreases

Credit liability later:
  entered +1000 -> delta -1000
  raw liability balance becomes more negative
  outstanding becomes more positive
```

There is no `if liability then flip sign` branch.

## 3. Command contract

```kotlin
data class CreateExpenseCommand(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amount: MoneyAmount,
    val financialDate: LocalDate,
    val occurredAt: LocalDateTime?,
)
```

In Phase 030:

```text
amount.minorUnits > 0
```

Negative values are rejected by the use case until Phase 031 changes the allowed input domain.

## 4. Application orchestration

CreateExpense owns the same resolution sequence as CreateIncome:

1. Account exists;
2. Account is eligible for new entry;
3. amount currency equals Account currency;
4. Category exists;
5. Category is ACTIVE/selectable;
6. CategoryKind.EXPENSE;
7. TransactionPolicy derives delta;
8. injected ID/clock produce identity/audit time;
9. one POSTED TransactionRecord persists atomically.

Factor common helpers only when they preserve readable kind-specific intent.

Do not build `GenericCreateTransactionCommand<*>` or a map of string fields merely to remove a few lines.

## 5. Account eligibility

Do not make EXPENSE asset-only.

Phase 020 already permits future:

```text
ASSET + STANDARD
ASSET + DEBIT_CARD
LIABILITY + STANDARD
LIABILITY + CREDIT_CARD
```

Card profile-specific eligibility arrives later, but the canonical expense service must not encode an assumption that every expense account is an asset.

New-entry lifecycle/visibility rules still apply.

## 6. Repository and SQL

Use the same `TransactionRepository.insert()` and same table.

No:

```text
expense_transaction
ExpenseRepository
ExpenseBalanceUpdater
```

The existing balance query sees the committed POSTED delta.

## 7. Files in scope

### Create

```text
CreateExpenseCommand
CreateExpense use case/service
focused application tests
```

### Modify

- shared transaction application helper only if justified;
- composition root;
- test fixture builders.

### Do not modify

- SQL table shape unless a defect is discovered;
- Android expense editor (Phase 032);
- rebate allowance (Phase 031);
- income rules;
- transfer model;
- card profile.

## 8. Failure and atomicity

Same guarantees as income:

```text
validation failure -> no row
persistence failure -> no row
successful return -> row committed
balance changes only after commit
```

Do not swallow storage errors and report a successful expense.

## 9. Implementation sequence

1. Add positive-expense application tests.
2. Implement CreateExpense using canonical TransactionPolicy.
3. Share only proven common resolution code with income.
4. Add real DB integration tests.
5. Prove asset and liability fixtures receive the same negative delta rule.
6. Wire composition root.
7. Run balance/income regression tests.

## 10. Required tests

```text
create_expense_persists_one_posted_row
positive_expense_derives_negative_delta
expense_reduces_asset_raw_balance
expense_makes_liability_raw_balance_more_negative
expense_increases_liability_outstanding_projection
income_category_rejected
archived_expense_category_rejected
hidden_expense_category_rejected
inactive_or_hidden_account_rejected
include_in_totals_false_does_not_block_entry
currency_mismatch_rejected
negative_expense_rejected_in_phase_030_use_case
zero_expense_rejected
persistence_failure_leaves_balance_unchanged
```

## 11. Manual proof

Synthetic asset Account starting +5000:

```text
expense +1200
-> delta -1200
-> raw balance +3800
```

Synthetic liability Account starting 0:

```text
expense +1200
-> delta -1200
-> raw balance -1200
-> outstanding +1200
```

Verify one row in each case and no classification-specific delta logic.

## 12. Compatibility

This phase must leave the Phase-031 semantic extension possible without schema churn. `enteredAmountMinor` is already signed-capable `Long`; only application validation presently restricts it positive for CreateExpense.

## 13. Non-goals

- rebates;
- expense UI;
- transfer fee linking;
- card statement assignment;
- budget consumption;
- analytics.

## 14. Completion checklist

- [ ] Expense uses canonical table/repository.
- [ ] Positive entered amount derives negative delta.
- [ ] Asset and liability use identical delta rule.
- [ ] CategoryKind.EXPENSE is enforced.
- [ ] Negative input remains intentionally disabled until Phase 031.
- [ ] Balance integration tests pass.
- [ ] Income behavior is unchanged.

## 15. Handoff to Phase 031

Phase 031 may widen the CreateExpense input domain to signed non-zero amounts and define the exact meaning of negative EXPENSE. It must not introduce a new Refund/Rebate transaction kind.

## 16. Consolidated M2 amendment — Cross-currency Expense (2026-12-06)

Following Phase 035 (`Cross-Currency Transfer Facts`), `CreateExpenseCommand` was generalized to `CategorizedAmountSpec` (`AccountCurrency`, `ForeignCurrencyAmounts`, `ForeignCurrencyByRate`). Canonical `TransactionRecord` accounting remains strictly in the owning account's currency (`currencyId`, `enteredMinorUnits`, `accountDeltaMinor = checkedNegate(enteredMinorUnits)`), while cross-currency expenses (including negative rebates/corrections) persist an owned one-to-one `TransactionExchangeFact` (`transaction_exchange_fact`, Schema v15) atomically via `TransactionRepository.insertWithExchangeFact`.
