# Phase 017 - Exact Exchange-Rate Facts

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 016  
**Next:** Phase 018 - Account Group Domain and Persistence  
**Risk:** High  
**Runtime behavior change:** Adds exact conversion facts and conversion service; no UI  
**Schema/persistence change:** Yes - currency_rate table

## 1. Outcome

Introduce an exact, auditable exchange-rate fact model so cross-currency operations can state **which rate was used, between which currencies, for which effective date, and with what exact decimal value**.

## 2. Inherited state

Phase 016 provides stable Currency records and exact `MoneyAmount`. No exchange-rate persistence exists.

## 3. Design decision

A rate is a fact, not a mutable property of Currency. Do not reproduce Money Manager's `CURRENCY.RATE REAL` design.

Canonical representation:

```text
ExchangeRateFact
  rateId
  baseCurrencyId
  quoteCurrencyId
  effectiveDate
  rate: ExactDecimal(unscaled: Long, scale: Int)
  source: MANUAL | MIGRATED | SYSTEM
  createdAt
```

Meaning is fixed: `1 base = rate quote`. Never infer direction from field names at call sites.

`ExactDecimal` is not `MoneyAmount`; it is dimensionless exact decimal arithmetic with bounded scale. Conversion must specify rounding policy when target minor units cannot represent the exact result.

## 4. Persistence

Create `currency_rate` with FKs to `currency`, positive rate constraint, `base != quote`, exact `rate_unscaled` + `rate_scale`, effective date and source. Add an index for `(base_currency_id, quote_currency_id, effective_date DESC)`.

Do not enforce one global rate per date if future source provenance may require multiple facts; instead define repository selection policy explicitly. B1 manual/current selection may choose the latest eligible fact deterministically.

## 5. Application contract

Create `CurrencyConverter` / `ExchangeRateService` that:
- never searches inverse direction silently without recording inversion;
- can invert a fact exactly only within bounded precision policy;
- converts `MoneyAmount` using explicit target currency and rounding mode;
- returns conversion metadata so later transfers can persist the exact fact used.

Do not let UI code multiply minor units by rate.

## 6. Files in scope

Create currency-domain exact decimal/rate types, repository port, SQLDelight repository, `CurrencyRate.sq`, migration and focused tests. Modify currency composition only. Do not touch accounts/transactions/settings UI.

## 7. Implementation sequence

1. Define `ExactDecimal` invariants and checked operations needed for rates.
2. Define `ExchangeRateFact` semantics and direction tests.
3. Add SQL schema/indexes/migration.
4. Implement repository selection by effective date.
5. Implement converter with explicit rounding.
6. Add inversion and round-trip tests with synthetic currencies of different scales.
7. Verify no floating-point arithmetic enters canonical conversion.

## 8. Tests

- positive rate accepted; zero/negative rejected;
- base=quote rejected as a stored external rate fact;
- exact decimal serialization stable;
- latest rate on/before effective date selected deterministically;
- direction is correct (`1 base = x quote`);
- inversion produces bounded exact result or explicit precision failure;
- conversion to target minor units uses requested rounding policy;
- conversion metadata identifies fact/direction used;
- DB FK prevents unknown currency IDs;
- migration/fresh schema parity.

## 9. Non-goals

No online FX provider, rate refresh job, UI editor, historical market-data engine, transfer implementation or Money Manager rate import.

## 10. Completion checklist

- [ ] Rates are exact scaled decimals, never binary floats.
- [ ] Direction semantics are unambiguous and tested.
- [ ] Conversion returns provenance of the rate fact used.
- [ ] Persistence/indexes support effective-date lookup.
- [ ] No account/transaction code changed.
- [ ] Focused tests + `verifyFast` pass.

## 11. Handoff to Phase 018

Account groups may now reference no currency information themselves; Phase 018 should model grouping/ordering/behavior taxonomy only. Phase 019 will attach a CurrencyId to each Account.
