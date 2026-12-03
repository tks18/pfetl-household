# Phase 009 - Reusable Material Components and Surface States

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 008  
**Next:** Phase 010 - Form, Selector, Bottom-Sheet and IME Standards  
**Risk:** Low  
**Runtime behavior change:** Android placeholder surfaces adopt the first reusable PFETL Household component vocabulary  
**Schema/persistence change:** None

## 1. Outcome

Create the small, opinionated set of reusable Android UI primitives that later Household screens will compose instead of styling raw Material components independently.

At phase end, the app has canonical PFETL implementations for page framing, section headers, financial summary presentation, list rows and loading/empty/error/disabled states. The four placeholder destinations use these primitives sufficiently to prove consistency, but no finance feature is invented merely to showcase them.

This phase is not a generic design-system library. Every component must correspond to a recurring Household interaction or state already evidenced by the Money Manager screen corpus or the planned Household product.

## 2. Why this phase follows Phase 008

Phase 008 fixed root navigation, adaptive presentation, insets and predictive back. Reusable content components can now be designed inside a stable shell instead of encoding assumptions about bottom bars, rails or system-bar padding.

Phase 010 will build input-heavy forms and selectors. It should inherit stable page/section/state primitives so form-specific components do not also become responsible for screen framing and error/empty presentation.

## 3. Inherited state

Phase 008 guarantees:

- `androidApp` launches into the Material 3 Household shell;
- theme, typography, spacing and financial-number presentation are centralized;
- motion and haptic roles are centralized;
- compact/wide top-level navigation and edge-to-edge behavior are established;
- no financial domain or persistence feature exists yet.

Do not redesign any of those systems here.

## 4. Component vocabulary to create

Create only the following initial vocabulary, using names consistent with the repository conventions established in Phases 004-008.

### `HouseholdScreen`

Purpose: canonical page frame inside the root navigation shell.

Responsibilities:

- applies content width/padding rules from design tokens;
- exposes title/subtitle/action slots without owning a second app bar;
- accepts scrollable or fixed content without hard-coding one container type;
- provides a consistent place for page-level loading/error/empty replacement when a feature chooses that pattern;
- never reads navigation or window APIs directly.

### `HouseholdSectionHeader`

Purpose: separate information groups without excessive cards.

Contract:

```text
required title
optional supporting text
optional trailing action
```

Use typography/spacing hierarchy rather than decorative borders. A section header must not become a mini toolbar.

### `HouseholdSummaryMetric`

Purpose: display one financial/operational metric with label, primary value and optional supporting delta/context.

Important: it accepts already-semantic display data. It must not calculate income, expense, balance or percentages.

It must support:

- neutral value;
- semantic income/positive treatment;
- semantic expense/negative treatment;
- warning/attention state;
- non-money values such as counts or percentages.

Do not encode `green == positive` and `red == negative` as the only meaning. Semantic labels/icons and accessibility descriptions remain available.

### `HouseholdListRow`

Purpose: the baseline for transaction/account/category/settings-style rows.

Slots:

```text
leading
headline
supporting
trailing primary
trailing secondary
optional interaction affordance
```

The row must support non-clickable informational use as well as clickable use. Do not attach click semantics when no action exists.

### Surface-state family

Create explicit components/models for:

```text
Loading
Empty
Error
Disabled / unavailable
```

Do not use one giant `StateScreen(type=...)` with dozens of nullable fields. Shared visual structure may be private/internal, but call sites should be semantically obvious.

## 5. Files and symbols in scope

### Create

Under `androidApp/.../ui/component/`, create the smallest coherent files for:

- screen/page framing;
- section heading;
- summary metric;
- list row;
- loading state;
- empty state;
- error state.

A reasonable split is one file per substantial public component, but tiny state components may share a clearly named file.

Create preview files beside the components or in the established preview convention. Add focused screenshot coverage only for components whose visual contract is meaningful at this stage.

### Modify

- the four placeholder destination screens, only enough to demonstrate the shared primitives;
- design tokens only if implementation exposes a genuine missing token, and record why.

### Explicitly do not modify/create

- `shared/` domain/application packages;
- SQLDelight or database drivers;
- account/transaction/category models;
- form fields, amount entry, pickers or bottom sheets owned by Phase 010;
- charting;
- real dashboard metrics;
- Windows desktop components;
- feature-specific card/list abstractions.

## 6. State semantics

The four surface states have different meanings and must not be visually conflated.

### Loading

Use when the app is actively obtaining state and the user cannot yet act on meaningful content.

Rules:

- avoid indefinite full-screen spinners for tiny operations;
- support optional concise label when waiting would otherwise be ambiguous;
- animation respects reduced motion;
- do not show fake skeleton financial data in this foundation phase.

### Empty

Use when loading succeeded and the result legitimately contains no items/content.

Rules:

- title explains the empty condition;
- supporting text tells the user what it means;
- optional primary action is allowed only when there is a real next action;
- empty is not an error.

### Error

Use when an operation failed and the surface cannot show its intended state.

Rules:

- user-facing message is actionable and non-technical;
- optional retry callback is explicit;
- internal exception/stack trace is never rendered;
- component does not decide how retry works.

### Disabled / unavailable

Use when a known capability cannot currently be used, for example a future feature awaiting prerequisite configuration.

Do not misuse disabled styling for permission denial, validation error or loading.

## 7. Material 3 design rules

Use stable Material 3 components as the underlying primitives. Material 3 1.5.0 is the current stable authority baseline and includes the stabilized expressive direction; do not reach for 1.6 alpha APIs merely because they are newer. The permanent README remains the dependency authority. citeturn169164search0turn169164search3

Component wrappers must add PFETL semantics or consistency. Do not wrap `Text`, `Icon` or `Button` simply to rename them.

Prefer:

```text
Material component
+ Household tokens
+ Household semantics
```

over a custom-drawn replacement.

## 8. Accessibility contract

Every component created here must expose a sensible default semantic tree before Phase 011 performs the broader accessibility audit.

Required now:

- interactive list rows meet the 48dp minimum target;
- headings remain actual meaningful text nodes;
- loading exposes progress semantics when applicable;
- error retry has a clear role/label;
- semantic financial color never becomes the sole indicator;
- decorative icons are not redundantly announced.

Compose/Material APIs already provide useful accessibility semantics, but custom composition still requires verification. citeturn169164search11

## 9. Motion and haptics

Reuse Phase 006/007 roles.

- Loading may use the standard progress motion supplied by Material when appropriate.
- Empty/error state appearance should use quiet content transition, not celebratory motion.
- List-row tap uses normal Material indication; no haptic by default.
- Retry/primary action may use confirmation/rejection feedback only when the actual operation result warrants it, not on button press itself.

No component owns arbitrary animation durations.

## 10. Implementation sequence

1. Inventory raw Material components currently repeated across the four placeholder screens.
2. Define the public API for `HouseholdScreen`, `HouseholdSectionHeader`, `HouseholdSummaryMetric` and `HouseholdListRow` before styling details.
3. Implement each using existing Phase 005 tokens and stable Material 3 primitives.
4. Implement loading/empty/error states with semantically distinct APIs.
5. Add previews covering light/dark and at least one wide state for the screen/list primitives.
6. Refactor placeholders to consume the new components without inventing fake financial content.
7. Inspect the semantics tree for interactive/list/state components.
8. Run visual verification and manually compare spacing/hierarchy across all four destinations.

## 11. Required tests and previews

At minimum prove:

```text
HouseholdListRow without onClick -> no click action semantics
HouseholdListRow with onClick    -> one accessible click target >= 48dp
Error with retry                 -> retry action exposed exactly once
Error without retry              -> no phantom action
Loading                          -> progress semantics present when indeterminate
Empty                            -> empty title/supporting text readable at 200% font
SummaryMetric semantic state     -> not conveyed by color alone
```

Previews:

- list row: plain, supporting text, leading icon, two-line trailing value;
- summary metric: neutral/income/expense/attention;
- empty/error/loading;
- compact and wide `HouseholdScreen` composition;
- light and dark.

## 12. Manual QA

Open each placeholder destination and verify:

- page padding/title hierarchy is identical unless intentionally different;
- no nested-card visual clutter was introduced;
- switching compact/wide navigation does not alter content component spacing unexpectedly;
- 200% font does not clip the list-row trailing value or state messages;
- TalkBack reads one coherent row, not every decorative element;
- reduced motion does not leave loading/error transitions visually broken.

## 13. Non-goals

Do not:

- create a generic design-system package intended for external reuse;
- build form controls;
- implement pull-to-refresh;
- implement swipe actions;
- implement transaction/account rows with business semantics;
- create skeleton loaders for future finance content;
- add finance models merely to make previews realistic.

## 14. Completion checklist

- [ ] Initial Household component vocabulary exists and is intentionally small.
- [ ] Placeholder destinations use shared page/section/state primitives.
- [ ] Loading, empty and error are semantically distinct.
- [ ] Summary metrics support semantic finance presentation without calculating finance.
- [ ] Interactive components meet baseline target/semantics requirements.
- [ ] Representative previews and visual checks pass in light/dark and compact/wide states.
- [ ] No form, finance or persistence work was pulled forward.
- [ ] `verifyFast` and applicable visual checks pass.

## 15. Commit

```text
feat(android): add household surface components
```

## 16. Handoff to Phase 010

Phase 010 may assume:

- root navigation/layout is stable and adaptive;
- page, section, metric, list-row and surface-state primitives exist;
- Material/theming/motion/haptic vocabulary is centralized;
- no reusable form field, amount input, selector sheet or IME-flow contract exists yet.
