# Phase 004 - Android Material 3 Expressive App Shell

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 003  
**Next:** Phase 005 - Typography, Spacing and Financial Number Presentation System  
**Risk:** Medium  
**Runtime behavior change:** Android bootstrap becomes the first real product shell  
**Schema/persistence change:** None

## 1. Outcome

Replace the Phase-001 Android bootstrap surface with the first real PFETL Household application shell using stable Material 3 / Material 3 Expressive foundations, while keeping all finance destinations intentionally empty.

At phase end the app has a branded theme entry point, root scaffold, top-level destination model and deterministic placeholder destinations suitable for later design-system work. It must already feel like a deliberate product shell, but it must not pretend finance features exist.

## 2. Why this phase follows Phase 003

Phase 003 established composition roots and dependency direction. The UI can now be built without putting service construction into `MainActivity`.

Typography/spacing/money presentation in Phase 005 needs a concrete shell to render against. Motion, haptics and adaptive navigation in 006-008 likewise need stable shell/navigation concepts first.

## 3. Inherited state

Phase 003 guarantees:

- Android launches through `AndroidAppGraph`;
- shared code is UI-free;
- no navigation/product design system exists;
- no finance data exists.

Do not create fake account/transaction models to make the shell look populated.

## 4. Target Android structure

Create/establish:

```text
androidApp/.../
├── navigation/
│   ├── TopLevelDestination.kt
│   └── HouseholdNavigation.kt      # minimal root destination switching only
├── ui/theme/
│   ├── HouseholdTheme.kt
│   ├── HouseholdColorScheme.kt
│   └── HouseholdShapes.kt
├── ui/component/
│   └── HouseholdAppScaffold.kt
└── feature/
    ├── transactions/TransactionsPlaceholderScreen.kt
    ├── accounts/AccountsPlaceholderScreen.kt
    ├── analytics/AnalyticsPlaceholderScreen.kt
    └── settings/SettingsPlaceholderScreen.kt
```

The exact filename may follow repository convention, but ownership must remain under Android presentation, not shared.

## 5. Top-level destination contract

Initial top-level product destinations:

```text
Transactions
Accounts
Analytics
Settings
```

These are navigation/product concepts only. They do not imply the final internal screens are implemented.

Each destination owns:

- stable route/key identity;
- user-facing label resource;
- Material icon choice;
- whether it participates in top-level navigation.

Do not encode raw route strings throughout composables. Use the stable navigation mechanism selected for the current AndroidX baseline.

## 6. Theme baseline

`HouseholdTheme` becomes the only normal entry point for PFETL Android styling.

This phase owns only:

- Material 3 theme wiring;
- light/dark color-scheme structure;
- shape family baseline;
- system/dynamic color policy hook, but not user settings yet;
- semantic finance colors as named roles/placeholders, not hard-coded per screen.

Phase 005 owns detailed typography/spacing/financial number presentation. Phase 136 later owns user-facing theme/dynamic-color settings.

Do not use arbitrary colors in placeholder screens.

## 7. Material 3 Expressive policy

Use stable expressive components only where they are part of the current stable Material 3 line and improve hierarchy. This phase is about shell hierarchy, not animation spectacle.

Good uses now:

- app-bar/surface hierarchy;
- top-level selection/navigation treatment;
- shape/tonal hierarchy;
- expressive but restrained product branding.

Do not add custom spring animations yet; Phase 006 owns motion language.

## 8. Root scaffold behavior

The root scaffold must:

- host top-level navigation consistently;
- provide one content slot per destination;
- preserve destination state where the chosen navigation API supports it cleanly;
- avoid nested scaffolds for placeholder content;
- use string resources rather than hard-coded labels;
- leave room for edge-to-edge/inset handling that Phase 008 will finalize.

At this phase, back from a top-level destination should follow the navigation library's normal semantics; do not custom-intercept predictive back yet.

## 9. Placeholder screen design

Each placeholder screen should communicate scope honestly, e.g. a concise title and "planned in later phase" style neutral empty state. Do not display fake balances, fake charts, fake transactions or fake account names.

The purpose is to prove visual/navigation architecture, not demo future features.

## 10. Files in scope

### Create

- navigation destination/root navigation files;
- theme/color/shape files;
- root scaffold;
- four honest placeholder destination screens;
- focused Android UI/navigation tests and previews for the shell.

### Modify

- `MainActivity.kt` to render the new root under `HouseholdTheme`;
- Android resources for strings/icons/theme integration;
- Android build dependencies only for stable navigation/adaptive/material artifacts required now.

### Explicitly do not modify/create

- shared feature/domain packages;
- SQLDelight;
- accounts/transactions data;
- charts;
- settings persistence;
- motion scheme/haptics implementation;
- backup/security/evidence;
- Windows UI beyond ensuring Android changes do not leak into shared.

## 11. Implementation sequence

1. Pin/verify stable Android navigation and Material artifacts in version catalog.
2. Create semantic color/shape baseline and `HouseholdTheme`.
3. Define `TopLevelDestination` identities/labels/icons.
4. Build root navigation container and `HouseholdAppScaffold`.
5. Replace bootstrap screen with four honest placeholder destinations.
6. Add previews for light/dark root shell.
7. Add navigation UI test proving each top-level destination can be selected and has a unique semantics label.
8. Launch on emulator in light and dark mode.
9. Run `verifyFast` and Android-specific tests.

## 12. Required tests and visual proof

Automated:

- app starts on the designated default top-level destination;
- selecting each destination changes visible content exactly once;
- labels come from resources and have accessibility semantics;
- no destination constructs domain/data dependencies;
- shared module remains free of Compose UI imports.

Manual:

- launch compact phone emulator in light/dark;
- navigate through all four destinations;
- rotate/resize once and confirm shell remains usable even before Phase 008 adaptive polish;
- verify no placeholder implies real financial data exists;
- inspect that no content is visibly hidden under system bars.

## 13. UX acceptance

The shell should already communicate:

```text
PFETL Household
calm > flashy
clear hierarchy > decorative density
fast top-level switching
honest empty states
```

Reject the phase if it looks like a raw Android template or if each placeholder invents its own styling.

## 14. Kotlin/Compose concepts Shan should understand

- composable functions and recomposition at a conceptual level;
- immutable destination model;
- state-hoisted selected destination/navigation state;
- Material theme propagation through composition;
- Android string resources;
- why UI remains in `androidApp` instead of `shared`.

## 15. Non-goals

Do not:

- implement finance features;
- finalize typography/spacing scale;
- implement custom motion/haptics;
- implement responsive navigation rail/list-detail;
- add settings persistence;
- add fake demo data.

## 16. Completion checklist

- [ ] Android bootstrap surface is replaced by real Household root shell.
- [ ] Four top-level destinations have stable identities and accessible labels.
- [ ] `HouseholdTheme` is the styling entry point.
- [ ] Light/dark shell renders coherently.
- [ ] Placeholder screens are honest and contain no fake finance data.
- [ ] Navigation UI tests and previews exist.
- [ ] No Compose UI leaked into `shared`.
- [ ] `verifyFast` passes and app launches.

## 17. Commit

```text
feat(android): add household material app shell
```

## 18. Handoff to Phase 005

Phase 005 may assume:

- a real Android root shell and four top-level destinations exist;
- `HouseholdTheme` owns color/shape baseline;
- screens still use only minimal/default typography and spacing;
- no canonical financial-number presentation, motion scheme, haptics or adaptive-navigation system exists yet.
