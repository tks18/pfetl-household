# Phase 129 - Account Inclusion, Visibility and Transfer-Expense Settings UX

**Target release:** `v0.10.0`  
**Expected effort:** 3-5 focused hours  
**Previous:** Phase 128 - Account and Group Settings Experience  
**Next:** Phase 130 - Category and Tag Settings Experience

## 1. Outcome
Expose the independent Account policy dimensions from Phase 021 and the reporting policy from Phase 039 without collapsing them into one ambiguous "hide account" switch.

## 2. Three different concepts
The UI must teach and preserve:

```text
Account lifecycle
→ is this Account active or archived?

visibleInSelectors
→ may ordinary entry pickers offer it?

includeInTotals
→ does M7 overview aggregation include it?
```

They are intentionally orthogonal.

## 3. Settings row model
Each Account policy row should contain:

```text
AccountId
name
group
lifecycle
visibleInSelectors
includeInTotals
behavior/classification context
```

No balance is required to change these policies.

## 4. Visibility switch semantics
`visibleInSelectors=false` must not:

- archive the Account;
- hide historical detail;
- remove it from search;
- exclude it from totals;
- invalidate existing templates/automation silently.

The phase must audit consumers that query eligible Accounts and ensure they use the existing selector-eligibility rule.

## 5. Include-in-totals semantics
`includeInTotals=false` affects only overview aggregate membership defined by M7.

The Account row still displays its real balance in Account-specific contexts.

Test the exact equation:

```text
visible Account balance stays unchanged
overview aggregate changes by that Account's raw balance
```

## 6. Archived Account policy rendering
For archived Accounts:

- show policy values for history/audit;
- disable controls that no longer have operational meaning if domain says so;
- do not silently reset flags during archive/unarchive.

## 7. Bulk operations
Do not add "hide all" or "exclude all" bulk actions in B1 unless there is a concrete user need. This phase favors explicit per-Account controls to avoid accidental household-wide reporting changes.

## 8. Transfer-as-expense policy owner
Transfer-as-expense is a household semantic reporting policy, not an Account field. It is persisted through the Phase-127 HouseholdSettings repository and interpreted only by the Phase-039/099 reporting path.

## 9. Transfer-as-expense UX
Present a clear household-level setting with explanatory copy equivalent to:

```text
Treat eligible transfers as expense in reporting

This changes reporting classification only.
The underlying transfer remains a transfer.
```

Do not imply ledger mutation.

## 10. Policy model
Use the existing typed `TransferExpensePolicy` or define one bounded enum if Phase 039 left only a boolean contract. Avoid storing a raw boolean if the domain already distinguishes modes.

## 11. Effect preview
When toggling a reporting policy, optionally show a small explanation of affected surfaces:

- M6 Expense Statistics;
- category/account reporting where the policy is intentionally consumed.

Do not run expensive full-history recomputation merely to render Settings.

## 12. Save behavior
Account policy writes go through Account application services/repository. Transfer policy writes go through HouseholdSettings. A single screen may display both, but it must not pretend they share one transaction across two stores.

If one update fails, surface that failure specifically and leave the other committed value honest.

## 13. State model
Suggested UI state separates:

```text
accountsLoading
accountPolicyRows
transferExpensePolicy
accountMutationInFlight(AccountId?)
transferPolicyMutationInFlight
errors by operation
```

Do not use one global `isLoading` that freezes unrelated controls.

## 14. Conflict behavior
If an Account is archived while its policy switch is open, re-read the Account and apply current domain rules before persisting.

## 15. Historical correctness tests
Create historical transactions before changing each switch and prove:

- selector visibility changes future picker eligibility only;
- include-in-totals changes overview aggregates only;
- transfer policy changes reporting projection only;
- transaction kinds/amounts/dates/IDs remain byte-for-byte unchanged.

## 16. Accessibility
Each switch label must state the behavior rather than only "On/Off". Supporting descriptions must be available to TalkBack and remain readable at 200% font.

## 17. Files/symbols in scope
Likely:

```text
androidApp/.../settings/accounts/AccountPolicySettingsScreen.kt
androidApp/.../settings/accounts/AccountPolicySettingsViewModel.kt
shared/.../settings/application/UpdateTransferExpensePolicy.kt
existing Account policy use cases from Phase 021
```

## 18. Explicit exclusions
Do not touch transfer persistence, TransferPair structure, M6 contribution equations, Account classification, Account currency or lifecycle commands.

## 19. Tests
Add focused ViewModel/use-case tests for every independent switch, persistence failure, stale Account state, process recreation and financial non-rewrite assertions.

## 20. Completion checklist
- [ ] three Account concepts remain independent in UX and code;
- [ ] transfer-as-expense is household-level reporting policy;
- [ ] no raw transaction is rewritten;
- [ ] mutation failures are operation-specific;
- [ ] selectors/overview/reporting consumers observe the right fields;
- [ ] accessibility/manual QA pass.

## 21. Handoff to Phase 130
Category/Tag settings can now reuse the same administration-navigation patterns, but their lifecycle/history rules remain owned by the Category/Tag domains rather than Account settings.
