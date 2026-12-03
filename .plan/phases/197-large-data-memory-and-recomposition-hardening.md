# Phase 197 - Large-Data, Memory and Recomposition Hardening

**Target release:** `v1.0.0-rc.1`  
**Expected effort:** 16-24 focused hours  
**Previous:** Phase 196 - Baseline Profile and Startup Optimization  
**Next:** Phase 198 - Full Accessibility, Large-Text and Input Certification  
**Risk:** Critical runtime quality - data volume or memory pressure can make a financially correct app unusable  
**Runtime behavior change:** Performance/memory hardening only; financial outputs must remain identical  
**Schema/persistence change:** None unless a measured query/index defect demands a separately justified migration

## 1. Outcome

Prove PFETL Household remains responsive and memory-safe with **large realistic personal-finance histories**, then repair measured bottlenecks in data access, state shaping, Compose rendering, Evidence handling and analytics.

This phase is not "make recomposition count green".

It asks:

```text
Can the app preserve the same financial truth
while scrolling, searching, analyzing and previewing large state
without ANRs, unbounded heap growth or pathological UI work?
```

## 2. Inherited authority

Use:

- `PERF_LARGE` and `PERF_EVIDENCE` from Phase 195;
- Phase-195 benchmark traces/budgets;
- Phase-196 profiled release build/startup improvements;
- M8 Evidence streaming/chunking invariants;
- M6 analytics semantics;
- M15 zero-delta financial certification.

Any optimization changing a financial result invalidates the affected certification and is not accepted as a performance fix.

## 3. Workload tiers

Define reproducible tiers:

```text
L1 NORMAL
~10k transactions
25 Accounts
modest Evidence

L2 LARGE
100k+ transactions
75-100 Accounts
multi-year analytics
thousands of EvidenceItems

L3 STRESS
largest practical generated corpus supported by device-lab storage/time
used for manual/nightly diagnosis rather than every PR
```

Keep fixture seeds stable so trends are comparable.

## 4. Memory measurement authority

Measure peak/steady-state memory for at least:

- Daily scroll;
- repeated month/date navigation;
- Search query/result churn;
- Account detail navigation across many Accounts;
- analytics period/category drill-down;
- repeated Evidence previews;
- large image/PDF preview lifecycle;
- transaction composer open/close loops;
- snapshot initiation where UI remains foreground.

Record GC activity and retained growth where tooling supports it.

## 5. Leak loop tests

Create repeated navigation loops, for example:

```text
Daily -> Transaction -> back x 50
Accounts -> Account Detail -> back x 50
Evidence -> Preview -> back x 30
Statistics -> drill-down -> back x 30
```

After settling/GC opportunity, heap should not show unbounded monotonic growth caused by retained screens, bitmaps, database cursors, flows or coroutine scopes.

## 6. Evidence memory invariants

Reassert M8:

- raw large files are streamed;
- DB payload reconstruction is bounded/chunked;
- preview decoder does not require retaining entire original binary when platform APIs permit streaming;
- leaving preview releases heavyweight resources;
- dedupe does not duplicate in-memory payloads unnecessarily.

A 100MB Evidence payload must not imply a 100MB+ permanent Compose state object.

## 7. Image preview hardening

For images:

- decode to display-appropriate size where supported;
- preserve Save Original exact bytes independently;
- avoid keeping full-resolution bitmaps across navigation;
- handle EXIF/orientation safely if already supported by preview stack;
- failure/unsupported decode remains typed and does not mark valid opaque bytes corrupt.

## 8. PDF/opaque preview hardening

For PDFs/other formats:

- page/render resources must close deterministically;
- only necessary pages/previews should be active;
- repeated preview must not leak native memory;
- unsupported formats remain downloadable through Save Original.

## 9. Database query audit

Use traces/query inspection to identify expensive paths.

Audit especially:

- Daily period query;
- Account balance summaries;
- Search;
- category/statistics aggregation;
- transfer pair expansion/collapse;
- card statement/due calculations;
- Evidence metadata browse.

Do not add an index because a column "looks searchable". Add only when query plan and workload justify it.

## 10. Index change rule

If a new SQLite index is required:

1. capture before query plan/time;
2. specify exact query it serves;
3. consider write/storage cost;
4. add migration safely;
5. verify upgrade/fresh creation;
6. rerun affected M15 reconciliation;
7. benchmark after.

Performance cannot bypass schema governance.

## 11. Paging/windowing policy

Large timeline/search surfaces must not materialize the entire history into UI memory when bounded windows can preserve behavior.

Use repository-compatible paging/windowing only if it maintains:

- stable item identity;
- deterministic sort;
- transfer logical presentation;
- date separators/section summaries;
- search/filter semantics;
- scroll restoration behavior.

Do not introduce paging that makes totals depend on loaded rows.

## 12. Lazy layout identity

For Compose lazy lists/grids:

- provide stable keys from canonical IDs;
- use content types where heterogeneous rows benefit reuse;
- never key transactions by list position;
- preserve TransferPair logical identity where the UI presents one logical item.

Stable UI key does not redefine canonical identity; it derives from it.

## 13. Recomposition methodology

Use Compose tooling/traces to locate expensive or excessive recomposition.

Do not optimize merely because a composable recomposes.

Prioritize cases where recomposition causes:

- measurable frame misses;
- repeated expensive formatting/query transformation;
- large collection equality/comparison cost;
- unnecessary child subtree work;
- allocation pressure.

## 14. Stability policy

Do not spray `@Stable`, `@Immutable` or immutable collection wrappers over models as a ritual.

For large lazy datasets, structural equality over deep collections can cost more than recomposition. Prefer preserving instance identity across unchanged emissions and verify with benchmarks.

Any stability annotation must match actual mutability semantics.

## 15. State shaping

Move expensive, deterministic transformations out of hot composition when appropriate:

```text
repository/domain flow
-> ViewModel/presenter shaping
-> stable screen model
-> Compose
```

Avoid rebuilding sorted/grouped multi-thousand-row lists during every composition.

But do not cache derived data without correct invalidation.

## 16. Derived state

Use `derivedStateOf`/current equivalent only when it reduces genuinely high-frequency invalidations.

Do not wrap every expression in derived state.

## 17. State-read deferral

For rapidly changing visual state such as scroll/animation offsets, prefer layout/draw-phase reads where appropriate rather than invalidating broad composition trees.

Profile before/after.

## 18. Collection identity

For repeated repository emissions, avoid allocating semantically identical large lists when no underlying canonical state changed.

Where feasible, cache/map at ViewModel/domain boundaries using canonical version/fingerprint inputs.

Correctness rule:

```text
same canonical input -> reusable presentation instance allowed
changed canonical input -> recompute required
```

## 19. Formatting cost

Audit repeated:

- currency formatting;
- date formatting;
- signed amount styling;
- category breadcrumb construction;
- account display-name composition;
- analytics labels.

Cache immutable formatters or pre-shape repeated text where safe.

Never cache a formatted amount across currency/locale/settings changes without invalidation.

## 20. Search performance

Measure:

- empty->first character;
- incremental typing;
- result replacement;
- clear query;
- opening a result;
- filter combination.

Apply debounce only if it improves real UX and does not make exact short queries feel broken.

Cancellation must prevent stale slower query results from replacing newer ones.

## 21. Analytics performance

Analytics must retain M6 contribution semantics.

Potential hardening areas:

- query aggregation instead of loading raw history;
- bounded cached period summaries;
- cancellation of superseded period/category requests;
- background dispatcher for heavy computation;
- chart data shaping outside composition.

No transfer/card/opening-balance semantic shortcut is permitted.

## 22. Account balance performance

Account balances must remain exact.

If balance summaries are cached/materialized, define invalidation for:

- transaction create/edit/delete;
- transfer changes;
- opening balance changes;
- card settlement changes;
- restore/migration;
- Account lifecycle changes where display composition changes.

A stale fast balance is a defect.

## 23. Coroutine/lifecycle hardening

Audit long-lived flows and scopes for:

- duplicate collectors after navigation;
- uncancelled search/analytics jobs;
- preview jobs surviving screen exit;
- background work accidentally tied to composable scope;
- repeated repository subscriptions.

Use lifecycle-aware collection consistent with current architecture.

## 24. Main-thread policy

No large DB query mapping, hashing, image decode, Evidence reconstruction, backup packaging or analytics computation may block the Android main thread.

Add StrictMode/development diagnostics where useful, without enabling noisy production penalties.

## 25. ANR/jank stress

On `L2` and practical `L3`:

- rapid date swipes;
- repeated Search/filter changes;
- quick Account switching;
- transaction save while list visible;
- Evidence preview open/close;
- analytics period switching.

No ANR, deadlock or persistent jank burst attributable to application work is acceptable for RC.

## 26. Low-memory/process death

Exercise Android process recreation after navigating large state.

The app should restore only essential route/input state and requery canonical truth rather than serializing enormous datasets into saved state.

Security session remains memory-only.

## 27. Background contention

Run representative foreground journeys while:

- scheduled backup is eligible;
- snapshot acquisition occurs;
- Evidence import completes;
- automation materialization occurs if applicable.

Verify resource contention remains bounded and DB coordination follows existing contracts.

## 28. Performance budgets

Update Phase-195 budgets only with evidence and explicit rationale.

A regression caused by a correctness fix may be accepted only if still within user-acceptable hard limits and documented. Never silently widen a budget to make the build green.

## 29. Automated regression suite

Mandatory automated coverage should include:

- large-fixture repository/query tests;
- deterministic sort/order under paging/windowing;
- stale Search cancellation test;
- stable lazy-list key uniqueness test;
- memory-sensitive Evidence streaming tests;
- process recreation test on large screen model;
- benchmark smoke on large fixture;
- any new index migration/query-plan test.

## 30. Manual profiler QA

Perform at least one profiler/trace session for:

- Daily large scroll;
- Search typing;
- Account detail switching;
- analytics drill-down;
- repeated Evidence preview.

Record diagnosed hotspot and resulting action/no-action decision.

## 31. Performance evidence pack

Produce:

```text
large-data fixture manifest
memory/leak loop results
Macrobenchmark before/after deltas
query-plan evidence for any SQL/index change
Compose hotspot notes
ANR/jank stress results
remaining non-blocking performance backlog
```

## 32. Stop conditions

STOP and fix before continuing if:

- financial reconciliation changes unexpectedly;
- Account balance becomes load-window dependent;
- paging changes transaction order/identity;
- heap grows without bound in a critical loop;
- large Evidence preview causes OOM;
- main thread performs known large file/hash/query work;
- stale Search/analytics result can win a race;
- any critical journey exceeds hard M16 budget.

## 33. Implementation blast radius

Likely:

- repositories/queries;
- screen-model/ViewModel shaping;
- Compose lazy surfaces;
- analytics presentation pipeline;
- Evidence preview lifecycle;
- dispatcher/coroutine boundaries;
- optional DB indexes with migrations;
- benchmark tests.

## 34. Explicit non-goals

This phase does not:

- redesign product UX;
- change Money Manager parity semantics;
- add speculative caches everywhere;
- force every composable to be skippable;
- certify accessibility;
- certify haptics/motion aesthetics.

## 35. Completion checklist

- [ ] L1/L2/L3 fixtures defined and repeatable.
- [ ] Critical large-data journeys benchmarked.
- [ ] Memory/leak loops pass.
- [ ] Evidence preview/reconstruction remains bounded.
- [ ] Search stale-result race eliminated.
- [ ] Large timeline/account/analytics surfaces avoid whole-history UI materialization where unnecessary.
- [ ] Lazy keys derive from stable canonical identity.
- [ ] No cargo-cult stability annotations introduced.
- [ ] Main-thread heavy work audit clean.
- [ ] Any query/index changes have before/after evidence and migrations.
- [ ] M15 financial outputs remain identical.
- [ ] No hard performance budget violation remains.

## 36. Handoff

Phase 198 receives an Android candidate that is financially unchanged, startup-profiled, large-data capable and memory/recomposition hardened. It now certifies that the same critical journeys remain fully operable with accessibility services, large text, alternative input and reduced visual assumptions. Accessibility fixes must preserve the performance and financial invariants already certified.
