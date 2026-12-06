# Phase 130 - Category and Tag Settings Experience

**Target release:** `v0.10.0`
**Expected effort:** 4-6 focused hours
**Previous:** Phase 129 - Account Inclusion, Visibility and Transfer-Expense Settings UX
**Next:** Phase 131 - Transaction Input Preferences

## 1. Outcome
Provide complete Settings administration for Income Categories, Expense Categories and Tags while preserving stable historical identities, bounded category hierarchy and the no-hard-delete guarantees from M1.

## 2. Inherited category rules
Preserve:

- one Category entity with immutable `CategoryKind`;
- root + child hierarchy for B1;
- stable `CategoryId` across rename/re-parent;
- archive/hide rather than hard-delete when referenced;
- unresolved historical source category provenance remains representable;
- Income transactions require Income categories; Expense transactions require Expense categories for normal Household-created data.

## 3. Settings information architecture
Use three clearly separated views or tabs:

```text
Income Categories
Expense Categories
Tags
```

Do not mix Income/Expense roots into a single untyped tree where drag/drop could cross kinds.

## 4. Tree read model
Each category row needs:

```text
CategoryId
kind
name
parentId
sortOrder
lifecycle
visibleInSelectors
childCount
historicalUsageCount? (optional if cheap)
```

Historical usage counts are informational and must come from bounded aggregate queries, never one query per row.

## 5. Create root category
Validate name, kind and ordering. New root has `parentId=null`.

## 6. Create child category
Parent must:

- exist;
- share the same CategoryKind;
- be a root;
- be eligible for new children according to lifecycle rules.

Reject child-of-child in domain/application validation, not only UI.

## 7. Rename
Rename preserves CategoryId and all transaction references. Detail/analytics surfaces immediately resolve the new current label.

## 8. Re-parent child
Allow moving a child between roots of the same kind if the inherited domain permits it. Preserve CategoryId and historical transactions.

Do not rewrite old transactions to a new parent; hierarchy is resolved from current Category structure for current navigation/roll-up behavior as previously specified.

## 9. Kind immutability
Never offer Income ↔ Expense conversion for a persisted Category. The UI may display kind, but changing kind would violate historical transaction semantics.

## 10. Archive behavior
Archived Category:

- remains resolvable in history;
- remains available to analytics for historical rows;
- disappears from ordinary new-entry selectors;
- keeps CategoryId and hierarchy provenance.

If archiving a root with active children is not already defined, require children to be handled first rather than cascading invisibly.

## 11. Unresolved historical categories
The Settings tree does not manufacture placeholder Categories for unresolved imported references. Historical detail continues to show its explicit unavailable/provenance state.

## 12. Ordering
Persist root and sibling order deterministically. Reordering affects presentation only.

Provide an accessibility alternative to drag gestures.

## 13. Tag model
Tags remain orthogonal metadata with no Income/Expense kind.

Expose:

- create;
- rename;
- reorder;
- archive/unarchive where supported;
- selector visibility if separate from lifecycle in the existing model.

## 14. Tag deletion/history
A Tag referenced by `transaction_tag` cannot be physically deleted through ordinary UI. Archive preserves historical transaction-tag relations.

## 15. Duplicate-name policy
Use domain-defined normalization rules. If duplicate names within one sibling scope are forbidden, enforce in application/domain. If allowed, the UI must still disambiguate where needed.

## 16. Search/filter inside Settings
For a large tree, local search may filter currently loaded metadata. It must not change hierarchy state or produce a second canonical category index.

## 17. Mutation state
Each create/edit/archive sheet keeps its draft on persistence failure. Tree refresh happens after commit, not optimistically before database success unless rollback behavior is proven.

## 18. Files and symbols
Likely:

```text
androidApp/.../settings/categories/CategorySettingsScreen.kt
androidApp/.../settings/categories/CategorySettingsViewModel.kt
androidApp/.../settings/tags/TagSettingsScreen.kt
androidApp/.../settings/tags/TagSettingsViewModel.kt
shared/.../category/application/... focused read/use cases if missing
shared/.../tag/application/... focused read/use cases if missing
```

## 19. Do not modify
No TransactionRecord schema changes, no CategoryKind expansion, no generic recursive tree framework, no analytics formula changes.

## 20. Required tests
Test:

- create root/child;
- reject child-of-child;
- reject cross-kind parent;
- rename preserves ID;
- re-parent preserves ID/history;
- kind edit unavailable/rejected;
- archive preserves historical resolution;
- archived category excluded from creation selector;
- unresolved historical ref not replaced by fake category;
- Tag archive preserves join rows;
- ordering persists;
- stale edit/domain conflict handling;
- 200% font/TalkBack reorder alternative.

## Clean setup and demo retirement

On a fresh install or isolated QA profile, enter through the regular launcher. Create an account group, an account, an income category, an expense category, and a tag in Settings. Post income and expense using the created account and categories. Confirm the regular ledger remains usable after relaunch.

After this walkthrough passes, retire the temporary PFETL Demo launcher, seed catalog and reset controls. Include debug-only upgrade cleanup for the app-private `no_backup/pfetl-demo` directory, including its household and evidence databases, SQLite sidecars and readiness marker. Verify that cleanup preserves the regular ledger and Settings. Keep automated fixture sources that still serve tests.

## 21. Manual acceptance
Build a small Income and Expense tree, post transactions, rename/re-parent/archive categories, then verify Daily, Search, Statistics and old transaction detail remain coherent.

## 22. Non-goals
No budgets, auto-categorization, ML suggestions, arbitrary-depth hierarchy, category merge tool or bulk historical recoding.

## 23. Completion checklist
- [ ] Income/Expense trees stay type-safe;
- [ ] Category identity is stable across all supported edits;
- [ ] historical references survive archive;
- [ ] Tags remain orthogonal;
- [ ] ordering and accessibility are complete;
- [ ] downstream history/analytics smoke tests pass.

## 24. Handoff to Phase 131
With financial master-data administration complete, Phase 131 can focus strictly on device-local transaction-entry ergonomics and must not add domain fields to Categories, Tags or Transactions.
