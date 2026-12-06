# Phase 128 - Account and Group Settings Experience

**Target release:** `v0.10.0`
**Expected effort:** 4-6 focused hours
**Previous:** Phase 127 - Typed Household and Device Settings Architecture
**Next:** Phase 129 - Account Inclusion, Visibility and Transfer-Expense Settings UX
**Risk:** Medium domain-management UX

## 1. Outcome
Create the authoritative Settings surfaces for Account Groups and Accounts without introducing a second Account domain model. The screens must expose create/rename/reorder/archive operations through existing application services and preserve every historical identity rule established in M1-M7.

## 2. Inherited Account authority
This phase reuses:

- `AccountGroupId` and AccountGroup persistence from Phase 018;
- `AccountId`, denomination currency and group relation from Phase 019;
- Account classification/behavior from Phase 020;
- lifecycle and visibility semantics from Phase 021;
- debit/credit specialized profile rules from M3;
- Account workspace behavior from M7.

Settings is an administration surface, not a new owner.

## 3. Navigation structure
Under Settings provide:

```text
Accounts & Groups
├── Account Groups
└── Accounts
```

Do not bury group management inside an Account picker sheet. Both surfaces must remain discoverable and independently testable.

## 4. Account-group list read model
Create a settings-specific read model that contains at least:

```text
GroupId
name
sortOrder
lifecycle
activeAccountCount
archivedAccountCount
```

Counts are metadata. Do not calculate balances on this screen.

## 5. Group ordering contract
Reordering groups changes only presentation order. It must not:

- change Account IDs;
- change Account group membership;
- change balance queries;
- rewrite transaction history.

Persist a deterministic dense ordering after drag/drop or move-up/down actions.

## 6. Create group command
Use a typed command such as:

```kotlin
CreateAccountGroup(name)
```

Validation:

- trimmed name non-empty;
- bounded length;
- reject control-only names;
- duplicate-name policy follows existing AccountGroup domain rule, not a UI-only assumption.

## 7. Rename group
Rename preserves `AccountGroupId`. Existing Accounts immediately display the new label through their relation; no Account rows or transactions are rewritten.

## 8. Archive group rule
A group with active Accounts cannot simply disappear. Choose and document the existing domain-safe behavior:

```text
archive request
→ if active Accounts remain, reject with actionable count
→ user moves/archives Accounts first
```

Do not cascade-archive Accounts unless an inherited service explicitly owns such behavior.

## 9. Account list read model
The Accounts settings list should expose:

```text
AccountId
name
group
currency
classification
behavior
lifecycle
visibility summary
```

Do not reuse M7 Accounts Overview row if that would drag balance queries into Settings.

## 10. Create Account flow
The create form must use typed selectors for:

- group;
- denomination currency;
- classification;
- supported behavior.

Compatibility matrix from Phase 020 remains authoritative. UI may disable impossible combinations but domain validation must still reject them.

## 11. Account currency immutability
After Account creation, denomination currency remains non-editable through ordinary Settings. Explain this in UI when needed.

A migration/correction workflow is explicitly out of scope.

## 12. Classification/behavior mutation
Do not allow arbitrary post-history conversion such as:

```text
ASSET STANDARD → LIABILITY CREDIT_CARD
```

If the current domain permits a limited pre-history edit, expose only that proven path. Otherwise render classification/behavior read-only after creation.

## 13. Rename Account
Rename preserves AccountId and all historical references. Search/detail/transfer/category history must immediately resolve the new display label without rewriting transactions.

## 14. Move Account between groups
Moving an Account changes only `groupId`. It preserves currency, classification, behavior and all history.

Test moving both active and archived Accounts according to existing domain eligibility.

## 15. Archive Account
Archive semantics follow Phase 021:

- history remains readable;
- balance remains queryable;
- Account stops appearing in ordinary creation selectors according to selector rules;
- no transaction row is deleted or rewritten.

## 16. Unarchive behavior
If the domain supports unarchive, restoring the Account must preserve the same AccountId and prior settings. If profile prerequisites are invalid, fail with a typed reason rather than partially restoring.

## 17. Credit-card creation handoff
When behavior is `CREDIT_CARD`, creation must route into the existing CreditCardProfile setup contract. Do not insert a bare credit-card Account that violates Phase 053 requirements.

Settings may use a multi-step form:

```text
Account basics
→ credit-card profile
→ validate aggregate
→ commit
```

## 18. Debit-card creation handoff
Likewise a `DEBIT_CARD` instrument must resolve a valid funding Account through Phase 062 rules. Do not permit a debit-card Account without its required profile.

## 19. Empty/error/loading states
Provide explicit states for:

- no groups yet;
- no Accounts yet;
- repository load failure;
- mutation in progress;
- mutation failure with retained form state.

Do not close dialogs on failed save.

## 20. Concurrent mutation safety
If an Account is changed elsewhere while the edit sheet is open, save must revalidate the latest aggregate. Do not overwrite a newer lifecycle/group/profile state from stale UI memory.

## 21. Accessibility
Require:

- drag ordering alternative for TalkBack users;
- lifecycle state announced in text, not color only;
- Account classification/behavior described semantically;
- destructive archive confirmation identifies exact Account/Group;
- 200% font without clipping critical controls.

## 22. Files/symbols expected
Likely create/modify:

```text
androidApp/.../settings/accounts/AccountGroupsSettingsScreen.kt
androidApp/.../settings/accounts/AccountGroupsSettingsViewModel.kt
androidApp/.../settings/accounts/AccountsSettingsScreen.kt
androidApp/.../settings/accounts/AccountsSettingsViewModel.kt
androidApp/.../settings/accounts/components/...
shared/.../account/application/... only if missing focused read/use cases
```

Prefer existing Account repositories/services over new Settings-specific write repositories.

## 23. Do not modify
Do not change Account schema merely for list rendering unless a proven missing persisted field exists. Do not touch transaction, balance, analytics or evidence schemas.

## 24. Automated tests
Cover:

- group create/rename/reorder;
- group archive rejected with active Accounts;
- Account create for supported classification/behavior combinations;
- unsupported matrix rejected by domain even if UI is bypassed;
- Account rename preserves ID;
- move group preserves all financial fields;
- archive preserves historical read/balance behavior;
- credit-card/debit-card profile requirements enforced;
- denomination currency cannot be ordinary-edited;
- stale edit revalidation;
- failed mutation retains form input;
- accessibility semantics for lifecycle/destructive actions.

## Clean setup and debug demo acceptance

On a fresh install or isolated QA profile, open the regular launcher and complete Phase 127's household currency bootstrap. Confirm there are zero groups, accounts, and transactions. Create a group and an account through Settings, then verify the account appears in both entry selectors once appropriate categories exist. Use PFETL Demo separately to exercise account-group operations against a populated household. Keep the temporary demo available through Phase 130 while category setup remains scheduled there.

## 25. Manual acceptance
On device create at least:

- one asset Account;
- one liability standard Account;
- one credit card;
- one debit card linked to a funding Account.

Rename/move/archive appropriate examples, then verify Daily/Accounts workspaces and historical transactions still resolve correctly.

## 26. Non-goals
No balances, transfer-as-expense setting, include-in-totals switch, category management, bulk Account migration or Account currency correction here.

## 27. Completion checklist
- [ ] Group management uses canonical IDs and services;
- [ ] Account management uses canonical aggregate rules;
- [ ] no financial history is rewritten;
- [ ] card/debit profile invariants are preserved;
- [ ] lifecycle actions are accessible and recoverable;
- [ ] tests/manual device proof pass.

## 28. Handoff to Phase 129
Phase 129 layers the policy controls for `includeInTotals`, selector visibility and transfer-as-expense reporting onto the settings experience. It must not re-own Account creation or lifecycle operations implemented here.
