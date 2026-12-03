# Phase 016 - Currency Model and Exact Money Representation

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 015  
**Next:** Phase 017 - Exact Exchange-Rate Facts  
**Risk:** High  
**Runtime behavior change:** Introduces canonical currency and money semantics; no user-facing finance workflow yet  
**Schema/persistence change:** Yes - first real household.db domain table

## 1. Outcome

Replace the platform-probe-only household database with the first real financial contract: canonical currencies and exact monetary values. At phase end, every future financial feature has one unambiguous answer to “what is an amount?” and “how many decimal places does this currency use?”.

This phase owns **currency identity, decimal scale, exact minor-unit money and formatting semantics**. It does not own exchange rates, accounts, transactions or currency settings UI.

## 2. Why this follows Phase 015

Phase 015 proved SQLDelight, migrations, Android read/write, JVM read-only and BLOB viability. Financial schema can now begin without betting the domain on an unproven persistence stack.

Money must precede accounts because every account is denominated in one currency. Exchange rates follow in Phase 017 because a rate is meaningless until both currencies and their scales are stable.

## 3. Inherited state

Phase 015 guarantees two independent databases, migration verification, foreign-key enforcement, transactional rollback and working Android/JVM drivers. Probe tables may exist only as documented technology scaffolding.

The shared foundation already contains `CurrencyCode` and `MoneyAmount` from Phase 002. This phase is allowed to refine them if persistence reveals a real mismatch, but must not create a second money type.

## 4. Forensic/source anchors

The supplied Money Manager schema has a `CURRENCY` table with `uid`, `ISO`, `SYMBOL`, `DECIMAL_POINT`, `RATE`, `IS_MAIN_CURRENCY` and visibility/lifecycle metadata. The later backup contains two currencies and both use two decimal points.

Important: Money Manager stores `RATE` as SQLite `REAL`. PFETL Household must **not** copy binary floating-point rate storage. Source rate representation is migration provenance only.

## 5. Target domain contract

Canonical concepts:

```text
CurrencyCode      ISO-like uppercase code used by MoneyAmount
CurrencyId        stable UUID identity of configured currency record
Currency          id + code + display metadata + decimalScale + lifecycle
MoneyAmount       minorUnits: Long + currency: CurrencyCode
```

Rules:
- `CurrencyCode` is normalized uppercase ASCII and non-blank;
- decimal scale is explicit and constrained to a sane supported range, initially 0..6;
- `MoneyAmount` never stores decimal text or floating point internally;
- arithmetic requires equal currency unless an explicit exchange operation is invoked later;
- addition/subtraction/negation use checked `Long` arithmetic and fail on overflow;
- zero retains its currency;
- formatting derives decimal placement from Currency, never from device locale guesses alone.

## 6. Persistence design

Create the real `currency` table in `household.db`:

```text
currency_id       TEXT PRIMARY KEY
code              TEXT NOT NULL UNIQUE
name              TEXT NOT NULL
symbol            TEXT NULL
decimal_scale     INTEGER NOT NULL
symbol_position   TEXT NOT NULL
is_active         INTEGER NOT NULL
sort_order        INTEGER NOT NULL
created_at        TEXT NOT NULL
updated_at        TEXT NOT NULL
```

Use CHECK constraints for `decimal_scale`, boolean fields and symbol position. Do not add main/sub currency flags here; Phase 134 owns household currency preferences. Do not add exchange rate columns; Phase 017 owns rate facts.

Retire the household platform probe only through a monotonic migration if it was placed in the production schema. Never rewrite Phase 015 migration history.

## 7. Files and symbols in scope

### Create
- `shared/.../feature/currency/domain/Currency.kt`
- `shared/.../feature/currency/application/port/CurrencyRepository.kt`
- `shared/.../feature/currency/data/SqlDelightCurrencyRepository.kt`
- `shared/src/commonMain/sqldelight/household/Currency.sq`
- next monotonic household `.sqm` migration
- focused currency/money tests

### Modify
- Phase-002 `CurrencyCode` / `MoneyAmount` only if required to enforce this contract;
- `AndroidAppGraph` and `DesktopAppGraph` only enough to expose the currency read repository where needed for tests.

### Do not modify
- account schema;
- transaction schema;
- exchange-rate model;
- settings/preferences;
- Android navigation/screens;
- evidence database.

## 8. Repository API design

Repository operations should remain small:

```text
get(CurrencyId)
getByCode(CurrencyCode)
listActive()
insert(Currency)
updateMetadata(...)
```

Do not add generic CRUD or `Map<String, Any?>`. The repository maps SQLDelight rows into domain `Currency` and never leaks generated row types.

## 9. Implementation sequence

1. Re-open Phase-002 money types and remove any ambiguity discovered by persistence.
2. Add Currency domain object and validation tests first.
3. Add `Currency.sq` with constraints and deterministic ordering query.
4. Add monotonic migration from Phase 015 schema.
5. Implement SQLDelight mapper/repository.
6. Add exact arithmetic tests including overflow and currency mismatch.
7. Add persistence round-trip and migration tests.
8. Run `verifyFast` and migration verification.

## 10. Tests

Required cases:
- `INR`/`USD`-style codes normalize and round-trip;
- blank/invalid code rejected;
- decimal scale outside supported range rejected;
- duplicate code rejected by DB;
- `MoneyAmount(12345, INR)` represents 123.45 when scale=2;
- negative and zero amounts retain currency;
- same-currency add/subtract exact;
- cross-currency arithmetic rejected;
- overflow raises explicit failure;
- fresh latest schema equals migrated schema logically;
- active currency ordering deterministic.

## 11. Compatibility and migration posture

No Money Manager data is imported in this phase. The schema is designed so Phase 175 can map source currency UID/code/scale while preserving source UID separately in migration provenance.

## 12. Non-goals

Do not implement exchange rates, main/sub currency selection, locale preference, account balances, transaction formatting UI, or Money Manager migration.

## 13. Completion checklist

- [ ] One canonical `MoneyAmount` representation exists and uses integer minor units.
- [ ] Currency persistence is the first real `household.db` domain schema.
- [ ] No `Double`/`Float` is used for canonical money.
- [ ] DB constraints enforce code uniqueness and scale bounds.
- [ ] Probe retirement, if needed, is migration-safe.
- [ ] Focused domain/DB/migration tests pass.
- [ ] `verifyFast` passes.

## 14. Handoff to Phase 017

Phase 017 may assume canonical currencies have stable IDs/codes/scales and exact `MoneyAmount` arithmetic exists. It must add explicit exchange-rate facts without changing currency identity or introducing floating-point money.
