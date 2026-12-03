# Phase 017 - Exact Exchange-Rate Facts

**Target release:** `v0.2.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 016 - Currency Model and Exact Money Representation  
**Next:** Phase 018 - Account Group Domain and Persistence  
**Risk:** High  
**Runtime behavior change:** Adds exact, dated currency-conversion facts and a shared conversion service; no UI  
**Schema/persistence change:** Yes - adds exchange-rate fact persistence

## 1. Outcome

Introduce an exact and auditable exchange-rate model with one fixed direction convention:

```text
1 base currency = rate quote currency
```

At phase end, any later cross-currency transfer can retain the exact fact used for conversion without consulting a mutable “current rate” later.

This phase owns exact rate representation, direction, persistence, deterministic selection and conversion arithmetic. It does not own user currency preferences, market-rate providers, transfer persistence or UI.

## 2. Inherited state

Phase 016 guarantees:

- stable `CurrencyId` / `CurrencyCode`;
- explicit decimal scale;
- canonical `MoneyAmount(minorUnits, currency)`;
- checked same-currency arithmetic;
- no floating-point canonical money.

## 3. Evidence anchor and deliberate divergence

Money Manager stores `CURRENCY.RATE` as SQLite `REAL`; the inspected backup includes an INR/USD rate value.

That source field is migration evidence only.

PFETL Household must **not** reproduce:

```text
Currency.rate: Double
```

A rate changes over time and is a fact about two currencies at an effective time/date. It is not intrinsic Currency metadata.

## 4. Exact decimal contract

Create one bounded exact decimal type for non-money ratios:

```kotlin
data class ExactDecimal(
    val unscaled: Long,
    val scale: Int,
)
```

B1 constraints:

- scale `0..12`;
- positive/negative values supported generally, but exchange rates require `> 0`;
- canonical normalization policy is explicit. Either preserve provided scale or strip trailing zeros deterministically, but tests must lock the choice;
- multiply/divide operations used by conversion are checked for overflow;
- no `Double`/`Float` conversion inside canonical financial paths.

Do not turn `ExactDecimal` into an arbitrary math library. Implement only operations required by FX.

## 5. Exchange-rate fact

```kotlin
@JvmInline
value class ExchangeRateId(val value: String)

enum class ExchangeRateSource {
    MANUAL,
    MIGRATED,
    SYSTEM,
}

data class ExchangeRateFact(
    val id: ExchangeRateId,
    val baseCurrencyId: CurrencyId,
    val quoteCurrencyId: CurrencyId,
    val effectiveDate: LocalDate,
    val rate: ExactDecimal,
    val source: ExchangeRateSource,
    val createdAt: Instant,
)
```

Invariants:

- base != quote;
- rate > 0;
- both currencies exist;
- fact is immutable after persistence except correction through an explicit replace/correct use case later if ever needed;
- source is provenance, never selection priority by accident.

## 6. Direction and inversion

Direction is never inferred from parameter order at random call sites.

For:

```text
base = USD
quote = INR
rate = 86.58475
```

meaning is exactly:

```text
1 USD = 86.58475 INR
```

If a consumer requests INR -> USD and only USD -> INR exists, inversion must be explicit:

```text
invert(fact, targetScale, roundingMode)
```

The returned conversion metadata records that an inverted fact was used. Never silently swap currencies and pretend the original fact had the opposite direction.

## 7. Rounding contract

Converting to target minor units can require rounding. Every conversion call supplies a bounded rounding mode from a closed enum, e.g.:

```text
HALF_UP
HALF_EVEN
DOWN
UP
```

Do not inherit JVM/Android default rounding implicitly.

Conversion result must return both money and provenance:

```kotlin
data class MoneyConversion(
    val source: MoneyAmount,
    val target: MoneyAmount,
    val rateFactId: ExchangeRateId,
    val rateDirection: RateDirection,
    val roundingMode: MoneyRoundingMode,
    val roundingDeltaMinor: Long,
)
```

`roundingDeltaMinor` may be zero. Later transfer persistence can retain enough information to reproduce the historical result.

## 8. Persistence schema

Conceptual SQLDelight table:

```sql
CREATE TABLE exchange_rate_fact (
    exchange_rate_id TEXT NOT NULL PRIMARY KEY,
    base_currency_id TEXT NOT NULL REFERENCES currency(currency_id) ON DELETE RESTRICT,
    quote_currency_id TEXT NOT NULL REFERENCES currency(currency_id) ON DELETE RESTRICT,
    effective_date TEXT NOT NULL,
    rate_unscaled INTEGER NOT NULL,
    rate_scale INTEGER NOT NULL CHECK(rate_scale BETWEEN 0 AND 12),
    source TEXT NOT NULL CHECK(source IN ('MANUAL','MIGRATED','SYSTEM')),
    created_at_epoch_ms INTEGER NOT NULL,
    CHECK(base_currency_id <> quote_currency_id)
);
```

Application/domain validation enforces `rate > 0`; if a robust SQLite CHECK can express this without duplicating decimal arithmetic unsafely, add it, otherwise test repository guard explicitly.

## 9. Query/index contract

Required queries:

```text
selectRateById(id)
selectLatestEligibleRate(base, quote, asOfDate)
selectRatesForPair(base, quote, fromDate, toDate)
insertRateFact(...)
```

Index:

```text
(base_currency_id, quote_currency_id, effective_date DESC, created_at_epoch_ms DESC)
```

Selection policy for “latest eligible” is deterministic:

```text
effective_date DESC,
created_at_epoch_ms DESC,
exchange_rate_id DESC
```

Do not enforce one fact per pair/date unless product requirements later demand it; multiple historical sources/corrections may be useful.

## 10. Application service

Create a shared `CurrencyConverter` with explicit APIs conceptually:

```text
convert(sourceMoney, targetCurrency, rateFact, targetScale, roundingMode)
convertWithLatestRate(sourceMoney, targetCurrencyId, asOfDate, roundingMode)
```

The second call may ask repository for a fact. It must return the selected fact/provenance, not only the target amount.

UI code must never perform `minorUnits * rate` itself.

## 11. Files and symbols in scope

### Create

- `ExactDecimal` and rate domain types;
- `ExchangeRateRepository` port;
- SQLDelight adapter;
- `ExchangeRate.sq`;
- monotonic migration;
- `CurrencyConverter`;
- exact arithmetic/repository/conversion tests.

### Modify

- currency composition root only;
- Phase-016 exact-money utilities only if a tested overflow helper is genuinely shared.

### Explicitly do not modify

- Account;
- TransactionRecord;
- transfer tables;
- currency preference/DataStore;
- Android screens;
- evidence database.

## 12. Implementation sequence

1. Freeze `ExactDecimal` bounds and normalization in pure tests.
2. Implement checked multiply/divide helpers needed for conversion.
3. Add `ExchangeRateFact` and direction invariants.
4. Add SQL schema, query ordering and index.
5. Add monotonic migration + fresh/migrated parity test.
6. Implement repository mapping.
7. Implement direct conversion with explicit rounding.
8. Implement latest-rate selection service.
9. Add inversion metadata and tests.
10. Inspect SQL query plan for pair/date selection.

## 13. Required tests

```text
rate_rejects_same_base_quote
rate_rejects_zero_or_negative
rate_round_trip_preserves_unscaled_and_scale
latest_rate_selection_deterministic
future_rate_not_selected_for_past_as_of
convert_exact_no_rounding_delta
convert_fractional_target_uses_requested_rounding
inverse_conversion_marks_inverted_direction
cross_currency_conversion_never_uses_double
conversion_overflow_fails_explicitly
archived_currency_history_still_allows_fact_read
currency_delete_restricted_while_rate_fact_exists
```

Include at least one INR/USD-style example with synthetic numbers, not personal data.

## 14. Manual proof

Persist synthetic USD->INR facts for two dates. Query with an as-of date between them and prove only the eligible earlier fact is selected. Convert a value requiring sub-minor-unit rounding and print/inspect:

```text
source minor units
selected rate ID
rate direction
rounding mode
target minor units
rounding delta
```

Repeat after inserting a newer future-dated rate and prove historical output does not change.

## 15. Non-goals

No online FX provider, scheduled refresh, “current rate” setting, transfer workflow, base-currency analytics, portfolio FX attribution or UI.

## 16. Completion checklist

- [ ] Rate is a separate immutable fact, not Currency metadata.
- [ ] Rate direction has one global meaning.
- [ ] Canonical FX arithmetic uses no floating point.
- [ ] Historical selection is deterministic by as-of date.
- [ ] Rounding is always explicit.
- [ ] Conversion returns provenance, not only money.
- [ ] Inversion cannot be silent.
- [ ] Query/index behavior is tested.
- [ ] Migration parity and repository tests pass.

## 17. Commit boundary

```text
feat(currency): add exact exchange-rate facts and conversion
```

## 18. Handoff to Phase 018

Phase 018 may assume money and FX facts are exact and auditable. It must introduce account grouping as organization only and must not encode asset/liability or card behavior in group taxonomy.
