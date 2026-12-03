# Phase 145 - Settings and Product Operations UX Completion Gate

**Target release:** `v0.10.0`
**Expected effort:** 8-12 focused hours
**Previous:** Phase 144 - More, Help and Diagnostics Hub
**Next:** Phase 146 - Android PIN Enrollment and Verification
**Risk:** Milestone certification gate
**Release result:** `v0.10.0` only after every mandatory assertion passes

## 1. Outcome
Certify M9 as a production-ready settings/interoperability/operations milestone and prove it did not weaken financial identity, historical integrity, evidence durability, Android responsiveness or privacy.

No waived mandatory gate is allowed for `v0.10.0`.

## 2. Certification fixture
Create a deterministic large household containing at least:

- multiple AccountGroups;
- 50+ Accounts across asset/liability/credit/debit behaviors;
- 3+ currencies and ExchangeRateFacts;
- Income/Expense category trees + tags;
- 50k+ transactions with transfers/rebates/opening balances/card settlements/installments/automation;
- budgets + overrides + carry-over;
- Daily Notes;
- evidence metadata/payloads from M8;
- customized HouseholdSettings;
- customized Android DevicePreferences;
- active/archived/hidden/excluded Accounts and Categories.

Use privacy-safe generated data only.

## 3. Immutable pre-gate fingerprint
Before M9 mutations, capture canonical hashes/snapshots of protected financial identities/fields:

```text
TransactionId + kind + financialDate + accountId + currencyId + entered/accountDelta
TransferPairId + leg IDs
AccountId + denomination currency
CategoryId + kind
EvidencePayloadId + SHA256
```

Settings-only tests must prove these protected values remain unchanged.

## 4. Settings ownership gate
For every setting introduced in 127-136, assert:

```text
owner
persistence store
snapshot/export inclusion rule
default
mutation use case
consumer
```

Reject any setting implemented as duplicated values in SQL + DataStore or as arbitrary string keys outside the typed adapter.

## 5. Household vs device persistence gate
Perform process death and snapshot/restore:

- household semantic settings survive and travel with snapshot;
- device preferences survive local process death;
- device preferences do not travel with household snapshot/structured export.

## 6. Account/Group settings gate
Exercise create/rename/reorder/move/archive for Groups/Accounts including credit/debit profile invariants. Verify all IDs/history remain stable.

## 7. Account policy independence gate
Prove independently:

```text
visibleInSelectors
includeInTotals
lifecycle
```

change only their documented surfaces.

Changing one must not silently change another.

## 8. Transfer-as-expense gate
Toggle policy and verify:

- TransferPair and leg kinds unchanged;
- ledger balances unchanged;
- M6 expense reporting changes only according to policy;
- linked transfer fee remains counted exactly once.

## 9. Category/Tag administration gate
Rename/re-parent/archive referenced categories and tags, then verify Daily/Search/Statistics/history resolution, unresolved provenance behavior and stable IDs.

## 10. Transaction-input preference gate
Test minimal/maximal optional fields, reorder, hide optional controls, start focus, autocomplete toggle, continuous-entry carry and process recreation.

Required financial fields must never become unreachable.

## 11. Navigation preference gate
Test every supported start destination, unknown legacy fallback, swipe on/off and explicit date controls. Back-stack state must not mutate simply because preference changed.

## 12. Period semantics gate
Construct transactions around configured month/week boundaries. Verify:

- M6 household periods change with setting;
- M5 calendar-month ledger does not;
- transaction dates remain unchanged;
- budget override conflicts block unsafe period change.

## 13. Currency-role gate
Change main/sub roles across a multi-currency fixture and prove:

- Account/Transaction currencies unchanged;
- exact FX required for converted totals;
- missing FX reports unavailable;
- sub-currency ordering persists.

## 14. Appearance gate
Run screenshot/accessibility matrix across:

```text
Light static
Dark static
System mode
Dynamic color supported
alternate semantic Income/Expense colors
```

Verify semantic distinction without relying on color alone.

## 15. Canonical export coverage gate
Compare Phase-137 coverage matrix with actual export bundle. Every declared portable entity is present; every excluded private/device/evidence-BLOB class is absent.

## 16. Export exactness gate
Validate:

- 64-bit minor units exact;
- exact rate values;
- UUIDs/text exact;
- ISO dates exact;
- nulls exact;
- enum tokens exact;
- deterministic record ordering.

## 17. XLSX security gate
Generated workbook must neutralize formula-like user text. Parser must reject formula cells in canonical financial/ID fields, macros/external relationships and hostile ZIP/container fixtures.

## 18. XLSX round-trip gate
Perform:

```text
Household A
→ canonical export
→ XLSX
→ parser/dry-run
→ fresh Household B
→ atomic import
→ canonical export B
```

Assert semantic equivalence of all supported portable entities and IDs.

## 19. Idempotent re-import gate
Import the same workbook again into Household B:

```text
NEW = 0
IDENTICAL = all supported rows
CONFLICT = 0
writes = no-op where expected
```

## 20. Conflict gate
Modify one financial cell under an existing ID and prove dry-run marks CONFLICT and commit is impossible. No overwrite escape hatch.

## 21. Atomic import fault matrix
Inject SQL failure at representative dependency stages:

- currency/group stage;
- account/profile stage;
- category/tag stage;
- transaction stage;
- transfer/join stage;
- budget/automation stage;
- settings stage.

After each failure, DB must equal pre-import state.

## 22. SAF/export operation gate
Test save/share through local provider and at least one remote/document provider where available. Verify cancellation, permission failure, mid-write failure, no broad storage permission and temp cleanup.

## 23. Reset Contents preserve/remove oracle
Before reset, capture explicit expected sets. After Phase-142 reset assert every removable entity absent and every preserved entity semantically identical.

Particularly verify:

```text
Accounts preserved
Categories/Tags preserved
settings preserved
DevicePreferences preserved
transactions/evidence removed
balances cleared according to opening-balance scope
card profiles remain but outstanding clears
```

## 24. Reset Contents crash matrix
Crash at every durable reset state and relaunch. The coordinator must converge idempotently to the declared final state.

## 25. Automation/installment post-reset gate
After content reset, run reconciliation workers. They must not unexpectedly rematerialize deleted historical content. Future behavior begins from the explicitly defined reset baseline.

## 26. Complete Reset oracle
Compare post-Phase-143 state against a separate fresh-install/bootstrap fixture:

```text
schema versions equivalent
bootstrap/default rows equivalent
HouseholdSettings default equivalent
DevicePreferences default equivalent
zero user history/evidence
```

## 27. Complete Reset external-file gate
Create an external SAF export before reset and prove the file survives Complete Reset untouched.

## 28. Complete Reset crash matrix
Inject failures between household reset, evidence reset, DataStore reset, worker cleanup, bootstrap and UI restart. Every path must converge to one valid fresh state.

## 29. Diagnostics privacy gate
Open More/Diagnostics, run checks and copy sanitized diagnostics. Assert absence of:

- transaction descriptions/payees/notes;
- secret/token/PIN material;
- provider URIs/private filesystem paths;
- raw evidence bytes;
- unnecessary personally identifying Account labels.

## 30. Performance corpus
Measure on target-like Android device/emulator:

- Settings screen first load;
- Account/Category settings list with large master-data counts;
- canonical export 50k+ transactions;
- XLSX export;
- XLSX parse/dry-run;
- atomic import;
- More screen open;
- lightweight diagnostics;
- Reset operations on representative corpus.

No database/file work on main thread.

## 31. Memory gate
Track peak memory for export/XLSX parse. The implementation must not hold duplicate workbook XML + entire financial history + duplicate canonical bundle unnecessarily.

If limits are unacceptable, optimize before release rather than documenting the regression.

## 32. Accessibility matrix
At minimum:

- TalkBack traversal;
- 200% font;
- light/dark/dynamic schemes;
- non-color state semantics;
- alternative to drag reorder;
- explicit destructive confirmations;
- progress/error announcements.

## 33. Financial non-regression suite
Run the full trusted M1-M8 financial tests after all M9 work. No change in:

- transaction sign rules;
- Account balances;
- card outstanding/statement/settlement equations;
- Budget progress math;
- M6 analytics contribution semantics;
- M7 account movement semantics;
- EvidencePayload hashes/reconstruction.

## 34. Migration/upgrade gate
From the Phase-126 database state:

```text
upgrade app
→ run new SQL/DataStore migrations
→ load defaults for new M9 fields
→ preserve all prior household/evidence truth
```

Test fresh install separately.

## 35. Release artifact check
Before `v0.10.0`:

- migration files committed;
- schema versions intentional;
- release build/R8 succeeds with `isMinifyEnabled = true` and `isShrinkResources = true` enabled in `androidApp` and narrow, justified rules in `proguard-rules.pro` (no broad `-keep class **` escapes);
- Android personal release keystore (`local.properties`/env-driven `signingConfig`, never committed in VCS) is wired before installing any build meant to retain real household data so future upgrades preserve app-private DB/Keystore state in-place;
- no debug-only diagnostic data leaks;
- dependencies/licenses recorded;
- exported workbook opens in supported external tool;
- roadmap/checklist updated only after all gates pass.

## 36. Explicit release blockers
Release is blocked by any:

- financial identity rewrite from a setting;
- import partial commit;
- reset hybrid state after recovery;
- formula/hostile workbook acceptance;
- evidence loss outside declared reset scope;
- device preference leaking into household portable truth;
- inaccessible destructive action;
- unacceptable main-thread I/O/memory regression.

## 37. Completion checklist
- [ ] settings ownership matrix certified;
- [ ] all 127-136 settings journeys pass;
- [ ] export coverage/exactness certified;
- [ ] XLSX security + round-trip certified;
- [ ] import atomicity/idempotence certified;
- [ ] Reset Contents oracle + recovery certified;
- [ ] Complete Reset fresh-state equivalence certified;
- [ ] diagnostics privacy certified;
- [ ] accessibility/performance/memory gates pass;
- [ ] full financial/evidence regression suite green;
- [ ] upgrade + fresh install green;
- [ ] release build with R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) and external keystore signing readiness green.

## 38. Commit and release
Certification fixes should be semantically grouped. Only after all mandatory checks pass should the version be advanced/tagged as the M9 release according to repository release conventions.

## 39. Handoff to Phase 146
Phase 146 may begin M10 Android PIN enrollment only from this certified M9 baseline. Security state must build on, not blur, the settings/device-preference/reset boundaries proven here.
