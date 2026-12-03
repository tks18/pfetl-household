# Phase 182 - MMBAK Budgets, Tags and Remaining Used State Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 181 - MMBAK Credit, Debit and Installment-State Migration  
**Next:** Phase 183 - MMBAK Photos into Canonical Evidence  
**Risk:** Residual source-state migration  
**Release result:** Observed used Budget/Tag state is migrated into canonical typed models while empty or semantically unproven source tables remain unmapped rather than guessed.


## 1. Outcome

Handle remaining source state after the financial ledger is stable. Scope is intentionally evidence-driven.

Later reference counts:

```text
BUDGET          2
BUDGET_AMOUNT   2
TAG             2
TX_TAG           0
REPEATTRANSACTION 0
FAVTRANSACTION    0
MEMO              0
MESSAGEMACRO2     0
SMS_RAW_READ       0
CODE_DATA          0
CODE_LINK          0
```

## 2. Budget identity/scope

Source `BUDGET.uid` is the identity key. `targetUid` determines category target when non-empty; `IS_TOTAL` distinguishes source total budget. Resolve category targets through Phase 177.

Map into Phase-073 `BudgetDefinition` only after source `DO_TYPE/PERIOD_TYPE/TRANSFER_TYPE` combination is explicitly recognized by the migration mapping table.

Unknown enum combination is `BUDGET_ENCODING_REVIEW_REQUIRED`, not a guessed monthly budget.

## 3. Budget amounts

Join `BUDGET_AMOUNT.budgetUid` to source Budget. Parse `AMOUNT` exactly through BigDecimal → canonical minor units in the appropriate Household currency.

`BUDGET_PERIOD`/period rows map to base amount or override only where source semantics are proven. Do not create Phase-074 overrides merely because the table has a period column.

## 4. Source `IS_DEL` warning

The supplied two used Budget rows and their amount rows have `IS_DEL=1`. This demonstrates why generic source deletion semantics are unsafe.

For BUDGET/BUDGET_AMOUNT, do **not** interpret `IS_DEL=1` as deleted without table-specific evidence. Treat these observed rows as migration candidates because they are the source's used budget state and preserve the raw flag in provenance.

## 5. Tag migration

Create canonical Tag identities for source TAG rows with name/order/lifecycle mapping according to confirmed fields. The supplied two Tags are system-like source rows; do not infer financial semantics from their names.

Since `TX_TAG` contains zero rows in the supplied backup, no transaction-tag relations are created from the private fixture.

## 6. Empty source tables

Empty table ≠ missing feature implementation.

For these zero-row tables:

```text
REPEATTRANSACTION
FAVTRANSACTION
MEMO
MESSAGEMACRO2
SMS_RAW_READ
CODE_DATA
CODE_LINK
TX_TAG
```

M14 records `0 observed rows` and performs no canonical mutation.

Do not reverse-engineer enum fields merely from schema names.

## 7. Canonical features remain independent

PFETL already has:

- Automation rules;
- transaction templates/bookmarks;
- Daily Notes;
- Tags;

Their existence does not justify creating instances from empty Money Manager tables.

## 8. Unknown used tables

Phase 173 structural report may find extra non-empty tables not covered by M14. Any potentially user-owned non-empty unknown table becomes a dry-run warning/stop according to severity. Do not silently declare migration complete while ignoring unknown used state.

## 9. Settings-like source state

Where a used source field clearly maps to already-owned HouseholdSettings (currency roles, period policy, etc.), migration proposes it through the owning typed settings service. Do not create a generic "Money Manager settings JSON" in PFETL.

If a source setting cannot be proven, preserve it only in migration provenance/diagnostics.

## 10. Tests

- observed Budget + amount relationship maps exactly;
- unknown budget enum blocks/reviews;
- source budget `IS_DEL=1` is not generically dropped;
- Category target must resolve or report unresolved;
- Tag identity stable across rerun;
- zero TX_TAG yields zero relations;
- all zero-row feature tables cause zero canonical instances;
- extra unknown non-empty table surfaces warning/blocking issue;
- rerun idempotent.

## 11. Completion checklist

- [ ] Used Budget state maps through typed Budget domain.
- [ ] Source deletion flags are interpreted table-specifically.
- [ ] Tags map without invented semantics.
- [ ] Empty feature tables remain empty canonical state.
- [ ] Unknown used source state cannot disappear silently.

## 12. Create / modify / do not modify

Create migration mappers for Budget/Amount/Tag and a source-table coverage registry that records every recognized MMBAK user-state table as:

```text
MAPPED_USED
OBSERVED_EMPTY
UNSUPPORTED_NONEMPTY
PROVENANCE_ONLY
```

Do not modify canonical Budget math, carry-over engine, Automation schedule grammar, template semantics or DailyNote model to mimic unused source tables.

## 13. Budget migration candidate

A validated candidate should explicitly hold:

```text
BudgetId mapping
scope: TOTAL or Category(CategoryId)
source period encoding
canonical Period/Cadence proposal
exact amount
currency
carry/transfer-related source flags as mapped-or-provenance-only
issues
```

Do not let raw integer `PERIOD_TYPE` or `TRANSFER_TYPE` cross into domain APIs.

## 14. Used-state coverage report

At dry-run completion, every source table from Phase 173's supported schema inventory appears in a coverage report. This prevents accidental omission when Money Manager adds/uses a table in another backup.

Example:

```text
INOUTCOME          MAPPED_USED
BUDGET             MAPPED_USED
PHOTO              deferred Phase 183
REPEATTRANSACTION  OBSERVED_EMPTY
MEMO               OBSERVED_EMPTY
```

If a normally-empty table becomes non-empty and no mapper owns it, M14 completion becomes `REVIEW_REQUIRED` or `BLOCKING`, not silent success.

## 15. Transaction tags in future backups

If `TX_TAG` becomes non-empty in a future MMBAK, migration may map it only when:

- `txUid` resolves to a canonical Transaction/appropriate aggregate;
- `tagUid` resolves to canonical Tag;
- lifecycle/source relation semantics are understood.

Until then, non-empty unexpected relations are surfaced rather than guessed.

## 16. Budget longitudinal policy

Existing source Budget UID + same semantic fingerprint is no-op. A changed amount/scope/period on later source import is mutable financial-planning metadata, not immutable ledger history, but may update only when canonical Budget still equals `lastCanonicalImportHash`. Local PFETL budget edits cause review conflict.

## 17. Tests and manual proof expansion

Add:

- source coverage registry includes every supported table;
- previously empty table becoming non-empty blocks if unsupported;
- budget local edit vs later source change conflicts;
- budget exact amount round-trips minor units;
- category-scoped budget preserves mapped CategoryId;
- tag order/lifecycle update respects local divergence;
- no AutomationRule/Template/DailyNote created from zero rows.

Private review confirms exactly the observed used/empty counts without exposing Budget amounts in logs.

## 18. Non-goals

No generic MMBAK settings mirror, no SMS parser migration, no message-macro implementation, no recurrence reverse engineering, no memo-to-DailyNote guessing.


## 19. Handoff

Phase 183 handles the remaining PHOTO surface, whose bytes are not actually stored inside the MMBAK and therefore require a separate evidence-recovery workflow.
