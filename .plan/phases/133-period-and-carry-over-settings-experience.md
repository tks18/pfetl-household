# Phase 133 - Period and Carry-Over Settings Experience

**Target release:** `v0.10.0`  
**Expected effort:** 4-6 focused hours  
**Previous:** Phase 132 - Start Screen, Date Swipe and Navigation Preferences  
**Next:** Phase 134 - Main and Sub-Currency Settings Experience

## 1. Outcome
Expose Household month-start, week-start and budget carry-over semantics through typed portable settings without rewriting transaction dates or invalidating existing budget overrides silently.

## 2. Authoritative engines
Reuse:

- `HouseholdPeriodPolicy` from Phase 069;
- normalized month-start semantics from Phase 070;
- week-start semantics from Phase 071;
- carry-over policy from Phase 072;
- Budget definitions/period overrides from Phases 073-076;
- Statistics period interpretation from Phase 099.

Settings does not calculate periods itself.

## 3. Month-start control
Allow valid configured day according to the period engine's supported range. UI preview must use the same engine to show representative boundaries, e.g.:

```text
Start day: 26
Current period: Nov 26 – Dec 25
Next period: Dec 26 – Jan 25
```

Do not duplicate short-month normalization in Compose.

## 4. Week-start control
Use a typed DayOfWeek selector. Changing it affects weekly grouping/reporting only; transaction `financialDate` is untouched.

## 5. Carry-over control
Expose only policies already supported by Phase 072. Copy and helper text must describe how unused/overspent budget amounts flow, not imply ledger changes.

## 6. Historical interpretation rule
Changing period settings changes how existing transactions are grouped into household periods from that point forward. It does not rewrite historical records.

This is a reporting-methodology change and should be clearly explained before commit.

## 7. Budget override conflict preview
Existing `BudgetPeriodOverride` rows are keyed/defined against period identity. Before changing month-start semantics, run a dry validation that identifies overrides whose effective period meaning would become ambiguous or shift.

Do not silently reinterpret an override under a different period key.

## 8. Resolution policy for conflicts
Choose one explicit safe behavior based on current Budget contract:

```text
if incompatible overrides exist
→ block change
→ show affected override count/list
→ user must clear/recreate/resolve them explicitly
```

Do not auto-move override amounts to guessed new periods.

## 9. Atomic semantic update
Month-start/week-start/carry-over fields live in HouseholdSettings and update atomically. If validation or persistence fails, previous complete policy remains active.

## 10. Preview query isolation
Preview calculations are pure/domain reads. They must not persist candidate settings before user confirms.

## 11. Downstream consumers to verify
After commit, prove updated policy is observed by:

- Budget progress/settings;
- M6 Weekly/Monthly Statistics;
- any period labels using HouseholdPeriodPolicy.

M5 calendar-month ledger remains calendar-based and should not change.

## 12. Process and snapshot behavior
These settings survive process death and are included in household snapshots/export. Restoring a snapshot restores period interpretation with it.

## 13. Files/symbols
Likely:

```text
androidApp/.../settings/period/PeriodSettingsScreen.kt
androidApp/.../settings/period/PeriodSettingsViewModel.kt
shared/.../settings/application/ValidatePeriodSettingsChange.kt
shared/.../settings/application/UpdatePeriodSettings.kt
shared/.../budget/... override conflict query if missing
```

## 14. Tests
Cover:

- month start 1 and late-month anchors;
- leap/non-leap February previews;
- week-start every supported day;
- carry-over mode round-trip;
- transaction rows unchanged after settings change;
- M5 calendar month unaffected;
- M6 household period changes as expected;
- conflict detection with existing overrides;
- failed write leaves old policy;
- snapshot/restore includes policy.

## 15. Manual acceptance
Create transactions around a month boundary and budgets with an override. Preview a changed start day, verify conflict behavior, resolve it intentionally, commit, and compare M5 Monthly vs M6 Monthly Statistics to confirm their different semantics remain deliberate.

## 16. Non-goals
No transaction-date migration, no fiscal-year engine, no per-budget custom month start, no historical-versioned reporting methodology yet.

## 17. Completion checklist
- [ ] period controls call canonical engines;
- [ ] candidate preview is non-persistent;
- [ ] override conflicts cannot be silently reinterpreted;
- [ ] transaction history is untouched;
- [ ] downstream consumers observe new committed policy;
- [ ] snapshot/process tests pass.

## 18. Handoff to Phase 134
Phase 134 adds portable currency-role settings and must follow the same rule: settings change reporting/presentation role, never rewrite Account or Transaction denomination history.
