# Phase 056 - Credit Card Expense Recognition Policy

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 055  
**Next:** Phase 057  
**Risk:** High  
**Runtime behavior change:** Card expense analytics can use transaction-time or lump-sum recognition  
**Schema/persistence change:** Yes - recognition policy on card profile/settings

## 1. Outcome

Introduce explicit credit-card expense recognition policy matching the observed Money Manager choice: recognize purchases at transaction time, or recognize the statement as a lump sum at payment/settlement time. This phase changes reporting classification only.

## 2. Why this phase exists here

The screenshot corpus exposes a card-expense display/recognition setting. Without a first-class policy, later analytics can double-count purchases and settlements.

## 3. Inherited state

Card purchases already exist as canonical EXPENSE rows and always affect liability immediately. Billing cycles are deterministic. No settlement exists yet.

## 4. Target state

```text
CardExpenseRecognitionPolicy
  TRANSACTION_TIME
  LUMP_SUM_AT_SETTLEMENT
```

Ledger truth is identical under both policies. A pure recognition service emits reporting facts/windows, not replacement transactions.

## 5. Files and symbols in scope

### Modify
- `CreditCardProfile`/settings persistence with recognition policy
- migration default to `TRANSACTION_TIME` unless README authority specifies another default

### Create
- `CardExpenseRecognitionPolicy.kt`
- `CardExpenseRecognitionService.kt` or equivalent pure application/domain policy
- tests

### Do not modify
- transaction amounts/deltas
- balance engine
- settlement rows (not yet present)

## 6. Detailed design

### Transaction-time mode
Each card purchase contributes expense on its purchase date/category. Settlement later contributes zero additional expense.

### Lump-sum mode
Individual card purchases remain ledger expenses but are excluded from the user-facing recognized-expense series for the relevant reporting surface; the settled statement amount is recognized on settlement/payment date. Category drilldown policy must be explicit later: do not invent category allocation in this phase.

### No double counting
For any closed statement, recognized expense under a selected policy must never include both all purchases and the settlement amount.

### Policy changes
Changing policy reprojects analytics; it does not mutate historical transactions.

## 7. Implementation sequence

1. Add enum/persisted profile field.
2. Add pure recognition decision API.
3. Test same ledger under both policies.
4. Add guard tests proving policy change leaves transaction rows/balances byte-for-byte semantically unchanged.
5. Defer UI setting to card settings phase.

## 8. Required tests and proof

Use a synthetic statement with three purchases. Prove transaction-time total equals sum purchases on purchase dates; lump-sum recognized amount is deferred; switching policy changes only projection; no balance changes; no duplicate expense.

## 9. Non-goals / do not pull forward

Do not implement settlement itself, category redistribution for lump-sum mode, budgets, installments or final analytics screens.

## 10. Completion checklist

- [ ] Recognition is an explicit typed policy.
- [ ] Ledger rows are policy-independent.
- [ ] Double counting is mechanically prevented.
- [ ] Policy changes are projection-only.
- [ ] Tests cover both modes on identical source transactions.

## 11. Handoff to Phase 057

Phase 057 may compute statement/bill totals using canonical purchases and this recognition policy, but must not persist duplicate purchase facts.
