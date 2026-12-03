# Phase 142 - Reset Contents Only

**Target release:** `v0.10.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 141 - Structured Excel Import Dry-Run and Commit UX  
**Next:** Phase 143 - Complete Reset  
**Risk:** Critical destructive operation

## 1. Outcome
Implement a recoverable "Reset Contents Only" operation that removes financial/history content while preserving the user's household setup and device preferences exactly as defined by the M9 contract.

## 2. Scope must be explicit
This operation is not "delete some tables". Define the retained vs removed universe from domain ownership.

### Remove
At minimum:

- TransactionRecords including Opening Balance rows;
- TransferPairs and transfer-linked provenance;
- transaction-tag joins;
- card settlements and derived execution provenance that depends on transaction history;
- materialized installment occurrences/execution history while preserving plan definitions according to chosen rule;
- automation occurrence/execution history while preserving rules;
- Daily Notes if roadmap classifies them as content;
- evidence links/items/payloads if "contents" includes retained transaction/account documents, as previously decided;
- any search/index/cache rows derived from removed content.

### Preserve
At minimum:

- Currencies and rate/reference setup required by household configuration;
- AccountGroups;
- Accounts and specialized profiles;
- Categories;
- Tags;
- Budget definitions/configuration, with history/overrides handled by explicit rule;
- installment plan definitions if they are setup rather than posted content;
- automation rules;
- HouseholdSettings;
- Android DevicePreferences;
- appearance/input/navigation preferences.

The implementation must create a table/entity coverage matrix and resolve any ambiguous type before coding.

## 3. Budget semantics
Decide explicitly which budget artifacts are definitions versus period content:

- `BudgetDefinition` is configuration and preserved;
- historical `BudgetPeriodOverride` may represent configured intent for specific periods. Preserve unless the existing domain treats it as content tied to deleted history.

Do not guess during delete sequencing.

## 4. Installment semantics
Preserve `InstallmentPlan` only if the product expectation after content reset is to retain future setup. Any materialized occurrence provenance pointing to deleted transactions must be removed/rebased safely.

If an active plan would immediately rematerialize deleted historical transactions, reset must update/cancel occurrence execution state according to an explicit post-reset baseline. This is a key test case.

## 5. Automation semantics
Preserve AutomationRule definitions. Remove occurrence/materialization history tied to deleted transactions. Reconciliation after reset must not recreate past-due history unexpectedly unless the existing automation contract explicitly says so.

Define a reset cutoff/baseline so future worker runs begin from a safe state.

## 6. Evidence semantics
The previously locked M9 scope says content reset removes retained evidence. Because evidence is in a second SQLite database, the operation requires a recoverable two-database protocol.

No financial setup row in `household.db` should depend on evidence survival.

## 7. Two-database reset strategy
There is no distributed SQLite transaction across `household.db` and `household_evidence.db`. Implement a reset journal/operation state in the authoritative operational location.

Conceptual state machine:

```text
PLANNED
→ HOUSEHOLD_CONTENT_CLEARED
→ EVIDENCE_CONTENT_CLEARED
→ VERIFIED
→ COMPLETE
```

On crash, relaunch resumes idempotently from the last durable state.

## 8. Ordering
Prefer clearing household links/content before evidence payload cleanup only if doing so cannot leave financial rows referencing deleted evidence. Since household DB carries no evidence pointers by design, either direction can be made safe, but document the chosen order and recovery reasoning.

## 9. Preflight
Before confirmation calculate summary counts:

```text
transactions to remove
evidence items/payloads to remove
daily notes
execution-history rows
preserved accounts/categories/rules
```

Do not scan/re-hash all evidence just to show counts.

## 10. Confirmation UX
Use a clearly named destructive flow:

```text
Reset contents only
```

Explain what stays and what goes. Require explicit confirmation, but avoid requiring users to type long phrases unless the product convention already uses that.

## 11. Backup recommendation
If snapshot capability exists at this stage of the roadmap, offer a non-blocking recommendation to create a backup first. Do not pretend structured Excel export is equivalent to full backup, especially because evidence is removed.

## 12. Household DB deletion transaction
Within `household.db`, delete/reset all scoped rows in one transaction with foreign keys enabled. Use explicit repository/reset service, not UI-issued `DELETE` statements.

## 13. Identity behavior after reset
Preserved master-data IDs remain unchanged. New transactions after reset receive new TransactionIds. Deleted financial IDs are not recycled.

## 14. Derived indexes/search
FTS/index rows tied to deleted transactions must be cleaned through canonical triggers/rebuild service. Post-reset search returns no historical financial events.

## 15. Balance proof
After reset, Account balances should reflect preserved setup only. If Opening Balance rows are removed as content, balances become zero unless a separate preserved setup source legitimately contributes. This expectation must be asserted explicitly.

## 16. Card proof
Credit-card outstanding/statement due must clear consistently with transaction/settlement deletion. Card profile close/due/autopay configuration remains.

## 17. Budget proof
Budget definitions remain; actual spend/progress resets because transactions are gone. Carry/override interpretation must remain internally valid.

## 18. Evidence verification
After evidence clear:

- zero retained EvidenceItems/Links/Payloads expected by scope;
- no abandoned chunks;
- evidence DB schema/migrations remain intact and ready for new import.

Do not delete the database file itself if that complicates migration/version integrity; prefer transactional content clear unless architecture proves file recreation safer.

## 19. Device preferences
DataStore is untouched. Theme, start screen, input preferences and semantic colors survive exactly.

## 20. Operation result
Return a typed `ResetContentsResult` with counts and recovery status. UI shows completion only after both databases are verified.

## 21. Failure/recovery scenarios
Inject crash/failure:

- before household clear;
- after household clear before evidence clear;
- during evidence clear;
- after both clears before verification;
- after verification before UI success.

Rerun must converge to the same final reset state without further data loss beyond declared scope.

## 22. Files/symbols
Likely:

```text
shared/.../reset/domain/ResetContentsPlan.kt
shared/.../reset/domain/ResetOperationState.kt
shared/.../reset/application/PlanResetContents.kt
shared/.../reset/application/ExecuteResetContents.kt
shared/.../reset/data/... household clear adapter
shared/.../reset/data/... evidence clear adapter
androidApp/.../settings/reset/ResetContentsScreen.kt
```

## 23. Tests
Build a rich household fixture containing every removable/preserved class. Snapshot IDs/values before reset and assert exact retained/removed sets afterward.

Include crash-window recovery tests, automation/installment post-reset reconciliation tests, zero-search results, zero balances, preserved profiles/settings/preferences and evidence DB health.

## 24. Manual acceptance
On device create representative financial history and evidence, customize settings/theme, execute reset, restart app, inspect Settings/Accounts/Categories/Budgets and verify financial/history/evidence surfaces are empty while setup remains.

## 25. Non-goals
No factory reset, no uninstall/app-data clear, no deleting external exports/backups, no selective date-range reset.

## 26. Completion checklist
- [ ] remove/preserve matrix is exhaustive;
- [ ] two-database reset is recoverable/idempotent;
- [ ] financial balances/history/search clear correctly;
- [ ] evidence content clears fully;
- [ ] setup + device preferences remain byte/semantically equivalent;
- [ ] crash-window tests pass;
- [ ] completion shown only after verification.

## 27. Handoff to Phase 143
Phase 143 extends the destructive-operation infrastructure to a true fresh-install-equivalent reset, including semantic settings and device preferences, while preserving external files/backups outside app ownership.
