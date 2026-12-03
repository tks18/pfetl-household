# Phase 199 - Premium Visual, Motion and Haptic Certification

**Target release:** `v1.0.0-rc.1`  
**Expected effort:** 14-22 focused hours  
**Previous:** Phase 198 - Full Accessibility, Large-Text and Input Certification  
**Next:** Phase 200 - Versioned Household First-Party Read Contract  
**Risk:** Critical release gate - polished visuals can accidentally obscure financial truth, accessibility or performance  
**Release result:** M16 closes only when one unchanged Android candidate passes critical-journey performance, startup/profile, large-data/memory, accessibility and premium interaction-quality certification; only then may `v1.0.0-rc.1` be tagged.  
**Schema/persistence change:** Defect fixes only; no new financial architecture

## 1. Outcome

Close **M16 - Android Production Quality Certification** and decide whether the Household Android app is a genuine release candidate rather than merely a correct beta.

Phase 199 certifies the final presentation layer:

```text
financially exact
+ fast enough on real devices
+ robust at large personal scale
+ accessible
+ visually coherent
+ motion/haptics purposeful
= RC candidate
```

Premium does not mean animated everywhere. Premium means the product feels deliberate, calm, responsive and trustworthy.

## 2. Candidate immutability principle

The final M16 gate must refer to one candidate identity:

```text
Git commit
app version/build
schema versions
Baseline Profile revision
benchmark fixture revision
visual design token revision
```

If Phase 199 makes a code change after performance/accessibility evidence was captured, rerun the affected gates.

Do not combine stale PASS evidence from materially different builds.

## 3. Required M16 evidence

Phase 199 consumes:

```text
195 CriticalJourneyBenchmarkReport
196 BaselineProfile + StartupOptimizationReport
197 LargeDataMemoryHardeningReport
198 AccessibilityCertificationReport
193 UxParityAudit
194 ReplacementCertification GO_BETA evidence
```

Plus current release build verification.

## 4. Visual-system authority

Audit the implemented design system rather than inventing per-screen decoration.

At minimum cover:

- color roles;
- typography scale;
- spacing rhythm;
- shape/corner system;
- elevation/surface hierarchy;
- icon style;
- amount/status semantic styling;
- component states;
- light/dark theme;
- error/warning/success treatment.

One-off screen styling requires explicit rationale.

## 5. Financial hierarchy principle

The UI must make financial truth easier to read.

Priority order generally follows:

```text
current financial context
-> primary amount/balance/action
-> Account/Category/transfer identity
-> date/status/supporting metadata
-> secondary decoration
```

Do not let gradients, illustration or oversized chrome dominate the actual finance information.

## 6. Daily ledger certification

Audit the main daily-use surface for:

- date navigation clarity;
- visible period context;
- Income/Expense/Transfer differentiation without color-only reliance;
- amount alignment/readability;
- category/account hierarchy;
- logical transfer collapse where required;
- opening-balance distinction;
- smooth scrolling;
- add action reachability;
- empty/loading/error states;
- dark theme;
- large text.

This is the primary product surface and must feel finished.

## 7. Transaction composer certification

Income/Expense/Transfer composer must feel like one coherent system while preserving type-specific fields.

Check:

- amount prominence;
- kind switching clarity;
- Account/Category selectors;
- transfer source/destination clarity;
- negative correction input clarity;
- date controls;
- optional field density;
- Evidence attachment;
- Save/cancel hierarchy;
- validation motion/error placement;
- IME interactions.

No visual simplification may hide a financially required field.

## 8. Selector quality

Account and Category selectors require:

- strong selected state;
- useful search when applicable;
- group/tree hierarchy;
- archived/hidden policy clarity;
- large-list performance;
- predictable back/dismiss behavior;
- no accidental selection from animation lag.

## 9. Accounts certification

Accounts overview/detail must visually distinguish:

- Asset;
- Liability;
- Credit Card;
- Debit Card/payment instrument;
- raw/canonical balance meaning versus derived outstanding/statement concepts.

Never use `abs()`-style presentation that makes debt semantics ambiguous.

## 10. Analytics certification

Charts/statistics must be visually useful without implying false precision.

Check:

- period and metric labels;
- exact values available through accessible detail;
- Income/Expense semantics;
- transfer policy visibility where relevant;
- empty/missing-FX states;
- category comparison readability;
- chart motion not blocking comprehension;
- large-text fallback.

## 11. Calendar/search certification

Calendar:

- days with activity are readable;
- selection state obvious;
- date-to-ledger transition coherent;
- busy months remain performant.

Search:

- query focus/clear affordance;
- filter chips/controls hierarchy;
- result snippets understandable;
- zero-result state actionable;
- stale result replacement impossible.

## 12. Evidence visual certification

Evidence browsing/preview must feel integrated rather than like a file-debug screen.

Check:

- thumbnail/type fallback;
- metadata hierarchy;
- linked subject context;
- health/degraded/corrupt state wording;
- preview loading/error state;
- Save Original prominence;
- large-image/PDF motion/zoom behavior if supported;
- memory release after close.

Unknown type remains a valid retained file, not visually branded as corruption.

## 13. Settings/security/backup certification

High-stakes operations need calm, explicit presentation.

Audit:

- PIN/biometric enrollment/unlock;
- backup destination/status;
- local snapshot creation;
- restore warnings;
- migration/recovery summaries;
- destructive confirmations;
- diagnostics/about.

Do not use celebratory animation for destructive operations or ambiguous recovery outcomes.

## 14. Motion taxonomy

Classify every notable motion into:

```text
NAVIGATION
STATE_CHANGE
SPATIAL_CONTINUITY
FEEDBACK
DECORATIVE
```

Each animation must have a product reason.

Remove motion that exists only because the API made it easy.

## 15. Motion timing policy

Use a small coherent timing/easing vocabulary from the implemented design system.

Avoid arbitrary per-screen durations.

Motion should be:

- short enough to preserve input efficiency;
- long enough to communicate relationship;
- interruptible where the user can rapidly navigate;
- reduced/disabled according to accessibility/system settings.

## 16. Navigation transitions

Transitions should reinforce hierarchy:

- list -> detail;
- composer/sheet -> parent;
- modal selection -> composer;
- settings hierarchy.

Avoid large theatrical transitions for routine ledger operations.

## 17. Shared/spatial transitions

Use only when they genuinely improve continuity and remain compatible with performance/accessibility targets.

Do not implement fragile shared-element complexity merely to impress.

## 18. Loading behavior

Prefer content placeholders/progress only when work is genuinely asynchronous and perceptible.

Avoid spinner flashes for sub-frame work.

Avoid indefinite spinners without state/failure ownership.

Financial write completion must never be visually implied before persistence actually succeeds.

## 19. Haptic taxonomy

Define a small app haptic vocabulary:

```text
SELECTION
CONFIRMATION
WARNING
ERROR
```

Use platform-supported haptic feedback APIs rather than arbitrary vibrator waveforms where standard feedback fits.

Not every tap needs vibration.

## 20. Haptic placement

Candidates:

- date/selector selection where useful;
- successful critical save after durable completion;
- destructive confirmation boundary;
- validation/error boundary;
- biometric/platform-owned feedback remains platform-owned.

Avoid duplicate haptic feedback when the system control already supplies it.

## 21. Financial-save feedback invariant

Do not emit success haptic/animation until the canonical mutation has succeeded.

If a transaction save fails:

```text
no success animation
no success haptic
state remains editable/recoverable
error is explicit
```

## 22. Theme certification

Test at least:

- light;
- dark;
- dynamic color if product policy supports it;
- fixed app palette fallback if applicable.

Financial semantic states must retain sufficient contrast in every supported theme.

## 23. Dynamic color rule

If dynamic color is supported, it may influence surface/accent presentation but must not erase stable semantic distinctions or reduce financial readability.

The app remains recognizable and trustworthy across palettes.

## 24. System bars/insets

Audit edge-to-edge/insets for:

- status/navigation bars;
- IME;
- bottom sheets;
- gesture navigation;
- cutouts;
- compact phones.

No primary action should be obscured by system UI.

## 25. One-hand ergonomics

On primary phone size, frequent actions should be reachable without awkward top-edge dependency where design allows.

Do not move critical financial context solely for reachability; balance ergonomics with hierarchy.

## 26. Empty/error/offline-like states

Every major surface needs deliberate:

```text
EMPTY
LOADING
CONTENT
RECOVERABLE_ERROR
BLOCKING_ERROR
```

where those states apply.

A blank white screen is not a state design.

## 27. Microcopy quality

High-stakes copy must name what happened and what remains safe.

Prefer:

```text
Restore validation failed. Your current Household was not changed.
```

over:

```text
Something went wrong.
```

Avoid cute wording around money loss/recovery/security.

## 28. Screenshot/reference review

Reuse Phase-193 live PFETL capture matrix and refresh changed screens.

Review side-by-side against:

- PFETL design-system intent;
- Money Manager corpus only for job/workflow continuity;
- accessibility large-text captures.

The goal is not pixel parity.

## 29. Performance regression gate

After final visual/motion changes rerun affected Phase-195 benchmarks.

Mandatory checks include at least:

- cold startup if launch theme/splash changed;
- Daily scroll if row visuals changed;
- composer open/save if transitions changed;
- Accounts/analytics if chart/animation changed;
- Evidence preview if visual pipeline changed.

No hard budget regression remains open.

## 30. Accessibility regression gate

Rerun Phase-198 checks for changed components.

Especially verify:

- contrast;
- semantics after custom components/animations;
- focus behavior in animated containers;
- reduced-motion path;
- large-text clipping;
- haptic not required to understand state.

## 31. Visual defect severity

Classify:

```text
VISUAL_P0 = financial state misleading/hidden or critical action unusable
VISUAL_P1 = major daily-use hierarchy/contrast/layout defect
VISUAL_P2 = noticeable inconsistency/friction
VISUAL_P3 = polish
```

RC requires:

```text
open VISUAL_P0 = 0
open VISUAL_P1 = 0
```

## 32. Final M16 gate matrix

Require PASS:

```text
PERF_CRITICAL_JOURNEYS
BASELINE_PROFILE_PACKAGED
STARTUP
LARGE_DATA
MEMORY
RECOMPOSITION_RENDERING
ACCESSIBILITY
LARGE_TEXT
ALTERNATIVE_INPUT
LIGHT_THEME
DARK_THEME
MOTION
REDUCED_MOTION
HAPTICS
SECURITY_UX
BACKUP_RECOVERY_UX
```

## 33. RC decision model

```text
M16_CERTIFICATION

if any hard performance gate fails -> NO_GO_RC
if any A11Y_P0/P1 open -> NO_GO_RC
if any VISUAL_P0/P1 open -> NO_GO_RC
if M15 financial semantics invalidated -> NO_GO_RC + rerun M15
otherwise -> GO_RC
```

## 34. Release tag rule

Only after `GO_RC`:

1. verify clean candidate commit/build identity;
2. verify central version source is `v1.0.0-rc.1`;
3. run canonical release verification;
4. archive M16 evidence references;
5. build intended Android release artifact;
6. tag `v1.0.0-rc.1` according to repository policy.

Planning completion alone never authorizes tagging.

## 35. Release ledger update

At actual implementation/release time:

- check Phases 195-199 complete in README ledger;
- append actual `v1.0.0-rc.1` release-history row;
- record real date/tag/commit/artifacts;
- never pre-fill fictional metadata.

## 36. Android artifact smoke

Install the exact RC artifact on a clean physical device and verify:

- launch;
- security enrollment/unlock;
- deterministic synthetic Household creation/import path available per test setup;
- Daily browse;
- transaction save;
- transfer;
- Search;
- Accounts;
- analytics;
- Evidence;
- local snapshot;
- settings/theme;
- app restart.

## 37. Crash/ANR sanity

For the RC candidate:

- zero known reproducible crash in critical journey;
- zero known ANR in critical journey;
- no uncaught recovery-state exception;
- no OOM in representative Evidence/large-data use.

Known non-critical defects must be explicitly triaged and cannot undermine production cutover assumptions.

## 38. Privacy/logging sanity

Recheck release logs/traces for:

- no PIN/passphrase;
- no raw transaction memo/content unless deliberately redacted policy allows;
- no Evidence bytes;
- no source backup secrets;
- no full private file paths unnecessarily exposed.

Performance trace instrumentation from M16 must obey this boundary.

## 39. Architecture amendment rule

If final certification exposes a contradiction:

```text
STOP
-> identify owning phase/contract
-> amend deliberately
-> propagate consequence
-> fix implementation
-> rerun affected certification
```

Do not lower the gate to preserve the target date.

## 40. Explicit non-goals

Phase 199 does not:

- integrate PFETL Core;
- integrate Analytics Studio;
- make Windows writable;
- retire Money Manager;
- cut stable `v1.0.0`;
- redesign financial semantics;
- add speculative features after beta parity.

Those belong to M17 or later.

## 41. Final completion checklist

- [ ] Phase-195 critical-journey suite passes on RC candidate.
- [ ] App-specific Baseline Profile is packaged and verified.
- [ ] Startup profile/optimization evidence passes.
- [ ] Large-data benchmarks pass hard budgets.
- [ ] Memory/leak certification passes.
- [ ] No critical main-thread/ANR/OOM issue remains.
- [ ] No open A11Y_P0/P1.
- [ ] Large-text and alternative-input certification passes.
- [ ] No open VISUAL_P0/P1.
- [ ] Light/dark theme certified.
- [ ] Motion taxonomy applied and reduced-motion path passes.
- [ ] Haptics are purposeful and non-essential to understanding.
- [ ] Final visual changes do not regress performance/accessibility.
- [ ] Security/recovery UX remains explicit and safe.
- [ ] Release trace/log privacy audit clean.
- [ ] Exact RC artifact smoke-tested on clean physical device.
- [ ] M15 financial/replacement certification remains valid.
- [ ] `M16Certification.decision == GO_RC` before tag.

## 42. M16 release result

When every mandatory assertion passes:

```text
M16 complete
Android product quality = RC certified
release target          = v1.0.0-rc.1
```

Money Manager still remains available as rollback/reference until Phase 204 production cutover.

## 43. Handoff

Phase 200 begins **M17 - PFETL Ecosystem Integration and Production Cutover** from a financially certified, replacement-capable and Android-production-quality RC candidate. Phase 200 defines the versioned first-party read contract that PFETL Core and Analytics Studio may consume. M17 must not bypass Household ownership boundaries or make the ecosystem depend directly on undocumented internal SQLite structure. Stable `v1.0.0` remains reserved for Phase 204 after integration, regression reconciliation and cutover/rollback certification.
