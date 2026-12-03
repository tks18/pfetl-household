# Phase 018 - Account Group Domain and Persistence

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 017  
**Next:** Phase 019 - Account Domain and Persistence  
**Risk:** Medium  
**Runtime behavior change:** Adds account-group configuration data; no account rows yet  
**Schema/persistence change:** Yes - account_group table

## 1. Outcome

Create the canonical account-group concept used to organize Accounts without copying Money Manager's numeric `ASSETGROUP.TYPE` enum into PFETL domain truth.

## 2. Forensic anchor

The source `ASSETGROUP` table contains stable UID, display name, numeric TYPE, order and lifecycle/sync metadata. The later backup has 20 groups spanning bank, credit-card, debit-card, savings, loan, cash and other behaviors.

The source TYPE is evidence for migration. Canonical Household code uses explicit typed group behavior/classification.

## 3. Target contract

```text
AccountGroup
  accountGroupId
  name
  kind: STANDARD | BANK | CASH | CREDIT_CARD | DEBIT_CARD | SAVINGS | LOAN | PREPAID | OTHER
  sortOrder
  lifecycle: ACTIVE | ARCHIVED
```

`kind` influences defaults/presentation and later eligibility checks; it must not become a giant switch that implements card/account financial logic. Specialized behavior belongs to account behavior profiles in later phases.

## 4. Persistence

Create `account_group` with stable UUID key, name, kind, sort order, lifecycle, timestamps. Use CHECK constraints for kind/lifecycle and deterministic ordering `(sort_order, name, account_group_id)`.

Do not add source numeric type or source UID to the canonical table. Phase 174 migration provenance owns source IDs.

## 5. Files in scope

Create group domain types, repository port/adapter, `AccountGroup.sq`, migration and tests. No Android settings UI yet. Do not create Account table in this phase.

## 6. Design rules

- group name non-blank after trim;
- duplicate names may be allowed only if UX can distinguish them; prefer rejecting case-folded duplicate active names for B1;
- archived groups remain readable for historical accounts;
- archiving a group with active accounts is not implemented yet because accounts do not exist; repository must not encode destructive cascade behavior;
- sort order is presentation metadata, not identity.

## 7. Implementation sequence

1. Define `AccountGroupId`, `AccountGroupKind`, lifecycle model using existing foundation conventions.
2. Add domain validation tests.
3. Add SQL table/queries/migration.
4. Implement repository mapping.
5. Prove archive/read/list ordering behavior.
6. Add architecture test that group domain has no card-specific implementation dependencies.

## 8. Tests

- all canonical group kinds round-trip;
- unknown persisted kind fails loudly through mapper;
- blank name rejected;
- deterministic ordering;
- archived group excluded from active list but fetchable by ID;
- no delete cascade path exists;
- migration/fresh schema parity.

## 9. Non-goals

No account creation, balances, group editing UI, source TYPE mapping, card logic or migration.

## 10. Completion checklist

- [ ] Group taxonomy is explicit and provider/source neutral.
- [ ] Source numeric enums are not canonical truth.
- [ ] Archived groups remain historically readable.
- [ ] Persistence and tests are complete.
- [ ] `verifyFast` passes.

## 11. Handoff to Phase 019

Phase 019 may assume stable AccountGroupId and group lifecycle exist. It must introduce Accounts with CurrencyId + GroupId while keeping specialized card/debit fields out of the base account table.
