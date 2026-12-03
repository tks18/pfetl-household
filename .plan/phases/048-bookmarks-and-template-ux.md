# Phase 048 - Bookmarks and Template UX

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 047 - Transaction Template Domain  
**Next:** Phase 049 - Transaction Detail Read Model  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Build the Android bookmark/template experience: save current draft as a named template, browse templates, apply one to the current editor, reorder/delete/manage them, and make the common case genuinely faster than re-entering repeated transactions.

## 2. Interaction contract

Entry editor exposes a lightweight template affordance, not a permanent giant panel.

```text
bookmark/template action
 -> TemplateSheet
      Salary
      Rent
      Fuel
      Transfer to Savings
      ...
 -> tap
 -> preview/resolve
 -> apply patch to draft
 -> user reviews
 -> Save through normal service
```

Applying never auto-saves.

## 3. Save-as-template

From a valid or partially valid draft, user can choose `Save as template`, provide a name and choose whether amount is included if product supports that option. Do not capture current date/time. Long-form notes are outside this milestone and are never captured by templates.

## 4. Invalid/stale template behavior

If referenced account/category is archived or unavailable:
- show template as unavailable with reason;
- allow edit/delete;
- do not silently choose another account/category;
- applying may patch the still-valid fields while leaving invalid required fields unresolved only if this behavior is explicit and clear. Prefer fail-to-apply for the first implementation if ambiguity remains.

## 5. UI quality

Use Material 3 list/sheet patterns, semantic icons and subtle motion. Template rows should communicate kind and key defaults without exposing database concepts. Support dark mode, 200% font and TalkBack. Reordering, if implemented here, must be accessible without drag-only interaction.

## 6. Tests

- apply template changes only represented fields;
- current date/time remains current;
- applying transfer template does not create transfer until Save;
- stale template cannot silently create wrong transaction;
- save-as-template excludes TransactionId and audit timestamps;
- delete template leaves ledger untouched;
- repeated apply does not duplicate tags in draft;
- accessibility exposes template name, kind and unavailable reason.

## 7. Manual proof

Create templates for salary, fuel expense and a transfer. Apply each from a fresh editor and confirm the transaction can be completed with materially fewer taps. Archive one referenced category/account and verify safe stale behavior.

## 8. Non-goals

No scheduling, recurrence, automation execution, cloud template sync or AI template suggestions.

## 9. Completion checklist

- [ ] Template browse/apply/save/delete flows are complete.
- [ ] Apply is reviewable and never auto-saves.
- [ ] Stale references fail safely.
- [ ] Daily-use tap reduction is manually demonstrated.

## 10. Commit

`feat(android): add transaction templates and bookmarks`

## 11. Handoff to Phase 049

Phase 049 may build the canonical transaction-detail projection over the now-stable financial and entry models. It must remain read-only and must not recreate transaction semantics in presentation code.
