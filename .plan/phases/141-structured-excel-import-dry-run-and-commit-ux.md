# Phase 141 - Structured Excel Import Dry-Run and Commit UX

**Target release:** `v0.10.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 140 - Structured Excel Import Parser and Validation  
**Next:** Phase 142 - Reset Contents Only  
**Risk:** High destructive write boundary

## 1. Outcome
Turn the fully validated Phase-140 import candidate into a reviewable dry-run and one atomic `household.db` commit, with explicit user confirmation and no partial state if any insert or invariant fails.

## 2. Hard boundary
Phase 141 may only commit a candidate that has passed Phase 140. UI cannot downgrade a blocking parser/domain error into a warning.

The commit path must not reopen the XLSX file and parse it differently.

## 3. Import journey
Canonical user journey:

```text
Choose structured workbook
→ parse + validate
→ show Dry Run summary
→ inspect warnings/conflicts
→ if blocking issue: no Commit action
→ if clean: explicit Import confirmation
→ one atomic DB commit
→ post-commit verification
→ success summary
```

## 4. Dry-run summary
Present at least:

```text
schema version
source file name
counts per entity
NEW rows
IDENTICAL rows skipped
CONFLICT rows
warnings
blocking errors
```

Do not bury conflict details behind a generic "Import failed" message.

## 5. Entity-level details
Allow expansion to see affected entity types and a bounded sample/list of issues with sheet/row references. Large issue lists should page/virtualize rather than rendering thousands of rows at once.

## 6. Commit eligibility
`Commit Import` is enabled only when:

- parser complete;
- schema supported;
- zero blocking errors;
- zero CONFLICT rows under B1 policy;
- candidate graph is complete;
- current DB state has not invalidated the dry-run assumptions.

## 7. Stale dry-run protection
The database may change between dry-run and commit. Capture a lightweight state/version token or re-run collision/invariant validation inside the commit boundary before writes.

If state changed incompatibly:

```text
commit aborted
→ dry run marked stale
→ user revalidates
```

Do not blindly write against stale assumptions.

## 8. Commit transaction
All imported `household.db` rows are written in one SQL transaction in dependency-safe order.

Example ordering:

```text
Currencies / ExchangeRates
→ AccountGroups
→ Accounts + profiles
→ Categories / Tags
→ Transactions
→ TransferPairs / joins
→ Budgets / overrides
→ automation/plans
→ DailyNotes
→ HouseholdSettings
```

Use the actual export coverage matrix and FK dependencies. Do not rely on deferred FK violations to sort themselves out.

## 9. Identical rows
`IDENTICAL` candidate rows are skipped, not rewritten. This makes reimport idempotent and avoids updating timestamps merely because the same export is imported again.

## 10. New rows
`NEW` rows preserve exported canonical IDs. Never mint replacement IDs during ordinary structured import.

## 11. Conflict rows
`CONFLICT` is a hard stop in B1. No per-row overwrite checkbox, merge wizard or "prefer file" option.

This conservative rule keeps financial truth deterministic.

## 12. HouseholdSettings import
Portable semantic settings are imported only if the workbook contract includes them and they validate against imported/existing Currency references.

Device preferences are never imported from this workbook.

## 13. Evidence boundary
Structured XLSX import does not reconstruct evidence payloads. If export omits evidence as specified, import must not create dangling EvidenceLinks pretending payloads exist.

## 14. Post-commit verification
Before reporting success, query critical counts/identities and run a lightweight integrity validation:

- foreign keys clean;
- imported IDs resolve;
- transfer pairs valid;
- settings resolvable;
- imported transaction balances/query paths work.

If post-commit verification is inside the same transaction, failure rolls back. If some checks require post-commit read, failures must surface as severe diagnostics and never silently claim full success.

## 15. Failure semantics
Any SQL/domain failure during transaction:

```text
ROLLBACK
→ previous household remains intact
→ dry-run candidate remains reviewable/retryable if still valid
```

No half-imported data.

## 16. Cancellation semantics
Cancellation before commit is safe and discards transient candidate state. Once commit transaction starts, either allow it to finish atomically or use database cancellation only if rollback is guaranteed.

Do not cancel midway and leave uncertainty.

## 17. Import operation state
Use explicit states:

```text
Idle
PickingFile
Validating(progress)
DryRunReady
CommitConfirming
Committing
Verifying
Success
Failed
Cancelled
StaleDryRun
```

## 18. Confirmation copy
The final confirmation must state:

- this changes household data;
- conflicts have already been checked;
- import is atomic;
- evidence/device preferences are not included where applicable.

No fear-heavy copy, but no ambiguity.

## 19. Duplicate tap protection
A single candidate can have at most one commit operation in flight. Rapid taps must not launch two SQL transactions.

## 20. Process death
If process dies before commit, no live state changed. If process dies during SQLite transaction, SQLite atomicity must recover to pre-commit or fully committed state; on relaunch run integrity checks before presenting outcome if uncertain.

Do not persist an optimistic "success" flag before verification.

## 21. Observability
Record operation-level diagnostic metadata such as schema version, row counts and result. Do not log transaction descriptions/payees/notes or workbook contents.

## 22. Files/symbols
Expected:

```text
androidApp/.../import/StructuredImportScreen.kt
androidApp/.../import/StructuredImportViewModel.kt
shared/.../import/application/CommitHouseholdImport.kt
shared/.../import/application/RevalidateImportCandidate.kt
shared/.../import/data/SqlDelightHouseholdImportWriter.kt
```

## 23. Automated tests
Cover:

1. clean NEW-only import;
2. IDENTICAL-only reimport is no-op;
3. mixed NEW + IDENTICAL;
4. any CONFLICT blocks commit;
5. stale DB state between dry-run/commit aborts;
6. failure at each entity-write stage rolls back all earlier inserts;
7. duplicate commit tap produces one transaction;
8. imported IDs preserved exactly;
9. imported HouseholdSettings valid;
10. device preferences unchanged;
11. evidence DB unchanged;
12. process/repository recreation after success resolves imported graph.

## 24. Round-trip acceptance
Use Phase 139 export of a rich fixture:

```text
source household
→ XLSX export
→ fresh empty household
→ parse/dry-run
→ commit
→ canonical export again
```

Compare semantic bundles for equivalence, excluding allowed manifest timestamps/app-version differences.

## 25. Manual QA
On device test clean import, same-file reimport, edited conflicting workbook, corrupted workbook, cancellation, large workbook progress and simulated low-storage/write failure where practical.

## 26. Non-goals
No generic merge UI, no partial-sheet import, no arbitrary mapping, no evidence import, no Money Manager native format import.

## 27. Completion checklist
- [ ] dry-run exposes exact candidate impact;
- [ ] blocking conflicts cannot be overridden;
- [ ] stale candidates are revalidated;
- [ ] commit is one atomic transaction;
- [ ] identical rows are idempotent skips;
- [ ] failure leaves old household intact;
- [ ] round-trip semantic equivalence passes.

## 28. Handoff to Phase 142
With structured import complete, Phase 142 can implement destructive reset operations using the same standards: explicit scope, preflight, atomic/recoverable execution and no accidental evidence/settings leakage.
