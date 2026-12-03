# Phase 058 - Credit Card Settlement Persistence

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 057  
**Next:** Phase 059  
**Risk:** Critical  
**Runtime behavior change:** Card bills can be paid without creating a second expense  
**Schema/persistence change:** Yes - settlement linkage/provenance

## 1. Outcome

Implement credit-card settlement as an atomic financial movement from a payment account to the credit-card liability, linked to the statement being paid. Settlement must reduce both cash/bank balance and card outstanding liability without creating another EXPENSE.

## 2. Why this phase exists here

This is the point most likely to create double counting if modeled casually. The settlement must reuse transfer mechanics while retaining card-specific statement linkage.

## 3. Inherited state

Phase 033-039 provides paired transfers; Phase 057 provides deterministic statement identity/amount due. Recognition policy exists but cannot alter ledger truth.

## 4. Target state

A `CreditCardSettlement` links one `CardStatementId` to one transfer aggregate (or equivalent paired movement) plus paid amount/date. Full payment is the first supported path; partial payment can be represented if cheap but must not compromise the phase.

## 5. Files and symbols in scope

### Create
- `CreditCardSettlement.kt`
- settlement repository/table or link table
- `SettleCreditCardStatement` application service
- focused DB/integration tests

### Reuse
- TransferPair persistence and exact cross-account movement

### Modify
- statement read model to project payment status

### Explicitly do not modify
- EXPENSE purchase rows
- recognition policy based on settlement except through read projection
- transaction editor

## 6. Detailed design

### Atomic transaction
Within one SQLite transaction: validate statement/payment account; create paired movement from payment account to card account; persist settlement link; commit. Failure anywhere rolls back all rows.

### Amount
Default settlement amount = current unpaid statement amount. Reject zero/negative. Overpayment is not silently accepted in V1 unless explicitly supported and tested.

### Idempotence
A statement cannot accidentally be fully settled twice. Use a unique constraint or service-level invariant backed by DB uniqueness for the supported full-payment path.

### Accounting
Settlement changes account balances only. It is never an EXPENSE. In transaction-time recognition mode it adds zero expense. In lump-sum mode the reporting layer may recognize the paid statement amount, but the persisted settlement still remains a transfer-like movement.

## 7. Implementation sequence

1. Add settlement identity/table/link.
2. Implement service by composing/reusing transfer write boundary, not duplicating transfer SQL.
3. Add uniqueness/idempotence guard.
4. Project PAID status into statement service.
5. Add rollback injection test.
6. Reconcile both account balances before/after settlement.

## 8. Required tests and proof

- payment account decreases exactly by settlement amount; card liability decreases exactly by same amount for same currency;
- no EXPENSE row is created by settlement;
- second full settlement rejected;
- injected failure leaves no transfer leg or settlement link;
- deleting/altering underlying purchase after settlement produces explicit statement recomputation behavior, not silent corruption;
- both recognition modes remain non-double-counting.

## 9. Non-goals / do not pull forward

Do not implement automatic scheduling, settlement UI, partial-payment strategy beyond what is safely represented, interest, late fees or statement import.

## 10. Completion checklist

- [ ] Settlement is transfer-like, never expense.
- [ ] Statement linkage is durable.
- [ ] Atomic rollback is proven.
- [ ] Duplicate full settlement is prevented.
- [ ] Account balances reconcile exactly.
- [ ] Recognition policy remains projection-only.

## 11. Handoff to Phase 059

Phase 059 may expose this service through a modern card statement/payment UX; it must not write financial rows directly from Compose.
