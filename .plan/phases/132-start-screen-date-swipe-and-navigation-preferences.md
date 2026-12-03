# Phase 132 - Start Screen, Date Swipe and Navigation Preferences

**Target release:** `v0.10.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 131 - Transaction Input Preferences  
**Next:** Phase 133 - Period and Carry-Over Settings Experience

## 1. Outcome
Make start destination and date-swipe/navigation ergonomics typed device preferences while keeping navigation routes compile-time bounded.

## 2. Start destination vocabulary
Define allowed destinations from existing top-level product surfaces, for example:

```text
DAILY
CALENDAR
MONTHLY
TOTAL
ACCOUNTS
STATISTICS
```

Use actual route taxonomy. Do not persist arbitrary route strings.

## 3. Unsupported destination recovery
When a future app version removes/renames a destination, stored legacy values compile through a migration map or fall back to the documented default. App startup must never crash because DataStore contains an old route token.

## 4. Startup resolution
At authenticated app launch:

```text
load DevicePreferences
→ resolve StartDestination
→ ensure destination currently available
→ navigate once
```

Do not redirect repeatedly on every preference emission while the user is already navigating.

## 5. Date-swipe preference
Expose a device toggle controlling horizontal date navigation gestures on supported Daily/Calendar-style surfaces.

The setting changes gesture availability only. Previous/Next buttons/date picker remain functional and accessible.

## 6. Gesture conflict rules
Date swipe must not steal gestures from horizontal components that already own them. Screens declare whether the gesture applies through the existing navigation/UI contract rather than checking a global boolean inside every pointer handler.

## 7. Preference observation timing
Changes apply to newly composed navigation surfaces. If changing live is safe, use one central gesture-policy provider. Do not duplicate DataStore collection across screens.

## 8. Back-stack behavior
Changing the configured start screen does not rewrite the current back stack. It takes effect on the next fresh authenticated launch/home reset according to navigation architecture.

## 9. Process recreation
Stored start destination and swipe policy survive process death. Transient navigation state remains separate from persisted preference.

## 10. Reset defaults
Resetting this preference group restores documented default start destination and swipe behavior only.

## 11. Files/symbols
Expected:

```text
androidApp/.../settings/navigation/NavigationPreferencesScreen.kt
androidApp/.../settings/navigation/NavigationPreferencesViewModel.kt
androidApp/.../navigation/StartDestinationResolver.kt
androidApp/.../navigation/DateSwipePolicy.kt
```

## 12. Tests
Cover every supported destination, legacy/unknown value fallback, startup resolution exactly once, changing preference without back-stack mutation, swipe disabled while buttons still work, gesture conflict exclusions, process recreation and reset defaults.

## 13. Accessibility
Start destinations use human labels. Swipe is never the sole route to another date. TalkBack users must retain explicit controls.

## 14. Non-goals
No user-defined navigation tabs, deep-link editor, gesture scripting or Windows preference sync.

## 15. Completion checklist
- [ ] start destination is typed;
- [ ] legacy values recover deterministically;
- [ ] date swipe is optional but never required for access;
- [ ] navigation stack is not mutated unexpectedly;
- [ ] one central resolver/policy consumes preferences;
- [ ] tests/manual launch journeys pass.

## 16. Handoff to Phase 133
The remaining settings now shift from device ergonomics back to portable household semantics, starting with period and carry-over policy.
