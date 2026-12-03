# Phase 005 - Typography, Spacing and Financial Number Presentation System

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 004  
**Next:** Phase 006 - Motion Scheme and Transition Language  
**Risk:** Low  
**Runtime behavior change:** Visual-system refinement only  
**Schema/persistence change:** None

## 1. Outcome

Establish one reusable visual rhythm for PFETL Household: typography roles, spacing tokens, density rules and a canonical Android presentation path for money/percent/rate values.

The phase prevents future screens from inventing font sizes, padding and amount formatting independently.

## 2. Why this phase follows Phase 004

The Material shell now provides real surfaces on which typography and spacing can be evaluated. Motion should not be designed before static hierarchy is coherent.

The financial-number presenter is introduced before finance screens so later account/transaction UI consumes one presentation contract rather than formatting money ad hoc.

## 3. Inherited state

Phase 004 guarantees:

- `HouseholdTheme` and root shell exist;
- color/shape baseline exists;
- four top-level placeholders render;
- no detailed typography/spacing or financial-number presentation contract exists.

## 4. Target visual tokens

Create under `androidApp/.../ui/theme/`:

```text
HouseholdTypography.kt
HouseholdSpacing.kt
HouseholdDimensions.kt      # only if non-spacing dimensions justify it
```

Prefer Material typography roles mapped deliberately rather than dozens of custom text styles.

Define a small spacing scale, for example semantic steps such as `xs/sm/md/lg/xl`, backed by concrete dp values. The exact values should be tuned visually, but screens must consume named tokens instead of magic `7.dp`, `13.dp`, etc.

Do not create a CSS-like mega design-token framework.

## 5. Typography hierarchy

Define roles for at least:

- top-level screen title;
- section heading;
- primary row/title text;
- secondary/supporting text;
- label/caption;
- hero financial amount;
- standard financial amount;
- tabular/list amount.

Use Material typography as the base. If a role needs tabular numerals or a specific font feature, centralize it.

Large amounts must remain legible without becoming visually louder than the screen context warrants.

## 6. Financial presentation contract

Domain `MoneyAmount` remains unformatted. Android presentation gets a dedicated formatter/presenter, e.g.:

```text
MoneyTextFormatter
PercentTextFormatter
RateTextFormatter
```

Responsibilities:

- locale-aware grouping/decimal presentation;
- currency symbol/code policy;
- exact decimal scale from currency metadata when available;
- negative sign presentation;
- compact formatting only when explicitly requested by a view, never globally;
- accessibility-friendly full spoken/value description separate from visually compact text when needed.

At this phase, because the full currency registry is not yet implemented, design the API around a presentation descriptor/scale input rather than hard-coding INR. Synthetic preview examples may use INR/USD but must not become defaults.

Never derive accounting sign semantics in the formatter. It formats the value it receives.

## 7. Semantic income/expense color boundary

Create named presentation roles such as `income`, `expense`, `neutral`, `warning` in the Android color system, but do not let dynamic color make income/expense indistinguishable.

The role must never be the only carrier of meaning; later screens must pair color with sign/icon/text semantics.

User customization of these colors belongs to Phase 135.

## 8. Files in scope

### Create/modify

- `HouseholdTypography.kt`;
- `HouseholdSpacing.kt`;
- financial text formatter/presenter under Android UI/presentation utility package;
- preview/demo components that exercise amount hierarchy with synthetic values;
- unit tests for formatter behavior;
- screenshot/previews for typography/spacing shell states.

### Modify

- `HouseholdTheme.kt` to install typography;
- root shell/placeholders to consume spacing/typography tokens instead of ad-hoc values.

### Explicitly do not modify/create

- domain money arithmetic;
- currency persistence/rates;
- real account/transaction screens;
- charting;
- motion/haptics;
- settings persistence.

## 9. Implementation sequence

1. Audit Phase-004 shell for every hard-coded text style/padding value.
2. Define minimal typography roles and spacing scale.
3. Wire typography into `HouseholdTheme`.
4. Implement financial-number formatter API with synthetic currency descriptors.
5. Add exact formatter tests for positive/negative/zero/large values and locale grouping.
6. Update shell/placeholders to use tokens.
7. Add preview matrix: light/dark, normal/large amount, 200% font check.
8. Manually inspect on emulator at default and enlarged font scales.

## 10. Required tests

Formatter tests must cover:

```text
0
positive amount
negative amount
large grouped amount
currency with 0 decimal places
currency with 2 decimal places
currency with 3 decimal places
full vs compact presentation request
locale grouping/decimal separator
accessibility/full-value description remains unambiguous
```

Visual proof:

- no clipped hero amount at representative compact width;
- 200% font does not hide critical shell labels;
- light/dark semantic colors retain contrast;
- shell contains no arbitrary local font-size/padding constants except truly component-specific dimensions.

## 11. Design decisions

Do not globally abbreviate money (`1.2M`) in daily finance screens. Compact notation is appropriate only where the specific analytical surface explicitly requests it.

Do not use monospace everywhere merely for numeric alignment. Prefer tabular-number features/roles where supported and visually appropriate.

Do not format values in ViewModels if doing so would destroy structured semantics needed for accessibility/localization. Presentation formatter belongs close to UI but outside individual composables.

## 12. Kotlin/Compose concepts Shan should understand

- immutable token objects;
- CompositionLocal/theme propagation only where Material/theme semantics justify it;
- formatter as presentation service vs domain value;
- resource/localization boundary;
- why exact `MoneyAmount` survives all the way until presentation formatting.

## 13. Non-goals

Do not:

- implement currency registry or exchange rates;
- add custom fonts unless explicitly approved and necessary;
- implement charts;
- implement user theme preferences;
- add animations.

## 14. Completion checklist

- [ ] Typography roles are centralized and installed in HouseholdTheme.
- [ ] Spacing scale exists and shell uses it.
- [ ] Financial values have one Android presentation API.
- [ ] Formatter never performs financial classification/arithmetic.
- [ ] Semantic finance colors are named roles and not sole meaning carriers.
- [ ] Formatter tests cover scale/sign/locale edge cases.
- [ ] 200% font and compact-width visual checks pass.
- [ ] `verifyFast` passes.

## 15. Commit

```text
feat(design): add household typography and money presentation
```

## 16. Handoff to Phase 006

Phase 006 may assume:

- static visual hierarchy, typography, spacing and amount presentation are centralized;
- the shell has no bespoke animation timing/spring definitions;
- no semantic motion vocabulary or reduced-motion implementation exists yet.
