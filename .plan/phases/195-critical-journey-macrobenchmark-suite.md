# Phase 195 - Critical-Journey Macrobenchmark Suite

**Target release:** `v1.0.0-rc.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 194 - Production Money Manager Replacement Gate  
**Next:** Phase 196 - Baseline Profile and Startup Optimization  
**Risk:** High - production quality can be falsely inferred from debug/emulator feel  
**Runtime behavior change:** Measurement infrastructure only; product behavior may change only for benchmark determinism or defects exposed by measurement  
**Schema/persistence change:** None except deterministic benchmark fixtures isolated from production data

## 1. Outcome

Establish the **release-grade Android performance measurement authority** for PFETL Household.

Phase 194 proved that the beta candidate is financially and behaviorally correct. Phase 195 answers a different question:

```text
Can the exact daily-use journeys that make PFETL useful
be measured repeatably on production-like Android builds
before any optimization is attempted?
```

This phase must leave the repository with a deterministic Macrobenchmark harness, critical-user-journey definitions, fixture/state preparation, trace capture, regression evidence and explicit pass/fail rules suitable for M16.

Do not optimize first and invent measurements later.

## 2. Inherited authority

Phase 195 inherits without reinterpretation:

- Phase 194 `GO_BETA` semantics;
- the M15 candidate financial semantics and certification evidence;
- Android as sole Household mutation authority;
- security lock/PIN/biometric boundaries from M10;
- snapshot/restore and Evidence durability contracts from M11;
- M12 background backup behavior;
- all M5-M9 navigation and UX contracts;
- Phase 193 premium-UX audit and its unresolved non-blocking improvement backlog.

Performance work must never change money semantics, identity, provenance, backup safety, security boundaries or migration results merely to improve a benchmark.

## 3. Platform authority

At implementation time use the current stable Android benchmark toolchain already compatible with the repository's AGP/Kotlin/Compose versions.

Required architecture:

```text
release-like target APK
+ dedicated com.android.test benchmark module
+ MacrobenchmarkRule
+ physical-device execution for release evidence
+ trace/JSON benchmark artifacts
```

The benchmarked target must be non-debuggable and as release-like as repository signing policy permits. R8/minification/shrinking must match production intent when practical.

Do not compare debug Compose performance to release targets.

## 4. Benchmark module boundary

Create or normalize a dedicated Android benchmark module.

It may know:

- application package/activity entry points;
- stable test-only fixture seeding hooks;
- test-only navigation locators/semantics;
- benchmark build variant identity.

It must not gain privileged access that bypasses the real critical journey being measured.

For example, benchmark setup may seed a deterministic 50k-transaction database through a test fixture installer, but the measured ledger journey must still open the real app, real repository and real UI path.

## 5. Candidate identity

Every benchmark result must persist enough metadata to identify:

```text
app version
Git commit
build variant
schema versions
benchmark module version
Android API level
physical device model
RAM class
refresh rate
power/thermal state where obtainable
benchmark library version
fixture profile ID
compilation mode
iteration count
```

A result without candidate identity is diagnostic evidence, not a certification result.

## 6. Deterministic benchmark fixtures

Build privacy-safe fixtures only.

At minimum define:

### `PERF_DAILY`

- 25 Accounts;
- several Groups;
- Income/Expense category trees;
- 10k transactions;
- transfers, rebates, negative Income corrections, opening balances;
- representative notes/tags;
- modest Evidence metadata.

### `PERF_LARGE`

- 75-100 Accounts;
- 100k+ transactions across multiple years;
- deep category history;
- transfer/card/settlement/budget activity;
- search-heavy text distribution;
- thousands of EvidenceItems;
- enough payload metadata to exercise Evidence browse without forcing huge bytes into every mandatory run.

### `PERF_EVIDENCE`

- large images/PDF/binary payloads;
- shared/deduplicated payloads;
- chunk boundaries;
- preview/save-original candidates.

The fixture generator must be deterministic from a seed and must not depend on the user's production databases.

## 7. Fixture reset contract

Each benchmark declares its state class:

```text
COLD_PROCESS
WARM_PROCESS
KNOWN_DB_STATE
KNOWN_NAV_STATE
KNOWN_SECURITY_STATE
```

Setup must restore the declared state before measurement.

Do not allow benchmark iterations to accumulate transactions, search history or navigation state unless accumulation is itself the behavior under test.

## 8. Critical journey catalogue

Create named critical journeys that correspond to real daily use, not artificial micro-actions.

Minimum suite:

```text
CJ01 Cold protected app startup -> lock/home ready
CJ02 Unlock -> Daily ledger interactive
CJ03 Daily ledger scroll on PERF_LARGE
CJ04 Open transaction composer -> save Expense -> ledger updated
CJ05 Create transfer -> both account views updated
CJ06 Search -> query -> results -> open result
CJ07 Calendar -> select busy date -> ledger ready
CJ08 Accounts overview -> account detail -> Monthly/Annual switch
CJ09 Statistics/analytics -> period/category drill-down
CJ10 Evidence browse -> preview representative image/PDF
CJ11 Settings navigation -> appearance/security/backup surfaces
CJ12 Snapshot creation initiation -> bounded progress visible
```

Journeys whose mutation would pollute subsequent runs must use fixture reset or transactional setup policy.

## 9. Startup benchmarks

Measure at minimum:

- cold startup;
- warm startup where meaningful;
- protected cold startup ending at lock surface;
- unlocked/start-destination startup where test policy can prepare auth safely.

Capture Time To Initial Display and Time To Full Display when the app can signal meaningful full readiness.

Do not fake TTFD by reporting before required ledger/account state is ready.

## 10. Scroll/render benchmarks

For high-density Compose surfaces, measure frame behavior during deterministic gestures:

- Daily transaction list;
- Search results;
- Accounts list;
- category/statistics lists;
- Evidence browser;
- any chart/analytics surface with non-trivial rendering.

Use stable scroll paths and sufficient list size to avoid measuring only initial viewport composition.

## 11. Interaction benchmarks

Measure user-perceived completion for selected stateful actions:

```text
Tap Add
-> composer usable

Tap Save Expense
-> persistence complete
-> ledger/account balance visibly reflect result

Submit Search
-> result set stable

Select Account
-> account view usable
```

Separate visual animation duration from underlying work where possible. A fast animation over blocked main-thread work is not a pass.

## 12. Metrics

Collect metrics supported by the current toolchain and applicable to the journey, including:

- startup timing;
- frame timing/jank;
- frame overrun where supported;
- trace sections around database/query/render work;
- custom app trace markers for bounded high-level operations;
- memory/GC observations only as diagnostic evidence here, with Phase 197 owning certification.

Do not create one magical aggregate score.

## 13. Trace instrumentation

Add high-level trace sections only where they clarify subsystem cost, for example:

```text
Household.Open
Ledger.Query
Ledger.MapUi
Search.Query
Accounts.Summary
Analytics.Contribution
Evidence.PreviewPrepare
Snapshot.Acquire
```

Trace labels must not include account names, transaction memos, filenames, amounts or secrets.

## 14. Compilation modes

For startup and critical runtime paths, benchmark at least:

```text
no app-specific profile / minimal compilation baseline
current default release behavior
```

Phase 196 adds the generated Baseline Profile and compares benefit against these measurements.

Do not use fully compiled mode as the only evidence if ordinary user installs will not begin in that state.

## 15. Device policy

Release evidence requires at least one representative physical Android device.

Prefer two performance classes if hardware is available:

```text
primary daily device class
lower/mid-range stress class
```

Emulators remain useful for CI correctness but must not be the sole RC performance authority.

Record OS/API level and display refresh rate.

## 16. Thermal/noise discipline

Performance runs must control obvious noise:

- sufficient battery/power state;
- avoid active system update/download load;
- allow device thermal state to recover between expensive suites;
- repeat enough iterations to detect variance;
- discard a run only for documented environmental invalidation, never because the number is inconvenient.

## 17. Baseline capture

Before Phase 196 optimization, store the Phase-195 baseline distribution for every mandatory journey.

At minimum persist:

```text
median
p90 or p95 where sample size supports it
iteration count
raw benchmark output
trace artifact references
candidate metadata
```

The exact percentile policy must stay consistent across comparison runs.

## 18. Regression budgets

Do not invent universal millisecond SLAs detached from device class.

Instead define per-journey budgets using:

1. user-perceived acceptability;
2. Phase-195 measured baseline;
3. Android quality guidance;
4. known frame deadlines for the device refresh rate;
5. realistic variance.

Store each budget as a named policy, not a comment in a test.

Example categories:

```text
HARD_LIMIT
REGRESSION_PERCENT
JANK_RATE_LIMIT
MANUAL_REVIEW
```

## 19. CI strategy

Split execution deliberately:

### Pull request

- benchmark module compiles;
- smoke benchmark on supported lab/emulator if available;
- no stale journey IDs;
- fixture generation deterministic.

### Nightly / dedicated device

- broader Macrobenchmark suite;
- trends retained;
- trace artifacts uploaded.

### Release candidate

- mandatory physical-device suite;
- same release-like build intended for RC gate.

Do not block every local edit on a 30-minute device benchmark.

## 20. Failure semantics

A benchmark failure class must distinguish:

```text
HARNESS_FAILURE
FIXTURE_FAILURE
ENVIRONMENT_INVALID
FUNCTIONAL_FAILURE
PERFORMANCE_REGRESSION
```

Functional failure always blocks interpreting the performance result.

A journey that cannot complete is not "slow"; it is functionally failed.

## 21. Benchmark determinism tests

Automate checks that:

- fixture counts/hashes repeat from same seed;
- reset returns same canonical state;
- journey locators do not depend on translated/personal strings where avoidable;
- benchmark setup does not leave live backup/migration work running;
- source production data is never opened.

## 22. Financial integrity guard

For mutation journeys, compare pre/post canonical fingerprints expected from exactly that action.

Example Expense journey:

```text
one new EXPENSE
expected Account delta
expected analytics contribution
no unrelated transaction mutation
```

Performance harness bugs must never become a back door around M15 truth.

## 23. Security-state benchmarks

Keep security benchmarks safe:

- no real PIN/passphrase in source;
- test credentials only in instrumentation scope;
- lock/unlock timing must not weaken KDF policy;
- never lower production PIN KDF cost merely to improve startup numbers.

Measure the real security policy.

## 24. Benchmark UX

Long-running manual benchmark suites should provide clear operator instructions and output locations.

Do not add production UI just for benchmarking unless that UI is useful to production diagnostics.

## 25. Implementation blast radius

Likely areas:

- Android Gradle modules/build logic;
- benchmark module;
- fixture/test-support module;
- semantics/test tags for stable automation;
- high-level trace markers;
- CI workflow/device-lab configuration;
- performance-result artifact retention.

Do not change domain contracts merely to simplify instrumentation.

## 26. Explicit non-goals

This phase does not:

- generate the final Baseline Profile;
- optimize startup;
- refactor every Compose screen;
- certify memory pressure;
- perform final accessibility certification;
- perform final visual/motion/haptic polish;
- change M15 financial semantics.

Those belong to 196-199.

## 27. Automated tests

At minimum:

- benchmark module build test;
- fixture determinism test;
- critical-journey registry completeness test;
- candidate metadata serialization test;
- result parser/budget policy tests;
- benchmark reset integrity test;
- sensitive-data trace-label test;
- representative Macrobenchmark smoke on supported environment.

## 28. Manual QA

On a physical device:

1. install the release-like benchmark target;
2. run startup benchmark;
3. run Daily scroll;
4. run transaction-save journey;
5. run Search;
6. run Account detail;
7. inspect generated trace;
8. verify trace contains useful subsystem labels and no private content;
9. verify benchmark result includes device/build/fixture identity.

## 29. Completion checklist

- [ ] Dedicated Macrobenchmark architecture exists.
- [ ] Target build is release-like/non-debuggable.
- [ ] Deterministic PERF fixtures exist.
- [ ] Critical journey catalogue implemented.
- [ ] Startup, scroll and interaction benchmarks run.
- [ ] Candidate/device metadata recorded.
- [ ] Raw results and traces retained.
- [ ] Regression budgets encoded.
- [ ] CI/nightly/release execution split documented.
- [ ] Physical-device baseline captured.
- [ ] No production/private Household data required.
- [ ] No financial/security semantics weakened.

## 30. Handoff

Phase 196 receives an unchanged M15-correct beta candidate plus a trustworthy critical-journey performance baseline. It may generate and tune Baseline/Startup Profiles and optimize startup, but every claimed improvement must be demonstrated against the Phase-195 suite. If optimization changes financial behavior or invalidates the candidate fingerprint, affected M15 certification must be rerun before RC certification continues.
