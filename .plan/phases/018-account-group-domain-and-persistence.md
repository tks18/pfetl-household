# Phase 018 - Account Group Domain and Persistence

**Target release:** `v0.2.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 017 - Exact Exchange-Rate Facts  
**Next:** Phase 019 - Account Domain and Persistence  
**Risk:** Medium  
**Runtime behavior change:** Adds persistent account organization; no balances or accounting behavior  
**Schema/persistence change:** Yes - adds `account_group`

## 1. Outcome

Create stable Account Group identity and ordering for organizing Accounts while explicitly preventing group taxonomy from becoming financial truth.

At phase end, Accounts can later reference a group, but **classification and behavior are still absent**.

## 2. Evidence anchor

Money Manager `ASSETGROUP` contains:

```text
uid
ACC_GROUP_NAME
TYPE INTEGER
ORDERSEQ
IS_DEL
```

The source `TYPE` is useful migration provenance, but PFETL Household must not encode accounting from it.

The canonical rule is:

> **AccountGroup answers “where should this account be organized?” It never answers “is this an asset/liability?” or “is this a credit/debit card?”**

## 3. Canonical domain contract

```kotlin
@JvmInline
value class AccountGroupId(val value: String)

enum class AccountGroupLifecycle {
    ACTIVE,
    ARCHIVED,
}

data class AccountGroup(
    val id: AccountGroupId,
    val name: String,
    val sortOrder: Int,
    val lifecycle: AccountGroupLifecycle,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

Deliberately absent:

```text
kind
classification
behavior
currency
balance
card settings
```

Do not recreate `ASSETGROUP.TYPE` as a canonical enum.

## 4. Naming and lifecycle rules

- trimmed name must be non-blank;
- bound maximum length in shared domain;
- duplicate active names may be rejected case-insensitively if that matches the desired UX, but choose and test one policy now;
- archive preserves identity and historical Account references;
- hard delete is allowed only if completely unreferenced and repository already has a safe need for it; default B1 policy is **archive, not delete**.

Sort order affects presentation only.

## 5. Persistence schema

```sql
CREATE TABLE account_group (
    account_group_id TEXT NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    normalized_name TEXT NOT NULL,
    sort_order INTEGER NOT NULL,
    lifecycle TEXT NOT NULL CHECK(lifecycle IN ('ACTIVE','ARCHIVED')),
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL
);
```

If active-name uniqueness is adopted, use an index/constraint compatible with archived historical rows. Do not rely only on a Compose-layer duplicate check.

## 6. Queries

```text
selectAccountGroupById(id)
selectActiveAccountGroupsOrdered()
selectAllAccountGroupsOrdered()
insertAccountGroup(...)
renameAccountGroup(...)
reorderAccountGroup(...)
archiveAccountGroup(...)
```

Ordering:

```text
sort_order ASC, normalized_name ASC, account_group_id ASC
```

## 7. Application operations

Keep operations explicit:

```text
CreateAccountGroup
RenameAccountGroup
ReorderAccountGroups
ArchiveAccountGroup
```

Do not add a generic `save(group)` if it hides whether identity/lifecycle/name changed.

Archiving a group that will later contain active Accounts must be decided in Phase 019/021 once Account exists. This phase should expose repository support but not invent fake Account checks before Account is implemented.

## 8. Source/migration posture

Do not import the Money Manager groups now.

Future migration may persist:

```text
source ASSETGROUP.uid -> migration provenance -> AccountGroupId
source ASSETGROUP.TYPE -> migration provenance only
```

No code in runtime account behavior may branch on the old numeric source TYPE.

## 9. Files in scope

### Create

- AccountGroup domain types;
- AccountGroup repository port;
- SQLDelight adapter;
- `AccountGroup.sq`;
- monotonic migration;
- domain/repository/migration tests.

### Modify

- composition roots only enough to expose repository;
- architecture guards if useful to prevent future group->financial semantics coupling.

### Explicitly do not modify

- `Account` table/domain;
- classification/behavior enums;
- transaction schema;
- balance engine;
- Android account settings UI;
- migration importer.

## 10. Implementation sequence

1. Freeze `AccountGroupId`, name normalization and lifecycle tests.
2. Add `account_group` schema and deterministic ordering queries.
3. Add migration and schema parity test.
4. Implement repository mapping.
5. Implement explicit create/rename/reorder/archive use cases if application layer already follows that convention.
6. Add architecture test/grep guard preventing `ASSETGROUP.TYPE`-like numeric semantics from entering domain.
7. Verify no account/balance dependency was pulled forward.

## 11. Required tests

```text
blank_group_name_rejected
name_normalization_deterministic
active_group_order_stable
rename_preserves_group_id
reorder_changes_presentation_only
archive_preserves_row_identity
archived_group_excluded_from_active_list
source_numeric_type_not_present_in_domain_contract
fresh_schema_equals_migrated_schema
```

If active-name uniqueness is adopted, test case/whitespace collisions explicitly.

## 12. Manual proof

Create three synthetic groups, reorder them, rename one, archive one, and prove:

- IDs never change;
- active list ordering is deterministic;
- archived group remains directly readable;
- no classification/behavior field exists in DB/domain.

## 13. Non-goals

No Account records, account balances, group totals, asset/liability semantics, cards, loans, icons/colors UI, source migration or account settings screen.

## 14. Completion checklist

- [ ] AccountGroup is organization only.
- [ ] No source numeric TYPE becomes canonical truth.
- [ ] Identity survives rename/reorder/archive.
- [ ] Ordering is deterministic.
- [ ] Persistence constraints match domain rules.
- [ ] No account/transaction work is pulled ahead.
- [ ] Migration and repository tests pass.

## 15. Commit boundary

```text
feat(accounts): add persistent account groups
```

## 16. Handoff to Phase 019

Phase 019 may reference stable AccountGroup IDs from Account. It must keep Account identity minimal and must not infer financial classification or behavior from the selected group.
