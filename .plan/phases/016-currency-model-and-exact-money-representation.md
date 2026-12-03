# Phase 016 - Currency Model and Exact Money Representation

**Target release:** `v0.2.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 015 - SQLDelight Two-Database Platform Gate  
**Next:** Phase 017 - Exact Exchange-Rate Facts  
**Risk:** High  
**Runtime behavior change:** Introduces the canonical representation of currencies and money; no transaction workflow yet  
**Schema/persistence change:** Yes - first production financial table in `household.db`

## 1. Outcome

Replace the technology-probe-only household schema with the first real financial contract: **one canonical currency model and one exact money representation**.

At phase end, every later account, transaction, transfer, card, budget and analytics phase has one answer to:

```text
What identifies a currency?
How is an amount represented?
Where is decimal scale defined?
How is arithmetic checked?
How is persistence encoded?
```

This phase owns currency identity, currency metadata, decimal scale, exact minor-unit money, arithmetic invariants and persistence mapping. It does **not** own exchange rates, household base-currency preference, accounts, transactions or UI.

## 2. Why this phase exists here

Phase 015 proved:

- Android read/write SQLDelight;
- JVM/Windows read-only SQLDelight;
- two independent databases;
- FK enforcement;
- rollback behavior;
- monotonic migrations;
- representative BLOB storage.

Financial schema can therefore begin without mixing technology validation with domain design.

Currency precedes Account because every Account has exactly one denomination currency. Exchange rates follow in Phase 017 because a rate is meaningless until currency identity and decimal scale are stable.

## 3. Evidence anchors

The supplied Money Manager backup contains `CURRENCY` with fields including:

```text
uid
NAME
ISO
MAIN_ISO
RATE REAL
SYMBOL
IS_MAIN_CURRENCY
IS_SHOW
DECIMAL_POINT
```

The inspected backup contains INR and USD, both with `DECIMAL_POINT = 2`.

Source evidence informs migration, but **does not define the Household schema**. In particular:

- `RATE REAL` must not be copied into canonical currency;
- `MAIN_ISO` / `IS_MAIN_CURRENCY` are preference concepts deferred to their owning phase;
- source `uid` is migration provenance, not the canonical `CurrencyId`.

## 4. Canonical domain contracts

Use the existing Phase-002 primitives where they already satisfy this contract. Refine rather than duplicate.

```kotlin
@JvmInline
value class CurrencyId(val value: String)

@JvmInline
value class CurrencyCode(val value: String)

data class Currency(
    val id: CurrencyId,
    val code: CurrencyCode,
    val name: String,
    val symbol: String?,
    val decimalScale: Int,
    val symbolPosition: SymbolPosition,
    val lifecycle: CurrencyLifecycle,
    val sortOrder: Int,
)

data class MoneyAmount(
    val minorUnits: Long,
    val currency: CurrencyCode,
)
```

`CurrencyCode` is a stable normalized code used on value objects. `CurrencyId` is database identity. They are deliberately not interchangeable.

### 4.1 `CurrencyCode`

Rules:

- trim surrounding whitespace before validation;
- normalize to uppercase ASCII;
- non-blank;
- 3-letter ISO code is preferred for B1 currencies;
- do not embed display name or symbol;
- do not derive identity from locale.

### 4.2 Decimal scale

`Currency.decimalScale` is explicit and bounded to `0..6` for B1.

The scale belongs to Currency metadata, not `MoneyAmount`. `MoneyAmount(12345, INR)` becomes `123.45` only when interpreted with INR scale `2`.

### 4.3 `MoneyAmount`

Canonical money is:

```text
minorUnits: signed Long
currency: CurrencyCode
```

Forbidden canonical representations:

```text
Double
Float
SQLite REAL
locale-formatted decimal String
BigDecimal persisted as arbitrary text without bounded scale
```

`MoneyAmount` is immutable.

## 5. Arithmetic contract

Provide checked operations only:

```text
plus(other)
minus(other)
negate()
absoluteValue() where Long.MIN_VALUE is defended
compareTo(other)
```

Rules:

- add/subtract only same-currency amounts;
- overflow is explicit failure, never wraparound;
- `Long.MIN_VALUE` negation/absolute-value overflow is explicit;
- zero retains currency;
- no implicit FX conversion;
- no implicit decimal rounding.

Do not create generic numeric operator magic that can hide currency mismatch.

## 6. Persistence schema

Create `currency` in `household.db` through the next monotonic migration.

Conceptual SQLDelight schema:

```sql
CREATE TABLE currency (
    currency_id TEXT NOT NULL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    symbol TEXT,
    decimal_scale INTEGER NOT NULL CHECK(decimal_scale BETWEEN 0 AND 6),
    symbol_position TEXT NOT NULL CHECK(symbol_position IN ('BEFORE','AFTER')),
    lifecycle TEXT NOT NULL CHECK(lifecycle IN ('ACTIVE','ARCHIVED')),
    sort_order INTEGER NOT NULL,
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL
);
```

Do **not** add:

- exchange rate;
- main/base currency flag;
- source UID;
- locale;
- conversion preference.

Migration provenance belongs to migration-specific tables later, not this aggregate.

## 7. SQLDelight query contract

Create focused queries:

```text
selectCurrencyById(id)
selectCurrencyByCode(code)
selectActiveCurrenciesOrdered()
insertCurrency(...)
updateCurrencyMetadata(...)
archiveCurrency(id, updatedAt)
```

Ordering for `selectActiveCurrenciesOrdered`:

```text
sort_order ASC, code ASC, currency_id ASC
```

Do not create `select * + generic update map` APIs.

## 8. Repository/application boundary

Port:

```kotlin
interface CurrencyRepository {
    suspend fun get(id: CurrencyId): Currency?
    suspend fun getByCode(code: CurrencyCode): Currency?
    suspend fun listActive(): List<Currency>
    suspend fun insert(currency: Currency)
    suspend fun updateMetadata(currency: Currency)
    suspend fun archive(id: CurrencyId, updatedAt: Instant)
}
```

The repository maps SQLDelight-generated rows to domain objects. Generated database rows must not escape the data layer.

No `CurrencyService` abstraction is required unless validation cannot live cleanly in constructors/application use cases. Avoid service-for-service's-sake.

## 9. Formatting boundary

Shared domain owns exact numeric meaning, not Android typography.

Provide a deterministic formatting primitive only if already required by shared tests:

```text
minor units + decimalScale -> canonical decimal text
```

Locale grouping, symbol placement and Android visual styling remain presentation concerns from the established formatting foundation.

## 10. Files and symbols in scope

### Create

- shared currency domain file(s);
- `CurrencyRepository` port;
- SQLDelight currency repository;
- `Currency.sq`;
- next household migration;
- currency/money domain tests;
- SQLDelight repository/migration tests.

### Modify

- Phase-002 `CurrencyId`, `CurrencyCode`, `MoneyAmount` only where required to converge to one canonical definition;
- composition roots only enough to construct the repository for tests/future consumers.

### Explicitly do not modify

- account schema;
- transaction schema;
- exchange-rate persistence;
- settings/DataStore currency preferences;
- Android navigation/screens;
- `household_evidence.db`;
- Money Manager import code.

## 11. Implementation sequence

1. Re-open Phase-002 money types and remove any duplicate/ambiguous representation.
2. Freeze `CurrencyId`, `CurrencyCode`, `MoneyAmount` constructors/invariants in pure tests.
3. Add `Currency` + lifecycle/symbol-position enums.
4. Add checked same-currency arithmetic and overflow tests.
5. Add `Currency.sq` and explicit deterministic queries.
6. Add monotonic migration from Phase 015 schema; never rewrite historical migrations.
7. Implement SQLDelight mapper/repository.
8. Add fresh-schema versus migrated-schema parity test.
9. Inspect generated SQLDelight API to ensure no nullable mismatch leaks into domain.
10. Run shared/JVM/Android fast verification used by the repository.

## 12. Required automated tests

Domain:

```text
currency_code_normalizes_uppercase
currency_code_blank_rejected
currency_scale_below_zero_rejected
currency_scale_above_six_rejected
money_same_currency_add_exact
money_same_currency_subtract_exact
money_cross_currency_add_rejected
money_negate_long_min_rejected
money_overflow_add_rejected
zero_retains_currency
```

Persistence:

```text
currency_round_trip_preserves_identity_and_scale
duplicate_currency_code_rejected
active_currency_order_deterministic
archive_preserves_row_identity
fresh_schema_equals_migrated_schema_for_currency
```

Architecture:

```text
currency_domain_has_no_android_dependency
currency_domain_has_no_sqldelight_generated_type_dependency
canonical_money_uses_no_double_or_float
```

## 13. Manual proof

Using synthetic INR/USD data only:

1. insert two currencies;
2. query by ID and code;
3. inspect persisted minor-unit examples;
4. prove `12345` minor INR renders canonically as `123.45` with scale 2;
5. attempt duplicate code and invalid scale and observe explicit DB/domain rejection;
6. archive one currency and prove identity remains readable while `listActive` excludes it.

Do not import personal Money Manager rows in this phase.

## 14. Non-goals

No FX conversion, base-currency setting, accounts, opening balances, transactions, account totals, analytics or currency settings UI.

## 15. Completion checklist

- [ ] Exactly one `MoneyAmount` type exists in shared domain.
- [ ] Canonical money uses signed `Long` minor units.
- [ ] Currency scale is explicit and DB constrained.
- [ ] Same-currency arithmetic is exact and overflow-safe.
- [ ] Cross-currency arithmetic cannot happen implicitly.
- [ ] `currency` contains no exchange rate or preference fields.
- [ ] SQLDelight rows do not leak into domain/application APIs.
- [ ] Fresh/migrated schema parity passes.
- [ ] No `Double`/`Float` represents canonical money.
- [ ] Repository verification suite is green.

## 16. Commit boundary

Suggested semantic commit:

```text
feat(currency): establish exact money and currency persistence
```

Split migration/schema and domain only if repository convention benefits review; do not create one commit per file.

## 17. Handoff to Phase 017

Phase 017 may assume stable Currency IDs/codes/scales and exact MoneyAmount arithmetic. It must model exchange rate as a separate auditable fact and must not mutate Currency to hold a floating-point current rate.
