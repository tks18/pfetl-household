# Phase 046 - Input Order, Continuous Entry and IME Flow

**Target release:** `v0.3.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 045 - Financial Date, Optional Time and Time-Zone Semantics  
**Next:** Phase 047 - Transaction Template Domain  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Preference persistence only; no financial schema change

## 1. Outcome

Turn the existing transaction editors into a fast daily-entry system by defining configurable field visibility/order, deterministic focus/IME behavior, and `Save & Continue` semantics in one phase.

The feature must optimize entry without allowing preferences to change financial validation or canonical transaction meaning.

## 2. Why these concerns belong together

Field order, keyboard flow and continuous entry are one interaction system:

```text
configured visible fields
        ↓
focus graph / IME next actions
        ↓
Save or Save & Continue
        ↓
new draft with explicit carry-forward policy
```

Splitting them across unrelated phases previously caused roadmap drift. This phase owns the entire fast-entry interaction contract.

## 3. Field vocabulary

Use stable field keys, not display strings:

```text
AMOUNT
CATEGORY
ACCOUNT
SOURCE_ACCOUNT
DESTINATION_ACCOUNT
DESCRIPTION
PAYEE
TAGS
FINANCIAL_DATE
TIME
```

Transaction-kind-specific required fields remain required even if a malformed preference attempts to hide them.

There is no `MEMO` field.

## 4. Preference contract

Persist presentation preferences outside financial tables, using DataStore or the already-approved settings mechanism.

Conceptually:

```kotlin
data class EntryLayoutPreference(
    val kind: EditorKind,
    val orderedFields: List<EntryFieldKey>,
    val optionalHiddenFields: Set<EntryFieldKey>
)
```

Validation must repair/reject:

- duplicate field keys;
- unknown keys;
- missing required fields;
- impossible source/destination arrangement for transfer;
- fields unsupported by the transaction kind.

Preferences never bypass domain/service validation.

## 5. Required-field authority

Examples:

```text
INCOME
amount + destination account + income category + financial date required

EXPENSE
amount + source account + expense category + financial date required

TRANSFER
amount + source + destination + financial date required
```

Exact cross-currency requirements continue to come from TransferService, not preference logic.

## 6. Focus graph and IME

Generate focus order from the effective visible ordered field list.

Rules:

- text/amount fields use `Next` when another focusable field follows;
- final text field uses a context-appropriate action, never accidental Save if validation is incomplete;
- picker fields participate in logical traversal without fake text focus;
- after selecting a picker item, focus advances only according to the configured flow;
- error focus moves to the first invalid required field;
- 200% font and keyboard-visible layouts keep primary actions reachable.

Do not scatter hard-coded `FocusRequester` chains through composables.

## 7. Save & Continue contract

Expose two explicit actions where useful:

```text
Save
Save & Continue
```

Both call the same canonical create service.

`Save & Continue` may create the next draft only after persistence succeeds.

### Carry-forward policy

Default first implementation:

```text
reset:
  amount
  description
  payee
  tags

retain:
  transaction kind
  financial date
  optional time policy only if explicitly chosen

configurable/intentional carry:
  account/category only if product decision is explicit and visually clear
```

Do not silently carry sensitive or financially consequential fields merely because it saves taps.

If the retained-field policy is configurable, keep it bounded to an approved whitelist.

## 8. Duplicate-submit safety

While save is in flight:

- disable/serialize Save actions;
- one user intent produces at most one financial aggregate;
- ViewModel/application command uses an explicit submission token or equivalent local guard;
- do not rely solely on button disabled state.

After failure the original draft remains intact.

## 9. Process recreation

Preference state persists through DataStore.

Current draft restoration remains editor state, not a fake pending database transaction.

This phase must cooperate with Phase 051's later dirty/edit safety rather than inventing a second draft store.

## 10. Android state/actions

Explicit actions should include the equivalent of:

```text
FieldChanged
PickerRequested
PickerResult
Submit
SubmitAndContinue
SubmissionSucceeded
SubmissionFailed
```

Side effects such as navigation or haptics are emitted once, not represented as sticky UiState booleans.

## 11. Tests

### Preference

- required field cannot be hidden;
- duplicates rejected/repaired deterministically;
- unknown key rejected;
- transfer source/destination remain present;
- preference change cannot modify existing transaction data.

### Focus/IME

- focus follows effective configured order;
- hidden optional field skipped;
- validation focuses first invalid required field;
- picker return resumes correct flow.

### Continuous entry

- success creates exactly one transaction;
- Save & Continue creates new draft only after success;
- failed save keeps all entered values;
- rapid double-submit creates one aggregate;
- retained/reset fields follow documented policy exactly;
- newly created draft gets new identity context and never reuses TransactionId/TransferPairId.

## 12. Manual proof

On a physical device configure at least two field orders, enter five expenses using Save & Continue, then one income and one transfer. Record whether the keyboard/picker flow requires unnecessary taps or focus jumps.

Confirm directly in SQLite that five Save & Continue actions created five and only five financial aggregates.

## 13. Non-goals

No templates, automation, recurrence, transaction detail screen, notes, card behavior or AI prediction.

## 14. Completion checklist

- [ ] Stable field-key preference model exists.
- [ ] Required fields cannot be hidden/reordered into an invalid contract.
- [ ] IME/focus derives from effective order.
- [ ] Save & Continue uses the same canonical financial services.
- [ ] Duplicate submission is prevented beyond UI button state.
- [ ] Carry-forward/reset policy is documented and tested.

## 15. Handoff to Phase 047

Phase 047 may now persist reusable transaction intent as templates. Templates must resolve into the same draft model governed by this phase rather than inventing their own entry flow.
