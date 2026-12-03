# Phase 046 - Configurable Field Visibility and Input Ordering

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 045  
**Next:** Phase 047 - Transaction Template and Bookmark Domain and Persistence  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Introduce typed transaction-entry presentation preferences for field visibility and ordering, matching the useful configurability seen in Money Manager without turning the editor into a generic form-builder.

## 2. Scope decision

Configuration may control presentation of already-existing optional fields. It may **not** remove required financial fields or change validation/accounting.

Canonical configurable field IDs are a closed typed set, for example:

```text
DESCRIPTION
PAYEE
MEMO
TAGS
DATE_TIME
```

Amount, transaction kind, required account(s), required category for income/expense and Save cannot be hidden.

## 3. Persistence

Store preferences in the application settings store, not `household.db` financial tables. Use the existing platform settings seam chosen by README/M0. Version/validate the preference model so corrupt or obsolete ordering falls back safely to defaults.

## 4. Files and symbols

Create shared/presentation-safe `TransactionEntryPreferences` contract if cross-platform consumption is needed, Android settings adapter, and editor field-order projection. Do not create a reflection-driven form engine.

## 5. Rendering algorithm

1. Start from the canonical field registry for current transaction kind.
2. Remove optional fields explicitly hidden.
3. Apply persisted order only to configurable fields.
4. Insert non-configurable required fields at their fixed semantic positions.
5. Ignore unknown stale field IDs safely and surface them to settings migration/cleanup if needed.

The result must be deterministic.

## 6. UX

This phase only makes the editor honor preferences and establishes the preference model. Full Settings UI may be completed in the later Settings milestone. Provide a minimal developer/test seam if no user-facing settings page exists yet; do not build the entire Settings product early.

## 7. Tests

- required fields cannot be hidden through malformed preferences;
- optional field hide/show works;
- custom order is deterministic;
- stale/unknown field ID does not crash editor;
- preference corruption falls back to canonical defaults;
- income/expense/transfer expose only fields valid for that kind;
- changing preferences never changes persisted transaction values.

## 8. Non-goals

No arbitrary custom fields, scripting, per-category layouts, dynamic schema, drag/drop Settings UI, or conditional business rules.

## 9. Completion checklist

- [ ] Typed bounded preference model exists.
- [ ] Editor derives layout deterministically.
- [ ] Required financial controls are structurally protected.
- [ ] Preference storage is outside financial ledger DB.
- [ ] Default layout remains premium without customization.

## 10. Commit

`feat(android): add bounded transaction entry preferences`

## 11. Handoff to Phase 047

Phase 047 may now persist reusable transaction templates against the stable editor field vocabulary.
