# Phase 081 - Repeat Schedule Editor and Future Preview

**Target release:** `v0.5.0`
**Expected effort:** 5-6 focused hours
**Previous:** Phase 080
**Next:** Phase 082 - Android WorkManager Automation Execution
**Risk:** Medium-High
**Runtime behavior change:** Users can create/edit/pause/archive repeat rules and preview future dates
**Schema/persistence change:** Uses Phase-077 rule persistence only

## 1. Outcome

Add the Android product experience for recurring transaction rules. The editor configures intent and schedule; the preview renders pure calculated future occurrences. It never creates future `TransactionRecord` rows.

## 2. Entry points

Integrate into the existing transaction editor and Settings/Automation management surfaces without duplicating transaction forms.

Recommended flows:

```text
Transaction editor -> Repeat -> configure schedule -> save rule
Settings/Automation -> rules -> add/edit/pause/archive
```

When starting from a transaction draft, initialize AutomationIntent from the draft fields but store a separate rule identity.

## 3. Schedule editor fields

Minimum:
- frequency: Daily / Weekly / Monthly / Yearly;
- interval;
- weekday for Weekly;
- desired day-of-month for Monthly;
- month + desired day for Yearly;
- start date;
- optional end date;
- optional max occurrences;
- approval mode: Automatic / Require confirmation.

Hide irrelevant fields by schedule kind rather than accepting meaningless combinations.

## 4. Intent editor

Reuse the unified transaction editor components where practical:
- Income: account, category, amount, optional tags/description;
- Expense: same;
- Transfer: source, destination, amount/exchange facts.

Do not embed the entire Phase-050 ViewModel as a child if it creates coupling. Reuse components and map to typed AutomationIntent.

## 5. Future preview

Show the next bounded set, e.g. 5-10 occurrences:

```text
31 Jan 2027
28 Feb 2027
31 Mar 2027
30 Apr 2027
31 May 2027
```

Preview is computed from `RecurrenceCalculator` and clearly labeled as planned, not posted.

For confirmation mode, preview may show “Requires approval” badge.

## 6. Editing rule semantics

Editing applies to **future non-terminal occurrences** only. Already MATERIALIZED/SKIPPED history is immutable.

When schedule/intent changes:
1. persist rule update;
2. Phase-078 reconciliation logic cancels obsolete future unmaterialized occurrences or marks them superseded using the bounded state chosen in implementation;
3. generate new future occurrence identities from the updated rule.

Do not rewrite past materialized transactions.

For B1, prefer a clear cutoff: edits take effect from a user-selected/effective date defaulting to today. Avoid retroactive schedule mutation.

## 7. Pause/resume/archive

- Pause: no new automatic posting while paused; existing past due attention remains visible unless explicitly cancelled.
- Resume: reconciliation catches occurrences according to the chosen pause policy. Freeze policy here: B1 pause means **do not create occurrences whose due date fell entirely inside the paused interval** unless the user explicitly opts to catch up. Keep default simple: skip paused interval.
- Archive: no future generation; history remains.

The exact pause timestamps/dates must be persisted if needed to enforce this.

## 8. Android state/actions

State includes:

```text
ruleId?
intentDraft
scheduleDraft
approvalMode
futurePreview
validationErrors
isSaving
hasUnsavedChanges
```

Actions include schedule field updates, pause/resume/archive, save, back.

Use existing dirty-back/predictive-back contract from Phase 051.

## 9. Required tests

Shared/application:
- editing future rule leaves materialized transaction unchanged;
- monthly 31 preview matches calculator;
- pause interval policy;
- resume regeneration;
- archive prevents future occurrences.

Android:
- dynamic schedule fields;
- preview updates after anchor change;
- validation errors;
- duplicate submit protection;
- dirty back;
- accessibility/goldens at 200% font.

## Debug demo acceptance

Provide representative synthetic schedules in PFETL Demo. Walk through creating, editing and previewing occurrences. Demo rules must stay isolated from normal-ledger WorkManager jobs when Phase 082 lands.

## 10. Manual acceptance

On physical device create:
1. monthly expense on day 31;
2. weekly transfer;
3. confirmation-required income.

Verify previews, edit one rule, pause/resume another, and prove no future transaction rows exist merely because preview is visible.

## 11. Non-goals

No WorkManager scheduling, notifications, natural-language recurrence, holiday/business-day rules or calendar sync.

## 12. Completion checklist

- [ ] Rule editor covers all supported schedule/intent kinds.
- [ ] Preview uses shared calculator only.
- [ ] Future preview creates no ledger rows.
- [ ] Edit/pause/archive preserve posted history.
- [ ] Android dirty-back/accessibility/goldens pass.

## 13. Commit

`feat(android): add repeat schedule editor and preview`

## 14. Handoff to Phase 082

Phase 082 may wake the application in background and reconcile/materialize due automatic occurrences. It must treat WorkManager as a wake-up adapter, not recurrence authority.
