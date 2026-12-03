# Phase 050 - Unified Income Expense Transfer Editor Shell

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 049  
**Next:** Phase 051 - Draft Preservation and Dirty-Back Safety  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Create the unified transaction-entry shell that presents Income, Expense and Transfer as one coherent product surface while preserving their separate domain/application services underneath.

## 2. Architecture rule

**Unified UI does not mean unified financial command.**

```text
TransactionEditorRoute
  kind = INCOME | EXPENSE | TRANSFER
       |
       +-> IncomeDraft / CreateIncome
       +-> ExpenseDraft / CreateExpense
       +-> TransferDraft / CreateTransfer
```

Do not create a giant nullable `UniversalTransactionCommand` with fields for every kind.

## 3. Type switching

Switching type is a draft transformation, not transaction conversion in persistence. Define an explicit policy:
- amount may carry if currency/account compatibility permits;
- description/payee/memo may carry;
- category is cleared when switching income<->expense because kind differs;
- transfer source may derive from prior expense account only if explicit and safe; otherwise clear;
- transfer destination has no income/expense equivalent and is cleared;
- tags may carry because orthogonal;
- no persisted row exists until Save.

Prompt or prevent switching when doing so would discard significant dirty fields only if necessary; avoid modal fatigue.

## 4. UI structure

Use a Material 3 segmented control/tab treatment appropriate to the established design system. Transaction type is visually prominent but not oversized. Content below reuses the canonical fields/pickers from Phases 040-049.

The editor should feel like one screen, not three screens stacked behind tabs. Preserve focus intelligently when switching kind; dismiss incompatible picker/sheet state first.

## 5. Navigation entry points

The floating/add action should open the unified editor at the configured/default kind. Existing direct deep links may request a kind. Editing an existing transaction opens locked to its persisted kind unless a later explicit conversion feature is designed; do not allow edit-time kind conversion here.

## 6. Tests

- type switch transforms only allowed draft fields;
- category cleared across income/expense kind change;
- no TransactionId created on switch;
- transfer destination never leaks into income/expense;
- Save routes to the correct service exactly once;
- edit mode cannot change persisted kind;
- selected type survives recomposition/process state restoration seam;
- TalkBack announces selected type and control role;
- golden states cover all three kinds in light/dark and compact width.

## 7. Manual proof

From one editor session switch Income -> Expense -> Transfer -> Expense, entering representative fields between switches. Verify no hidden stale value can create an unintended financial result. Save one of each and inspect persisted kinds/account deltas.

## 8. Non-goals

No card/installment/repeat controls yet; those later capabilities plug into this shell through explicit extensions.

## 9. Completion checklist

- [ ] One coherent editor shell exists.
- [ ] Financial commands remain kind-specific.
- [ ] Type-switch carry/clear policy is explicit and tested.
- [ ] Edit mode cannot mutate transaction kind.
- [ ] All existing entry UX contracts are reused, not duplicated.

## 10. Commit

`refactor(android): unify transaction entry shell`

## 11. Handoff to Phase 051

Phase 051 may assume one editor shell owns draft presentation and may now make draft loss/recreation behavior robust.
