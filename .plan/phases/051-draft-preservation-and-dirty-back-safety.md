# Phase 051 - Draft Preservation and Dirty-Back Safety

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 050  
**Next:** Phase 052 - Transaction Entry Completion Gate  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Make transaction drafts resilient to navigation, configuration change and Android process recreation, with precise dirty-state/back semantics. The goal is to prevent accidental loss without turning every exit into a confirmation-dialog gauntlet.

## 2. Draft lifecycle

Distinguish:

```text
NEW_EMPTY
NEW_DIRTY
EDIT_CLEAN
EDIT_DIRTY
SAVING
SAVE_FAILED
```

Dirty state is derived from meaningful canonical draft differences, not from “a field received focus”.

For edit mode, compare against the persisted baseline snapshot. For new mode, compare against canonical defaults.

## 3. Saved-state boundary

Persist only draft presentation/input state needed to survive process recreation using Android saved-state facilities. Do **not** write unsaved drafts into `household.db` as fake transactions.

Avoid placing large objects or repository entities in saved state. Store stable IDs and primitive/value representations, then re-resolve display data.

Sensitive memo/payee text may exist in saved instance state; follow Android security constraints and README privacy rules. Do not log it.

## 4. Back behavior

- active sheet/picker dismisses first;
- clean/empty editor exits immediately;
- dirty editor requests confirmation with clear Discard / Keep editing actions;
- after successful Save, no stale dirty prompt appears;
- predictive back animation integrates with the same decision path, not a separate callback stack.

## 5. Process recreation

Restore:
- transaction kind;
- amount text/value;
- stable selected IDs;
- text fields;
- tags;
- date/time;
- editor preferences-derived layout remains re-derived, not serialized wholesale.

On restore, revalidate referenced IDs because account/category lifecycle may have changed while process was gone.

## 6. Tests

- empty editor back exits without dialog;
- focus-only interaction stays clean;
- changing then restoring a field to baseline becomes clean;
- dirty new/edit editor prompts once;
- process recreation restores exact draft values;
- stale account/category after restore becomes explicit validation error, not silent substitution;
- successful save clears saved draft state;
- failed save preserves it;
- predictive back and toolbar back share one policy.

## 7. Manual proof

Use Android developer option “Don't keep activities” or equivalent process recreation test. Build a partially completed income, expense and transfer draft, background/kill/recreate, and prove restoration. Exercise dirty-back with keyboard and sheets open.

## 8. Non-goals

No long-term draft inbox, cloud draft sync, autosave to ledger, undo history or multi-draft tabs.

## 9. Completion checklist

- [ ] Dirty state is semantic, not focus-based.
- [ ] Unsaved draft survives supported recreation.
- [ ] No fake transaction is persisted.
- [ ] Back/predictive-back policy is unified.
- [ ] Save success/failure interacts correctly with draft state.

## 10. Commit

`feat(android): harden transaction draft lifecycle`

## 11. Handoff to Phase 052

Phase 052 may assume the editor is functionally complete and resilient. It must certify daily-use quality before cards/installments begin extending it.
