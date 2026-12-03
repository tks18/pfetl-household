# Phase 201 - PFETL Core Household Adapter via Fresh Core Archaeology

**Target release:** `v1.0.0`  
**Expected effort:** 12-20 focused hours  
**Previous:** Phase 200 - Versioned Household First-Party Read Contract  
**Next:** Phase 202 - PFETL Core Regression Reconciliation  
**Risk:** High cross-repository - stale assumptions about PFETL Core could corrupt identity or financial semantics  
**Release result:** A current-repository Core adapter consumes the Phase-200 contract without bypassing Household ownership boundaries.  
**Schema/persistence change:** Core adapter/configuration changes; Household persistence unchanged

---

## 1. Outcome

Phase 201 integrates the current PFETL Core with Household through the Phase-200 first-party read contract.

The operative phrase is **current PFETL Core**.

This phase is forbidden from implementing an adapter from remembered architecture, historical documentation or assumptions frozen when this Household plan was written.

Before code changes:

```text
fresh Core repository archaeology
        ↓
current ingestion + contracts + configuration + observability understood
        ↓
smallest compatible Household adapter designed
        ↓
implementation
```

If the actual Core repository is not available at implementation time, the phase stops.

---

## 2. Inherited authority

Phase 201 inherits:

- Phase-200 first-party read contract as the Household integration boundary;
- Android-only Household mutation authority;
- M15 financial certification;
- M16 Android production certification;
- existing PFETL Core repository as implementation authority for Core behavior.

Authority ordering for this phase:

```text
current PFETL Core code
+ current Household code
+ Phase-200 contract
> historical Core memories/docs
```

If archaeology contradicts this phase's integration assumptions, amend the phase/plan rather than forcing current code into an obsolete model.

---

## 3. Required implementation inputs

Before implementation, provide the current PFETL Core repository at the exact intended integration baseline.

Record:

```text
repository identity
commit SHA
tag/version if applicable
working-tree status
runtime/toolchain version
configuration baseline used for regression
```

Do not integrate against an unrecorded moving target.

---

## 4. Archaeology deliverable

Produce an implementation-time archaeology note, preferably repository-local and reviewable, covering at minimum:

1. application/package structure;
2. current ingestion entry points;
3. current source discovery/configuration;
4. Household/Money Manager-related source handling if any;
5. bronze/silver/gold or equivalent transformation boundaries if they still exist;
6. canonical IDs and deduplication assumptions;
7. exact money/currency handling;
8. configuration ownership;
9. observability/event model;
10. multiprocessing/concurrency relevant to ingestion;
11. run lifecycle;
12. snapshot/restore/control-plane interactions relevant to Household;
13. test harness and golden regression outputs;
14. current data products consumed by Analytics Studio;
15. current versioning/release process.

The note exists to prevent architecture-by-memory.

---

## 5. Identify current Household source path

Archaeology must answer explicitly:

```text
What does Core currently ingest for household finance?
```

Possible outcomes include:

- Money Manager backup/database;
- exported SQLite;
- CSV/Excel intermediary;
- an older PFETL-specific source;
- no current Household integration;
- multiple overlapping routes.

Do not assume the answer.

---

## 6. Legacy-source disposition

Classify each existing Core Household source path as:

```text
REPLACE_AT_CUTOVER
KEEP_FOR_ROLLBACK_ONLY
KEEP_FOR_NON_HOUSEHOLD_PURPOSE
DEPRECATE_LATER
UNKNOWN_REQUIRES_DECISION
```

Phase 201 must not silently delete Money Manager support if Phase 204 still needs rollback.

---

## 7. Adapter responsibility

The adapter converts Phase-200 Household read records into the **current Core ingestion/domain boundary**.

It owns translation such as:

```text
HouseholdReadContract
        ↓
PFETL Core source adapter
        ↓
existing Core validation/transform contracts
```

It does not own Household financial semantics.

The adapter must preserve, not reinterpret:

- transaction kinds;
- signed amounts;
- transfer identity;
- opening balance;
- stable Account/Category/Tag IDs;
- currency/rate facts;
- Evidence references where Core consumes them.

---

## 8. No database coupling

Core must not bypass Phase 200 by querying:

```text
household.db private tables
household_evidence.db private tables
SQLDelight-generated schema internals
```

If Core performance requires a materialized representation, Phase 200's supported serialized/materialized contract is the place to solve that.

Do not create an unofficial second contract inside Core.

---

## 9. Identity mapping

Prefer carrying canonical Household IDs into Core source lineage directly.

Core may derive its own stable downstream identifiers according to its existing contracts, but the lineage must retain the Household canonical identity needed for reproducibility.

Do not use:

- Account name;
- Category name;
- description;
- date + amount;
- row position

as the source identity when stable Household IDs exist.

---

## 10. Idempotence

Repeated ingestion of the same Household contract snapshot must be idempotent under the current Core architecture.

Required invariant:

```text
same Household contract identity
+ same Core configuration
→ same accepted canonical outputs
```

No duplicate transactions, transfer legs, Accounts or Evidence references may accumulate merely because the pipeline reruns.

---

## 11. Incremental/newer snapshot behavior

If Core supports incremental ingestion, archaeology must identify the existing incremental contract before adapter design.

The adapter may use:

- stable Household IDs;
- contract snapshot identity;
- canonical record hashes/change markers if Phase 200 supports them;

but must not invent date-window heuristics that can miss back-dated edits.

If safe incremental semantics cannot be proven, full deterministic read ingestion is preferred over unsafe optimization.

---

## 12. Signed transaction semantics

The adapter must include explicit tests for:

```text
INCOME +100
INCOME -25
EXPENSE +100
EXPENSE -25
OPENING_BALANCE
TRANSFER_OUT
TRANSFER_IN
```

Negative Income remains Income correction/deduction.

Negative Expense remains rebate/correction.

Do not normalize these away to satisfy an old Core assumption. If Core cannot currently represent them, STOP and amend the owning Core contract deliberately.

---

## 13. Transfer semantics

Preserve `TransferPairId` or an equivalent stable lineage relation through the adapter.

Core may produce separate transaction rows for analysis, but it must be possible to reconstruct the logical pair without fuzzy matching.

Transfer fees remain separate canonical Expense facts.

Cross-currency facts must preserve exact source/destination/rate semantics when present.

---

## 14. Opening balance semantics

Opening balances must not be reclassified as ordinary Income.

Core outputs that distinguish flow vs stock initialization must continue doing so.

If a historical Core pipeline used Money Manager `DO_TYPE=7`, replace that source-specific check with the canonical Household `OPENING_BALANCE` contract.

---

## 15. Account semantics

Map Accounts according to current Core domain requirements while preserving:

- canonical Household AccountId lineage;
- Asset/Liability/Card/Debit semantics;
- raw signed balance truth;
- include-in-totals policy where analytically relevant;
- Account Groups;
- currency;
- historical visibility.

Do not feed a positive display "outstanding amount" into a field whose contract expects signed canonical balance.

---

## 16. Category and tag semantics

Preserve stable Category and Tag identity.

Historical/deleted Categories referenced by old transactions remain valid lineage.

Core must not drop a transaction because its Category is no longer selectable for new Household entry.

---

## 17. Currency and exactness

Maintain exact money/rate representation until the Core's established exact financial boundary.

If Core uses decimal types, convert explicitly and test round-trip equality.

Do not introduce float conversion in the adapter.

---

## 18. Analytics semantics

Fresh archaeology must identify whether Core currently computes household Income/Expense analytics itself.

If it does, compare that methodology with the certified Household `AnalyticsContribution` contract.

Resolve conflicts explicitly.

Do not let one system count transfers/card settlement as Household Expense while the other excludes them without a documented reason.

---

## 19. Evidence integration

If Core/Document Vault currently indexes Evidence, adapt through Phase-200 Evidence descriptors and explicit byte-access capability where needed.

Preserve:

- Payload SHA-256;
- Payload identity;
- Item/provenance identity;
- Link target;
- corruption/degradation state.

Do not treat a filesystem path as durable Evidence identity.

If Core does not currently consume Household Evidence, do not force it into this phase solely because the contract exposes it.

---

## 20. Configuration

Prefer a small explicit source configuration such as:

```text
source_type = household_first_party
contract_location = ...
compatibility_policy = ...
```

adapted to actual Core configuration conventions.

Do not add dozens of user-facing settings for a single first-party source.

Household-specific semantic mapping should be code/contract-driven, not configurable into ambiguity.

---

## 21. Discovery

If Core has file/source discovery, integrate Household through the current discovery abstraction rather than hardcoding a path deep in a transformer.

The source must be recognizable through contract metadata, not filename guesswork alone.

---

## 22. Source validation

Before ingestion, validate:

- contract compatibility;
- contract digest/hash if present;
- producer metadata;
- required record families;
- exact-money encoding;
- referential integrity needed by Core.

An incompatible Household artifact must fail before partial downstream writes.

---

## 23. Run lifecycle

The adapter must participate in the current Core run lifecycle.

Archaeology must identify:

```text
source discovered
→ validation
→ read
→ transform
→ persist
→ publish/complete
```

and attach Household integration at the correct boundary.

Do not create a parallel mini-pipeline unless the current architecture explicitly requires one.

---

## 24. Observability

Use Core's current observability layer.

Emit useful fields such as:

```text
source_type=household_first_party
contract_version
contract_snapshot_id
record_family
accepted_count
rejected_count
duration
result
```

Do not add legacy logger paths or leak Household private text/Evidence bytes.

---

## 25. Failure semantics

Define typed adapter failures aligned to current Core patterns.

Examples:

```text
HouseholdContractUnsupported
HouseholdContractInvalid
HouseholdRecordInvalid
HouseholdReferentialIntegrityFailure
HouseholdExactMoneyConversionFailure
HouseholdAdapterInvariantFailure
```

Never silently skip a financial record that violates a required invariant.

---

## 26. Transactional safety

Follow current Core commit/rollback semantics.

If a Household ingestion run fails, Core must not leave a partially accepted source state presented as successful.

The exact mechanism depends on current Core archaeology and must be documented in implementation.

---

## 27. Legacy MMBAK comparison hook

For Phase 202 only, retain a controlled regression path allowing the same historical reference Household to be compared between:

```text
old/legacy Money Manager-derived Core path
vs
new Household-first-party Core path
```

where the old path still exists and is trustworthy enough for comparison.

Do not preserve it as a permanent dual-authority production architecture.

---

## 28. Tests from the Phase-200 fixture

Build Core adapter tests using the deterministic first-party contract fixture.

Assertions include:

- stable identity;
- no duplicates on rerun;
- signed Income correction;
- Expense rebate;
- opening balance;
- transfer pair + fee;
- category hierarchy/history;
- Account class/group;
- tags;
- budgets/currency if consumed;
- Evidence descriptors if consumed;
- deterministic output.

---

## 29. Tests from real migrated reference data

For private integration certification, use the M14/M15 reference migration result derived from the supplied MMBAKs.

The private fixture remains certification evidence, not a repository-shipped personal dataset.

Verify that the adapter can consume the certified Household state without source-specific MMBAK logic.

---

## 30. Performance

Measure adapter impact on the representative Core run.

Track at least:

- contract read time;
- transform time;
- peak memory attributable to adapter;
- total Core run delta;
- large-data behavior.

Do not regress Core materially just because the source is now cleaner.

If a performance issue exists, profile before adding caching/materialization complexity.

---

## 31. Security/privacy

The adapter must not request or expose:

- PIN verifier;
- biometric secrets;
- backup passphrase/key material;
- provider credentials.

If contract acquisition requires decrypting an M11 snapshot, use the existing approved recovery/security boundary rather than teaching Core to bypass encryption casually.

Prefer Household-produced first-party read material where architecture permits.

---

## 32. Documentation update

Update Core documentation/config examples only after archaeology confirms the final integration path.

Document:

- Household first-party source purpose;
- supported contract version;
- how to acquire/provide the read artifact;
- idempotence;
- failure behavior;
- deprecation status of old Money Manager source path.

Do not copy the entire Household architecture into Core docs.

---

## 33. Implementation blast radius discipline

The expected change should remain narrow:

- one source/adapter family;
- registration/discovery;
- configuration;
- tests/fixtures;
- documentation;
- any minimal canonical-contract correction proven necessary.

A large unrelated Core refactor is a STOP signal.

---

## 34. STOP conditions

STOP and reconcile the authority if archaeology shows:

- current Core cannot represent canonical Household signed semantics;
- current Core assumes transfer pairing by heuristics;
- Core requires direct writable Household DB access;
- integration would bypass the established run lifecycle;
- current Studio depends on undocumented fields that tempt the adapter to leak private persistence;
- existing output contracts would materially change without deliberate migration.

---

## 35. Explicit non-goals

Phase 201 does not:

- redesign Core globally;
- rewrite the Household contract for historical Core convenience;
- integrate Studio directly;
- retire Money Manager;
- cut `v1.0.0`;
- make Core a Household writer;
- add speculative cloud sync.

---

## 36. Completion checklist

- [ ] Exact Core baseline recorded.
- [ ] Fresh archaeology completed and reviewed.
- [ ] Current Household source path classified.
- [ ] Legacy source disposition recorded.
- [ ] Adapter consumes Phase-200 contract only.
- [ ] No direct private Household DB coupling.
- [ ] Stable Household identity preserved.
- [ ] Re-ingestion is idempotent.
- [ ] Signed Income/Expense corrections preserved.
- [ ] Opening balance preserved as non-ordinary Income.
- [ ] Transfer pair + fee semantics preserved.
- [ ] Account/category/tag/currency semantics mapped explicitly.
- [ ] Evidence integrated only if current Core actually consumes it.
- [ ] Current Core observability/run lifecycle used.
- [ ] Failure path cannot silently drop financial records.
- [ ] Deterministic fixture tests pass.
- [ ] Private migrated-reference smoke passes.
- [ ] Performance impact measured.
- [ ] Security-private data remains outside Core.
- [ ] M15/M16 certifications remain semantically valid.

---

## 37. Handoff

Phase 202 receives a working Core adapter plus a recorded pre-adapter Core baseline. It must now prove that replacing the Money Manager-derived source path with the Household first-party source does **not** corrupt downstream PFETL Core truth. Phase 202 is reconciliation, not further adapter invention.
