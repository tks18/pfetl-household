# Phase 136 - Theme System, Light, Dark and Dynamic Color

**Target release:** `v0.10.0`  
**Expected effort:** 4-6 focused hours  
**Previous:** Phase 135 - Semantic Income/Expense Color Preferences  
**Next:** Phase 137 - Canonical Data Export Model

## 1. Outcome
Complete the Android appearance preference system for System/Light/Dark mode and supported Material dynamic color while retaining PFETL semantic finance tokens, accessibility and deterministic startup behavior.

## 2. Theme mode contract
Use a closed enum:

```text
SYSTEM
LIGHT
DARK
```

Persist enum identifier in DevicePreferences.

## 3. System mode
`SYSTEM` follows current Android dark-theme state. The app must react to configuration changes without persisting a new preference.

## 4. Dynamic color capability
Expose dynamic color only on supported Android versions/devices. On unsupported devices:

- keep preference safely stored or normalize according to product rule;
- render with PFETL static scheme;
- do not show a broken toggle.

## 5. Theme precedence
Define one resolver:

```text
ThemeMode
+ system dark state
+ dynamic-color capability/preference
+ semantic finance color preferences
→ PFETL MaterialTheme tokens
```

No screen chooses its own dark/light palette.

## 6. Startup flash prevention
Load theme preference early enough that app startup does not visibly render Light then jump to Dark after first frame. Follow current Compose/app-shell architecture for preloaded preference state.

## 7. Semantic token integration
Income/Expense semantic tokens from Phase 135 remain readable and semantically stable under all theme modes. Dynamic color may style surfaces but cannot make Income and Expense indistinguishable.

## 8. Status/navigation bars
Edge-to-edge system bars must use resolved theme with correct icon contrast. Reuse Phase-004 shell/edge-to-edge architecture.

## 9. Chart/theme integration
Phase-100 PFETL chart wrappers must resolve axis/grid/label/background/semantic series tokens from the current theme rather than hard-coded colors.

## 10. Dialog/sheet/component audit
Audit core component library from Phase 009 for hard-coded light-only colors. Replace with theme roles only where necessary for correctness; do not redesign unrelated components.

## 11. Preference persistence
Theme and dynamic-color preferences remain device-local, excluded from snapshots/export.

## 12. Process/configuration behavior
Test:

- force-stop/relaunch;
- device system theme change while app running in SYSTEM mode;
- rotation/configuration recreation;
- dynamic color capability transition across emulator/API test matrices where practical.

## 13. Files/symbols
Likely:

```text
androidApp/.../theme/PfetlTheme.kt
androidApp/.../theme/ThemeResolver.kt
androidApp/.../settings/appearance/ThemeSettingsScreen.kt
androidApp/.../settings/appearance/ThemeSettingsViewModel.kt
chart wrapper theme adapter
```

## 14. Automated visual tests
Maintain screenshot/golden coverage for representative screens in:

```text
Light static
Dark static
Light dynamic (supported)
Dark dynamic (supported)
```

Include Income/Expense semantics and error/disabled states.

## 15. Accessibility
Check contrast, focus indicators, disabled controls, selected navigation, chart text and semantic colors. Theme alone cannot encode state.

## 16. Performance
Theme change should not trigger database reloads or financial recomputation. Recomposition is presentation-scoped.

## 17. Non-goals
No user-authored theme packs, custom typography editor, per-screen themes or Windows theme implementation.

## 18. Completion checklist
- [ ] SYSTEM/LIGHT/DARK resolve centrally;
- [ ] dynamic color is capability-gated;
- [ ] startup has no obvious theme flash;
- [ ] semantic finance colors survive all modes;
- [ ] chart/system bars/components are audited;
- [ ] visual/accessibility tests pass.

## 19. Handoff to Phase 137
Settings architecture and UX preferences are complete enough to shift M9 into interoperability operations. Phase 137 defines the format-independent canonical export model before any Android share or XLSX code is written.
