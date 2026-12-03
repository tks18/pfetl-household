# Phase 012 - Compose Preview and Screenshot Regression Infrastructure

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 011  
**Next:** Phase 013 - Android Benchmark and Baseline-Profile Harness  
**Risk:** Medium  
**Runtime behavior change:** None  
**Schema/persistence change:** None

## 1. Outcome

Create a deterministic visual-regression workflow for Android UI so future phases can prove that Material/spacing/motion-independent visual contracts did not drift accidentally.

At phase end, representative foundation components and shell states can be rendered from synthetic fixtures, compared against reviewed reference images, and verified through the permanent `verifyVisual` gate.

## 2. Why this phase follows Phase 011

Golden images are useful only after the foundation's semantics, large-text behavior and reduced-motion contract are intentional. Capturing references before that would freeze known defects.

This phase deliberately precedes finance screens so every later UI phase can add a small number of meaningful golden states rather than inventing screenshot tooling repeatedly.

## 3. Testing philosophy

Screenshot tests are **regression evidence, not design approval**.

Rules:

- a passing golden means pixels match the approved reference, not that the design is good;
- reference updates require deliberate human review;
- CI/verification must never auto-accept new goldens;
- fixtures contain synthetic data only;
- animation, clocks, random IDs, locale and font scale must be controlled where they affect deterministic output;
- do not screenshot every tiny component permutation.

## 4. Tool selection

Choose a stable screenshot approach compatible with the pinned Android/Compose toolchain. Prefer official/AndroidX-supported tooling when it is stable enough for the repository; otherwise choose a mature test-only library isolated from runtime.

Selection criteria:

```text
works with current AGP/Compose
runs predictably on Shan's Windows dev environment/CI target
supports Compose rendering
reference images are reviewable in Git
can force device size/theme/font scale
no runtime production dependency
```

If the best available API is still experimental/test-only, document that narrowly in the build/test configuration. Do not introduce an experimental runtime UI dependency to enable screenshots.

## 5. Canonical preview fixture model

Create synthetic presentation fixtures under test/preview ownership, not production domain state.

Initial fixture vocabulary should support:

- short/long labels;
- positive/negative/neutral financial display strings;
- large values;
- empty/error/loading states;
- form valid/error states;
- compact/wide shell.

Do not create fake Account/Transaction domain objects before those domain models exist.

Use display-only fixture models or component parameters.

## 6. Preview policy

Significant reusable components should have previews for states that materially affect layout.

Initial preview matrix:

```text
HouseholdScreen       compact + wide
HouseholdListRow      simple + dense/long
SummaryMetric         neutral + income + expense
Empty/Error/Loading   primary states
Text/Selector fields  normal + error + disabled
SelectionSheet        representative list content
```

Light/dark coverage is required for the visual system. Dynamic color does not need golden coverage yet because platform palette inputs make reference management noisy; it will be manually/targetedly tested later.

## 7. Golden suite scope

Create a small foundation suite, not hundreds of images.

Required references:

1. compact shell with one placeholder destination;
2. wide shell with rail/equivalent;
3. reusable content/component gallery state;
4. synthetic form harness normal state;
5. synthetic form harness validation state;
6. 200% font representative state;
7. dark-theme representative state.

Where possible, render with reduced motion/animations settled so the capture is deterministic.

## 8. `verifyVisual` contract

Phase 001 created the task name. This phase makes it enforcing.

`verifyVisual` must:

- run the configured screenshot comparison suite;
- fail on missing/unapproved/different references;
- produce a discoverable diff/output location;
- not rewrite references automatically;
- be documented in the root product README/developer section only if that README already owns developer commands.

Provide a separate explicit developer command/task for intentionally recording/updating references. Name it clearly so an agent cannot confuse it with verification.

## 9. Files in scope

### Create/modify

- `androidApp` screenshot-test source set/build configuration;
- test-only screenshot dependency/version catalog entry;
- preview fixture helpers;
- foundation golden suite;
- reference image directory according to chosen tooling;
- root Gradle `verifyVisual` wiring.

### Explicitly do not modify

- production UI solely to make screenshot tests easier unless the production UI is genuinely nondeterministic/incorrect;
- financial/domain/shared packages;
- benchmark module (Phase 013);
- SQLDelight;
- runtime app dependencies for screenshot-only tooling.

## 10. Determinism controls

If screenshot rendering depends on any of the following, control them explicitly:

```text
locale
layout direction
font scale
screen density/size
system theme
clock/time
animation progress
random IDs
```

At this stage the foundation should not depend on clock/random IDs. If it does, fix the ownership problem rather than masking it in tests.

Do not normalize away real layout differences that the product should notice.

## 11. Implementation sequence

1. Evaluate compatible screenshot approaches against the pinned toolchain.
2. Add test-only configuration and prove one trivial capture locally.
3. Define reference storage/update/verify workflow.
4. Create synthetic preview fixture helpers.
5. Add the seven foundation golden states.
6. Wire `verifyVisual` to comparison only.
7. Add explicit record/update command separate from verification.
8. Intentionally perturb one token/component locally to prove verification fails and diff output is understandable; revert the perturbation.
9. Run on clean checkout/worktree state.

## 12. Required proof

The phase is not complete merely because screenshots were generated.

Prove:

```text
unchanged UI       -> verifyVisual PASS
intentional pixel change -> verifyVisual FAIL + useful diff
reference missing  -> FAIL
record/update task -> changes reference deliberately
verify task        -> never mutates references
```

Also confirm synthetic fixtures contain no private financial data.

## 13. Manual review checklist

Review every initial reference image and confirm:

- typography hierarchy matches Phase 005;
- spacing/shape use tokens;
- light/dark contrast is sensible;
- wide shell is not a stretched phone layout;
- form error state is readable;
- 200% font does not clip critical content;
- no placeholder resembles real private data.

## 14. Non-goals

Do not:

- create screenshot coverage for every component permutation;
- benchmark rendering performance;
- add real account/transaction fixtures;
- auto-update goldens in CI;
- treat goldens as a substitute for accessibility tests.

## 15. Completion checklist

- [ ] A compatible screenshot framework is pinned test-only.
- [ ] Foundation preview fixtures are deterministic and synthetic.
- [ ] Initial reviewed golden suite exists.
- [ ] `verifyVisual` fails on visual drift and never rewrites references.
- [ ] Explicit reference-record/update command is separate.
- [ ] Failure diff/output is usable by a developer/agent.
- [ ] Light/dark, compact/wide and 200% representative states are covered.
- [ ] No finance/persistence work was pulled forward.

## 16. Commit

```text
build(android): add visual regression harness
```

## 17. Handoff to Phase 013

Phase 013 may assume visual regression is an enforcing, deterministic test surface. It must now establish performance measurement infrastructure without setting arbitrary performance claims before representative finance journeys exist.
