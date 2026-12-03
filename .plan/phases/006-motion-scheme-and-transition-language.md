# Phase 006 - Motion Scheme and Transition Language

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 005  
**Next:** Phase 007 - Semantic Haptics and Interaction Feedback  
**Risk:** Low  
**Runtime behavior change:** Centralized Android motion behavior  
**Schema/persistence change:** None

## 1. Outcome

Define one semantic motion language for PFETL Household and apply it to the existing shell so later screens cannot invent arbitrary durations, easing curves and springs.

Motion must reinforce hierarchy without slowing repetitive financial entry.

## 2. Why this phase follows Phase 005

Static hierarchy is now stable enough to animate deliberately. Haptics in Phase 007 should align with the same semantic interaction categories, and Phase 008 will use the motion scheme for adaptive navigation and predictive back.

## 3. Inherited state

Phase 005 guarantees:

- root shell and top-level destinations exist;
- typography/spacing/amount presentation are centralized;
- no canonical motion scheme exists.

## 4. Motion vocabulary

Create `HouseholdMotionScheme` under Android UI motion ownership with a small semantic vocabulary, not raw constants scattered across screens.

At minimum distinguish:

```text
Instant/None       state changes where animation harms speed/clarity
Standard           ordinary UI state transition
Emphasized         meaningful hierarchy/navigation transition
Success            confirmed creation/completion feedback
Attention          bounded warning/attention transition
```

Each semantic role maps to current stable Compose/Material motion primitives: duration/easing or spring specification as appropriate.

Do not expose raw millisecond values as public screen API.

## 5. High-frequency vs expressive rule

High-frequency interactions stay quiet:

- transaction form field changes;
- list scrolling;
- search/filter updates;
- settings toggles;
- repeated row selection.

Expressive motion is reserved for:

- top-level/navigation milestones;
- drill-down from aggregate to detail;
- successful create/save confirmation;
- major account/category context transition;
- hero/empty-state transformation where it aids comprehension.

The current shell should demonstrate only enough motion to prove the vocabulary, not animate every placeholder.

## 6. Reduced-motion contract

Create a presentation-level reduced-motion policy abstraction. At this phase it may read the platform animator-duration/accessibility preference or a temporary device preference seam, but it must not create the final settings architecture.

When reduced motion is active:

- non-essential transitions collapse to immediate/short fades;
- navigation remains understandable;
- no content disappears because an animation was skipped;
- success/error state remains communicated by text/icon/state, not motion alone.

## 7. Files in scope

### Create

- `ui/motion/HouseholdMotionScheme.kt`;
- reduced-motion policy/provider in Android presentation/platform seam;
- focused motion tests where deterministic state mapping can be tested;
- previews/demo state showing standard vs reduced motion.

### Modify

- root shell/navigation transitions to use semantic motion roles;
- theme/app root only if needed to provide motion policy cleanly.

### Explicitly do not modify/create

- transaction/account feature animations;
- haptic implementation;
- predictive-back custom behavior beyond ensuring compatibility;
- persistence/settings schema;
- shared domain/application code.

## 8. Implementation sequence

1. Inventory any animation/timing currently present from Phase 004/005.
2. Define semantic motion roles and map them to stable Compose primitives.
3. Implement reduced-motion policy seam.
4. Replace any shell-local animation constants with semantic roles.
5. Add one restrained top-level content transition that demonstrates the system without delaying navigation.
6. Add preview/test states for normal and reduced motion.
7. Manually test rapid destination switching and reduced-motion mode.

## 9. Required tests and QA

Automated where practical:

- semantic role returns expected normal/reduced specification;
- reduced-motion policy never returns an expressive spring for non-essential transitions;
- shell does not contain screen-local hard-coded animation duration constants outside the motion package.

Manual:

- switch top-level destinations rapidly; UI must remain responsive and never queue long animations;
- enable reduced motion/animator scale setting and confirm transitions remain understandable;
- verify no flashing/jumping content caused by edge-to-edge/system inset changes;
- verify animation does not intercept touch/back input.

## 10. Design constraints

Do not make finance feel game-like. No bouncing currency amounts, celebratory confetti, continuous decorative motion or animated gradients.

A successful transaction may eventually receive a short semantic confirmation, but the user must be able to enter the next transaction immediately.

Prefer Material/Compose motion primitives over custom animation engines.

## 11. Kotlin/Compose concepts Shan should understand

- animation specification as data/configuration;
- spring vs tween/easing conceptually;
- state-driven animation in Compose;
- accessibility/reduced-motion as an input to presentation behavior;
- why motion semantics are centralized before feature screens proliferate.

## 12. Non-goals

Do not:

- implement shared-element transitions for future screens;
- implement transaction-save animation;
- add haptics;
- persist a user reduced-motion setting yet;
- tune Macrobenchmarks (Phase 013).

## 13. Completion checklist

- [ ] One `HouseholdMotionScheme` owns semantic motion roles.
- [ ] Existing shell uses semantic roles rather than arbitrary durations.
- [ ] Reduced-motion behavior is defined and manually proven.
- [ ] High-frequency navigation remains immediate/responsive.
- [ ] No finance/domain code depends on motion.
- [ ] `verifyFast` passes.

## 14. Commit

```text
feat(design): define household motion language
```

## 15. Handoff to Phase 007

Phase 007 may assume:

- interaction transitions have named semantic motion roles;
- reduced-motion behavior exists;
- no semantic haptic vocabulary or platform haptic adapter exists yet.
