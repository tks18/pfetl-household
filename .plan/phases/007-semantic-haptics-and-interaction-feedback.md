# Phase 007 - Semantic Haptics and Interaction Feedback

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 006  
**Next:** Phase 008 - Adaptive Navigation, Edge-to-Edge and Predictive Back  
**Risk:** Low  
**Runtime behavior change:** Android semantic haptic feedback available to UI  
**Schema/persistence change:** None

## 1. Outcome

Create a small semantic haptic-feedback system for Android and prove it through the existing shell/component interactions. Later feature screens request intents such as selection/confirmation/rejection instead of calling platform haptic constants directly.

## 2. Why this phase follows Phase 006

Motion already defines semantic interaction categories. Haptics should complement, not compete with, those categories. Phase 008 can then finalize navigation/back interactions with both motion and haptic policies available.

## 3. Inherited state

Phase 006 guarantees:

- Android shell exists;
- semantic motion/reduced-motion system exists;
- no haptic abstraction exists;
- no finance feature uses haptics yet.

## 4. Haptic vocabulary

Define a deliberately small set, for example:

```text
Selection
Confirmation
Rejection
LongPressThreshold
```

Do not expose Android `HapticFeedbackType` values to feature code. Map semantic intent to the best current stable platform feedback internally.

The vocabulary must remain meaningful across devices even when a device cannot reproduce every physical pattern exactly.

## 5. Usage rules

Allowed examples:

- selecting a meaningful picker choice: light selection feedback;
- successful explicit save/create: confirmation;
- rejected destructive/invalid action: rejection/error feedback;
- long-press reaching the actionable threshold: long-press feedback.

Forbidden/default-off examples:

- every row tap;
- every navigation destination tap;
- scrolling;
- typing each amount digit;
- passive chart animation;
- repeated feedback while a button is held.

Haptic feedback never substitutes for visible/accessibility feedback.

## 6. Architecture

Create Android-only presentation/platform seam, e.g.:

```text
ui/haptics/HapticIntent.kt
ui/haptics/HouseholdHaptics.kt
```

A composable-facing API may use `LocalHapticFeedback` internally, but feature code should request semantic intent through the Household abstraction/helper.

Do not put haptics in `shared` because the current requirement is Android product interaction. Windows gets desktop interaction feedback independently later.

## 7. Settings/accessibility behavior

Respect system/device haptic availability and user/system settings. Failure/unavailability must degrade silently to no vibration without breaking the action.

Do not create a Household haptics preference in this phase unless the platform requires a seam for future settings; user preference belongs to settings architecture later.

Reduced motion does not automatically mean haptics disabled; treat them as separate accessibility/preferences unless platform guidance indicates otherwise.

## 8. Files in scope

### Create

- semantic haptic intent/mapping files;
- focused unit tests for intent-to-platform mapping where testable;
- one preview/demo or debug-only component to exercise intents if needed.

### Modify

- at most one existing shell/component interaction to prove selection/confirmation behavior without making top-level navigation buzz constantly.

### Explicitly do not modify/create

- shared/domain code;
- persistence/settings;
- transaction save flow;
- security biometric haptics;
- Windows haptics;
- custom vibration waveform engine.

## 9. Implementation sequence

1. Define semantic haptic intents.
2. Implement Android mapping using stable platform/Compose APIs.
3. Add graceful no-op behavior for unavailable/disabled haptics.
4. Integrate one controlled demonstration interaction.
5. Add tests for mapping/no-op behavior where feasible.
6. Test on emulator and preferably a physical Android device because emulator haptics are not authoritative.
7. Remove any temporary debug trigger before phase completion unless intentionally kept in a developer-only surface.

## 10. Required proof

Automated:

- every semantic intent has one mapping/fallback path;
- unavailable platform feedback does not throw;
- feature-facing API does not expose raw platform haptic constants.

Manual physical-device proof if available:

- selection feedback is subtle;
- confirmation is distinguishable but brief;
- rejection is not excessively strong;
- rapid repeated tapping does not produce an uncontrolled vibration stream;
- disabling system haptics produces graceful no-op behavior.

If no physical device is available, mark physical feel as a required deferred verification before Phase 015 gate rather than pretending emulator proof is sufficient.

## 11. Kotlin/Compose concepts Shan should understand

- semantic enum/sealed intent vs platform constant;
- adapter/mapping layer;
- CompositionLocal/platform service access;
- graceful capability degradation;
- why interaction feedback belongs to presentation, not financial domain logic.

## 12. Non-goals

Do not:

- invent custom vibration waveforms;
- add haptic feedback everywhere;
- tie haptics to financial amount magnitude;
- implement biometric/security feedback;
- add settings persistence.

## 13. Completion checklist

- [ ] Semantic haptic vocabulary exists and is Android-owned.
- [ ] Feature code need not know raw Android haptic constants.
- [ ] System-disabled/unavailable haptics degrade safely.
- [ ] At least one interaction proves the abstraction without creating noisy UX.
- [ ] Physical-device feel is verified or explicitly recorded as deferred to the platform gate.
- [ ] `verifyFast` passes.

## 14. Commit

```text
feat(design): add semantic household haptics
```

## 15. Handoff to Phase 008

Phase 008 may assume:

- Android shell has stable theme/typography/spacing;
- semantic motion and haptics exist;
- top-level navigation is still primarily compact/basic and edge-to-edge/predictive-back/adaptive behavior has not been fully certified.
