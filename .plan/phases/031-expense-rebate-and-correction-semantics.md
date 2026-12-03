# Phase 031 — Expense Rebate and Correction Semantics

**Target release:** `v0.3.0`  
**Expected effort:** 3 focused hours  
**Previous:** Phase 030 — Expense Transaction Persistence  
**Next:** Phase 032 — Expense Entry Experience  
**Risk:** High — accounting classification semantics  
**Runtime behavior change:** Allows negative EXPENSE entered amounts as rebates/corrections  
**Schema/persistence change:** None

## 1. Outcome

Make rebates/corrections a first-class **EXPENSE semantic**, not a new transaction kind and not fake income.

A negative entered EXPENSE reduces net spending while creating the opposite account delta of an ordinary expense.

## 2. Canonical equation

For every non-zero EXPENSE:

```text
accountDeltaMinor = checkedNegate(enteredAmountMinor)
```

Therefore:

```text
ordinary expense:
entered +1000 -> delta -1000

rebate/correction:
entered -250 -> delta +250
```

This equation is the authority. UI labels such as “rebate” do not alter persisted kind.

## 3. Why not REFUND or INCOME

A rebate belongs to the expense category that it corrects/reduces.

Persisting it as INCOME would distort:

- income totals;
- expense category history;
- budget consumption;
- later trends;
- financial interpretation.

Therefore:

```text
kind = EXPENSE
category.kind = EXPENSE
entered amount may be negative
```

## 4. Account behavior examples

### Asset account

```text
Purchase +1000 -> delta -1000
Rebate   -250 -> delta +250
Net raw balance effect = -750
Net expense entered = +750
```

### Liability/card account later

```text
Purchase +1000 -> delta -1000 -> outstanding +1000
Rebate   -250 -> delta +250  -> outstanding  +750
```

No card-specific refund kind is required.

## 5. Application change

Widen `CreateExpense` validation:

Before:

```text
entered > 0
```

After:

```text
entered != 0
```

All other rules remain:

- Account eligibility;
- Account currency match;
- EXPENSE category requirement;
- POSTED lifecycle;
- exact checked arithmetic.

## 6. No original-transaction linkage required in B1

A rebate may exceed a previous purchase and may not have a one-to-one original transaction in the user's evidence.

Do not require:

```text
originalTransactionId
refundOfId
maximum rebate <= prior expense
```

If a future workflow adds explicit linkage, it is provenance, not a prerequisite for correct signed expense accounting.

## 7. Analytics contract established now

Later expense aggregation must use the signed entered expense amount, not `abs()`:

```text
netExpense = SUM(enteredAmountMinor) for POSTED EXPENSE
```

Because rebates are negative, they naturally reduce spending.

Budget progress must inherit the same rule.

Account balances continue to use `accountDeltaMinor` instead.

This is an important separation:

```text
expense analytics -> enteredAmountMinor
account balance    -> accountDeltaMinor
```

## 8. Files in scope

### Modify

- CreateExpense input validation;
- TransactionPolicy tests if negative EXPENSE was only latent in Phase 027;
- expense application/integration tests;
- shared amount validation messages if needed.

### Do not modify

- TransactionKind enum;
- CategoryKind;
- Account balance engine;
- income path;
- Android expense editor until Phase 032;
- analytics implementation.

## 9. Overflow behavior

`Long.MIN_VALUE` cannot be safely negated.

Required behavior:

```text
enteredAmountMinor == Long.MIN_VALUE
-> validation/domain failure
-> no row persisted
```

Do not coerce or saturate.

## 10. Implementation sequence

1. Add failing negative-expense application test.
2. Widen amount validation to non-zero.
3. Ensure TransactionPolicy checked-negation path is used.
4. Add asset and liability rebate integration tests.
5. Add net-expense arithmetic tests using signed entered values.
6. Run all income/expense/balance regressions.

## 11. Required tests

```text
negative_expense_persists_as_expense
negative_expense_keeps_expense_category
negative_expense_derives_positive_delta
negative_expense_increases_asset_balance
negative_expense_reduces_liability_outstanding
positive_100_plus_negative_25_nets_to_75_expense
rebate_larger_than_prior_expense_is_not_rejected_by_fake_link_rule
zero_expense_still_rejected
long_min_value_rejected
negative_expense_does_not_create_income_row
```

## 12. Manual proof

Persist:

```text
EXPENSE +100.00
EXPENSE -25.00
```

for the same asset/category.

Prove:

```text
account delta total = -75.00
signed expense total = +75.00
income rows created = 0
```

Repeat with liability fixture and prove outstanding changes from 100.00 to 75.00.

## 13. Non-goals

- linked refund workflow;
- merchant refund matching;
- chargeback state machine;
- tax treatment;
- UI implementation;
- automatic sign inference from description.

## 14. Completion checklist

- [ ] Negative non-zero EXPENSE is accepted.
- [ ] Kind remains EXPENSE.
- [ ] Category remains EXPENSE.
- [ ] Delta is exact checked negation.
- [ ] Asset/liability behavior reconciles with Batch 03 v2.
- [ ] Analytics/budget signed-amount contract is documented.
- [ ] No REFUND/REBATE enum was added.
- [ ] Full regression suite is green.

## 15. Handoff to Phase 032

Phase 032 may expose negative expense entry clearly in Android. The UI must show the meaning to the user but must not translate it into INCOME or a different persisted kind.
