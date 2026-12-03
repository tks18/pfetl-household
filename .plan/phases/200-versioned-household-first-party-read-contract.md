# Phase 200 - Versioned Household First-Party Read Contract

**Target release:** `v1.0.0`  
**Expected effort:** 10-16 focused hours  
**Previous:** Phase 199 - Premium Visual, Motion and Haptic Certification  
**Next:** Phase 201 - PFETL Core Household Adapter via Fresh Core Archaeology  
**Risk:** High integration boundary - a weak contract would couple PFETL consumers to private Household persistence  
**Release result:** M17 integration may proceed only through a tested, versioned, read-only Household first-party contract.  
**Schema/persistence change:** Contract/read-model additions only; no financial semantic rewrite

---

## 1. Outcome

Phase 200 establishes the **only supported first-party read boundary** through which PFETL Core, Analytics Studio and future PFETL-owned consumers may read Household state.

The phase does not build Core or Studio adapters. It defines the stable contract those adapters are allowed to consume.

The contract must make this statement true:

```text
Household owns canonical financial state
        ↓
versioned first-party read contract
        ↓
PFETL-owned read consumers

NOT:
consumer guesses private SQLite structure
```

The phase is complete only when a first-party consumer can read a **consistent, version-identified, immutable view** of Household truth without depending on undocumented SQLDelight tables, internal column names or writable database access.

---

## 2. Inherited authority

Phase 200 inherits all completed contracts through Phase 199.

Non-negotiable inherited boundaries:

- Android is the sole Household writer;
- Windows is read-only;
- `household.db` and `household_evidence.db` remain physically separate;
- the pair forms one recovery unit;
- exact money never uses floating point;
- canonical IDs are stable and never derived from display text;
- transfer pairs remain two physical legs plus one logical pair identity;
- opening balance remains its own transaction kind;
- signed Income and Expense correction semantics remain unchanged;
- Household analytics semantics remain distinct from raw Account movement;
- retained Evidence uses Payload / Item / Link separation;
- app PIN and backup passphrase remain separate secrets;
- M11 snapshot/restore remains the recovery authority;
- M15 replacement certification and M16 RC certification remain valid unless implementation changes invalidate them.

M17 must integrate the ecosystem **around** these contracts, not weaken them.

---

## 3. Why this phase exists

PFETL Core and Analytics Studio are long-lived first-party consumers, but direct dependence on Household persistence internals would create three failures:

1. a harmless Household schema migration could break Core;
2. Studio could accidentally encode SQLDelight/private-table semantics as product truth;
3. future Household refactors would become hostage to undocumented external queries.

The first-party read contract creates an anti-corruption boundary.

```text
private persistence schema != public first-party read schema
```

The contract is intentionally narrower than the entire internal model. It exposes what the ecosystem needs to reason about Household truth while leaving implementation-only state private.

---

## 4. Contract shape

Implement one versioned contract family named conceptually:

```text
HouseholdReadContract
```

The concrete repository naming may follow established code conventions, but the responsibilities are fixed.

The contract contains:

```text
ContractMetadata
HouseholdReadSnapshot
HouseholdAccountRecord
HouseholdAccountGroupRecord
HouseholdCategoryRecord
HouseholdTagRecord
HouseholdTransactionRecord
HouseholdTransferRecord
HouseholdCardRecord / card read facts as required
HouseholdBudgetRecord
HouseholdCurrencyRecord
HouseholdEvidenceItemRecord
HouseholdEvidenceLinkRecord
HouseholdEvidencePayloadDescriptor
```

Do not mechanically expose every internal entity. Add a record only when it has an explicit first-party read purpose.

---

## 5. Version identity

Every produced read view must carry explicit compatibility identity.

Minimum metadata:

```text
contract_name
contract_major
contract_minor
producer_app_version
household_schema_version
household_evidence_schema_version
snapshot_id
created_at
household_db_sha256
household_evidence_db_sha256
```

If the read view is derived from an M11 portable snapshot, also carry the source snapshot/manifest identity required to prove lineage.

The consumer must never infer compatibility from application version alone.

---

## 6. Compatibility policy

Use semantic compatibility rules for the **read contract itself**.

### Major

Increment when an existing consumer cannot safely interpret the contract without code change.

Examples:

- field meaning changes;
- enum meaning changes;
- money representation changes;
- record identity changes;
- required field removed;
- transaction-kind semantics change.

### Minor

Increment for backward-compatible additions.

Examples:

- optional field added;
- new optional record family added;
- new enum value only when old consumers are required to reject/ignore it safely according to an explicit policy.

### Patch

Implementation bug fixes do not require contract-version change when serialized/API semantics are unchanged.

Do not tie contract-major increments to Household app major versions automatically.

---

## 7. Consumer compatibility result

Define a typed compatibility decision such as:

```text
SUPPORTED
SUPPORTED_WITH_IGNORED_OPTIONALS
UNSUPPORTED_TOO_NEW
UNSUPPORTED_TOO_OLD
INVALID_METADATA
```

Consumers must fail explicitly on an unsupported major contract.

They must not continue by "trying the columns that exist".

---

## 8. Consistency boundary

A first-party read view must represent one coherent Household state.

The preferred source is a coordinated stable pair produced through the already-certified snapshot/checkpoint boundary, not two unrelated live file copies.

The implementation may expose a lightweight local read-snapshot mechanism if it can prove the same invariant:

```text
household.db state T
+
household_evidence.db state T
+
contract metadata referring to that exact pair
```

Do not claim atomicity across two SQLite files that does not exist.

The contract must instead rely on an explicit coordinated capture protocol.

---

## 9. Live-database rule

PFETL Core and Studio must not open the Android application's live writable databases through shared storage or synchronized folders.

Disallowed:

```text
Drive-mounted live SQLite
consumer reads while Android writes
consumer copies DB files without checkpoint/coordination
consumer enables WAL recovery itself
```

First-party integration consumes a stable read artifact or a deliberately prepared read session.

---

## 10. Read-only guarantee

The first-party contract exposes no mutation commands.

There is no:

```text
insertTransaction()
updateAccount()
deleteEvidence()
```

Consumer libraries/adapters must not receive writable SQLDelight drivers or writable SQLite handles as an implementation shortcut.

If a local SQLite representation is used internally, open it read-only and query-only where supported.

---

## 11. Money representation

Contract money values preserve exact canonical representation.

Expose the existing exact-money facts, for example conceptually:

```text
amount_minor_units
currency_code
```

or the exact canonical representation already implemented by the repository.

Do not serialize finance values as IEEE-754 `Double`/`Float` merely because Python or chart libraries accept them easily.

Rate facts likewise preserve exactness according to the existing exchange-rate contract.

---

## 12. Transaction contract

Transaction records expose enough information to reconstruct canonical semantics without reverse-engineering private tables.

Minimum concepts as applicable:

- stable TransactionId;
- canonical transaction kind;
- financial date;
- optional time/time-zone facts according to existing contracts;
- signed entered amount;
- Account identity;
- Category identity when applicable;
- description/payee facts according to current model;
- tags through stable IDs;
- transfer-pair identity when applicable;
- opening-balance distinction;
- deletion/historical visibility semantics required by first-party analytics;
- source/provenance identity only where intentionally public to first-party consumers.

Do not flatten transfer semantics into generic Income/Expense for consumer convenience.

---

## 13. Transfer contract

A consumer must be able to distinguish:

```text
TRANSFER_OUT
TRANSFER_IN
TransferPairId
transfer fee Expense
cross-currency transfer facts when present
```

The contract may expose a logical `HouseholdTransferRecord` in addition to transaction legs, but that record must be derived from canonical pair identity, never heuristic pairing.

---

## 14. Opening balance contract

Opening balance remains explicit.

Consumers must not infer opening balance from:

- earliest transaction;
- description text;
- category;
- Money Manager source fields.

Expose the canonical opening-balance semantics directly.

---

## 15. Category and hierarchy contract

Expose:

- stable CategoryId;
- Income/Expense semantic family;
- parent CategoryId where applicable;
- display name;
- historical/active status required for correct history;
- ordering only if it is an intentional first-party read fact.

Historical Categories referenced by transactions remain readable even if no longer active for new entry.

---

## 16. Account contract

Expose canonical Account truth, not UI-derived projections only.

Required concepts as applicable:

- stable AccountId;
- AccountGroupId;
- account class/behavior;
- currency;
- canonical raw balance basis or sufficient facts to derive it;
- visibility/historical lifecycle;
- include-in-totals policy;
- debit funding relationship;
- card relationship/facts where required.

Liability display `abs()` projections must never replace signed canonical truth.

---

## 17. Analytics firewall

The read contract must allow Core/Studio to distinguish:

```text
canonical transaction/account movement facts
```

from:

```text
Household analytics contribution facts
```

If the ecosystem needs the M6 analytics semantics, expose them through an explicit versioned read model or deterministic contract function.

Do not force consumers to rediscover the inclusion/exclusion policy from raw transaction kinds.

---

## 18. Budget contract

Expose only canonical budget facts supported by Household.

Include stable identity, period/scope/category relationships, exact amount and active/historical semantics as applicable.

Empty Money Manager source capabilities remain irrelevant. The first-party contract represents PFETL Household canonical state, not the MMBAK schema.

---

## 19. Evidence contract

The default first-party read contract exposes **Evidence metadata and identity**, not raw bytes automatically.

At minimum:

```text
EvidenceItemId
EvidencePayloadId
EvidenceLink identity + subject
media/type metadata
original filename where policy permits
byte length
SHA-256
availability/corruption state
```

A raw-byte access capability, if needed by a first-party consumer, must be an explicit bounded operation that reconstructs from the certified Evidence store and preserves integrity verification.

Do not duplicate Evidence bytes into every contract export by default.

---

## 20. Sensitive-field policy

Classify first-party read fields.

Suggested classes:

```text
FINANCIAL
PERSONAL_TEXT
EVIDENCE_METADATA
SECURITY_PRIVATE
INTERNAL_IMPLEMENTATION
```

`SECURITY_PRIVATE` and `INTERNAL_IMPLEMENTATION` never leave the Household boundary through this contract.

Never expose:

- app PIN verifier;
- biometric key metadata beyond what a consumer genuinely requires, normally none;
- backup-passphrase derived keys;
- provider secrets/tokens;
- restore-journal internals unless explicitly required for diagnostics and separately modeled.

---

## 21. Deterministic ordering

Serialized or materialized record collections must have deterministic ordering where the transport requires ordering.

Define stable ordering keys, normally canonical IDs after primary business ordering.

Do not let SQLite incidental row order become a reproducibility dependency.

---

## 22. Nullability and unknown values

Every field's nullability must be intentional.

Distinguish:

```text
not applicable
unknown
not captured
empty string
zero
```

Do not collapse these into one representation.

Unknown future enum values must follow the compatibility policy from Section 6.

---

## 23. Serialization / transport boundary

Choose the simplest transport that works across the actual PFETL ecosystem after repository archaeology.

Acceptable direction:

```text
typed in-process model
+
versioned cross-process/cross-language materialization when required
```

Do not introduce a local HTTP server, RPC framework or message bus without demonstrated need.

Because PFETL Core is a separate codebase and may not share Kotlin runtime types, Phase 200 must define a language-neutral serialized form or a deterministic materialized read artifact **if Phase 201 archaeology proves it is required**.

The contract schema is authoritative; the encoding is subordinate.

---

## 24. Contract fixture

Create a deterministic first-party contract fixture containing at least:

- Asset Account;
- Liability Account;
- debit funding relation;
- Income;
- negative Income correction;
- Expense;
- negative Expense rebate;
- opening balance;
- transfer pair;
- transfer fee;
- tags;
- category hierarchy;
- budget;
- two currencies / exchange-rate facts if supported by fixture;
- Evidence metadata/link;
- historical Category/Account state.

The fixture becomes the cross-language adapter oracle.

---

## 25. Contract digest

For materialized artifacts, compute a canonical digest over contract metadata + records using a documented canonical encoding.

Purpose:

- detect accidental mutation;
- support Core regression tests;
- prove Studio input identity;
- make Phase 202/203 evidence reproducible.

The digest is not a replacement for database/snapshot hashes; it is a consumer-contract identity.

---

## 26. Error model

Define typed failures such as:

```text
UnsupportedContractVersion
InvalidContractMetadata
InconsistentDatabasePair
ReadSnapshotPreparationFailed
ReadContractValidationFailed
EvidenceDescriptorInvalid
SensitiveFieldPolicyViolation
```

Do not return an empty dataset on contract preparation failure.

---

## 27. Validation

Before publishing a contract view, validate:

- supported schema versions;
- pair consistency;
- referential integrity needed by the contract;
- exact-money encoding;
- transfer pair integrity;
- opening-balance explicitness;
- category/account references;
- Evidence descriptors;
- contract metadata completeness.

A first-party read artifact that fails validation is not published.

---

## 28. Performance boundary

The contract must not require loading the entire Household into memory for ordinary iteration.

Provide bounded/paged/streamed access where data volume makes it appropriate.

Materialization may be batch-oriented, but it must have bounded memory behavior for the Phase-197 large fixture.

---

## 29. Concurrency

Contract preparation must coordinate with Household writers using the existing safe snapshot/checkpoint infrastructure or an equally strong repository-owned read capture path.

It must not:

- hold the UI frozen for unbounded time;
- leave writer services permanently quiesced after failure;
- expose a half-created artifact;
- mix pre/post-write states across the two databases.

---

## 30. Observability

Emit structured first-party contract events through existing observability conventions where present.

Useful fields:

```text
contract_version
snapshot_id
record_family
record_count
duration
result
failure_type
```

Do not emit private transaction descriptions, Evidence bytes or security secrets merely for diagnostics.

---

## 31. Repository placement

Keep the contract close to the shared domain/application boundary, not inside Android UI and not inside a PFETL Core repository.

A plausible shape is:

```text
shared/.../integration/firstparty/
    domain/
    application/
    serialization/   # only if required
```

Adapt to actual repository conventions rather than creating a new module jungle.

---

## 32. Automated tests

Mandatory tests include:

1. contract fixture round-trip;
2. deterministic ordering/digest;
3. exact-money preservation;
4. negative Income correction preservation;
5. Expense rebate preservation;
6. transfer pair + fee preservation;
7. opening-balance explicitness;
8. historical Category retention;
9. Account group/reference integrity;
10. Evidence metadata/link integrity;
11. unsupported major rejection;
12. backward-compatible minor handling;
13. no security-private field leakage;
14. inconsistent DB pair rejection;
15. read-only consumer cannot mutate Household;
16. Phase-197 large fixture bounded-memory materialization/iteration.

---

## 33. Golden contract artifact

Persist a test-only golden contract generated from the deterministic fixture.

A deliberate contract-semantic change must visibly update:

- schema/version;
- golden artifact;
- compatibility tests;
- consumer expectations.

Accidental serialized changes fail tests.

---

## 34. Manual QA

From an RC candidate:

1. create/restore deterministic fixture;
2. prepare first-party read view;
3. inspect metadata/version;
4. inspect representative Accounts/transactions/transfers/budgets/Evidence;
5. verify no secret material exists;
6. hash/digest artifact;
7. regenerate without Household changes;
8. verify deterministic equivalence;
9. make one canonical Household change;
10. regenerate and confirm only expected contract facts change.

---

## 35. Architecture STOP conditions

STOP rather than improvising if:

- the actual Core repository requires a materially different transport than assumed;
- contract production would require writable consumer access;
- a consumer needs a private internal fact not safely modeled yet;
- a two-database consistent view cannot be proven;
- a contract field's financial meaning is ambiguous.

Resolve the owning architecture before continuing.

---

## 36. Explicit non-goals

Phase 200 does not:

- modify PFETL Core;
- modify Analytics Studio;
- expose a public third-party API;
- create cloud synchronization;
- make Windows writable;
- serialize PIN/passphrase/security internals;
- duplicate all Evidence bytes by default;
- retire Money Manager;
- tag `v1.0.0`.

---

## 37. Completion checklist

- [ ] First-party read schema/model defined.
- [ ] Contract major/minor compatibility policy implemented.
- [ ] Explicit contract metadata identifies producer/schema/pair.
- [ ] Coordinated-consistency boundary proven.
- [ ] Consumer path is read-only.
- [ ] Exact money preserved without floating point.
- [ ] Signed Income/Expense correction semantics preserved.
- [ ] Transfer/opening-balance semantics explicit.
- [ ] Account/category/tag/budget/currency identities stable.
- [ ] Analytics semantic firewall preserved.
- [ ] Evidence metadata/link model exposed safely.
- [ ] Security-private fields excluded.
- [ ] Deterministic contract fixture and digest implemented.
- [ ] Unsupported versions fail explicitly.
- [ ] Large-fixture memory behavior acceptable.
- [ ] Golden contract tests pass.
- [ ] No M15/M16 certification invalidated.

---

## 38. Handoff

Phase 201 receives a stable, versioned Household first-party read boundary and must perform **fresh archaeology of the then-current PFETL Core repository before writing any adapter**. Phase 201 may adapt Core to this contract; it may not redesign Household persistence around assumptions from an old Core version.
