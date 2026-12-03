# Phase 143 - Complete Reset

**Target release:** `v0.10.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 142 - Reset Contents Only  
**Next:** Phase 144 - More, Help and Diagnostics Hub  
**Risk:** Critical fresh-state recovery

## 1. Outcome
Implement a complete in-app reset that returns PFETL Household to the same supported state as a fresh installation/bootstrap, without uninstalling the app or deleting files outside app-owned storage.

## 2. Definition of "complete"
After success:

```text
household.db
→ equivalent to newly bootstrapped supported database

household_evidence.db
→ equivalent to newly bootstrapped empty evidence database

Android DevicePreferences
→ product defaults

app-private transient/export/share cache
→ cleaned according to ownership
```

Externally saved exports/backups remain untouched.

## 3. Reuse, do not duplicate, Phase 142
Use the reset-operation framework/state machine from Phase 142. Complete Reset adds destruction/rebootstrap of preserved configuration and device preferences; it must not implement a separate ad-hoc deletion engine.

## 4. Preflight summary
Show counts and explain that Accounts, Categories, settings, evidence and preferences will be removed/reset.

Distinguish clearly from Reset Contents Only.

## 5. Confirmation strength
Because this is the strongest destructive operation in M9, require a second deliberate confirmation step. Use product-appropriate confirmation rather than accidental one-tap action.

## 6. Database reset strategy
Choose one tested strategy:

### Strategy A: transactional clear + bootstrap
Clear all user/domain rows while keeping schema, then run canonical bootstrap/default creation.

### Strategy B: close/delete/recreate app-owned DB files
Only if SQLDelight/database lifecycle, WAL cleanup and cross-platform assumptions make this safer and tests prove migration/bootstrap correctness.

Document the selected approach. Do not mix both unpredictably.

## 7. Evidence database reset
Evidence DB returns to empty valid schema with no Payload/Item/Link/chunk rows and correct schema version.

## 8. Household settings reset
All semantic settings return to Phase-127 fresh defaults, including period/currency role bootstrap requirements.

If fresh install requires initial currency selection/onboarding, complete reset must transition to that onboarding state rather than inventing a default that fresh install would not use.

## 9. Device preferences reset
Clear/reset DataStore through its repository/store API. After restart:

- theme default;
- dynamic color default;
- semantic colors default;
- start destination default;
- input preferences default;
- date swipe default.

## 10. Security boundary
M10 PIN/biometric does not exist yet in this roadmap. Do not pre-implement security credential reset here. When M10 later adds security state, its plan must extend Complete Reset deliberately.

## 11. App-private cache cleanup
Clean M9-owned temporary export/share/import staging artifacts. Do not recursively delete unrelated app directories without explicit ownership.

## 12. External files
Never delete SAF-created files, Downloads, Drive exports, or future backup files outside app-private storage. The app may no longer know their URI after reset, but bytes remain user-owned.

## 13. Recovery journal
Persist enough reset-operation state outside the data being destroyed to resume after crash. If the journal lives in one DB that is itself recreated, move/reset coordination to a safe app-private operation file/store until completion.

## 14. Relaunch behavior
After reset completion, restart navigation/application state into the same entry point as fresh install. Clear stale back stack and cached ViewModels so deleted Accounts/Transactions cannot remain visible.

## 15. Background work
Cancel/reconcile any scheduled M3/M4 workers that reference old Account/Automation IDs before or during reset. After bootstrap, only valid default schedules are registered.

## 16. Verification
Before marking complete verify:

- DB schema versions valid;
- expected bootstrap rows only;
- zero user transactions/evidence;
- DevicePreferences defaults;
- no orphan WorkManager jobs referring to old domain IDs;
- no stale search indexes;
- app can create first Account/transaction after reset.

## 17. Failure injection
Test crashes:

- before DB clear;
- between household/evidence reset;
- after DB reset before DataStore clear;
- after DataStore clear before bootstrap;
- after bootstrap before UI restart.

Recovery must converge to one fresh valid state, not a hybrid old/new household.

## 18. Files/symbols
Expected modifications around Phase-142 reset coordinator plus:

```text
CompleteResetPlan
ExecuteCompleteReset
BootstrapHouseholdAfterReset
AndroidDevicePreferencesResetter
background-work cancellation adapter
navigation fresh-start hook
```

## 19. Tests
Assert that all pre-reset domain IDs are absent, defaults exactly match fresh-install fixture, DB/evidence integrity passes, WorkManager stale jobs are absent, external test file is untouched, and first-use workflow succeeds.

## 20. Manual acceptance
Save an external export, configure rich household/preferences, perform Complete Reset, verify onboarding/fresh screen, then inspect filesystem/provider to prove external export still exists. Create a new household record afterward.

## 21. Non-goals
No uninstall, no secure erase guarantee for SQLite free pages, no deletion of cloud backups, no OS account reset.

## 22. Completion checklist
- [ ] outcome matches fresh supported bootstrap;
- [ ] both databases valid/empty as expected;
- [ ] semantic + device settings reset;
- [ ] stale workers/navigation/cache removed;
- [ ] external files untouched;
- [ ] crash recovery converges;
- [ ] first-use flow works after reset.

## 23. Handoff to Phase 144
With settings/import/export/reset operations complete, Phase 144 assembles the user-facing More/Help/Diagnostics hub and exposes these capabilities without duplicating their logic.
