# Phase 196 - Baseline Profile and Startup Optimization

**Target release:** `v1.0.0-rc.1`
**Expected effort:** 10-16 focused hours
**Previous:** Phase 195 - Critical-Journey Macrobenchmark Suite
**Next:** Phase 197 - Large-Data, Memory and Recomposition Hardening
**Risk:** High - startup tuning can hide work, break security initialization or optimize synthetic paths only
**Runtime behavior change:** Faster startup and critical-path execution while preserving observable behavior
**Schema/persistence change:** None unless an independently justified defect fix is required

## 1. Outcome

Generate, integrate and verify **app-specific Baseline/Startup Profile coverage** for PFETL Household, then optimize startup only where Phase-195 traces prove meaningful cost.

The result must be measurable on a release-like build:

```text
same app semantics
+ same security/recovery boundaries
+ faster or no-worse critical journeys
+ no hidden deferred correctness work
```

This is not a license to move required initialization off-screen until it surprises the user later.

## 2. Inherited authority

Phase 196 consumes:

- Phase-195 benchmark module and critical journey IDs;
- Phase-195 baseline distributions and traces;
- Phase-194 beta financial/replacement certification;
- security initialization/lock contracts from M10;
- coordinated DB open/recovery behavior from M11;
- start-destination and settings semantics from M9.

The benchmark suite is the measurement authority. Developer intuition is diagnostic input only.

## 3. Baseline Profile architecture

Use the repository-compatible stable Baseline Profile toolchain.

Profile generation must:

- run from the dedicated benchmark/profile module;
- exercise production critical journeys;
- write generated profile rules into the correct Android app/source-set location;
- be reproducible from documented Gradle tasks;
- be included in the release build;
- remain version-controlled or reproducibly generated according to repository policy.

Do not hand-author a large profile file by guessing class names.

## 4. Profile journey selection

The profile should prioritize paths with high probability and high user cost.

Minimum generation flow:

```text
launch cold
-> lock or home readiness according to security state
-> unlock test state if required
-> Daily ledger
-> open transaction composer
-> account/category selector
-> save representative transaction
-> Search
-> Accounts overview/detail
-> analytics/statistics entry
-> Evidence browse entry
```

Do not bloat profile generation with every settings screen merely to maximize rule count.

## 5. Startup Profile intent

Where supported by the repository/toolchain, generate/use startup-focused profile rules for code needed before or immediately around first-frame/full-display readiness.

Startup Profile coverage should bias layout/order for actual startup work, not background features irrelevant to launch.

## 6. Compilation comparison

Using Phase 195, compare at minimum:

```text
NO_APP_PROFILE
vs
APP_BASELINE_PROFILE
```

for:

- cold startup;
- warm startup where meaningful;
- Daily ledger first use;
- transaction composer first open;
- Search first use;
- Account detail first use.

Record distributions, not one lucky iteration.

## 7. Startup state machine audit

Map startup explicitly:

```text
PROCESS_CREATE
-> dependency/bootstrap
-> recovery/journal check
-> settings/security load
-> lock decision
-> DB readiness as permitted
-> initial navigation
-> first frame
-> full destination ready
```

Identify which work is:

```text
MUST_COMPLETE_BEFORE_FIRST_FRAME
MUST_COMPLETE_BEFORE_INTERACTION
CAN_DEFER_AFTER_INTERACTION
BACKGROUND_ONLY
```

The classification must be justified from product invariants.

## 8. Security-first startup invariant

If app security is enabled:

```text
cold process
-> protected surface
```

must remain true even after optimization.

Never expose financial content briefly before the lock surface to improve TTID.

Never cache a reversible PIN or weaken KDF work.

## 9. Recovery-first invariant

If the durable restore journal indicates recovery handling is required, startup must resolve that authority before normal financial writes become available.

Do not defer recovery-state evaluation until after presenting a writable ledger.

## 10. Database-open optimization

Use traces to evaluate:

- SQL driver creation;
- migrations/version checks;
- WAL/checkpoint side effects;
- repository construction;
- first ledger/account queries;
- Evidence DB open timing.

Permitted improvements may include lazy creation of truly unrelated services or avoiding duplicate queries.

Forbidden shortcuts include:

- skipping integrity/recovery checks required by contract;
- opening writable DBs before lock/recovery policy allows;
- caching stale financial summaries as canonical truth without invalidation.

## 11. Dependency graph audit

Inspect startup DI construction.

Classify objects as:

```text
EAGER_REQUIRED
LAZY_ON_FIRST_USE
BACKGROUND_AFTER_READY
```

Move only proven non-critical heavy objects out of startup.

Examples to investigate, not assume:

- analytics engines;
- Evidence preview decoders;
- export/import helpers;
- migration tooling;
- Windows-only/shared adapters accidentally initialized on Android;
- backup publication clients.

## 12. First-destination query audit

For the configured start destination, ensure startup does not query every major surface preemptively.

For example, Daily startup should not eagerly materialize full multi-year analytics unless the UI needs it.

Use query traces and repository call counts to prove the change.

## 13. Compose first-frame audit

Inspect the initial composition for:

- expensive synchronous formatting;
- avoidable large list materialization;
- image decode on main thread;
- repeated derived calculations;
- navigation graph construction cost;
- unnecessary composition of off-screen destinations.

Fix only measured hotspots.

## 14. Splash/launch presentation

The launch experience may use the platform splash/brand treatment, but it must not become a curtain that hides uncontrolled startup time.

If full readiness takes longer than expected, surface a meaningful bounded state only when required by product behavior.

## 15. Full-display signal

Define TTFD signal only when the destination is genuinely usable.

Examples:

```text
Daily: ledger viewport populated + controls responsive
Lock: PIN/biometric interaction available
Accounts: visible account list/summaries ready
```

Do not signal full display immediately after navigation while critical state is still loading.

## 16. Profile freshness

Document when profile regeneration is mandatory:

- major navigation/startup refactor;
- critical journey code movement;
- Compose/AGP/toolchain migration affecting profile generation;
- substantial UI rewrite of profiled journeys;
- before RC if profile freshness cannot be proven.

A stale profile is not automatically harmful, but its benefit must be remeasured.

## 17. Profile installation verification

Add release verification that the built artifact actually packages the intended profile and that supported devices can consume it.

Do not treat successful generation as proof of shipping.

## 18. R8/minification and release signing parity

Benchmark and verify the exact shrink/optimization/signing posture intended for RC and v1.0.0:

- ensure `isMinifyEnabled = true` and `isShrinkResources = true` are active on `androidApp` `release` (recognizing R8 provides size/startup optimization and symbol hygiene, not cryptographic secrecy);
- ensure personal release keystore signing reads from `local.properties` or environment variables outside VCS so production upgrades preserve app-private DB/Keystore data in-place;
- justify each keep rule in `androidApp/proguard-rules.pro`;
- prevent broad `-keep class **` style escapes;
- rerun release build and startup benchmarks.

## 19. Optimization acceptance rule

Every startup optimization requires:

```text
measured before
measured after
no functional regression
no security/recovery regression
no M15 semantic regression
```

If improvement is below noise, prefer simpler code.

## 20. No profile cargo cult

Do not optimize for:

- number of profile rules;
- percentage of methods compiled;
- artificial class-load count;
- recomposition count during startup by itself.

Optimize user journeys and verified bottlenecks.

## 21. Background work startup interaction

Audit WorkManager/background backup scheduling so app startup does not synchronously initialize remote publication work unnecessarily.

Likewise, a scheduled backup starting near foreground launch must not starve the main thread or DB access.

## 22. Cold-start with large Household

Run startup on `PERF_LARGE`.

The app must not assume a tiny personal database merely because the primary user is one person.

Inspect:

- first ledger query bounds;
- account summary cost;
- category preload cost;
- search index initialization if any;
- Evidence metadata initialization.

## 23. Cold-start after process death

Verify clean restoration of navigation/device preference state without reconstructing huge UI state synchronously.

Security state remains memory-only as designed; process death with protection enabled returns to locked state.

## 24. Startup after upgrade/migration

Use a representative prior schema fixture and measure first startup requiring normal schema migration.

Migration cost may be exceptional and should be reported separately from ordinary startup.

Never hide migration failure to protect benchmark numbers.

## 25. Startup after restore

Exercise first launch after M11 restore/commit.

The app must honor restore journal and open the new authoritative pair correctly.

## 26. Performance evidence pack

Phase output includes:

```text
BaselineProfile source/generated artifact
profile generation journey list
profile generation command
before/after benchmark report
startup trace comparisons
optimization change log
startup state classification
functional/security regression results
```

## 27. Implementation blast radius

Likely:

- app build configuration;
- baseline profile/benchmark module;
- startup/bootstrap code;
- DI graph construction;
- initial repository queries;
- first-screen Compose code;
- trace instrumentation;
- CI/release verification.

No domain/schema change should be required for ordinary optimization.

## 28. Explicit non-goals

This phase does not:

- solve all large-data scrolling issues;
- certify heap behavior;
- globally refactor Compose stability;
- certify accessibility;
- redesign the visual system;
- alter security KDF parameters for speed;
- change transaction semantics.

## 29. Automated tests

At minimum:

- profile generation task smoke;
- release packaging includes profile;
- cold-start functional test protected/unprotected;
- recovery-required startup test;
- process-death lock-state test;
- start-destination correctness test;
- no eager forbidden-service initialization test where practical;
- benchmark comparison parser/regression test.

## 30. Manual QA

On physical device:

- fresh install cold startup;
- subsequent cold startup;
- protected startup and biometric/PIN fallback;
- startup on large fixture;
- first Daily interaction;
- first composer open;
- first Search;
- inspect trace before/after;
- verify no flash of financial content before lock.

## 31. Completion checklist

- [ ] App-specific Baseline Profile generated from critical journeys.
- [ ] Profile is packaged in RC-like build.
- [ ] Startup state machine documented.
- [ ] Security/recovery startup invariants preserved.
- [ ] Before/after Phase-195 benchmarks captured.
- [ ] Profile benefit measured on physical device.
- [ ] Startup hotspots optimized only where evidence supports it.
- [ ] Large-fixture startup checked.
- [ ] Process-death/restore/upgrade startup paths tested.
- [ ] R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) and external release-keystore signing verified with no broad keep-rule or semantic shortcut introduced.

## 32. Handoff

Phase 197 receives a startup-profiled, benchmarked candidate with critical startup work classified and measured. It now hardens the broader runtime against large data, memory pressure and Compose rendering/recomposition pathologies. Phase 197 must continue using Phase 195 for user-journey evidence and must not trade financial correctness for lower allocation or frame cost.
