# Phase 057 - Credit Card Statement and Bill Computation

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 056  
**Next:** Phase 058  
**Risk:** High  
**Runtime behavior change:** Card statement summaries become queryable  
**Schema/persistence change:** None

## 1. Outcome

Build a deterministic read model for a credit-card statement: cycle boundaries, purchases, rebates/corrections, total activity, amount due, payment status placeholder and due date. The statement is derived from ledger truth, not a second mutable accounting store.

## 2. Why this phase exists here

Settlement needs an exact amount and statement identity to pay. The UI also needs a trustworthy statement summary before a payment action is exposed.

## 3. Inherited state

Phases 054-056 provide cycle boundaries, card purchases and recognition policy. No settlement records exist yet.

## 4. Target state

`CreditCardStatement` is a read model identified by `(cardAccountId, closingDate)` or a typed `CardStatementId` deterministically derived from those facts. It contains cycle dates and exact totals. It is recomputable from transactions.

## 5. Files and symbols in scope

### Create
- `CreditCardStatement.kt` read model
- `CreditCardStatementService.kt`
- SQLDelight queries optimized for card/date range if needed
- statement computation tests

### Modify
- repository read ports only; no write ports

### Do not create
- mutable statement balance column
- copied statement purchase rows
- payment transaction

## 6. Detailed design

### Amount due
Start from card ledger activity belonging to the cycle. Include expense rebates/corrections according to canonical sign semantics. Exclude unrelated transfers and opening balance unless product semantics explicitly require an existing balance to be due; if opening balance is needed, model it deliberately in tests rather than accidentally through SUM(*).

### Identity
A statement identity must remain stable when recomputed. Do not use random UUID each query.

### Read model
Expose purchase count, gross purchases, rebates/credits, net statement activity, due date and recognition-mode metadata needed by UI. Payment status remains UNPAID/PARTIAL/PAID only after Phase 058 introduces settlements.

## 7. Implementation sequence

1. Define statement identity/read model.
2. Add range queries.
3. Implement pure computation.
4. Test rebates and boundary dates.
5. Benchmark query on synthetic multi-year card history if necessary; avoid premature caching.

## 8. Required tests and proof

- empty cycle returns zero statement cleanly;
- purchases on close date included; next-day excluded;
- negative expense rebate reduces amount due;
- recomputation returns same statement ID/totals;
- recognition policy metadata does not change liability total;
- no writes occur while reading statements.

## 9. Non-goals / do not pull forward

Do not persist statement snapshots, implement settlement, minimum due/interest/fees, rewards or bank statement import.

## 10. Completion checklist

- [ ] Statement is derived and deterministic.
- [ ] Boundary dates match Phase 054.
- [ ] Rebates/corrections reconcile.
- [ ] Statement identity is stable.
- [ ] No duplicate accounting state was introduced.

## 11. Handoff to Phase 058

Phase 058 may settle a deterministic statement against a payment account and then project payment status back onto this read model.
