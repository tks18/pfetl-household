# Phase 140 - Structured Excel Import Parser and Validation

**Target release:** `v0.10.0`
**Expected effort:** 7-9 focused hours
**Previous:** Phase 139 - Excel Export
**Next:** Phase 141 - Structured Excel Import Dry-Run and Commit UX
**Risk:** High data-integrity boundary

## 1. Outcome
Parse a PFETL Household structured XLSX into a fully typed, non-persistent import candidate and reject malformed, malicious, incompatible or financially invalid workbooks before any live database mutation is possible.

## 2. Import scope
B1 imports only the PFETL-owned workbook schema emitted by Phase 139. It is not a generic Money Manager/Excel ingestion engine.

## 3. Trust boundary
Treat every workbook as hostile input even when it was previously exported by this app. Parser must enforce size, structure, type and graph limits.

## 4. Pipeline
Canonical order:

```text
open workbook container safely
→ validate ZIP/container limits
→ inspect relationships/features
→ read Manifest
→ validate schema version
→ validate required sheet set
→ validate headers
→ parse typed scalar rows
→ validate per-entity invariants
→ validate graph/foreign keys
→ validate financial invariants
→ compare against current household state
→ produce ImportDryRun candidate/report
```

No live write appears in this pipeline.

## 5. ZIP-bomb protections
Before fully parsing:

- cap compressed/uncompressed size ratio;
- cap total uncompressed bytes;
- cap entry count;
- cap individual XML/shared-string sizes;
- reject path traversal entry names;
- reject unexpectedly nested archive behavior if parser exposes it.

Limits should be generous enough for valid large household exports and covered by tests.

## 6. Unsupported workbook features
Reject or safely ignore according to explicit policy:

- macros/VBA;
- external workbook links/relationships;
- embedded OLE objects;
- unsupported custom XML that changes canonical data;
- formulas in canonical financial/identity cells.

Canonical import uses values, not executable workbook logic.

## 7. Manifest validation
Manifest must provide supported schema version and expected sheet/count metadata. Missing/duplicate Manifest is fatal.

Future schema version:

```text
unsupported newer version
→ hard stop with clear message
```

Do not guess.

## 8. Required/optional sheets
Maintain an explicit schema descriptor defining required sheets for each supported version. Unknown extra sheets may be ignored with warning only if they cannot affect canonical import.

## 9. Header validation
Each canonical sheet requires exact machine headers. Detect:

- missing header;
- duplicate header;
- renamed header;
- unexpected canonical-breaking column.

Optional additive columns may be handled only through schema-version rules.

## 10. Scalar parsing
Parse into typed values with row/column location errors:

```text
UUID/typed ID
Long minor units
Int scale/version/sort
Boolean closed tokens
LocalDate/Instant ISO
Enum token
nullable text
```

No locale-dependent number/date parsing.

## 11. Cell type discipline
If `amount_minor_units` contains floating cell type or scientific notation that cannot be proven exact, reject. Do not coerce `1.2E+15` into a guessed Long.

## 12. Formula discipline
If a canonical identity/financial field is a formula cell, reject even if cached value exists. User text fields may contain literal leading `=` only when stored as text by the workbook.

## 13. Per-entity validation
Validate inherited rules, including:

- unique IDs;
- valid Currency scales;
- Account behavior/classification compatibility;
- immutable kind semantics;
- Category hierarchy/kind constraints;
- Transaction kind/sign/category/currency rules;
- Transfer pair structure;
- Budget/automation contract rules;
- HouseholdSettings role invariants.

Reuse domain validators rather than reimplementing equations in the importer.

## 14. Graph validation
After parsing all sheets, resolve references in memory/staged structures:

- Account.group/currency;
- Transaction.account/category/currency;
- TransactionExchangeFact.transaction/foreignCurrency/accountCurrency + same-sign/`DIRECT` rate invariants;
- TransactionTag joins;
- TransferPair legs/accounts;
- Budget/category/currency;
- settings main/sub currencies;
- profile links;
- installment/automation references included by export contract.

## 15. Historical unresolved category seam
If the export contract explicitly represents imported historical unresolved category provenance, preserve it through its typed field. Do not convert a broken ordinary PFETL CategoryId reference into "historical unresolved" just to make a malformed workbook pass.

## 16. Existing-state collision analysis
Compare candidate IDs to current DB and classify:

```text
NEW
IDENTICAL
CONFLICT
```

Identity/content comparison must use canonical fields, not formatted XLSX display values.

## 17. B1 collision rule
Lock:

```text
NEW       → eligible insert
IDENTICAL → idempotent skip
CONFLICT  → hard conflict
```

No silent overwrite, no fuzzy merge, no newly generated replacement ID.

## 18. Dry-run result model
Produce a rich non-persistent result:

```text
schema version
entity counts
new/identical/conflict counts
warnings
errors with sheet/row/column
blocking issues
candidate import graph
estimated commit operations
```

UI should not need to understand parser internals.

## 19. Memory behavior
Large workbooks should parse in a bounded manner. If full graph validation requires retaining typed IDs/records, measure and document upper bounds for the target corpus rather than loading workbook XML plus duplicated domain objects wastefully.

## 20. Parser isolation
Third-party XLSX parser types stay in the data/format adapter. Application/domain receive PFETL typed import records and errors.

## 21. No mutation guard
Tests should inject repositories that fail if called during parse/validation. A parser test must prove zero SQL writes occur before Phase 141 commit.

## 22. Files/symbols
Likely:

```text
shared/.../import/domain/HouseholdImportCandidate.kt
shared/.../import/domain/ImportIssue.kt
shared/.../import/domain/ImportCollision.kt
shared/.../import/application/ValidateHouseholdImport.kt
androidApp or shared format adapter/.../XlsxHouseholdImportParser.kt
schema descriptor matching Phase 139
```

## 23. Security tests
Build malformed fixtures for:

- ZIP bomb ratio;
- path traversal entry;
- huge shared strings;
- macro-enabled workbook;
- external relationship;
- formula in amount/ID;
- duplicate sheet/header;
- unsupported schema version;
- scientific-notation overflow;
- invalid UUID;
- duplicate entity ID.

## 24. Domain tests
Fixtures must cover invalid Account behavior, broken Category parent, income/expense category-kind mismatch, bad transaction delta/sign, malformed transfer pair, broken joins, invalid currency roles and existing-state conflicts.

## 25. Round-trip test
Generate workbook using Phase 139 from a rich household fixture, parse it here, and prove the candidate is semantically equivalent to the canonical export bundle.

## 26. Manual developer proof
Open/export workbook in a spreadsheet editor, make controlled legal and illegal changes, then inspect dry-run diagnostics for row/column precision. Do not commit yet.

## 27. Non-goals
No UI commit, no generic arbitrary Excel mapping, no Money Manager native import, no merge wizard, no evidence BLOB import.

## 28. Completion checklist
- [ ] hostile container limits enforced;
- [ ] schema/headers/types strictly validated;
- [ ] domain validators reused;
- [ ] graph/collision analysis complete;
- [ ] zero live writes during parse;
- [ ] round-trip and malicious fixtures pass;
- [ ] typed dry-run result is ready for Phase 141.

## 29. Handoff to Phase 141
Phase 141 owns user review and the single atomic commit of a validated candidate. It may not weaken parser errors or perform ad-hoc row coercion in UI.
