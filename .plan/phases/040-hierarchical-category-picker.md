# Phase 040 - Hierarchical Category Picker

**Expected effort:** 2-3 focused hours
**Previous:** Phase 039
**Next:** Phase 041 - Grouped Account Picker
**Risk:** Medium
**Runtime behavior change:** Yes
**Schema/persistence change:** No

## 1. Outcome

Build the canonical hierarchical category-selection experience used by Income and Expense entry. The picker must make the Phase-024/025 category trees fast to navigate without flattening or duplicating category truth in Android UI state.

At phase end, an editor can request a category for a known transaction kind and receive one stable `CategoryId`. The picker owns navigation and presentation only; it never changes transaction kind, amount sign, or category persistence.

## 2. Why this phase follows Phase 039

The financial kernel is now complete for income, expense and transfer. Income/expense entry exists, but the category interaction is still deliberately minimal. This phase improves only category selection before richer account/tag/text controls are layered in.

## 3. Inherited state

- `CategoryId`, category kind and parent-child hierarchy exist from Phases 024-025.
- referenced categories are archival identities, not hard-deleted settings rows.
- income entry accepts only income categories; expense entry accepts only expense categories.
- Material selection-sheet, motion, haptic and accessibility contracts exist from M0.
- no transfer category is invented; transfers remain category-free unless a later explicit policy says otherwise.

## 4. Target interaction

```text
Expense editor
  -> tap Category
  -> ExpenseCategoryPicker
       top-level categories
       -> tap Education
          -> child categories
             Tuition Fees
             Books
             ...
       -> choose Tuition Fees
  -> sheet closes
  -> editor receives CategoryId only
```

Back inside a child level returns to its parent level. Back at the root dismisses the sheet. Search is intentionally deferred; the hierarchy must first be excellent without it.

On compact windows or with large text, show one level at a time. Where the window can fit two readable panes, show parent categories beside the selected parent's children. Use the same selected-category treatment and picker interaction for Income and Expense.

## 5. Files and symbols in scope

### Create
- `androidApp/.../transaction/category/CategoryPickerSheet.kt`
- `androidApp/.../transaction/category/CategoryPickerViewModel.kt` or the closest existing presentation-state seam
- `androidApp/.../transaction/category/CategoryPickerUiState.kt`
- focused Compose UI tests and previews

### Modify
- income/expense editor category field wiring only
- shared category read port only if a hierarchy query is missing

### Explicitly do not modify
- category persistence schema or lifecycle rules
- transaction sign policy
- account picker
- tags
- templates/bookmarks
- category settings/editor screens
- transfer semantics

## 6. Picker contract

Input:
- required `CategoryKind` supplied by the caller. Phase 041 will request `EXPENSE` for the linked transfer fee through the same contract as the Expense editor;
- optional current `CategoryId`;
- read-only category hierarchy.

Output:
- exactly one selectable active category ID, or cancellation.

Archived categories may remain displayable when they are already selected on an historical/editing transaction, but must not appear as normal choices for a new transaction. Parent categories may be selectable only if the domain model permits transactions at that node; do not infer this from whether children exist.

## 7. State design

Keep UI state explicit:

```text
kind
currentParentId
breadcrumb
visibleRows
selectedCategoryId
isLoading
```

Do not store a second mutable category tree in the ViewModel. Read canonical hierarchy from the application port and derive visible rows.

## 8. Material / motion contract

- use the established Household selection-sheet surface;
- preserve a clear title and current hierarchy context;
- use tonal hierarchy, not rainbow category decoration;
- child navigation uses the Phase-006 shared-axis/navigation motion;
- selection emits the established light confirmation haptic once;
- no haptic on simple scrolling;
- long category names wrap rather than truncate the financial meaning.

## 9. Implementation sequence

1. Add/read the minimum hierarchy query needed for active categories by kind.
2. Define picker state and actions: open child, go parent, select, dismiss.
3. Implement root-level rows and child affordance.
4. Implement child-level navigation and breadcrumb/title behavior.
5. Wire income and expense category fields to the picker.
6. Preserve current selection when reopening.
7. Add previews for root, child, long labels, empty state and dark mode.
8. Add focused UI tests.

## 10. Tests

Required:
- expense picker never returns an income category;
- income picker never returns an expense category;
- opening a parent shows the correct children;
- back from child returns to parent before dismissing;
- selecting a child returns its stable `CategoryId` and closes once;
- archived category is absent from new-entry choices;
- historical selected archived category can still render by name;
- rotation/recomposition does not reset hierarchy level unexpectedly;
- 200% font does not hide selection or back controls.

## 11. Manual proof

On a physical Android device, enter both Income and Expense, navigate at least two category branches, reopen a selected category, exercise predictive back, dark mode and 200% font. Confirm that selection feels faster than scrolling a flat list and that no category mutation occurs.

## 12. Non-goals

Do not add category search, favorites, recents, icons management, category editing, drag/drop ordering or analytics.

## 13. Completion checklist

- [ ] One canonical hierarchical picker serves both income and expense.
- [ ] Kind filtering is enforced outside presentation guesses.
- [ ] Archived/history behavior is correct.
- [ ] Back/navigation/accessibility behavior is proven.
- [ ] Income and expense editors consume only `CategoryId` output.
- [ ] Focused tests and visual previews pass.

## 14. Commit

`feat(android): add hierarchical transaction category picker`

## 15. Handoff to Phase 041

Phase 041 reuses the expense category picker for the optional transfer fee and adds the grouped picker for its paying account. The category belongs to the linked expense. Phase 040 integrates the shared picker into Income and Expense entry.
