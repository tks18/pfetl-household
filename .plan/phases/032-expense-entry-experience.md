# Phase 032 — Expense Entry Experience

**Target release:** `v0.3.0`
**Expected effort:** 4–5 focused hours
**Previous:** Phase 031 — Expense Rebate and Correction Semantics
**Next:** Phase 033 — Paired Transfer Persistence
**Risk:** Medium–High — highest-frequency daily capture flow
**Runtime behavior change:** Adds Android Add Expense with rebate/correction support
**Schema/persistence change:** None

## 1. Outcome

Build the production Android EXPENSE entry flow on top of `CreateExpense`, including an understandable negative-amount rebate/correction state, while reusing only the genuinely common pieces from Income entry.

Expense entry is expected to be the highest-frequency workflow. It must be fast, predictable, accessible, and impossible to accidentally reinterpret a rebate as income.

## 2. Live workflow evidence

The screenshot corpus shows Expense as a first-class transaction mode with amount, category, account, date/time and save/continue affordances near the top of the workflow. Category selection is hierarchical and Account selection is explicit.

Household should preserve speed while modernizing hierarchy/feedback. Later phases own the richer pickers and extra optional fields.

## 3. Feature slice

Create beside Income:

```text
ExpenseEntryRoute
ExpenseEntryScreen
ExpenseEntryViewModel
ExpenseEntryUiState
ExpenseEntryAction
ExpenseEntryEffect if required
```

Do not create a giant generic `TransactionEntryViewModel<T>`.

Share components such as amount field/date row/primary action only when they have identical interaction contracts.

## 4. UI state

Conceptually:

```kotlin
data class ExpenseEntryUiState(
    val amountText: String,
    val amountMeaning: ExpenseAmountMeaning,
    val selectedAccountId: AccountId?,
    val selectedCategoryId: CategoryId?,
    val financialDate: LocalDate,
    val occurredTime: LocalTime?,
    val isSaving: Boolean,
    val validation: ExpenseEntryValidation,
)

enum class ExpenseAmountMeaning {
    EXPENSE,
    REBATE_OR_CORRECTION,
}
```

`amountMeaning` is derived presentation state, not persisted financial kind.

## 5. Amount interaction

The amount control accepts signed decimal input supported by the exact Money parser.

Presentation:

```text
+ amount / ordinary positive input
-> normal Expense context

negative amount
-> explicit helper/badge: Rebate / correction
-> kind still EXPENSE
```

Do not hide the sign and silently flip it behind the user.

Do not use only color to communicate rebate state.

## 6. Category/account selection

Expense category selector shows only:

```text
CategoryKind.EXPENSE
ACTIVE
visibleInSelectors=true
```

Account selector follows Phase-021 new-entry eligibility.

The UI must not assume asset-only. A later credit-card Account can use the same canonical expense editor/application path once card-specific profile UX is added.

## 7. Save contract

Compose sends:

```text
CreateExpenseCommand(
  accountId,
  categoryId,
  signed MoneyAmount,
  date/time
)
```

The ViewModel never computes:

```text
accountDeltaMinor
liabilityOutstanding
net expense
```

Save and Save & Continue invoke the exact same application write path.

Success feedback occurs only after commit.

## 8. Error behavior

Examples:

```text
zero -> inline validation, no save
invalid numeric text -> inline validation
Long overflow -> inline/domain error
stale archived category -> application failure; keep draft, require reselection
stale archived account -> application failure; keep draft, require reselection
persistence failure -> error state; keep draft
```

Never substitute a default Account/Category after a stale selection.

## 9. Back/duplicate safety

Match Income flow:

- dirty draft prompts;
- clean draft exits;
- predictive/toolbar/system back share policy;
- rapid double Save invokes one in-flight request;
- failure re-enables Save without clearing fields.

Phase 051 later owns full process-recreation draft preservation.

## 10. Files in scope

### Create

```text
androidApp/.../transactions/expense/ExpenseEntryRoute.kt
ExpenseEntryScreen.kt
ExpenseEntryViewModel.kt
ExpenseEntryUiState.kt
ExpenseEntryAction.kt
previews/goldens/UI tests
```

### Modify

- Add transaction launcher/navigation;
- Android composition root;
- genuinely shared entry components only where proven common.

### Do not modify

- CreateExpense financial semantics;
- transaction schema;
- transfer UI/domain;
- card/installment controls;
- rich category/account picker phases 040/041;
- tags phase 042;
- description/payee phase 043;
- templates/repeat/evidence.

## 11. ViewModel/action examples

Actions should be explicit, for example:

```text
AmountChanged(text)
AccountSelected(accountId)
CategorySelected(categoryId)
DateSelected(date)
TimeSelected(time)
SavePressed
SaveAndContinuePressed
BackRequested
DiscardConfirmed
```

Avoid generic `FieldChanged(name, Any)`.

## 12. Required state/UI tests

```text
positive_amount_shows_expense_state
negative_amount_shows_rebate_state
negative_amount_still_builds_expense_command
zero_amount_blocks_save
expense_selector_never_shows_income_category
hidden_or_archived_category_not_selectable
hidden_or_archived_account_not_selectable
include_in_totals_false_account_can_be_selected
double_save_invokes_use_case_once
save_failure_preserves_signed_amount_and_selections
successful_save_feedback_after_commit_only
dirty_back_prompts
clean_back_exits
```

## 13. Golden matrix

Capture at least:

```text
empty expense
valid ordinary expense
negative rebate state
validation error
saving
persistence failure
long category/account labels
light
dark
200% font
keyboard visible
```

Rebate meaning must remain visible in grayscale/color-blind contexts.

## 14. Physical-device acceptance

Run these journeys:

### Ordinary expense

```text
starting asset balance +1000
enter expense +100
save
-> exactly one EXPENSE row
-> delta -100
-> balance +900
```

### Rebate

```text
enter expense -25
save
-> exactly one EXPENSE row
-> delta +25
-> balance +925
```

### Liability fixture/dev surface

```text
starting raw liability -100
enter rebate -25
-> delta +25
-> raw liability -75
-> outstanding +75
```

Also test rapid double tap, predictive back, rotation/process recreation to the extent already supported by the M0 harness, and TalkBack traversal.

## 15. Performance expectations

Entry screen should not issue database reads on every recomposition.

Load selector/read data through ViewModel/application streams and collect lifecycle-aware state.

Saving is one application call. No busy polling for balance confirmation.

## 16. Non-goals

- unified income/expense/transfer editor shell;
- search/autocomplete;
- transaction detail screen;
- category/account creation from picker;
- evidence;
- automation;
- analytics.

## 17. Completion checklist

- [ ] Expense editor is production-shaped.
- [ ] Positive and negative entered amounts are both understandable.
- [ ] Persisted kind remains EXPENSE for rebate.
- [ ] UI performs no ledger/liability arithmetic.
- [ ] Selectors obey kind/lifecycle rules.
- [ ] Duplicate save is prevented.
- [ ] Failure preserves draft.
- [ ] Golden/accessibility matrix passes.
- [ ] Physical-device ordinary/rebate flows reconcile exactly.

## 18. Handoff to Phase 033

The application now has canonical user-created INCOME and EXPENSE paths. Phase 033 may introduce paired transfers as a new aggregate over two canonical transfer legs. It must preserve TransactionPolicy sign rules and must not model a transfer as income+expense.

## 19. Consolidated M2 amendment — Cross-currency Expense Entry (2026-12-06)

`ExpenseEntryScreen` and `ExpenseEntryViewModel` share the Material 3 Expressive `TransactionCurrencySelectorField`, `TransactionCurrencySelectionSheet`, and `TransactionForeignExchangeCard` with Income Entry (`Settled amount` and `Exchange rate` segmented modes, zero floating-point conversion, and negative rebate support across foreign and account currencies).
