# Phase 011 - Accessibility Baseline and Reduced-Motion Contract

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 010  
**Next:** Phase 012 - Compose Preview and Screenshot Regression Infrastructure  
**Risk:** Medium  
**Runtime behavior change:** Accessibility and reduced-motion behavior become explicit product contracts  
**Schema/persistence change:** None

## 1. Outcome

Audit the complete Android foundation built in Phases 004-010 and establish accessibility/reduced-motion rules that later feature screens inherit by construction.

At phase end, the shell, navigation, reusable surfaces and form primitives have verified semantics, target sizes, traversal behavior, large-text resilience and a single reduced-motion preference contract. This phase fixes foundation defects now rather than certifying placeholders as perfect forever.

## 2. Why this phase exists here

Accessibility is cheapest before real finance screens proliferate. The current app is still small enough to inspect every interactive primitive and semantics tree.

Phase 006 introduced reduced-motion behavior conceptually. Phase 011 turns that into a testable application contract and ensures later motion APIs consume one source of truth.

## 3. Inherited state

Phase 010 guarantees:

- Material shell/navigation is adaptive and predictive-back compatible;
- typography/spacing/motion/haptics are centralized;
- reusable surface/list/state components exist;
- reusable form/selector/sheet/IME behavior exists;
- no finance screens exist.

## 4. Accessibility authority

Use Material/Compose semantics defaults where they are correct; customize only where composition changes the intended meaning. Android's Compose accessibility guidance explicitly notes that Material/Foundation provide useful defaults, while interactive targets should be at least 48dp. citeturn169164search11

The project contract is:

```text
semantic meaning > visual decoration
one logical action -> one coherent accessibility action
state changes -> perceivable without color alone
critical content -> usable at 200% font
```

## 5. Semantic audit scope

Audit every component/surface currently present:

- top-level compact navigation;
- wide navigation rail/equivalent;
- app bars/title surfaces;
- `HouseholdListRow`;
- `HouseholdSummaryMetric`;
- loading/empty/error states;
- text field;
- money field shell;
- selector field;
- selection sheet;
- primary/secondary buttons used in the harness.

For each, determine whether semantics should merge descendants, preserve descendants or hide decorative content.

Do not globally call `clearAndSetSemantics` as a shortcut.

## 6. Touch-target contract

All touch interactions must meet at least 48dp effective target size, even when the visible icon is smaller.

Audit:

- navigation icons/items;
- trailing row actions;
- selector affordances;
- sheet close/dismiss actions if present;
- retry/action buttons;
- icon-only controls.

Do not enlarge visual icons merely to satisfy touch target. Use layout/minimum-interactive sizing correctly.

## 7. Large-text contract

Test at 200% font scale.

Rules:

- primary financial/metric values may wrap or reflow; they may not clip critical digits;
- list rows may grow vertically;
- trailing values that cannot coexist horizontally must move/reflow rather than shrink to illegibility;
- buttons may wrap text or grow height;
- sheet titles/actions remain reachable;
- bottom navigation/rail labels follow stable component behavior rather than custom forced single-line hacks.

Do not solve large text by capping system font scale.

## 8. Focus and traversal

Establish predictable traversal:

```text
screen title/context
-> primary content
-> secondary content
-> actions
```

For forms, label/value/error should read coherently before the next field.

For list rows, avoid announcing decorative icon + headline + supporting + click action as four unrelated controls when there is one logical row action.

Wide/adaptive navigation must not leave hidden compact navigation focusable.

## 9. Reduced-motion contract

Create one application-level reduced-motion abstraction owned by Android presentation infrastructure.

Source precedence for B1 foundation:

1. respect platform animator/reduced-motion signals where available/reliable;
2. expose a test override/injection seam so screenshot/UI tests can force reduced motion;
3. a user-facing Household preference may be added later in settings without changing the consumer API.

`HouseholdMotionScheme` consumes this abstraction.

Reduced motion means:

- remove/shorten non-essential travel, shared-bound transitions and decorative motion;
- preserve immediate state changes and progress visibility;
- do not disable necessary feedback such as indeterminate progress entirely;
- predictive back remains understandable using stable platform behavior.

## 10. Haptic accessibility

Haptics remain supplemental. No action may require feeling the haptic to understand success/error/selection.

Verify that Phase-007 haptic intents have corresponding visual/semantic state where meaningful.

## 11. Files in scope

### Create/modify

- accessibility helper(s) only where repeated semantics logic genuinely exists;
- reduced-motion preference/provider contract under Android UI/motion infrastructure;
- focused UI/semantics tests;
- existing Phase 004-010 components where audit finds defects.

### Explicitly do not create

- a generic accessibility framework;
- custom screen reader abstractions;
- finance-specific semantics;
- user settings persistence;
- desktop accessibility implementation (Phase 014 establishes its own baseline).

## 12. Implementation sequence

1. Run a semantics inspection of every current interactive component before editing.
2. Record concrete defects: duplicate actions, missing roles/state, small targets, traversal issues.
3. Fix component semantics at the owning component, not individually in placeholder screens.
4. Add reduced-motion provider/override seam and route Phase-006 motion through it.
5. Test 200% font across shell, state components and synthetic form harness.
6. Test compact/wide layouts to ensure hidden navigation is absent from semantics.
7. Add automated semantics assertions for the most important primitives.
8. Manually run TalkBack through one complete shell + form-harness journey.

## 13. Required tests

At minimum:

```text
compact nav -> only visible navigation items in semantics tree
wide nav    -> compact nav semantics absent
clickable row -> one coherent click action
non-clickable row -> no click action
error field -> error meaning exposed
selector -> button/action role and selected value exposed
48dp target -> icon-only/action controls satisfy minimum size
reduced motion forced -> expressive transition path not used
200% font screenshot -> no clipped critical content
```

Do not assert implementation-specific semantics node counts where behavior can be asserted more robustly.

## 14. Manual QA

With TalkBack enabled:

- navigate all four top-level destinations;
- traverse loading/empty/error examples;
- use the synthetic form harness end-to-end;
- open/dismiss selector sheet;
- trigger a validation error;
- verify focus does not disappear after adaptive resize/rotation where practical.

Then repeat visual inspection at 200% font and with animations disabled/reduced.

## 15. Non-goals

Do not:

- certify future finance screens;
- add settings UI for reduced motion;
- create custom accessibility actions without a demonstrated need;
- redesign Material components that already satisfy the contract;
- add desktop accessibility code.

## 16. Completion checklist

- [ ] Current Android foundation passes the semantic audit.
- [ ] All current interactive primitives meet minimum target requirements.
- [ ] 200% font is usable across shell/components/form harness.
- [ ] Hidden adaptive-navigation variants are not focusable/announced.
- [ ] Reduced-motion has one injectable source of truth and motion consumes it.
- [ ] Haptics remain supplemental to perceivable UI state.
- [ ] TalkBack manual journey is recorded as passing.
- [ ] Focused semantics/large-text/reduced-motion tests pass.

## 17. Commit

```text
feat(android): establish accessibility baseline
```

## 18. Handoff to Phase 012

Phase 012 may assume the Android foundation has an explicit accessibility and reduced-motion contract. It must now make the visual contract mechanically inspectable through previews and screenshot regression infrastructure rather than relying on manual memory.
