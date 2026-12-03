# Phase 076 - Budget Settings Experience

**Target release:** `v0.5.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 075  
**Next:** Phase 077 - Automation Rule Domain  
**Risk:** Medium  
**Runtime behavior change:** Budgets become fully configurable from Android  
**Schema/persistence change:** None beyond Phases 073-074

## 1. Outcome

Provide the Android management experience for budget definitions and period overrides using only the application services already established.

The screenshot corpus proves Money Manager exposes Budget Setting from configuration. Preserve discoverability, but redesign the interaction with Household's existing Material 3 settings patterns.

## 2. Navigation

Integrate under the existing Settings/Configuration hierarchy:

```text
Settings
  -> Budgets
      -> active budget list
      -> Add budget
      -> Budget detail/edit
      -> period override editor
```

Do not create a second navigation root for budgets.

## 3. Budget list

Each row:
- name;
- scope summary (`Total expense` or category path);
- base amount;
- period kind;
- carry-over policy badge/summary;
- archived items separated or hidden behind filter consistent with account/category settings patterns.

Primary FAB/button: Add Budget.

## 4. Create/edit form

Fields:

```text
Name
Scope
  Total expenses | Expense category
Category selector when needed
Period kind
Base amount
Carry-over policy
```

Use existing amount field and category picker components rather than making budget-specific copies.

Validation is domain/application-owned. UI maps validation errors to fields but never duplicates rules as authoritative logic.

For semantic identity changes that the service rejects (scope/currency after history), explain that the user should archive/create new rather than offering a destructive hidden migration.

## 5. Override editor

From budget detail, expose selected household period and effective amount breakdown.

Action:

```text
Set override
Remove override
```

The editor clearly distinguishes:
- base amount;
- current period override;
- carry-in (read-only);
- effective amount (read-only).

Removing override requires no destructive confirmation beyond normal settings pattern because it restores base amount and does not delete transactions.

## 6. ViewModel/state

Use route/screen/viewmodel pattern from Batch 06.

State should distinguish:

```text
Loading
Ready(list/form)
Saving
ValidationError
SaveFailure
```

Prevent duplicate submits. Success haptic only after persistence succeeds.

## 7. Required UI tests

- create total budget;
- create category budget;
- category picker filters expense categories;
- invalid amount error;
- duplicate scope error;
- edit allowed fields;
- archive budget;
- set/remove override;
- dirty-back prompt only on semantic changes;
- process recreation retains unsaved form using existing draft mechanism where applicable;
- dark/light and 200% font screenshots;
- TalkBack descriptions for carry-over choices.

## 8. Manual acceptance

On physical Android device:
1. create Food monthly budget;
2. set carry policy;
3. set current-period override;
4. open progress screen and verify effective amount updates;
5. remove override and verify base restores;
6. archive budget and verify it disappears from active progress without deleting historical definition.

## 9. Non-goals

Do not add:
- AI budget suggestions;
- forecasting;
- copying budgets from previous period automatically;
- budget alerts/notifications;
- Windows mutation UI.

## 10. Completion checklist

- [ ] Settings exposes complete budget lifecycle.
- [ ] Existing picker/amount/draft components are reused.
- [ ] UI never owns budget math.
- [ ] Override breakdown is understandable.
- [ ] Archive is non-destructive.
- [ ] UI/accessibility/manual tests pass.

## 11. Commit

`feat(android): add budget settings experience`

## 12. Handoff to Phase 077

Budgeting is closed. Phase 077 begins automation as a separate domain and must not reuse BudgetDefinition as a scheduler or store future transactions in budget tables.
