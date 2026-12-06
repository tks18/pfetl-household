# Phase 137 - Canonical Data Export Model

**Target release:** `v0.10.0`
**Expected effort:** 5-7 focused hours
**Previous:** Phase 136 - Theme System, Light, Dark and Dynamic Color
**Next:** Phase 138 - Android Share and File Export Experience
**Risk:** High interoperability contract

## 1. Outcome
Define a deterministic, versioned, format-independent export snapshot of portable PFETL Household data. CSV/XLSX/share layers must consume this model rather than querying domain tables independently.

## 2. Export is not backup
State this permanently:

```text
Snapshot/backup
→ recovery fidelity
→ includes both canonical databases according to backup milestone

Structured export
→ interoperability / inspection
→ normalized household records
→ excludes retained Evidence BLOB payloads
```

Users must not be told that Excel export replaces snapshot backup.

## 3. Export contract version
Create a semantic `HouseholdExportSchemaVersion`, starting at the planned B1 value. The version identifies the logical exported record contract, independent of XLSX library or file naming.

## 4. Export manifest
Every structured export contains manifest metadata such as:

```text
schemaVersion
createdAt
appVersion
householdFormatVersion
recordCounts by entity
currency-role/main settings summary
```

Do not include private device identifiers or secrets.

## 5. Entity coverage
The canonical export must enumerate the portable household universe intentionally. At minimum evaluate/include:

- Currencies;
- ExchangeRateFacts needed by exported state if part of portable household truth;
- AccountGroups;
- Accounts and specialized profile fields;
- Categories;
- Tags;
- Transactions;
- TransactionExchangeFacts (1:1 cross-currency Income/Expense FX provenance);
- TransactionTags;
- TransferPairs and transfer-specific facts;
- Budgets and overrides;
- automation rules/occurrence definitions according to importability boundary;
- Daily Notes;
- HouseholdSettings;
- templates/installment plans if required for round-trip portable state.

The implementation must produce an explicit coverage matrix rather than relying on "all tables except...".

## 6. Evidence export boundary
M9 structured export does not embed `household_evidence.db` BLOB chunks. Evidence may be represented only through safe metadata/link references if the import contract can handle that honestly. Do not export unusable pseudo-links to bytes that are not present.

If evidence metadata cannot round-trip without payloads in B1, omit it and state that snapshot is required for evidence recovery.

## 7. Identity preservation
Export canonical UUID/string IDs exactly. Import later must be able to reconstruct graph relationships without inventing new IDs.

## 8. Money representation
Every money record uses:

```text
minorUnits: signed 64-bit integer
currencyId/code: explicit
```

Never export financial amounts as binary floating point as the canonical value.

Human-friendly decimal rendering may be an additional presentation column in XLSX, but import authority remains exact integer + currency.

## 9. Exact decimal/rate representation
Exchange rates use their exact unscaled/scale representation or another lossless textual decimal form proven to round-trip.

## 10. Date/time representation
Use ISO-8601 textual forms for LocalDate/Instant/local-time provenance. Do not use Excel serial dates in the canonical model.

## 11. Enum representation
Export stable contract tokens for enums. Document them in schema metadata/tests. Do not use localized UI labels as machine values.

## 12. Nullable semantics
Distinguish null/absent from empty string and zero. Format adapters must preserve this distinction.

## 13. Ordering
Export records in deterministic order per entity, typically stable sort by domain key or canonical chronology. Two exports of unchanged data at the same logical snapshot should have stable record ordering.

## 14. Read consistency
Build one logically consistent read snapshot. Do not allow transactions from time T1 and Account settings from time T2 to leak into one export because independent flows were collected asynchronously.

Use one database read transaction/snapshot boundary where supported.

## 15. Export snapshot type
Create typed records separate from mutable domain aggregates, e.g.:

```kotlin
data class HouseholdExportBundle(
    val manifest: ExportManifest,
    val currencies: List<ExportCurrency>,
    ...
)
```

Do not expose SQLDelight generated row types to format adapters.

## 16. Export service
Application service:

```text
CreateHouseholdExportBundle
→ open consistent read boundary
→ query each explicit export repository projection
→ validate graph completeness
→ return immutable bundle/streamable sections
```

For very large histories, prefer sequence/stream section APIs rather than holding every row in memory if current architecture permits.

## 17. Graph integrity before output
Before a format adapter writes bytes, verify at least:

- referenced Accounts/Categories/Currencies exist or are represented through explicit historical unresolved semantics;
- transfer pair legs resolve;
- tag join references resolve;
- settings currency roles resolve;
- IDs are unique within entity collection.

Export should fail with a typed integrity report rather than silently dropping broken rows.

## 18. Privacy contract
Do not include:

- PIN/biometric/Keystore material;
- DataStore device preferences unless a future user-selected settings export is explicitly designed;
- tokens/provider credentials;
- private logs;
- temp-file paths.

## 19. Files/symbols
Expected:

```text
shared/.../export/domain/HouseholdExportBundle.kt
shared/.../export/domain/ExportSchemaVersion.kt
shared/.../export/application/CreateHouseholdExportBundle.kt
shared/.../export/application/ExportIntegrityValidator.kt
shared/.../export/data/... projections
```

## 20. Tests
Create a representative canonical household fixture and prove:

- every intended entity appears exactly once;
- identities/foreign keys preserved;
- money exact;
- rates exact;
- dates exact;
- nulls preserved;
- deterministic ordering;
- no evidence BLOB/secret/device preference leakage;
- broken graph produces typed failure;
- unchanged DB produces semantically equivalent bundles.

## 21. Performance proof
Use a large transaction corpus and measure peak memory. If bundle materialization is too large, switch to section streaming before Phase 138/139 depend on the API.

## 22. Non-goals
No XLSX library here, no SAF share flow, no arbitrary spreadsheet schema, no snapshot encryption, no evidence archive packaging.

## 23. Completion checklist
- [ ] explicit export coverage matrix exists;
- [ ] schema version and manifest are typed;
- [ ] money/rates/dates/enums are lossless;
- [ ] read consistency and graph validation are proven;
- [ ] secrets/evidence bytes/device prefs are excluded by contract;
- [ ] large-fixture memory test passes.

## 24. Handoff to Phase 138
Phase 138 may serialize/share the canonical bundle through Android-facing file formats, but it cannot query household tables directly or invent an alternate export schema.
