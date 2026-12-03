# Phase 042 - Tag Picker and Tag Chips

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 041 - Grouped Account Picker  
**Next:** Phase 043 - Description and Payee Model  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Expose the Phase-026 tag model through a reusable multi-select tag picker and compact chips in transaction entry. Tags remain optional orthogonal labels, never category substitutes and never financial classifiers.

## 2. Inherited state

- stable `TagId` and transaction-tag relation exist;
- income/expense/transfer financial behavior is independent of tags;
- category and account selection UX are complete;
- transaction editors can accept optional metadata without changing sign/account delta.

## 3. Target interaction

```text
Tags
[ Work ] [ Reimbursable ] [+]

+ -> TagPickerSheet
     [x] Work
     [ ] Travel
     [x] Reimbursable
     ...
     Done
```

Selection order in the editor follows canonical tag ordering, not tap order, unless existing tag contract explicitly says otherwise.

## 4. Files and symbols

Create Android tag picker/chip components and focused state tests. Modify transaction draft metadata and persistence wiring only as needed to save the already-defined many-to-many relation.

Do not modify category hierarchy, create tag analytics, or introduce free-text ad-hoc tags that bypass the tag registry.

## 5. State and persistence contract

Draft holds `Set<TagId>`. UI resolves display names from the tag read port. Saving a transaction updates tag links in the same logical transaction as the transaction write where repository architecture permits. A failure must not leave half-applied tag links.

Editing an existing transaction starts from its persisted tag set. Removing a tag from a transaction removes only the relation, never the tag definition.

## 6. UX details

- selected tags render as compact assist/filter-style chips consistent with Household design tokens;
- chips have remove semantics with accessible labels;
- picker supports multi-select without dismissing after every tap;
- Done commits the picker selection to draft; system back cancels uncommitted picker changes;
- no haptic storm: light selection haptic may occur on check/uncheck, not on chip layout/recomposition.

## 7. Implementation sequence

1. Confirm transaction repository atomic tag-link update seam.
2. Extend transaction draft with immutable tag IDs.
3. Build picker state with working copy vs committed selection.
4. Build chips and remove action.
5. Wire income/expense/transfer editors.
6. Persist and reload tag links.
7. Add edit-mode tests and visual states.

## 8. Tests

- zero tags valid;
- multiple tags round-trip;
- duplicate tag ID impossible in draft/persistence;
- cancel picker preserves previous selection;
- Done applies exact selected set;
- removing chip removes relation only;
- archived/unavailable tag on historical transaction still renders safely but is not offered as new selection if lifecycle says so;
- failed transaction save does not partially rewrite tag links.

## 9. Non-goals

No tag creation/editing inside transaction entry, color taxonomy, tag search, tag analytics or automatic tagging.

## 10. Completion checklist

- [ ] Multi-select picker is reusable and accessible.
- [ ] Tags remain orthogonal to category/financial semantics.
- [ ] Persistence is atomic with transaction metadata update.
- [ ] Historical tag rendering is safe.
- [ ] All transaction types can carry tags where domain permits.

## 11. Commit

`feat(android): add transaction tag picker and chips`

## 12. Handoff to Phase 043

Phase 043 may assume structured classification inputs are complete and may now deepen human-readable transaction text fields.
