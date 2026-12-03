# Phase 175 - MMBAK Accounts, Groups and Currency Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 174 - Migration Provenance and Idempotent Entity Map  
**Next:** Phase 176 - MMBAK Account Behavior, Credit and Debit Link Migration  
**Risk:** Foundational entity mapping  
**Release result:** MMBAK currencies, account groups and accounts can be dry-run mapped into stable canonical identities with exact money/currency semantics while source taxonomy remains provenance.


## 1. Outcome

Map the structural entities every later transaction depends on, but deliberately defer financial behavior/classification to Phase 176.

Import order:

```text
Currencies
→ AccountGroups
→ Accounts
```

## 2. Reference facts

The later supplied backup contains:

```text
2 Currencies
20 Account Groups
75 Accounts
```

The earlier backup contains 72 Accounts; all 72 UIDs remain in the later snapshot and 3 new Account UIDs appear. All Group and Currency UIDs remain unchanged.

## 3. Currency mapping

For each source Currency:

- source `uid` → provenance key;
- `ISO` → canonical currency code after strict validation;
- `NAME`, `SYMBOL`, symbol position → presentation metadata only where the canonical Currency model supports it;
- `DECIMAL_POINT` → canonical minor-unit scale, validated against supported range;
- `IS_MAIN_CURRENCY` / `IS_SHOW` → candidate Household currency-role settings for Phase 134 state migration;
- `RATE` → exact `ExchangeRateFact` candidate, not a `Double` stored on Currency.

The supplied source has one main and one secondary currency, both scale 2.

## 4. Source REAL rate handling

Read SQLite numeric representation as text/BigDecimal. Convert to `ExactDecimal` only after validation. Preserve source textual numeric representation in migration observation metadata, not in canonical calculation code.

If rate is invalid/zero where conversion requires positive, flag review/block the affected rate. Currency identity itself may still migrate when safe.

## 5. Group mapping

Create canonical AccountGroup for **every source group**, including source-deleted/historical groups. Source `TYPE` does not become canonical financial behavior here.

Map:

```text
uid       -> provenance
name      -> AccountGroup.name
ORDERSEQ  -> sortOrder
IS_DEL=1  -> archived group lifecycle for ASSETGROUP only
TYPE      -> raw migration provenance
```

The reference has 16 non-deleted and 4 source-deleted groups.

## 6. Account mapping

Create a canonical Account identity for every `ASSETS` row, including empty/system-looking Accounts, because the source contains no general per-Account delete flag and there is no safe evidence-based rule for dropping rows merely because they currently have no transactions.

Map structural fields only:

```text
uid         -> provenance
NIC_NAME    -> Account.name
ORDERSEQ    -> sortOrder
groupUid    -> AccountGroupId
currencyUid -> CurrencyId
```

Phase 176 sets classification/behavior and specialized profile.

## 7. Account lifecycle/visibility

Do not infer Account deletion from an archived Group alone. The Account remains a migrated historical entity. If a source Group is archived, default the migrated Account to historical/non-selector visibility only if that matches canonical constraints and is presented in dry-run review; otherwise preserve Account active state and let the archived Group explain historical organization.

Never hard-delete migrated Accounts.

## 8. Name collisions

Two source entities with the same display name remain separate because source UID owns identity. Do not merge by name.

Canonical name validation may trim invalid control characters/forbidden extremes for UI safety, but preserve original source text in provenance if normalization changes it and report the adjustment.

## 9. Referential integrity

Blocking issues:

- Account `groupUid` not mapped;
- Account `currencyUid` not mapped;
- duplicate source UID within one entity kind;
- unsupported currency scale;
- malformed required name after bounded normalization.

Do not substitute a default group/currency silently.

## 10. Main/sub currency settings

Migration proposes the source roles into Phase-134 `HouseholdSettings` only when exactly one source main currency is valid. If the current PFETL Household already has locally configured roles, classify the difference through Phase-174 local-divergence rules rather than overwrite.

## 11. Exact ordering updates

For subsequent snapshots, changes to source `ORDERSEQ` are mutable metadata changes. Apply only when the corresponding canonical Group/Account ordering still equals the last imported canonical fingerprint. Otherwise show a local/source conflict.

## 12. Dry-run output

Report counts only by default:

```text
Currencies: new / unchanged / changed / conflict
Groups:     new / unchanged / changed / conflict / archived
Accounts:   new / unchanged / changed / conflict
```

Private names appear only in explicit review UI, never ordinary logs.

## 13. Write transaction

Currency/Group/Account mappings and canonical rows commit atomically inside `household.db` for this phase's slice. A failed Account FK validation rolls back the slice; no partial foundation should remain.

## 14. Tests

- reference-shaped 2/20/75 maps exactly;
- earlier 72 then later 75 creates only 3 additional Accounts;
- duplicate names remain distinct;
- archived source Group stays historically represented;
- unknown Group TYPE does not block structural mapping by itself;
- invalid Account group/currency reference blocks Account;
- exact currency scale/rate parsing does not use Double;
- local Account rename conflicts with later source rename/update instead of overwrite;
- same source snapshot rerun creates zero new rows.

## 15. Manual proof

On private reference backup, compare source counts to dry-run counts and inspect a sample of active + historical Groups, main + secondary currency, and unused Account rows. No source/private value is copied into repository fixtures.

## 16. Completion checklist

- [ ] Every Currency/Group/Account has stable provenance mapping.
- [ ] No identity is name-derived.
- [ ] Group numeric TYPE remains provenance only.
- [ ] Exact currency scale/rates are validated.
- [ ] Structural FK failures cannot default silently.
- [ ] Later snapshot adds only newly observed Accounts.

## 17. Create / modify / do not modify

Create migration-specific mapper/use-case files and SQLDelight queries for Currency/Group/Account foundation migration.

Modify only the canonical repositories/application services necessary to support **bulk transactional insertion by already-validated canonical commands**. Do not add migration-only optional fields to `Currency`, `AccountGroup` or `Account` merely to carry source data.

Do not modify:

- Account balance formulas;
- credit/debit specialized profile contracts (Phase 176 owns behavior population);
- normal Account creation UI;
- M9 settings semantics beyond invoking existing typed settings update ports;
- source MMBAK.

## 18. Implementation sequence

1. Implement pure Currency mapper and source validation.
2. Resolve/reserve Currency provenance mappings.
3. Implement AccountGroup mapper independent of source TYPE behavior.
4. Resolve/reserve Group mappings.
5. Implement structural Account mapper using mapped Group/Currency IDs.
6. Produce a dry-run candidate graph and validate all FKs before write.
7. Commit foundation rows + provenance mappings in dependency order.
8. Re-read canonical rows and compute `lastCanonicalImportHash` from persisted state rather than from pre-write assumptions.
9. Run reference-count and idempotence tests.

## 19. Typed failure vocabulary

Use explicit migration errors such as:

```text
INVALID_CURRENCY_CODE
UNSUPPORTED_CURRENCY_SCALE
INVALID_EXCHANGE_RATE_SOURCE
MISSING_ACCOUNT_GROUP
MISSING_ACCOUNT_CURRENCY
DUPLICATE_SOURCE_UID
INVALID_ACCOUNT_NAME
LOCAL_CANONICAL_DIVERGENCE
```

Do not return null/default Group/Currency IDs to keep migration moving.

## 20. Manual/private acceptance

Against the later private backup, review only privacy-safe counts in logs and inspect labels inside the migration UI. Confirm the three later-only Account UIDs appear as `New` when importing B after A, while all 72 earlier Accounts classify as `Unchanged` or metadata-change candidates according to their semantic fingerprints.


## 21. Handoff

Phase 176 receives stable Account/Group identities and may now interpret the confirmed source taxonomy into canonical classification/behavior/profile state.
