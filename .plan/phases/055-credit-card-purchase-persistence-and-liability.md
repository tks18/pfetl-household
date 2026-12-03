# Phase 055 - Credit Card Purchase Persistence and Liability

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 054  
**Next:** Phase 056  
**Risk:** High  
**Runtime behavior change:** EXPENSE can be posted to a credit-card account  
**Schema/persistence change:** Reuse canonical transaction schema

## 1. Outcome

Make an ordinary expense posted to a CREDIT_CARD account increase card liability while remaining the same canonical EXPENSE transaction kind used elsewhere.

## 2. Why this phase exists here

The card model must extend the canonical ledger, not create `card_transaction` as a second transaction universe. Settlement and recognition will depend on this invariant.

## 3. Inherited state

Phase 027 owns transaction sign semantics; Phase 030 owns expense persistence; Phase 053 identifies credit-card accounts; Phase 054 supplies billing-cycle membership.

## 4. Target state

A card purchase is one EXPENSE `TransactionRecord` whose account is the card. The balance engine interprets the liability account delta consistently. A typed query can retrieve purchases for a billing cycle without copying rows into a statement table.

## 5. Files and symbols in scope

### Modify
- expense creation validation to allow CREDIT_CARD accounts
- transaction queries for card + date range
- balance tests for liability accounts

### Create
- `CardPurchaseQuery`/read-model only if existing repository APIs cannot express cycle queries cleanly
- focused card-purchase tests

### Do not create
- `card_purchase` duplicate ledger table
- settlement rows
- statement snapshots
- recognition rows

## 6. Detailed design

### Ledger sign
Preserve the canonical EXPENSE transaction kind. The card account is a liability; its balance convention must remain the one established by Account classification. Do not flip transaction kind based on account type. Define tests in terms of observable liability/outstanding balance, not intuition about SQL signs.

### Cycle association
Statement membership is derived from transaction local date + `CardBillingCyclePolicy`. Do not persist mutable `statement_id` on every purchase unless later requirements prove it necessary.

### Editing
Moving an existing expense between bank and card accounts remains an expense edit and must recalculate both account balances atomically through the existing transaction service.

## 7. Implementation sequence

1. Extend account eligibility in expense service.
2. Add card-cycle purchase query.
3. Add liability balance tests.
4. Verify ordinary expense entry can select a card account through existing Account picker without a parallel editor.
5. Keep UI changes minimal; richer card presentation comes later.

## 8. Required tests and proof

- ₹100 card expense increases outstanding liability by exactly ₹100;
- deleting it reverses exactly;
- editing amount changes liability by delta only;
- moving bank expense to card reverses bank effect and creates card liability atomically;
- cycle query includes close-date boundary according to Phase 054;
- income/transfer/opening-balance semantics unchanged.

## 9. Non-goals / do not pull forward

Do not implement recognition timing, bill totals, settlement, auto-pay, rewards, credit limits or installments.

## 10. Completion checklist

- [ ] Card purchase reuses canonical EXPENSE.
- [ ] No duplicate card ledger exists.
- [ ] Liability balance behavior is proven.
- [ ] Billing-cycle query is deterministic.
- [ ] Existing expense editor remains the write surface.
- [ ] Regression suite remains green.

## 11. Handoff to Phase 056

Phase 056 may assume card purchases are canonical expenses and card outstanding liability is correct; it may change reporting recognition only, never ledger truth.
