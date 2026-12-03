# Phase 035 - Cross-Currency Transfer Facts

**Expected effort:** 2-3 hours  
**Previous:** Phase 034  
**Next:** Phase 036 - Transfer Entry Experience  
**Risk:** High - exact-money conversion  
**Runtime behavior change:** cross-currency transfer creation becomes supported  
**Schema/persistence change:** yes

## 1. Outcome

Support transfers between accounts with different currencies by retaining both exact entered amounts and an explicit exchange fact. Do not infer or recompute historical exchange facts later from mutable currency-rate tables.

## 2. Design principle

A cross-currency transfer is not required to have equal minor units. The invariant is that both legs belong to one pair and the conversion fact explains the relationship.

Conceptual extension:

```text
TransferExchangeFact
  transferPairId
  sourceAmount: MoneyAmount
  destinationAmount: MoneyAmount
  exactRate: ExchangeRate
  rateDirection: 1 source currency = rate destination currency
  roundingDelta / derivation metadata if needed
```

If the user enters both source and destination amounts, derive the exact rate for provenance. If the UX later chooses source amount + rate, derive destination with the project's explicit rounding rule. Never use `Double`.

## 3. Files in scope

### Create/modify
- transfer domain exchange-fact type;
- transfer schema/query migration for cross-currency facts;
- `TransferService` validation/construction;
- focused exact-arithmetic tests.

### Do not modify
- global `currency_rate` history as a substitute for transfer facts;
- analytics FX attribution;
- UI beyond data/state types strictly needed for Phase 036;
- card/investment FX semantics.

## 4. Persistence contract

Persist the cross-currency fact with the pair, either as explicit columns on `transfer_pair` or a tightly owned one-to-one table according to the existing schema conventions. Required persisted information must allow exact reconstruction without consulting current rates.

For same-currency pairs, no exchange fact is required and the Phase-033 equal-absolute-amount invariant remains.

## 5. Arithmetic and rounding

Use Phase-017 exact scaled exchange-rate representation. Conversion uses checked integer/decimal arithmetic with an explicit target-currency scale and one documented rounding mode. Any remainder/rounding result must be deterministic and testable.

Do not create a hidden balancing transaction merely because currencies differ. Account deltas are each expressed in their own account currency.

## 6. Service validation

Cross-currency command must provide enough information to establish both leg amounts and the exchange fact. Reject:
- zero/negative leg magnitude;
- source/destination currency equality with contradictory exchange fact;
- rate currency pair inconsistent with account currencies;
- non-positive rate;
- overflow;
- conversion result that cannot be represented in target minor units under the defined rule.

## 7. Implementation sequence

1. Define `TransferExchangeFact` in domain.
2. Extend schema/migration and pair mapper.
3. Add exact conversion helper reusing Phase-017 types, not a second FX utility.
4. Extend `CreateTransferCommand` with a discriminated same-currency/cross-currency amount specification rather than nullable-field soup.
5. Extend `TransferService` construction and repository persistence.
6. Add round-trip and migration tests.
7. Prove balances in each currency independently.

## 8. Tests

Required:
- same-currency behavior unchanged;
- INR -> USD and USD -> INR synthetic examples round deterministically;
- persisted pair reconstructs original source/destination amounts and exact rate;
- current/global rate changes do not change historical pair reconstruction;
- invalid rate direction/currency rejected;
- overflow rejected;
- target-minor-unit rounding follows one documented rule;
- no phantom balancing transaction created;
- migration preserves existing same-currency pairs.

## 9. Non-goals

No FX gain/loss analytics, no automatic online-rate lookup, no investment FX attribution, no UI rate picker beyond what Phase 036 needs.

## 10. Completion checklist

- [ ] Cross-currency transfers retain exact historical facts.
- [ ] No `Double`/`Float` enters canonical conversion.
- [ ] Same-currency invariants remain unchanged.
- [ ] Historical transfers never depend on mutable rate tables for reconstruction.
- [ ] Migration and exact-arithmetic tests pass.

## 11. Commit

`feat(transfers): add exact cross-currency transfer facts`

## 12. Handoff to Phase 036

Phase 036 may assume `TransferService` supports both same- and cross-currency commands and returns actionable typed validation failures. It may now build the Android transfer-entry experience without inventing financial rules.
