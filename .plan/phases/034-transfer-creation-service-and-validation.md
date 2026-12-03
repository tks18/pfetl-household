# Phase 034 - Transfer Creation Service and Validation

**Expected effort:** 2-3 hours  
**Previous:** Phase 033  
**Next:** Phase 035 - Cross-Currency Transfer Facts  
**Risk:** High  
**Runtime behavior change:** transfer creation becomes available to application code, not UI  
**Schema/persistence change:** none expected

## 1. Outcome

Add the application service that converts a validated same-currency transfer command into one `TransferPair` and two canonical transaction legs, using injected IDs/clock and the atomic repository from Phase 033.

## 2. Inherited state

Phase 033 guarantees the persistence representation and transaction boundary. Phase 034 owns orchestration and validation only.

## 3. Target command

Conceptual input:

```text
CreateTransferCommand
  sourceAccountId
  destinationAccountId
  amount: MoneyAmount
  financialDate
  optional localTime
  optional description/memo fields already canonical in TransactionRecord
```

For this phase, source and destination currencies must match. Cross-currency is Phase 035.

## 4. Files in scope

### Create
- `CreateTransferCommand.kt`
- `TransferService.kt` or `CreateTransfer.kt` consistent with the application naming established in earlier phases;
- focused service tests.

### Modify
- application composition root to wire `TransferRepository`, `AccountRepository`, `IdGenerator`, `HouseholdClock`.

### Do not modify
- SQL schema/queries unless Phase 033 exposed a proven defect;
- Android transfer screen;
- account balance formula;
- fees/cross-currency/edit/delete;
- analytics.

## 5. Validation policy

Before generating any IDs or writing:
- source exists and is eligible for financial activity;
- destination exists and is eligible;
- source != destination;
- neither account is archived for new activity;
- currencies are equal in this phase;
- amount currency equals both account currencies;
- amount magnitude is strictly positive;
- date is valid under existing date contract.

Do not silently absolute-value a negative amount. Reject it. Transfer direction is expressed by source/destination, not a signed user amount.

## 6. Construction policy

Generate:
- one `TransferPairId`;
- one out-leg `TransactionId`;
- one in-leg `TransactionId`.

Use one captured clock instant for creation metadata so the three records are observably one operation. The financial date remains the user-selected date.

```text
amount = +N
OUT entered = +N, delta = -N
IN  entered = +N, delta = +N
```

The service calls one aggregate repository operation. It must not call two generic transaction inserts.

## 7. Failure semantics

Validation failures return typed application failures and perform zero writes. Repository/database failures surface as actionable persistence failures; do not report success after a partial/unknown write.

A retry after a failed validation creates nothing. Duplicate-submit/idempotence for UI interaction is handled when the editor exists; do not invent a distributed idempotency framework here.

## 8. Implementation sequence

1. Define command and result/failure vocabulary using existing project result conventions.
2. Add account eligibility/currency validation using existing account read ports.
3. Build the pair/legs using injected IDs and clock.
4. Delegate one atomic write to `TransferRepository`.
5. Return the created pair identity/read model needed by later UI.
6. Add service tests before composition wiring.
7. Wire into `AndroidAppGraph` without adding navigation or screen.

## 9. Tests

Required:
- valid same-currency transfer creates exactly one pair/two legs;
- zero amount rejected;
- negative amount rejected;
- same account rejected;
- missing source/destination rejected;
- archived source/destination rejected for new activity;
- account-currency mismatch rejected;
- three generated IDs are distinct;
- one captured creation instant used consistently;
- repository failure propagates and no success result is returned;
- resulting account balances move by -N/+N and household net balance is unchanged.

## 10. Non-goals

No UI, cross-currency, fees, editing, deletion, transfer templates or scheduling.

## 11. Completion checklist

- [ ] Application code can create a same-currency transfer without knowing SQL.
- [ ] Validation is centralized and deterministic.
- [ ] Direction is source/destination, never negative input.
- [ ] Household net balance is unchanged by a same-currency transfer.
- [ ] No partial-write API is exposed to callers.

## 12. Commit

`feat(transfers): add validated transfer creation service`

## 13. Handoff to Phase 035

Phase 035 may assume same-currency transfer creation is complete and stable. It must extend the model with an explicit cross-currency exchange fact without weakening the same-currency invariant.
