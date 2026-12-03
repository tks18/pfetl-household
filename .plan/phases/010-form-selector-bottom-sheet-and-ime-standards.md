# Phase 010 - Form, Selector, Bottom-Sheet and IME Standards

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 009  
**Next:** Phase 011 - Accessibility Baseline and Reduced-Motion Contract  
**Risk:** Medium  
**Runtime behavior change:** Android gains canonical input/selection interaction primitives  
**Schema/persistence change:** None

## 1. Outcome

Define and prove the Android interaction grammar that all later transaction/account/category/settings forms will use: text entry, money entry shell, field errors, selector rows, modal bottom-sheet selection, keyboard actions, focus movement and save/cancel semantics.

The phase must produce reusable interaction primitives and a synthetic form harness. It must **not** create the real transaction editor or any financial persistence.

## 2. Why this phase exists now

The live Money Manager corpus shows that daily usability depends heavily on fast hierarchical selection and dense but understandable forms. Category/account selection is not well served by generic dropdowns, and transaction entry will later require predictable IME progression, amount entry, validation and modal selection.

Phase 009 supplied page/state/list primitives. Phase 010 now fixes input behavior before dozens of feature forms can diverge.

## 3. Inherited state

Phase 009 guarantees:

- stable root shell/navigation;
- PFETL visual tokens, motion and haptics;
- reusable page/section/list/state components;
- no form/selector standard and no finance model.

## 4. Form-state principle

Reusable UI controls own **interaction state**, not business truth.

A feature ViewModel will eventually own values such as amount/account/category/date. The reusable component receives value, validation state and callbacks.

Do not create a generic reflection-driven form framework.

Preferred pattern:

```text
Feature UiState
   -> explicit field props
Composable
   -> emits typed/user action
ViewModel
   -> validates / updates state
```

The component may keep ephemeral UI state such as whether a password is visible or a sheet is expanded, but not authoritative feature data.

## 5. Canonical input primitives

### `HouseholdTextField`

Wrap stable Material 3 text-field behavior only where PFETL adds consistent semantics:

- label/supporting/error placement;
- design tokens;
- enabled/read-only state;
- IME action;
- optional leading/trailing content;
- accessibility error association.

Do not hide the underlying `TextFieldState`/text-input behavior behind a home-grown string model if the pinned stable API provides the correct stateful pattern.

### `HouseholdMoneyField`

This is **not yet a `MoneyAmount` editor** because currency/domain integration belongs later.

It establishes interaction rules:

- numeric/decimal keyboard;
- locale-aware decimal separator presentation strategy;
- optional sign entry because rebates/opening balances later need signed amounts;
- no binary floating-point parsing;
- raw editable text remains separate from future canonical minor-unit conversion;
- selection/cursor behavior remains natural during edits.

Do not prematurely round or convert to `Double`.

### `HouseholdSelectorField`

Looks like a form field but is selection-driven rather than editable text.

Contract:

```text
label
selected primary text
optional supporting text
optional leading visual
error/supporting state
onOpen
```

It must be accessible as one actionable control and visually distinct from disabled text input.

### `HouseholdSelectionSheet`

Canonical modal selection container for future accounts/categories/tags where a bottom sheet is appropriate.

Provides:

- title;
- optional search slot (no search implementation yet);
- scrolling content slot;
- optional confirmation action for multi-select;
- dismiss/cancel behavior;
- IME/inset handling;
- predictive-back/dismiss behavior delegated to stable Material/platform APIs.

It does not know about accounts/categories.

## 6. Focus and IME contract

Later transaction entry must be fast with one thumb and keyboard.

Establish now:

- every text field can declare `Next`, `Done`, or other relevant IME action;
- `Next` requests the next logical focus target supplied by the feature, not DOM-like implicit guessing;
- `Done` clears focus only when the feature action does not require keeping the keyboard;
- selector fields do not accidentally trigger the software keyboard;
- opening a selector sheet clears or preserves focus deliberately to prevent keyboard + sheet collisions;
- system back dismisses IME before escaping a form when platform behavior naturally does so;
- bottom sheets respect IME and navigation-bar insets.

Do not add a global focus manager singleton.

## 7. Validation presentation

A field error is a state, not an exception.

Rules:

```text
untouched/valid -> normal supporting text if any
invalid         -> error styling + concise message
saving          -> feature decides whether fields remain enabled
read-only       -> visually readable, not styled as an error
```

Validation should not flash errors before the user has meaningfully interacted unless the feature requires immediate validation.

Reusable fields must accept validation messages but never implement financial rules such as “amount must be > 0”.

## 8. Files in scope

### Create

Under `androidApp/.../ui/component/form/` or the closest Phase-009 convention:

- text field wrapper;
- money-entry shell;
- selector field;
- selection-sheet container;
- field validation/supporting model if a small typed model improves consistency;
- synthetic form preview/test harness.

### Modify

- shared UI tokens only for a proven missing form spacing/shape token;
- no product destination should become a real feature form.

### Explicitly do not modify/create

- `shared/feature/transactions`;
- currency parsing/domain conversion;
- SQLDelight;
- account/category repositories;
- real transaction editor;
- date/time picker policy beyond what is required to prove form composition;
- custom keyboard;
- generic form schema/reflection framework.

## 9. Material and API choices

Use stable Material 3 APIs from the pinned baseline. Material 3 1.5.0 is stable and has continued migration toward stateful controls; prefer current stable stateful APIs over deprecated value/onValueChange overloads when applicable. citeturn169164search0

Use Material modal bottom sheet behavior unless a demonstrated interaction problem requires otherwise. Do not build custom sheet physics.

## 10. Synthetic form harness

Create a debug/test-only composable demonstrating:

```text
Name text field
Amount field
Selector field
Second text field
Primary action
```

It exists solely to verify:

- focus progression;
- keyboard type/action;
- validation presentation;
- sheet opening/dismissal;
- IME + sheet insets;
- 200% font;
- compact/wide layout.

Do not add the harness to production navigation. It may live in previews/tests or a debug-only route if instrumentation requires it.

## 11. Implementation sequence

1. Inspect stable Material text-field and bottom-sheet APIs in the pinned dependencies.
2. Define field/validation API shape without business types.
3. Implement text field and selector field first.
4. Implement money-entry shell preserving raw decimal text and sign without canonical conversion.
5. Implement selection-sheet container using stable Material behavior.
6. Build synthetic form harness.
7. Wire explicit focus requester sequence and IME actions in the harness.
8. Test keyboard/sheet interaction and predictive-back dismissal.
9. Add previews for valid/error/disabled/read-only states.
10. Remove any workaround that duplicates platform behavior once the stable API proves sufficient.

## 12. Required tests

At minimum:

```text
selector field click -> opens sheet callback, does not request text keyboard
text field invalid   -> error semantics/message exposed
money field          -> accepts signed decimal editing without Double conversion
IME Next             -> moves to explicitly configured next target
IME Done             -> clears focus in harness
sheet back/dismiss   -> returns to form without losing committed feature state
200% font            -> labels/error/action remain readable
```

Also verify no raw reusable component imports transaction/account/category domain types.

## 13. Manual QA

On emulator/device:

1. enter text in first field;
2. press Next and verify focus moves once;
3. enter a signed/decimal amount and edit digits in the middle without cursor jumping unexpectedly;
4. open selector while keyboard is visible;
5. dismiss selector with gesture/back;
6. trigger field error and confirm TalkBack announces the error meaningfully;
7. rotate/resize if supported and confirm typed harness state is not unexpectedly lost;
8. repeat at 200% font.

## 14. Design constraints

Forms should feel fast and quiet. Avoid expressive motion on every focus change. Selection-sheet entrance uses the stable Material motion; haptic is reserved for meaningful selection/confirmation if later feature UX calls for it.

Do not turn every selector into a bottom sheet blindly. This phase provides the standard when a sheet is appropriate; later wide-screen/desktop features may use dialogs or side panes.

## 15. Non-goals

Do not:

- implement transaction validation;
- implement currency/minor-unit conversion;
- implement category/account search;
- implement multi-select tags;
- implement date/time pickers;
- persist input state;
- create ViewModel base classes for forms.

## 16. Completion checklist

- [ ] Canonical text, money-shell and selector fields exist.
- [ ] Canonical selection-sheet container exists.
- [ ] Validation/error semantics are consistent and accessible.
- [ ] Explicit IME/focus progression is proven in the synthetic harness.
- [ ] Selector/sheet interaction behaves correctly with IME and predictive back.
- [ ] No financial/domain behavior leaked into reusable UI.
- [ ] 200% font and compact/wide harness states are usable.
- [ ] `verifyFast` and relevant visual/UI checks pass.

## 17. Commit

```text
feat(android): standardize household form interactions
```

## 18. Handoff to Phase 011

Phase 011 may assume:

- root navigation and reusable surfaces are stable;
- forms, selector fields, bottom sheets and IME/focus behavior have one canonical implementation;
- components have baseline semantics but the application has not yet undergone a systematic accessibility/reduced-motion audit;
- no finance/persistence features exist.
