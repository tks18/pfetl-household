# Phase 029 — Income Entry Experience

**Target release:** `v0.3.0`
**Expected effort:** 4 focused hours
**Previous:** Phase 028 — Income Transaction Persistence
**Next:** Phase 030 — Expense Transaction Persistence
**Risk:** Medium — first production financial-entry UX
**Runtime behavior change:** Adds Android Add Income flow
**Schema/persistence change:** None

## 1. Outcome

Build the first production-quality Android transaction-entry experience around `CreateIncome`, proving the M0 design/form/navigation foundations under a real financial workflow.

The goal is fast daily capture with clear validation and safe duplicate prevention, not a generic CRUD screen.

## 2. Screenshot/workflow evidence

The supplied live app corpus shows a compact transaction editor with:

- Income / Expense / Transfer mode;
- amount as the visual priority;
- category;
- account;
- date/time;
- optional note/tag/description areas;
- Save / Continue style action.

Household preserves the fast interaction shape while using the previously defined Material 3 Expressive system. Richer fields/pickers arrive in later dedicated phases and must not be prematurely recreated here.

## 3. Route/state/action architecture

Create an Android feature slice, conceptually:

```text
IncomeEntryRoute
IncomeEntryScreen
IncomeEntryViewModel
IncomeEntryUiState
IncomeEntryAction
IncomeEntryEffect (only if one-shot effects are required)
```

Suggested state:

```kotlin
data class IncomeEntryUiState(
    val amountText: String,
    val selectedAccountId: AccountId?,
    val selectedCategoryId: CategoryId?,
    val financialDate: LocalDate,
    val occurredTime: LocalTime?,
    val isSaving: Boolean,
    val validation: IncomeEntryValidation,
)
```

UI state stores stable IDs, not whole mutable Account/Category entities.

## 4. Required fields in this phase

```text
Amount
Income Category
Destination Account
Financial Date
optional time if the shared date/time primitive already supports it
Save
Save & Continue / Continue if present in the approved M0 interaction contract
```

Do not add the full later fields yet:

```text
Tag picker
rich memo/payee
transaction templates
repeat schedule
attachments/evidence
installments
```

## 5. Selector behavior

Dedicated rich Category/Account picker phases are later. This phase may use the bounded selector/bottom-sheet primitives from Phase 010.

Income Category selector:

```text
CategoryKind.INCOME only
ACTIVE only
visibleInSelectors=true
```

Account selector:

```text
ACTIVE
visibleInSelectors=true
```

Rows use IDs internally and resolve current labels for display.

## 6. Amount input

The user enters a non-zero signed income amount in Account currency. Positive values are normal income; negative values are explicitly presented as an **Income correction / deduction** state while the persisted kind remains INCOME.

Compose does not convert to signed ledger delta.

Flow:

```text
text input
-> exact Money parser
-> CreateIncomeCommand
-> application service
-> TransactionPolicy
```

No Double/Float parsing.

Invalid/overflow input must remain a validation state, never silently clamp.

## 7. Save behavior and duplicate protection

On Save:

1. synchronously reject obvious incomplete UI state;
2. set `isSaving=true`;
3. disable primary save action against rapid double tap;
4. invoke CreateIncome once;
5. success haptic only after commit result;
6. navigate/clear according to action;
7. failure keeps the draft intact and re-enables Save.

A recomposition may never re-fire the save call.

## 8. Save vs Save & Continue

Both actions call the same financial application service.

Only post-success behavior differs.

In this phase, keep carry-forward conservative:

```text
amount -> clear
category -> may clear unless M0 form contract already specifies otherwise
account -> may retain only if explicitly chosen in the approved interaction design
date -> current selected date retained
```

Phase 049 later owns the complete continuous-entry policy. Do not preempt it with hidden preferences.

## 9. Back/navigation safety

At minimum:

```text
empty/clean draft -> back exits
changed draft -> confirm discard or continue editing
saving -> back does not cause duplicate/half-state
```

Predictive back must use the same decision path as toolbar back.

Phase 051 later deepens draft preservation/process recreation.

## 10. Accessibility and IME

Required:

- amount field meaningful TalkBack label;
- validation error announced;
- selectors expose role/state;
- Save has clear enabled/disabled semantics;
- 200% font does not hide primary action;
- IME action/order follows visual flow;
- no color-only validation;
- touch targets meet M0 baseline.

## 11. Files in scope

### Create

```text
androidApp/.../transactions/income/IncomeEntryRoute.kt
IncomeEntryScreen.kt
IncomeEntryViewModel.kt
IncomeEntryUiState.kt
IncomeEntryAction.kt
previews
UI/state tests
screenshot/golden cases
```

### Modify

- navigation graph/destination registration;
- Android composition root;
- Add transaction launcher only enough to expose Income.

### Do not modify

- expense editor;
- transfer editor;
- canonical transaction policy;
- SQLDelight transaction schema;
- rich picker infrastructure reserved for 040/041;
- tags/notes/templates/repeat.

## 12. Required UI/state tests

```text
amount_required
account_required
income_category_required
negative_income_enters_correction_state
save_disabled_while_saving
double_tap_invokes_use_case_once
application_validation_error_preserves_draft
success_clears_or_navigates_exactly_once
back_on_dirty_draft_prompts
back_on_clean_draft_exits
income_selector_never_shows_expense_category
hidden_archived_account_not_selectable
```

## 13. Screenshot/golden matrix

At minimum:

```text
empty
partially filled
valid
validation errors
saving
application failure
light
dark
200% font
long account/category labels
keyboard visible
```

Dynamic color may be included if already part of the M0 test harness.

## 14. Physical-device acceptance

1. open Add Income from the intended launcher;
2. enter amount;
3. choose income category;
4. choose account;
5. change date;
6. save;
7. verify balance change through a debug/read surface or integration hook;
8. repeat with invalid amount and confirm no transaction is created;
9. rapidly tap Save and prove one row only;
10. test predictive back with dirty draft.

## 15. Non-goals

- unified transaction editor;
- category/account management from inside picker;
- autocomplete;
- tag chips;
- evidence;
- recurrence;
- analytics.

## 16. Completion checklist

- [ ] Income flow is production-shaped, not a demo form.
- [ ] ViewModel delegates financial creation to CreateIncome only.
- [ ] No UI delta arithmetic exists.
- [ ] Selector eligibility matches application rules.
- [ ] Duplicate save is structurally prevented.
- [ ] Failure preserves user input.
- [ ] Accessibility/golden matrix passes.
- [ ] Physical-device happy/error/back paths pass.

## 17. Handoff to Phase 030

Phase 030 extends the same canonical persistence architecture with EXPENSE. It must not fork a second transaction repository or copy income orchestration wholesale when a shared seam is genuinely identical.

## 18. Consolidated M2 amendment — Cross-currency Income Entry (2026-12-06)

`IncomeEntryScreen` and `IncomeEntryViewModel` now expose an optional transaction currency selector (shown when `> 1` active currency exists) and an animated `TransactionForeignExchangeCard` when the selected currency differs from the selected account currency. Users may enter either the settled account-currency amount (deriving the exact rate) or an exact `DIRECT` rate (`1 FOREIGN = rate ACCOUNT`, `HALF_UP` rounding), with zero floating-point math and polite live-region provenance preview.
