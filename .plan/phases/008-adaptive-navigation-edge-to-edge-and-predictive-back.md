# Phase 008 - Adaptive Navigation, Edge-to-Edge and Predictive Back

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 007  
**Next:** Phase 009 - Reusable Material Components and Surface States  
**Risk:** Medium  
**Runtime behavior change:** Android shell becomes adaptive/system-integrated  
**Schema/persistence change:** None

## 1. Outcome

Finish the Android shell's structural interaction model: true edge-to-edge rendering, window-size-aware top-level navigation, correct system/IME insets and predictive-back-compatible navigation behavior.

This phase turns the shell into a durable base for all later Android screens. Phase 009 can then build reusable components without having to revisit root layout/navigation assumptions.

## 2. Why this phase follows Phase 007

The shell, visual tokens, motion and haptics are now defined. Adaptive navigation/back behavior can use those systems consistently instead of inventing local transitions/feedback.

This must be completed before feature screens proliferate because retrofitting edge-to-edge and predictive back after dozens of screens is error-prone.

## 3. Inherited state

Phase 007 guarantees:

- root shell and four top-level destinations exist;
- theme/typography/spacing are centralized;
- semantic motion/reduced-motion and haptics exist;
- no finance features/persistence exist.

## 4. Edge-to-edge contract

Android renders edge-to-edge from the root activity.

Requirements:

- content may draw behind system bars where appropriate;
- interactive/critical content applies correct insets;
- top app bar/navigation surfaces handle status/navigation bar regions coherently;
- IME appearance does not permanently resize/obscure root navigation incorrectly;
- no screen should later need to call legacy `fitsSystemWindows` style hacks.

Centralize root inset policy in the app shell; feature screens consume scaffold/content insets rather than re-reading system bars independently unless they have a special full-bleed surface.

## 5. Adaptive top-level navigation

Use current stable adaptive/navigation guidance based on window size/posture, not device-name checks.

Expected behavior:

- compact width: bottom navigation/bar appropriate for the four top-level destinations;
- wider width: navigation rail or equivalent desktop/tablet-friendly top-level navigation;
- very wide layouts may reserve space for future list-detail, but do not implement feature panes yet.

Destination identity and state remain the same across navigation presentations.

Do not duplicate separate phone/tablet navigation graphs.

## 6. Predictive back contract

Use the selected stable Android navigation API's predictive-back support rather than intercepting root back manually.

At minimum prove:

- from a top-level root, system back follows platform expectation (typically exits/backgrounds rather than navigating to arbitrary previous tab history unless intentionally designed);
- future nested destinations can participate in predictive back without replacing the root architecture;
- transition/motion scheme remains coherent during back progress;
- reduced-motion behavior remains understandable.

Do not implement custom back gesture progress animation solely for placeholders if the navigation library already supplies correct behavior.

## 7. Navigation state policy

Top-level destination switching should preserve each destination's root state where supported cleanly. Do not build a bespoke multi-back-stack framework if the stable navigation library provides it.

Define the intended rule now:

```text
Top-level selection changes section.
Nested navigation belongs within the selected section later.
Reselecting current top-level destination may return to its root only if explicitly implemented by a later UX phase.
```

No fake nested destinations are required now.

## 8. Files in scope

### Modify

- `MainActivity.kt` edge-to-edge/system bar setup;
- root navigation/scaffold;
- top-level navigation presentation;
- motion integration for navigation transitions;
- Android UI tests/previews for compact/wide shell.

### Create if needed

- `WindowAdaptiveInfo`/navigation-layout helper owned by Android UI;
- inset policy helper only if it avoids duplication;
- predictive-back/navigation tests.

### Explicitly do not modify/create

- finance/domain/shared packages;
- SQLDelight;
- reusable form/list components owned by Phase 009/010;
- account/transaction screens;
- Windows desktop navigation;
- settings persistence.

## 9. Implementation sequence

1. Verify the current stable window/adaptive/navigation APIs pinned in Phase 001.
2. Enable/finalize edge-to-edge at `MainActivity`/root theme level.
3. Centralize system/content inset handling in the root scaffold.
4. Replace one-size top-level navigation with compact/wide adaptive presentation using the same destination model.
5. Verify destination state survives navigation-mode change during resize where practical.
6. Enable/verify predictive back through the stable navigation stack.
7. Integrate semantic motion roles; do not invent new timings.
8. Add compact/wide previews and UI tests.
9. Test IME/insets with a temporary non-production text field or test harness if no real form exists yet; remove the harness afterward.
10. Manually test phone emulator and resizable/wide emulator/window.

## 10. Required tests

Automated/UI:

- compact width renders bottom navigation presentation;
- wide width renders rail/equivalent presentation;
- same four destination identities/labels are available in both;
- selected destination remains selected across width change;
- no content semantics are duplicated because both nav presentations render simultaneously;
- root navigation uses stable back integration and does not install an unconditional back interceptor;
- shared module remains untouched by Android window/navigation APIs.

## 11. Manual QA matrix

Test at least:

```text
compact portrait
compact landscape
wide/resizable window
light theme
dark theme
normal motion
reduced motion
IME shown/hidden
system back gesture
```

Verify:

- no top/bottom content clipping;
- nav controls remain reachable;
- predictive-back preview/animation is coherent on supported emulator/device;
- resizing does not reset the selected top-level section unexpectedly;
- no haptic fires merely because the navigation mode changed;
- rapid section switching remains responsive.

## 12. Design constraints

Do not equate "adaptive" with simply stretching cards to fill a tablet. This phase only establishes root navigation/layout behavior. Feature-specific list-detail/adaptive layouts are designed when those features exist.

Do not add custom system-bar colors per screen. Root/theme owns default system integration; later exceptional full-bleed screens must justify deviations.

## 13. Kotlin/Compose concepts Shan should understand

- window size/adaptive info as state;
- conditional composition using one destination model;
- insets and edge-to-edge mental model;
- navigation state vs visual navigation component;
- predictive back as platform/navigation cooperation rather than a custom gesture detector.

## 14. Non-goals

Do not:

- implement reusable transaction/account components;
- implement list-detail finance screens;
- implement Windows desktop shell;
- persist selected destination/start screen;
- add custom back-stack framework;
- add finance features.

## 15. Completion checklist

- [ ] Android is edge-to-edge with centralized inset handling.
- [ ] Compact and wide windows use appropriate top-level navigation presentations.
- [ ] Destination identity/state is shared across navigation presentations.
- [ ] Predictive back uses stable platform/navigation integration.
- [ ] Reduced-motion behavior remains coherent.
- [ ] Compact/wide previews/tests exist.
- [ ] Manual QA matrix passes without clipping/reset/back anomalies.
- [ ] No finance/persistence work was pulled forward.
- [ ] `verifyFast` passes.

## 16. Commit

```text
feat(android): make household shell adaptive
```

## 17. Handoff to Phase 009

Phase 009 may assume:

- the Android shell is visually coherent, edge-to-edge, adaptive and predictive-back compatible;
- typography/spacing/financial-number presentation, motion and haptics are centralized;
- the app still contains only honest placeholder product destinations;
- reusable Material content components, loading/empty/error surfaces and form/selector standards have not yet been built.
