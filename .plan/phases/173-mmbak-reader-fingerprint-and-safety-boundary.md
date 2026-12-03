# Phase 173 - MMBAK Reader, Fingerprint and Safety Boundary

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 172 - Windows Security, Packaging, Performance and Accessibility Gate  
**Next:** Phase 174 - Migration Provenance and Idempotent Entity Map  
**Risk:** Untrusted legacy input boundary  
**Release result:** A selected Money Manager backup can be copied, fingerprinted, structurally validated and queried through a bounded read-only source adapter without mutating either the MMBAK or Household.


## 1. Outcome

Create the source boundary for all Money Manager migration work. Nothing in Phases 174-185 may query arbitrary SQLite directly; every mapper consumes typed source records from this reader.

The supplied forensic authority is two production `.mmbak` files, both SQLite `PRAGMA user_version = 19`. The later reference contains 75 Accounts, 20 Account Groups, 212 Categories, 1,355 `INOUTCOME` rows, 2 Currencies, 2 Budgets, 2 Budget Amount rows, 2 Photos and 2 Tags.

## 2. Source immutability

The selected source file is read through Android SAF. Immediately copy it to an app-private **migration staging** directory while streaming SHA-256 and byte count. Never open the provider URI as a writable SQLite database and never modify the user's original file.

```text
user-selected .mmbak
      ↓ bounded stream + SHA-256
private staging copy
      ↓
SQLite READONLY + query_only=ON
```

Fingerprint the original bytes, not a VACUUMed or migrated copy.

## 3. Snapshot fingerprint

Create `MmbakSnapshotFingerprint` containing at least:

```kotlin
data class MmbakSnapshotFingerprint(
    val sha256: Sha256,
    val byteSize: Long,
    val sqliteUserVersion: Int,
    val schemaDigest: Sha256,
)
```

`schemaDigest` is deterministic from sorted table/column/type metadata for migration-relevant tables. The byte hash remains the primary immutable snapshot identity.

## 4. Supported-source contract

B1 supports the confirmed schema family around `user_version = 19`. Validation checks required table/column surfaces before mapping:

```text
ASSETGROUP
ASSETS
CURRENCY
ZCATEGORY
INOUTCOME
BUDGET
BUDGET_AMOUNT
PHOTO
TAG
TX_TAG
REPEATTRANSACTION
FAVTRANSACTION
MEMO
MESSAGEMACRO2
SMS_RAW_READ
```

Unknown extra tables/columns are tolerated and recorded in structural diagnostics. Missing or incompatible required columns block the affected mapping before Household writes.

Do not use `SELECT *` in production migration adapters. Declare the exact columns needed by each typed source record.

## 5. SQLite safety boundary

Open the staged copy with:

```text
READONLY open mode
PRAGMA query_only = ON
```

Never execute source triggers, ATTACH arbitrary databases, load extensions, run writable pragmas, or issue source mutation SQL. Source SQL is fixed in code; user strings never become SQL identifiers/expressions.

Add write-probe tests against synthetic copies proving INSERT/UPDATE/DELETE/DDL fail.

## 6. Resource bounds

Treat the MMBAK as untrusted local input. Reader limits must include:

- maximum accepted backup byte size configurable through a conservative implementation constant;
- cancellation between row batches;
- bounded source strings before converting to domain text;
- bounded diagnostic issue counts with overflow summary;
- no whole-table materialization for `INOUTCOME`;
- streaming/keyset or rowid-based iteration where practical.

Reject corrupt SQLite cleanly rather than letting a JDBC/driver exception become a partial migration.

## 7. Typed source vocabulary

Create source-only records such as:

```text
MmbakAccountGroupRow
MmbakAccountRow
MmbakCurrencyRow
MmbakCategoryRow
MmbakTransactionRow
MmbakBudgetRow
MmbakBudgetAmountRow
MmbakPhotoRow
MmbakTagRow
```

These records preserve source values faithfully but are **not canonical domain entities**. Numeric source enums remain source vocabulary until an explicit mapper interprets them.

## 8. Exact scalar parsing

Do not route financial values through `Double` in mapper code.

- `INOUTCOME.ZMONEY` / `IN_ZMONEY` are read as source text and parsed with `BigDecimal`.
- CURRENCY `RATE` and REAL budget amounts are converted from SQLite's textual numeric representation into `BigDecimal`, then validated against canonical scale/rounding rules.
- Epoch-millisecond source timestamps use checked `Long` parsing.
- `WDATE` is parsed as ISO-like source date where present and is retained as an independent corroborating value.

If `WDATE` and date derived from source timestamp disagree, emit a blocking/attention issue rather than silently choosing one.

## 9. Date authority

For the supplied reference, `WDATE` contains the intended calendar date while `ZDATE` is epoch-millisecond provenance. Migration financial date uses the explicit source calendar date when valid. Timestamp-derived local date is a validation cross-check, not a reason to shift historical date through the current device time zone.

Optional source time fields remain provenance unless a valid time can be proven.

## 10. Source lifecycle fields are table-specific

Never create a generic rule `IS_DEL == 1 means deleted` across all tables. The source uses differently named/encoded lifecycle columns and the supplied Budget rows, for example, both carry `IS_DEL=1` despite representing used budget state.

Each mapper owns its source-table lifecycle interpretation and must preserve the raw value in provenance.

## 11. Structural report

Reader output includes a privacy-safe structural report:

```text
fingerprint
user_version
recognized tables/columns
row counts
unknown tables/columns
source anomalies by code/count
```

Do not print Account names, payees, descriptions, photo paths or transaction amounts into ordinary logs.

## 12. Source adapter interface

Conceptually:

```kotlin
interface MmbakReader : Closeable {
    val fingerprint: MmbakSnapshotFingerprint
    suspend fun structuralSummary(): MmbakStructuralSummary
    fun accountGroups(): Flow<MmbakAccountGroupRow>
    fun accounts(): Flow<MmbakAccountRow>
    fun currencies(): Flow<MmbakCurrencyRow>
    fun categories(): Flow<MmbakCategoryRow>
    fun transactions(): Flow<MmbakTransactionRow>
    // bounded remaining surfaces
}
```

The implementation may use sequence/cursor abstractions rather than `Flow` if that fits current shared/JVM boundaries; the invariant is bounded iteration and explicit lifetime.

## 13. Blast radius

Create migration-specific source packages under shared/data/application boundaries. Do not place source enums into canonical `domain` packages.

Expected areas:

```text
shared/.../migration/mmbak/source/
shared/.../migration/mmbak/reader/
androidApp/.../migration/picker/
shared/.../migration/mmbak/testfixtures/
```

No Household schema change belongs in this phase except migration metadata explicitly deferred to Phase 174.

## 14. Tests

Automate at least:

1. supported v19 reference-shaped database accepted;
2. wrong magic/non-SQLite rejected;
3. unsupported user_version rejected with typed reason;
4. missing required table/column reported;
5. unknown extra table tolerated;
6. source write probes fail;
7. source SHA-256 stable before/after read;
8. huge text value bounded/reported;
9. invalid money/date text rejected without defaulting to zero;
10. cancellation closes cursor/driver and deletes staging;
11. two supplied private backups produce the known privacy-safe structural counts in local/private verification only.

## 15. Manual acceptance

Select an MMBAK through Android system picker, inspect structural summary, cancel/reopen, then verify the original file hash is unchanged. Repeat with a deliberately corrupted copy and confirm no migration action becomes available.

## 16. Non-goals

No canonical entity mapping, no Household write, no reconciliation, no photo byte import and no migration UX beyond source selection/structural diagnostics.

## 17. Completion checklist

- [ ] MMBAK is copied and fingerprinted without whole-file memory loading.
- [ ] Staged SQLite opens physically read-only and query-only.
- [ ] Required schema surface is explicit.
- [ ] Typed source records replace arbitrary SQL access.
- [ ] Financial/date scalars parse without floating-point shortcuts.
- [ ] Structural diagnostics are privacy-safe.
- [ ] Source file remains byte-identical.

## 18. Handoff

Phase 174 may persist migration lineage/provenance only after Phase 173 can identify an immutable source snapshot and provide stable source UIDs without mutating the file.
