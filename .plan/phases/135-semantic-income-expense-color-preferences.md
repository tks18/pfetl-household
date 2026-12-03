# Phase 135 - Semantic Income/Expense Color Preferences

**Target release:** `v0.10.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 134 - Main and Sub-Currency Settings Experience  
**Next:** Phase 136 - Theme System, Light, Dark and Dynamic Color

## 1. Outcome
Allow the user to choose semantic presentation colors for Income and Expense while keeping color purely presentational and preserving accessibility when color is absent or overridden by system theme.

## 2. Ownership
These values are Android device preferences. They do not belong in `household.db`, snapshots or financial exports.

## 3. Semantic roles, not raw colors everywhere
Define presentation roles such as:

```text
IncomeSemanticColor
ExpenseSemanticColor
```

UI components consume resolved theme tokens, not arbitrary stored ARGB values directly.

## 4. Bounded palette
B1 should offer a curated palette of supported semantic color choices with tested light/dark contrast. Do not expose a fully arbitrary color picker unless the design system has a contrast-enforcement mechanism.

## 5. No financial meaning
Changing Income color must not change:

- TransactionKind;
- sign;
- analytics metric;
- category kind;
- chart values.

Color never becomes input to logic.

## 6. Component coverage
Audit components that visually distinguish Income/Expense:

- ledger amount text;
- analytics legends/bars/slices;
- category indicators;
- summary chips/cards where semantically appropriate.

Route all through one semantic color resolver.

## 7. Accessibility fallback
Every place using color must also expose text/icon/sign semantics. A color-blind or monochrome user must still distinguish Income vs Expense.

## 8. Contrast checks
For each allowed palette option, test contrast against supported light/dark surface roles. Reject combinations that fail product accessibility thresholds rather than saving them and hoping components compensate.

## 9. Dynamic color interaction
Phase 136 may enable Material dynamic color. Income/Expense semantic choices remain explicit semantic overrides where the design contract requires stable meaning. Define precedence clearly:

```text
semantic user choice
→ resolved against current theme for contrast
→ component token
```

## 10. Persistence
Store stable enum/token identifiers, not transient Compose `Color` serialization. Unknown future/legacy token falls back to default with typed migration.

## 11. Preview
Settings should show a small Income/Expense sample using current theme. Preview is presentation-only.

## 12. Reset
Reset semantic colors restores product defaults only for this preference group.

## 13. Files/symbols
Expected:

```text
androidApp/.../settings/appearance/SemanticColorSettingsScreen.kt
androidApp/.../theme/SemanticFinanceColors.kt
androidApp/.../theme/SemanticColorResolver.kt
DataStore preference codec additions
```

## 14. Tests
Cover every palette token in light/dark modes, preference round-trip, unknown-token fallback, chart/ledger token use, dynamic-color coexistence, reset behavior and proof that financial data is unchanged.

## 15. Manual QA
Test default and alternate combinations with light/dark theme, 200% font, TalkBack labels and at least one device/display with dynamic color enabled.

## 16. Non-goals
No category-specific color editor, no persisted chart styling per report, no arbitrary CSS/theme scripting.

## 17. Completion checklist
- [ ] semantic colors are device-local;
- [ ] components use central tokens;
- [ ] color never drives financial logic;
- [ ] contrast/fallback tests pass;
- [ ] reset/migration behavior is deterministic.

## 18. Handoff to Phase 136
Phase 136 now owns the broader app theme system and must integrate these semantic finance tokens without erasing their meaning.
