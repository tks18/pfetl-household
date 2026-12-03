# Phase 013 - Android Benchmark and Baseline-Profile Harness

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 012  
**Next:** Phase 014 - Windows Desktop Design and Interaction Baseline  
**Risk:** Medium  
**Runtime behavior change:** Release builds may consume a generated baseline profile; no product feature behavior changes  
**Schema/persistence change:** None

## 1. Outcome

Turn the existing `benchmark` module from a compile seam into a real Android Macrobenchmark/Baseline Profile harness that can measure startup and later critical journeys without contaminating production code.

At phase end, the project can generate/consume a baseline profile, execute at least one stable startup benchmark on a supported emulator/device, and run `verifyPerformance` as an honest gate for the currently available benchmark scope.

## 2. Why this phase exists before finance features

Performance must be measurable before the app becomes complex. This phase establishes instrumentation and workflow only; it does **not** claim that the placeholder shell represents final transaction-entry performance.

Later phases can add critical journeys to the same harness instead of inventing benchmark infrastructure after regressions appear.

## 3. Inherited state

Phase 012 guarantees:

- Android app builds and launches;
- root navigation/design system is stable enough for deterministic interaction;
- `benchmark` module exists from Phase 001 but is intentionally minimal;
- `verifyVisual` is enforcing;
- no finance/persistence feature exists.

## 4. Benchmark architecture

Use AndroidX Macrobenchmark/Baseline Profile tooling compatible with the pinned stable Android toolchain.

The benchmark module may depend on the Android application under test but production modules must not depend on benchmark code.

Initial benchmark vocabulary:

```text
cold startup
warm startup (if stable/useful)
root top-level navigation smoke journey
baseline profile generation journey
```

Do not fabricate transaction/account journeys yet.

## 5. Baseline Profile contract

Create a generated baseline profile that covers startup and the small amount of real navigation currently present.

Rules:

- profile generation is reproducible through a documented Gradle task;
- `androidApp` consumes the generated profile through supported Android tooling;
- generated profile is treated as build artifact/source according to official plugin conventions, not hand-edited line-by-line;
- later critical journeys extend the profile intentionally;
- no private data is needed.

## 6. Startup benchmark design

Measure a stable app-ready milestone, not merely process creation.

For the current shell, app-ready means the root Household destination is visibly/semantically available after launch.

Use Macrobenchmark metrics appropriate to the stable tooling. Record numbers as baseline observations, **not hard SLA thresholds yet**.

Why no hard threshold now:

- development hardware/emulator variability is high;
- the app contains almost no real work;
- meaningful budgets should be set after representative persistence and ledger journeys exist.

The harness must still fail on benchmark execution errors.

## 7. `verifyPerformance` contract

Phase 001 created the task name. This phase makes it execute the available benchmark/profile verification path when the required Android environment is present.

On environments that cannot run instrumentation (for example a headless machine with no configured device), the task must fail clearly or be separated into a compile/static verification task according to the repository's CI strategy. It must not print a misleading green “skipped” without an explicit reason.

Document the required device/emulator setup.

## 8. Files in scope

### Modify/create

- `benchmark/build.gradle.kts`;
- Macrobenchmark test class(es);
- baseline-profile generator class;
- `androidApp` baseline-profile consumption configuration;
- version-catalog entries for stable benchmark/profile tooling;
- root Gradle `verifyPerformance` wiring/documented task aliases.

### Explicitly do not modify

- product UI solely to make a benchmark easier unless a stable test tag/semantic marker is genuinely needed;
- finance/shared domain;
- SQLDelight;
- screenshot tooling;
- release signing/distribution.

## 9. Stable selectors for benchmarks

Prefer semantic/test tags only where they represent durable product landmarks such as the root shell or top-level destination.

Do not litter every component with benchmark-only IDs.

A benchmark journey should interact like a user where practical:

```text
launch
wait for Household root
select Accounts placeholder
select Stats placeholder
return Home
```

This is only a harness proof.

## 10. Implementation sequence

1. Verify current stable AndroidX benchmark/baseline-profile versions compatible with pinned AGP.
2. Configure benchmark module as the supported macrobenchmark target.
3. Add cold-start benchmark and prove it executes on the chosen emulator/device.
4. Add small top-level navigation journey if it is stable enough to measure.
5. Add baseline-profile generation journey.
6. Configure `androidApp` to consume the profile using supported plugin conventions.
7. Generate profile and rebuild release-like variant.
8. Wire/document `verifyPerformance` behavior.
9. Run benchmark more than once to confirm the harness itself is not flaky; do not optimize based on noise.

## 11. Required proof

Prove:

- benchmark APK/app target install and communicate correctly;
- cold startup measurement completes;
- root-ready landmark is deterministic;
- baseline profile generation produces a non-empty profile;
- application build consumes it;
- benchmark code is absent from production runtime dependency graph;
- no benchmark requires private data.

Record the observed startup result in the phase handoff as an informational baseline, including device/emulator configuration. Do not put the number into a permanent pass/fail SLA yet.

## 12. Failure handling

If benchmark tooling is incompatible with the current AGP/SDK despite using supported stable versions, STOP and document the exact incompatibility. Do not pin an old Android toolchain solely to satisfy the benchmark module without reviewing the broader impact.

If physical/emulator execution is too noisy, keep the harness and profile generation working; defer hard performance budgets to Phase 195 where representative journeys exist.

## 13. Kotlin/Android concepts Shan should understand

- instrumentation APK vs app-under-test;
- Macrobenchmark running outside the target process;
- cold/warm startup measurement;
- Baseline Profiles as ahead-of-time guidance for hot code paths, not a cache of app data;
- why performance measurement requires controlled device conditions.

## 14. Non-goals

Do not:

- optimize placeholder code to chase benchmark numbers;
- set final startup/scroll SLAs;
- create fake finance datasets;
- benchmark Windows;
- introduce custom tracing infrastructure.

## 15. Completion checklist

- [ ] Macrobenchmark harness executes against `androidApp`.
- [ ] Cold startup benchmark is stable enough to record.
- [ ] Baseline profile is generated and consumed by the app build.
- [ ] `verifyPerformance` has honest documented behavior.
- [ ] Production code has no benchmark dependency leakage.
- [ ] Device/emulator configuration and baseline observation are recorded.
- [ ] No premature optimization or fake finance journey was added.

## 16. Commit

```text
build(android): establish performance harness
```

## 17. Handoff to Phase 014

Phase 014 may assume Android now has enforceable visual and measurable performance infrastructure. It must establish an equivalent **product-quality baseline** for Windows presentation without trying to port Android's UI components or introduce Household persistence early.
