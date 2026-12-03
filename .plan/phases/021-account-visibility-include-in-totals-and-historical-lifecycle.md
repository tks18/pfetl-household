# Phase 021 - Account Visibility, Include-in-Totals and Historical Lifecycle

**Target release:** `v0.2.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 020 - Asset/Liability Classification and Account Behavior  
**Next:** Phase 022 - Opening Balance Persistence and Semantics  
**Risk:** High  
**Runtime behavior change:** Adds independent account lifecycle, selector visibility and aggregate-total inclusion policies  
**Schema/persistence change:** Yes - adds policy columns to Account

## 1. Outcome

Model three independent account policies:

```text
lifecycle          ACTIVE | ARCHIVED
visibleInSelectors Boolean
includeInTotals    Boolean
```

This phase prevents a single `hidden`, `deleted` or `active` flag from carrying several incompatible meanings.

## 2. Inherited financial invariants

Phase 020 owns:

```text
classification
behavior
raw signed ledger coordinate
liability outstanding projection
net-worth contribution semantics
```

Phase 021 must **not** change any of them.

The policy fields introduced here affect mutation eligibility and presentation/aggregation membership only.

## 3. Canonical semantics

### 3.1 Lifecycle

`ACTIVE`:

- available for normal mutation/new financial activity subject to other rules.

`ARCHIVED`:

- preserved historical identity;
- directly readable;
- historical transactions remain valid;
- excluded from normal “new activity” selectors;
- new opening balance/transaction creation rejected unless a future explicit restoration occurs.

Archive is not delete.

### 3.2 `visibleInSelectors`

An ACTIVE account can be intentionally hidden from routine selectors while remaining usable through explicit context if product later supports that.

For B1 new transaction pickers:

```text
ACTIVE && visibleInSelectors
```

is the normal selectable population.

`visibleInSelectors=false` does **not** archive, delete or exclude from totals.

### 3.3 `includeInTotals`

Controls membership in future Account overview aggregate totals only.

It does **not** alter:

- individual raw balance;
- historical visibility;
- transaction eligibility by itself;
- liability outstanding;
- net-worth semantics outside explicitly defined “account overview total” contexts.

Do not globally reinterpret this flag as “exclude from all analytics”.

## 4. Persistence migration

Add:

```sql
lifecycle TEXT NOT NULL CHECK(lifecycle IN ('ACTIVE','ARCHIVED'))
visible_in_selectors INTEGER NOT NULL CHECK(visible_in_selectors IN (0,1))
include_in_totals INTEGER NOT NULL CHECK(include_in_totals IN (0,1))
```

For Phase-019/020 synthetic preexisting rows in migration tests, safe defaults are:

```text
ACTIVE
visible_in_selectors = 1
include_in_totals = 1
```

This is a schema migration default for pre-production test rows, not a Money Manager import policy.

## 5. Account creation defaults

`CreateAccount` defaults:

```text
lifecycle = ACTIVE
visibleInSelectors = true
includeInTotals = true
```

Allow caller override for visibility/totals only if product needs it now; otherwise create active/default and provide explicit update use cases.

## 6. Explicit application operations

```text
SetAccountSelectorVisibility(accountId, visible)
SetAccountIncludeInTotals(accountId, include)
ArchiveAccount(accountId)
RestoreAccount(accountId)
```

Do not expose a generic patch-map update.

### Archive validation

Archive must be allowed even when historical records exist. It preserves FKs.

If future active automation/card profile constraints make archive unsafe, their owning phases may add additional checks. Phase 021 should not invent nonexistent dependencies.

### Restore

Restore returns lifecycle to ACTIVE. It does not automatically force `visibleInSelectors=true` or `includeInTotals=true`; independent policies retain their stored values.

## 7. Query vocabulary

Add explicit queries/read filters:

```text
selectActiveAccountsOrdered()
selectSelectableAccountsOrdered() // ACTIVE + visible
selectAccountsIncludedInTotals()
selectArchivedAccountsOrdered()
selectAccountById(id)              // regardless of lifecycle
```

Do not make `selectAccountById` silently hide archived rows; historical detail screens later need them.

## 8. Group/currency interactions

- archived AccountGroup may still be referenced historically;
- active Account creation still requires active Group/Currency;
- Account archive does not archive Group/Currency;
- Currency archive does not automatically archive Accounts in this phase; explicit policy can be added later if needed.

## 9. Financial non-effects

Add tests asserting policy mutations leave these unchanged:

```text
classification
behavior
currencyId
raw balance (once Phase 023 exists; pure placeholder invariant here)
```

Since actual balance engine arrives later, Phase 021 can test absence of financial-field mutation at row level and Phase 023 will add end-to-end balance proof.

## 10. Files and symbols in scope

### Create/modify

- Account lifecycle/policy enums/fields;
- migration;
- SQL queries;
- repository methods;
- explicit policy use cases;
- focused tests.

### Explicitly do not modify

- AccountGroup semantics;
- classification/behavior compatibility matrix;
- transaction table;
- opening balance;
- account balance engine;
- global settings/DataStore;
- account-management UI.

## 11. Implementation sequence

1. Freeze three-policy semantics in pure tests.
2. Add Account fields/enums.
3. Add monotonic migration/defaults for test-schema upgrade.
4. Update SQL mapper/repository.
5. Add lifecycle/selector/totals queries.
6. Add explicit update/archive/restore use cases.
7. Add cross-policy independence tests.
8. Add migration parity test.

## 12. Required tests

```text
new_account_defaults_active_visible_included
hide_from_selectors_keeps_account_active
exclude_from_totals_keeps_account_selectable_if_visible
archive_excludes_from_selectable
archive_preserves_direct_read
archive_preserves_classification_behavior_currency
restore_preserves_visibility_choice
restore_preserves_include_in_totals_choice
archived_account_cannot_be_used_for_new_financial_mutation_contract
selectable_query_order_deterministic
fresh_schema_matches_migrated_schema
```

## 13. Manual proof

Create one Account, independently toggle:

1. visibility false;
2. include-in-totals false;
3. archive;
4. restore.

After each step inspect row identity/classification/behavior/currency and query memberships. Prove no operation mutates the other policy unless explicitly intended.

## 14. Non-goals

No UI, no balance sums, no opening balance, no account-group archive cascade, no “hide from all analytics” policy, no card profile lifecycle.

## 15. Completion checklist

- [ ] Lifecycle, selector visibility and include-in-totals are three independent fields.
- [ ] Archive preserves historical identity.
- [ ] Direct reads can resolve archived Accounts.
- [ ] Restore does not overwrite independent visibility/totals choices.
- [ ] Include-in-totals is scoped to overview aggregation, not global financial truth.
- [ ] No policy mutation changes classification/behavior/currency.
- [ ] Migration and repository tests pass.

## 16. Commit boundary

```text
feat(accounts): add independent lifecycle and presentation policies
```

## 17. Handoff to Phase 022

Phase 022 may create the first financial ledger record only for ACTIVE accounts. It must preserve archived Account history, use Account currency exactly, and encode opening balance through the signed ledger coordinate frozen in Phase 020.
