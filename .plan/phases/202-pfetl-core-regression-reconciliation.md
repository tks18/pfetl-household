# Phase 202 - PFETL Core Regression Reconciliation

**Target release:** `v1.0.0`  
**Expected effort:** 10-18 focused hours  
**Previous:** Phase 201 - PFETL Core Household Adapter via Fresh Core Archaeology  
**Next:** Phase 203 - Analytics Studio End-to-End Validation via Fresh Studio Archaeology  
**Risk:** Critical financial regression gate - source replacement can produce plausible but wrong downstream truth  
**Release result:** M17 cannot continue until Core has zero unexplained financial/source-lineage regression and returns GO_CORE.  
**Schema/persistence change:** No planned schema change; defect fixes only if reconciliation proves them necessary

---

## 1. Outcome

Phase 202 proves that PFETL Core remains financially and operationally correct after Household becomes its first-party Household source.

Phase 201 answered:

```text
Can Core consume Household?
```

Phase 202 answers:

```text
Does Core still produce the right truth after the source changes?
```

The phase ends with a typed reconciliation decision:

```text
GO_CORE
NO_GO_CORE
```

No stable release may proceed on unexplained Core deltas.

---

## 2. Inherited authority

The reconciliation consumes:

- Phase-200 contract fixture/digest;
- Phase-201 adapter;
- recorded Core baseline from archaeology;
- M15 certified Household reference state;
- current Core tests/golden outputs;
- current Core code as implementation authority.

Do not compare against remembered historical outputs when reproducible current-baseline outputs are available.

---

## 3. Reconciliation philosophy

Not every difference is a regression.

Classify every observed delta:

```text
EXPECTED_SOURCE_IMPROVEMENT
EXPECTED_CANONICALIZATION_CHANGE
EXISTING_LEGACY_DEFECT_EXPOSED
UNEXPLAINED_REGRESSION
NONDETERMINISM
```

Only the first three may pass, and only with evidence.

`UNEXPLAINED_REGRESSION` and `NONDETERMINISM` are blockers.

---

## 4. Candidate identity

Every reconciliation run records:

```text
Household app/build/commit
Household contract version
Household contract digest/snapshot id
Core commit/version
Core configuration digest
Core environment/toolchain
run id
```

Do not compare outputs from mismatched candidates and call the result certification.

---

## 5. Reference datasets

Use three layers where possible.

### A. Deterministic synthetic contract fixture

Fast, repository-safe, covers edge semantics.

### B. Existing Core regression/golden dataset

Proves unrelated Core sources/features remain stable.

### C. Private migrated Household reference dataset

Derived from the real MMBAK migration/reconciliation evidence and used privately for replacement certification.

The private data is never committed to the repository.

---

## 6. Structural reconciliation

Compare source ingestion structure:

- Account count/identity;
- Category count/identity;
- Transaction count/identity;
- transfer pairs;
- opening balances;
- tags;
- currencies;
- budgets where Core consumes them;
- Evidence references where Core consumes them.

Counts are necessary but never sufficient.

Every record family requires stable-identity comparison.

---

## 7. Transaction reconciliation

For each canonical Household transaction that enters Core, prove the expected downstream lineage exists.

Compare at minimum:

- canonical source ID;
- kind;
- date/time facts;
- Account;
- Category;
- signed exact amount;
- currency;
- transfer relation;
- tag relation;
- any downstream canonical identifier.

Zero unexplained missing/duplicate financial records is required.

---

## 8. Signed corrections

Make negative Income and negative Expense dedicated reconciliation assertions.

Required truth:

```text
negative Income stays Income correction
negative Expense stays Expense rebate/correction
```

A total that matches only because one was reclassified and another error cancels it is a failure.

---

## 9. Opening-balance reconciliation

Opening balances reconcile separately from ordinary flows.

Verify:

- same source/canonical identity;
- same exact amount;
- same Account;
- included exactly once in balance construction;
- excluded from ordinary Income/Expense analytics where canonical policy requires.

---

## 10. Transfer reconciliation

For every transfer:

```text
one logical pair
one OUT leg
one IN leg
stable pair lineage
```

Fees reconcile separately as Expense.

No transfer may be reconstructed by date/amount fuzzy matching in the reconciliation harness.

---

## 11. Account-balance reconciliation

For every Account represented downstream, compare the exact expected balance or sufficient movement facts according to current Core architecture.

Do not certify only grand total.

Required:

```text
per-account unexplained delta = 0
```

Then compare group/portfolio totals as secondary checks.

---

## 12. Income/Expense analytics reconciliation

Compare by useful dimensions that current Core actually outputs, for example:

- total Income;
- total Expense;
- net;
- month;
- year;
- Category;
- Account where semantically valid;
- currency/base-currency view according to current Core.

The exact dimensions are determined by fresh Core archaeology.

Do not add artificial outputs solely to make this phase look comprehensive.

---

## 13. Analytics semantic firewall

Where Core analytics differ intentionally from raw Account movement, certify the methodology explicitly.

Test ordinary transfer and card settlement cases so they cannot leak into Household Income/Expense merely because they move money between Accounts.

---

## 14. Currency reconciliation

For multi-currency data:

- preserve transaction currency;
- preserve exact rate facts;
- reconcile converted values using current Core rounding policy;
- separate source-value error from presentation rounding.

No float-tolerance masking for exact canonical money.

---

## 15. Historical category/account behavior

Verify Core can process transactions referencing historical Categories/Accounts retained by Household.

A hidden/deactivated entity must not become a missing foreign key.

---

## 16. Evidence reconciliation

If Core integrates Household Evidence:

- Payload SHA-256 matches;
- Item identity/provenance matches;
- Link target matches;
- missing/corrupt state is preserved;
- no duplicate payload created for the same retained bytes unless existing Core semantics explicitly require a separate derived object.

If Core does not consume Evidence, record `NOT_APPLICABLE` rather than inventing a pass.

---

## 17. Idempotence reconciliation

Run the same Household input twice under identical Core configuration.

Require:

```text
output identity stable
row counts stable
no duplicate source lineage
no changed digest without cause
```

Where timestamps/operational metadata naturally differ, exclude them explicitly from semantic digest rather than ignoring entire records.

---

## 18. Longitudinal reconciliation

Use earlier → later Household states or deterministic equivalent.

Verify:

- previously existing source identities remain stable;
- new transactions/entities append correctly;
- changed mutable metadata follows current Core semantics;
- back-dated additions are not missed;
- old snapshot ingestion after newer state cannot silently roll downstream truth backward if Core maintains source-state progression.

If Core is stateless/full-refresh, document the corresponding deterministic behavior instead.

---

## 19. Non-Household regression

Run the broader Core regression suite.

The new Household adapter must not regress:

- investment sources;
- reference data;
- tax/other finance domains;
- control-plane functions;
- observability;
- snapshot/restore;
- unrelated exporters;

according to what current Core actually contains.

This list is archaeology-driven, not an instruction to resurrect retired features.

---

## 20. Output-schema regression

Compare downstream schemas consumed by Studio and other tools.

Classify:

```text
unchanged
backward-compatible addition
intentional breaking change requiring coordinated migration
unexplained break
```

Phase 203 must not discover a silent Core schema break for the first time through a blank dashboard.

---

## 21. Deterministic digest

Create semantic digests for stable Core outputs where practical.

Digest inputs must exclude intentionally volatile run metadata but include financially meaningful fields.

Use digests to detect accidental drift quickly, then produce row-level diffs for diagnosis.

---

## 22. Row-level diff format

For mismatched datasets, emit a machine-readable diff such as:

```text
entity_kind
stable_key
field
expected
actual
delta_class
severity
source_lineage
```

Do not bury mismatches in logs.

---

## 23. Monetary delta rules

Exact-money fields require exact equality at their canonical scale.

Converted/display fields may use only the explicit rounding contract of the current system.

Forbidden:

```text
abs(a-b) < 0.01
```

as a generic finance reconciliation rule.

---

## 24. Performance regression

Compare representative Core runtime/memory before and after adapter integration.

Track:

- full run;
- Household source portion;
- cached/fresh path if current Core distinguishes them;
- peak memory;
- record throughput.

Set a regression budget from measured baseline rather than arbitrary mythology.

A material unexplained degradation is `NO_GO_CORE`.

---

## 25. Observability regression

Verify the adapter participates in the current observability lineage.

A Household source event should be traceable through its Core run without introducing a second logging stack.

Check:

- run IDs;
- source context;
- errors;
- multiprocess propagation where applicable;
- privacy redaction.

---

## 26. Failure-path testing

Inject:

- unsupported contract version;
- truncated/corrupt contract artifact;
- missing required family;
- broken referential integrity;
- exact-money malformed value;
- duplicate stable ID;
- Evidence descriptor mismatch where applicable;
- interrupted Core run.

Verify the run fails safely and observably.

---

## 27. Rollback of Core integration

Before Phase 204 production cutover, Core must retain a documented way to return temporarily to the last known-good pre-Household source configuration if the new adapter fails in production.

That rollback is a Core configuration/code rollback, not a Household data rollback.

Do not confuse the two.

---

## 28. Reconciliation report

Produce a durable report with sections:

```text
candidate identity
fixtures/datasets
structural results
financial results
analytics results
idempotence
longitudinal results
non-Household regression
schema compatibility
performance
observability
open deltas
decision
```

All expected deltas need rationale/evidence.

---

## 29. Severity

Use at least:

```text
CORE_P0  financial corruption / missing records / irrecoverable failure
CORE_P1  blocking semantic or integration regression
CORE_P2  non-blocking correctness/operational issue
CORE_P3  polish/diagnostic improvement
```

`GO_CORE` requires zero open `CORE_P0` and `CORE_P1`.

Any unexplained monetary delta is at least `CORE_P1`, and normally `CORE_P0` when it changes financial truth.

---

## 30. Decision state

Conceptually:

```text
CoreRegressionCertification(
  structural,
  financial,
  analytics,
  idempotence,
  schema,
  performance,
  observability,
  blockingDefects,
  decision
)
```

Decision:

```text
if unexplained financial delta -> NO_GO_CORE
if missing/duplicate financial record -> NO_GO_CORE
if output schema breaks required consumer without migration -> NO_GO_CORE
if open CORE_P0/P1 -> NO_GO_CORE
if material unexplained performance regression -> NO_GO_CORE
else -> GO_CORE
```

---

## 31. Architecture amendment rule

If reconciliation exposes a semantic incompatibility:

```text
STOP
→ identify whether Household contract, Core adapter, or Core canonical model owns it
→ amend deliberately
→ rerun affected M15/M17 tests if semantics changed
```

Never "fix the diff" by coercing data until totals match.

---

## 32. Explicit non-goals

Phase 202 does not:

- build new Studio features;
- redesign Household UX;
- retire Money Manager;
- delete rollback source paths;
- weaken exactness for easier comparison;
- cut stable `v1.0.0`.

---

## 33. Completion checklist

- [ ] Candidate identity recorded.
- [ ] Synthetic contract fixture reconciles.
- [ ] Private migrated-reference state reconciles.
- [ ] Per-transaction lineage has zero unexplained missing/duplicates.
- [ ] Signed Income/Expense correction tests pass.
- [ ] Opening balances reconcile separately.
- [ ] Every transfer pair/fee reconciles.
- [ ] Per-account unexplained monetary delta = 0.
- [ ] Required Income/Expense analytics reconcile.
- [ ] Multi-currency exactness/rounding passes where applicable.
- [ ] Historical Category/Account references pass.
- [ ] Evidence reconciliation PASS or explicitly N/A.
- [ ] Same-input rerun is idempotent.
- [ ] Longitudinal behavior passes.
- [ ] Non-Household Core regression suite passes.
- [ ] Required downstream schemas remain compatible or coordinated migration exists.
- [ ] Performance regression within accepted measured budget.
- [ ] Observability lineage and privacy pass.
- [ ] Failure injections fail safely.
- [ ] Zero open CORE_P0/P1.
- [ ] `CoreRegressionCertification.decision == GO_CORE`.

---

## 34. Handoff

Phase 203 starts only from `GO_CORE`. It performs **fresh archaeology of the then-current Analytics Studio repository**, identifies its actual Core/data interfaces and validates the complete Household → Core → Studio path. Studio must consume the reconciled Core output/current supported interface, not reach around Core into private Household databases.
