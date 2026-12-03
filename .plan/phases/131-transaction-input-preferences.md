# Phase 131 - Transaction Input Preferences

**Target release:** `v0.10.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 130 - Category and Tag Settings Experience  
**Next:** Phase 132 - Start Screen, Date Swipe and Navigation Preferences

## 1. Outcome
Move transaction-entry ergonomics from hard-coded editor behavior into typed Android device preferences while preserving every financial requirement from M2 and every editor invariant from Phase 046.

## 2. Ownership
These preferences are device-local. They live in `DevicePreferencesRepository`, not `household.db`.

They must not change transaction persistence semantics.

## 3. Closed field vocabulary
Define a closed enum/sealed type for reorderable optional editor fields, e.g.:

```text
PAYEE
DESCRIPTION
TAGS
TIME
TEMPLATE
EVIDENCE
```

Required financial fields are not freely removable from the sequence.

## 4. Required-field invariant
For each transaction kind, the editor owns a required-field set. Settings may reorder optional fields around required anchors only within the constraints established by Phase 046.

Bypassing UI preferences must never allow creation of an invalid transaction.

## 5. Preference model
Suggested shape:

```kotlin
data class TransactionInputPreferences(
    val optionalFieldOrder: List<TransactionInputField>,
    val visibleOptionalFields: Set<TransactionInputField>,
    val startFocus: EditorStartFocus,
    val autocompleteEnabled: Boolean,
    val carryPolicy: ContinuousEntryCarryPolicy,
    val showTimeByDefault: Boolean,
)
```

Use actual inherited types where already defined.

## 6. Field-order normalization
On load:

- remove unknown/retired fields through migration logic;
- deduplicate entries deterministically;
- append newly introduced optional fields at their documented default positions;
- never drop a required field because it is missing from stored preference data.

## 7. Visibility rules
Only optional fields may be hidden. Hiding a field affects new editor presentation, not persisted historical data.

For example hiding `TAGS` does not delete existing transaction-tag relations.

## 8. Start-focus contract
Allow only safe targets such as Amount or another currently visible input. If stored preference points to a field that is hidden/not applicable for the transaction kind, fall back deterministically.

## 9. Autocomplete preference
Turning autocomplete off stops suggestion presentation. It does not clear previously entered descriptions/payees or delete local suggestion history unless a separate explicit clear-history operation exists.

## 10. Continuous-entry carry policy
Expose the bounded carry options already defined by Phase 046. Settings chooses among them; it does not implement carry logic itself.

## 11. Time visibility
`showTimeByDefault` controls initial editor presentation. FinancialDate remains required and authoritative; time remains optional capture context per Phase 045.

## 12. Live preference changes
If the user changes input preferences while a transaction draft is dirty in another navigation stack, the dirty editor keeps its current field structure until recreated/new draft. Do not rearrange controls underneath active input.

## 13. Preview in Settings
A lightweight editor-layout preview may show field order, but it must use presentation-only sample data and never instantiate a financial draft or write transaction state.

## 14. DataStore evolution
Add typed fields through the Phase-127 adapter/versioning pattern. Default migration for existing users must reproduce the pre-M9 editor behavior exactly unless the roadmap explicitly changes it.

## 15. ViewModel contract
Settings ViewModel exposes current preferences, reorder commands, visibility toggles and reset-to-defaults. Persist each intentional user operation through repository update serialization.

## 16. Reset defaults
Provide `Reset input preferences` that affects only this preference group. It must not reset theme/navigation/financial data.

## 17. Files/symbols
Likely:

```text
androidApp/.../settings/input/TransactionInputSettingsScreen.kt
androidApp/.../settings/input/TransactionInputSettingsViewModel.kt
androidApp/.../editor/TransactionEditorPreferenceResolver.kt
androidApp/.../settings/data/... codec updates
```

Avoid changes to canonical CreateIncome/CreateExpense/CreateTransfer services.

## 18. Tests
Prove:

- default ordering matches Phase 046 existing behavior;
- optional reorder persists;
- required fields cannot be hidden;
- hidden Tags does not delete tags;
- new preference field merges into old stored order deterministically;
- unknown legacy value recovers safely;
- dirty editor is stable across external preference change;
- new editor adopts new preference;
- reset affects only input preference group;
- process recreation round-trip.

## 19. Accessibility/manual QA
Reorder must have non-drag controls for TalkBack. Test editor at 200% font with minimal and maximal visible field sets, IME next/done traversal, and Save & Continue.

## 20. Non-goals
No arbitrary form-builder, no per-category field layouts, no custom scripts/macros, no SMS ingestion, no transaction-schema changes.

## 21. Completion checklist
- [ ] typed device-local preference model exists;
- [ ] required financial fields remain protected;
- [ ] editor consumes preferences through one resolver;
- [ ] preference evolution/defaults are deterministic;
- [ ] dirty drafts are not mutated under the user;
- [ ] tests/manual editor journeys pass.

## 22. Handoff to Phase 132
Phase 132 adds navigation-level device preferences using the same DataStore architecture without coupling them to transaction-entry configuration.
