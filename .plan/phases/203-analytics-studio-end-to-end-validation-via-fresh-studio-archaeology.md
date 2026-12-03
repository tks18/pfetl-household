# Phase 203 - Analytics Studio End-to-End Validation via Fresh Studio Archaeology

**Target release:** `v1.0.0`  
**Expected effort:** 12-20 focused hours  
**Previous:** Phase 202 - PFETL Core Regression Reconciliation  
**Next:** Phase 204 - Production Cutover, Rollback and Money Manager Retirement  
**Risk:** High end-to-end integration - Studio can hide upstream semantic or staleness defects behind correct-looking charts  
**Release result:** Studio is certified only against fresh repository archaeology and reconciled Core truth; GO_STUDIO is required for cutover.  
**Schema/persistence change:** Studio integration/query changes only as proven by archaeology; Household persistence unchanged

---

## 1. Outcome

Phase 203 proves that the current Analytics Studio works correctly end-to-end with Household as the authoritative household-finance source through PFETL Core.

The required path is conceptually:

```text
PFETL Household
→ Phase-200 first-party read contract
→ PFETL Core adapter
→ reconciled Core outputs/interfaces
→ Analytics Studio
```

Studio is validated against its **current repository**, not against assumptions preserved from an older Studio architecture.

If the current Studio repository is unavailable, this phase stops.

---

## 2. Inherited authority

Phase 203 requires:

- `GO_CORE` from Phase 202;
- Phase-200 contract identity;
- Phase-201 adapter identity;
- Phase-202 reconciled Core candidate/output;
- current Analytics Studio code as implementation authority;
- M15/M16 Household certifications.

Studio must not bypass the Core/Household boundaries just to make dashboards work quickly.

---

## 3. Fresh Studio archaeology

Before modifications, record:

```text
repository identity
commit/version
working-tree status
runtime/toolchain
launch entry point
```

Then inspect at minimum:

1. application architecture;
2. data access/query layer;
3. expected Core database/files/contracts;
4. schema assumptions;
5. caching/state management;
6. Household-specific screens;
7. transaction browsing/search;
8. Accounts analytics;
9. Income/Expense analytics;
10. investment/other domain integration;
11. Evidence/document search if present;
12. pipeline-file search if present;
13. refresh/update lifecycle;
14. error/empty/stale states;
15. observability/diagnostics;
16. packaging/release baseline;
17. automated UI/data tests.

Do not change Studio until these are understood.

---

## 4. Data-source map

Produce a concrete map:

```text
Studio surface
→ query/service
→ Core dataset/interface
→ upstream Household facts if applicable
```

This becomes the end-to-end lineage for validation.

The map should expose any Studio screen that accidentally queries legacy Money Manager artifacts directly.

---

## 5. Legacy direct-source elimination

If Studio currently reads Money Manager backup/database data directly for a feature that now belongs through Core, migrate that feature to the supported Core path.

Do not keep dual hidden authorities after cutover.

A temporary test comparison path may remain for Phase 203/204 evidence only.

---

## 6. Household coverage inventory

Classify every relevant Studio capability:

```text
SUPPORTED_UNCHANGED
SUPPORTED_AFTER_ADAPTER
REQUIRES_QUERY_UPDATE
REQUIRES_UI_UPDATE
INTENTIONALLY_NOT_APPLICABLE
BLOCKED
```

The classification must be based on the actual repository.

---

## 7. Transaction browsing validation

Where Studio exposes Household transactions, validate:

- counts;
- date ranges;
- signed amounts;
- Income/Expense labels;
- opening balances;
- transfer collapse/representation;
- category/account labels;
- search/filtering;
- stable drill-through identity.

Negative Income corrections and Expense rebates must render with correct semantics, not merely a confusing red/green sign.

---

## 8. Account validation

Validate Account-facing Studio surfaces against the Phase-202 reconciled Core truth.

Check:

- Account inventory;
- Account Groups;
- balances;
- liability/card semantics;
- include-in-total behavior where exposed;
- historical Accounts;
- currency;
- date-period movement.

No aggregate total may hide a per-Account mismatch.

---

## 9. Income/Expense analytics

For relevant Studio charts/tables/cards, compare values to Phase-202 canonical outputs.

Validate by:

- total;
- period;
- Category;
- Account where semantically valid;
- currency/base-currency view;
- selected filters.

Transfers/opening balances/card settlements must obey the same semantic firewall certified upstream.

---

## 10. Transfer UX/analytics

If Studio displays transfers, prove that logical transfers are not double-presented as independent household flow unless the surface intentionally shows Account movement.

The UI must make the difference understandable.

This is especially important where one Studio page is Household analytics and another is Account movement.

---

## 11. Opening-balance UX

Opening balances should be labeled/handled explicitly wherever they appear.

Do not show them as ordinary Income simply because a chart groups positive values together.

---

## 12. Currency validation

Validate all multi-currency Studio surfaces against the current Core contract:

- original currency;
- converted/base value;
- rate date/fact where shown;
- rounding;
- totals across currencies.

UI formatting may round; underlying reconciled numbers may not drift.

---

## 13. Budget validation

If Studio consumes budgets:

- budget identity/scope;
- period;
- exact amount;
- actual spend methodology;
- remaining/over-budget state;
- Category relation

must match Core/Household semantics.

If Studio does not currently expose budgets, mark that explicitly rather than inventing a new feature in this final cutover phase.

---

## 14. Evidence/document validation

If Studio includes Evidence or document search/browsing, validate against the actual current architecture.

Potential surfaces include:

```text
Household Evidence metadata
retained document search
pipeline file search
preview/open-original flows
```

Maintain the Evidence model:

```text
Payload bytes
Item/provenance
Link/subject
```

Studio must not assume external file paths remain available forever.

---

## 15. Cross-search validation

Where Studio offers unified search, verify results identify their source clearly:

- Household transaction;
- Account;
- Evidence/document;
- pipeline file;
- other PFETL domain.

Search is a presentation/index feature, not a new canonical source of financial truth.

---

## 16. Refresh lifecycle

Determine how Studio learns that Core has new data.

Validate:

```text
Household updated
→ first-party artifact/read state updated
→ Core run succeeds
→ Studio refreshes/opens new Core state
→ no stale mixed candidate presented
```

If Studio caches data, include candidate/version identity in invalidation.

Do not show old charts with new transaction-detail drill-through.

---

## 17. Candidate identity in diagnostics

Studio diagnostics/About should make the integrated candidate diagnosable where appropriate.

Useful internal metadata:

```text
Studio version/commit
Core version/commit
Core data build/run id
Household contract version/snapshot identity if propagated
last successful refresh
```

Do not overwhelm normal UI; this belongs in diagnostics.

---

## 18. Empty states

Validate empty states for:

- no transactions in period;
- no matching search;
- no budget data;
- no Evidence;
- filtered Account with no activity;
- unsupported optional domain.

An empty chart must not look like a zero financial result when data failed to load.

---

## 19. Error states

Differentiate:

```text
NO_DATA
NO_MATCH
STALE_DATA
CORE_UNAVAILABLE
SCHEMA_UNSUPPORTED
QUERY_FAILED
CORRUPT_DATA
```

Do not collapse every problem into "No data".

---

## 20. Read-only boundary

Studio remains a read/analysis application unless its current architecture explicitly owns unrelated write capabilities.

It must never write Household canonical state directly.

If future Studio actions need to change Household, that would require an explicit Android-authority command/sync design beyond v1.0.0.

---

## 21. End-to-end identity trace

For selected reference records, prove traceability:

```text
Household TransactionId
→ Core source lineage/downstream ID
→ Studio row/chart contribution/drill-through
```

Do this for at least:

- Income;
- negative Income correction;
- Expense;
- Expense rebate;
- opening balance;
- transfer;
- transfer fee;
- historical Category transaction;
- Evidence-linked transaction if supported.

---

## 22. End-to-end financial assertions

Create a small set of canonical assertions whose values are checked at all three layers:

```text
Household expected
Core reconciled
Studio displayed/query result
```

Examples:

- Account balance;
- month Income;
- month Expense;
- Category spend;
- transfer count;
- opening balance effect;
- budget actual.

Require equality according to each layer's explicit presentation rounding.

---

## 23. Visual/interaction regression

Do not redesign Studio wholesale during final cutover.

But repair integration-caused UX defects such as:

- clipped signed amounts;
- wrong color semantics;
- broken drill-through;
- stale filter labels;
- duplicate transfers;
- missing Category labels;
- loading jank caused by query shape change.

Keep repairs narrow and evidence-driven.

---

## 24. Performance

Benchmark representative Studio workflows before/after Household integration:

- initial open;
- data refresh;
- transaction browse;
- search;
- Accounts;
- major analytics dashboards;
- Evidence search where applicable.

Compare against current Studio baseline.

A major unexplained regression blocks stable cutover.

---

## 25. Large-data validation

Use the current realistic Core dataset plus, where feasible, the large synthetic Household/Core fixture.

Check:

- query latency;
- memory;
- rendering scale;
- chart cardinality;
- search result handling;
- pagination/virtualization.

Do not solve large-data issues by silently dropping records.

---

## 26. Accessibility/input sanity

If Studio has desktop UI, validate the current supported interaction baseline:

- keyboard navigation;
- focus visibility;
- high DPI;
- resizable windows;
- readable density;
- large text/system scaling where applicable;
- mouse/scroll interactions.

This is not a rerun of Android Phase 198; it is Studio-specific sanity based on the actual platform.

---

## 27. Security/privacy

Verify Studio does not surface or persist:

- Household security secrets;
- backup keys/passphrases;
- unnecessary private temp paths;
- Evidence bytes in logs;
- sensitive transaction content in telemetry beyond existing privacy policy.

Temporary decrypted data must follow the current Studio/Core security design.

---

## 28. Observability

Use current Studio diagnostics/observability.

Where lineage is available, correlate:

```text
Household contract candidate
→ Core run
→ Studio refresh/query
```

Do not build an entirely new telemetry stack for this phase.

---

## 29. Automated integration tests

Add tests at the narrowest stable boundary supported by the current Studio architecture.

At minimum cover:

- schema compatibility;
- representative Household query;
- signed correction rendering/value;
- transfer semantics;
- opening balance;
- Account balance;
- search/filter;
- stale/error distinction;
- no write path to Household.

Use deterministic Core fixtures where possible.

---

## 30. Manual end-to-end script

Run a real integrated candidate:

1. start from certified Household RC state;
2. create a small known Android change;
3. prepare first-party read state;
4. run Core;
5. verify `GO_CORE` assumptions remain true;
6. open/refresh Studio;
7. locate changed transaction;
8. verify Account balance impact;
9. verify Income/Expense analytics impact;
10. verify Search;
11. verify transfer/opening/Evidence representative cases;
12. restart Studio and verify persisted/cache behavior.

The script proves the ecosystem behaves as one product chain.

---

## 31. Studio certification report

Produce:

```text
StudioIntegrationCertification
  studioCandidate
  coreCandidate
  householdCandidate
  dataSourceMap
  financialAssertions
  workflowResults
  schemaCompatibility
  performance
  securityPrivacy
  blockingDefects
  decision
```

Decision:

```text
GO_STUDIO
NO_GO_STUDIO
```

---

## 32. Severity

Use:

```text
STUDIO_P0  incorrect financial truth / data corruption / dangerous behavior
STUDIO_P1  blocking integration/workflow regression
STUDIO_P2  non-blocking defect
STUDIO_P3  polish
```

`GO_STUDIO` requires zero open P0/P1.

Any displayed financial value that disagrees with reconciled Core truth without documented presentation rounding is blocking.

---

## 33. Architecture amendment rule

If Studio expects a fact absent from the supported Core/Household chain:

```text
STOP
→ determine rightful owner
→ add/alter contract deliberately if justified
→ rerun impacted Core reconciliation
→ rerun impacted Studio tests
```

Do not reach directly into Household SQLite as an emergency patch.

---

## 34. Explicit non-goals

Phase 203 does not:

- turn Studio into a Household writer;
- redesign the entire Studio product;
- bypass Core;
- introduce speculative AI features;
- retire Money Manager;
- cut stable `v1.0.0` before Phase 204.

---

## 35. Completion checklist

- [ ] Exact Studio baseline recorded.
- [ ] Fresh Studio archaeology completed.
- [ ] Data-source map produced.
- [ ] Legacy direct Money Manager dependencies identified and removed/migrated where applicable.
- [ ] Household transactions validate end-to-end.
- [ ] Signed correction semantics display correctly.
- [ ] Account balances validate.
- [ ] Income/Expense analytics validate.
- [ ] Transfer/account-movement firewall preserved.
- [ ] Opening balance displayed/handled explicitly.
- [ ] Currency views validate.
- [ ] Budget views validate or explicitly N/A.
- [ ] Evidence/document/search paths validate where present.
- [ ] Refresh/cache lifecycle cannot mix candidates.
- [ ] Representative identity trace proven Household → Core → Studio.
- [ ] End-to-end financial assertions pass.
- [ ] Performance within accepted measured budget.
- [ ] Desktop accessibility/input sanity passes.
- [ ] Security/privacy checks pass.
- [ ] Automated integration tests pass.
- [ ] Manual end-to-end script passes.
- [ ] Zero open STUDIO_P0/P1.
- [ ] `StudioIntegrationCertification.decision == GO_STUDIO`.

---

## 36. Handoff

Phase 204 starts only after `GO_STUDIO` and `GO_CORE`, with M15 replacement certification and M16 RC certification still valid. It performs the actual production cutover, proves rollback, freezes/archives the Money Manager source as historical evidence, runs PFETL Household as the authoritative daily application, validates Core/Studio on production-like state and only then authorizes Money Manager retirement and stable `v1.0.0`.
