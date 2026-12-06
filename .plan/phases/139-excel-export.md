# Phase 139 - Excel Export

**Target release:** `v0.10.0`
**Expected effort:** 5-7 focused hours
**Previous:** Phase 138 - Android Share and File Export Experience
**Next:** Phase 140 - Structured Excel Import Parser and Validation
**Risk:** Medium-high library/runtime compatibility

## 1. Outcome
Implement a versioned XLSX representation of the Phase-137 canonical export that is human-inspectable and lossless enough for the structured import contract built next.

## 2. Dependency compatibility gate
Before adopting any XLSX library:

- verify Android runtime compatibility on minimum/target API;
- verify method count/dependency size impact;
- verify streaming write support or bounded-memory behavior;
- verify no unsupported `java.awt`/desktop-only dependency is required;
- verify license is acceptable for the project.

If the candidate fails, amend the phase and choose another implementation behind the same interface.

## 3. Writer abstraction
Create:

```kotlin
interface XlsxWorkbookWriter {
    suspend fun write(bundle: HouseholdExportSource, sink: OutputStream): ExportWriteResult
}
```

The rest of the app must not import third-party workbook types.

## 4. Workbook schema version
The XLSX workbook carries the canonical export schema version in a `Manifest` sheet. XLSX formatting version may be tracked separately if needed, but import keys off the semantic contract.

## 5. Sheet set
Start from explicit sheets such as:

```text
Manifest
Currencies
ExchangeRates (if portable contract includes them)
AccountGroups
Accounts
Categories
Tags
Transactions
TransactionExchangeFacts
TransactionTags
TransferPairs
Budgets
BudgetOverrides
AutomationRules
DailyNotes
HouseholdSettings
```

Final sheet list must match the Phase-137 coverage matrix exactly.

## 6. Header contract
Each sheet has stable machine header names in row 1. User-friendly labels may be additional metadata, but import must not depend on localized headers.

## 7. Money columns
Canonical columns use:

```text
amount_minor_units
currency_id
```

Optional display columns may show decimal formatted amounts, but importer ignores them as authority.

## 8. Dates/times
Write ISO text cells for canonical date/time values. Avoid Excel serial date ambiguity across locale/timezone.

## 9. IDs/enums
UUIDs and enum tokens are text. Prevent Excel scientific notation by writing as string cells.

## 10. Nulls
Represent null consistently, preferably empty cell with manifest/schema semantics. Do not write literal `"null"` unless schema specifies it.

## 11. Formula policy
Canonical exported cells are values, not formulas. This makes import deterministic and avoids formula injection/execution ambiguity.

## 12. Injection safety
For any user text that starts with `=`, `+`, `-`, or `@`, ensure the workbook writes it as literal text, not executable formula. This is especially important for description/payee/DailyNote fields.

## 13. Large workbook streaming
Use row streaming or section iteration so 50k+ transactions do not require duplicating the whole workbook model in memory.

Measure peak memory on target-like Android environment.

## 14. Styling
Keep styling minimal and deterministic:

- frozen header row where cheap;
- readable column widths with sane caps;
- bold headers;
- no merged-cell maze;
- no finance formulas;
- no hidden sheets containing canonical truth.

Machine readability beats visual flourish.

## 15. Determinism
Given the same canonical bundle, rows/sheets appear in stable order. ZIP-level XLSX bytes need not be identical due to container metadata, but parsed semantic content must be stable.

## 16. Manifest checksums/counts
Manifest should include expected row counts per sheet and schema version. Optional per-sheet content hash may be added only if deterministic and useful for import validation; do not create complexity without a consumer.

## 17. Export result
Return typed statistics:

```text
file/stream bytes written
rows per sheet
schema version
warnings
```

Do not return third-party workbook objects.

## 18. Tests
Create golden semantic tests by reopening generated workbook with an independent/parser path where feasible and verifying:

- exact sheet names;
- exact headers;
- exact row counts;
- 64-bit minor units preserved;
- UUIDs preserved as text;
- Unicode preserved;
- ISO dates preserved;
- nulls preserved;
- formula-like user text remains literal;
- large corpus completes within memory budget.

## 19. Android manual proof
Generate XLSX on device, save through SAF, open in Excel/LibreOffice/Google Sheets if available, visually inspect, then feed the same workbook into Phase-140 parser tests once implemented.

## 20. Explicit exclusions
No charts/pivots/macros/password protection, no evidence BLOBs, no arbitrary user-edited workbook support beyond the structured schema.

## 21. Completion checklist
- [ ] third-party dependency passes compatibility gate;
- [ ] writer is isolated behind PFETL interface;
- [ ] workbook schema matches canonical export coverage;
- [ ] exact financial/identity values round-trip through parsing tests;
- [ ] formula injection is neutralized;
- [ ] large export memory proof passes.

## 22. Handoff to Phase 140
The structured XLSX format is now a concrete interchange contract. Phase 140 builds a hostile-input parser/validator for this PFETL-owned schema rather than assuming every workbook is trustworthy.
