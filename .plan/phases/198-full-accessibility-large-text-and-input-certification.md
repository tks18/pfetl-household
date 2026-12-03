# Phase 198 - Full Accessibility, Large-Text and Input Certification

**Target release:** `v1.0.0-rc.1`  
**Expected effort:** 14-20 focused hours  
**Previous:** Phase 197 - Large-Data, Memory and Recomposition Hardening  
**Next:** Phase 199 - Premium Visual, Motion and Haptic Certification  
**Risk:** Critical usability - daily finance must remain operable without relying on eyesight, color, tiny targets or touch-only gestures  
**Runtime behavior change:** Accessibility/focus/input repairs only; finance semantics unchanged  
**Schema/persistence change:** None

## 1. Outcome

Certify the complete Android critical-journey set for accessibility, large text and alternative input before RC.

M15 proved PFETL can replace Money Manager functionally. M16 requires that replacement not silently exclude accessible operation.

The gate asks:

```text
Can a user understand and operate the same financial jobs
with TalkBack, large text, non-color cues and non-gesture alternatives
without losing financial meaning or control?
```

## 2. Inherited authority

Use:

- Phase-192 workflow parity matrix;
- Phase-193 UX audit;
- Phase-195 critical journey IDs;
- Phase-197 hardened candidate;
- existing accessibility work from M5-M13.

Phase 198 is final certification, not the first time accessibility is considered.

## 3. Certification matrix

Every critical journey must be exercised across applicable modes:

```text
standard touch
TalkBack
large font/display scaling
keyboard navigation where Android device supports it
Switch Access / equivalent switch-navigation spot checks
reduced-motion/system animation scale behavior
light/dark theme
```

Not every combination needs exhaustive permutation if behavior is equivalent, but critical failures cannot be waived because another mode passes.

## 4. Critical accessibility journeys

Minimum:

```text
A11Y01 unlock with PIN and biometric fallback
A11Y02 browse Daily ledger and understand transaction rows
A11Y03 create Income
A11Y04 create Expense
A11Y05 create Transfer
A11Y06 select Account and Category
A11Y07 Search/filter/open result
A11Y08 Calendar/date navigation
A11Y09 Accounts overview/detail
A11Y10 analytics/statistics drill-down
A11Y11 Evidence browse/preview/Save Original
A11Y12 Settings/security/backup navigation
A11Y13 snapshot/restore confirmation/error surfaces
```

## 5. Semantics ownership

For each custom interactive component define:

- accessible label;
- role;
- state/value description;
- available actions;
- error description where relevant;
- traversal/grouping intent when default ordering is insufficient.

Prefer standard Material/Compose controls when they already supply correct semantics.

Do not duplicate visible text in content descriptions and cause noisy announcements.

## 6. Transaction-row semantics

A ledger row must communicate enough financial meaning without relying on color/icon position.

Announcement should derive from structured fields such as:

```text
transaction kind
signed/entered amount meaning
Account
Category / transfer destination
financial date/time as shown
status/attachment/bookmark cues when actionable
```

Do not flatten every visual detail into an unreadable paragraph.

## 7. Signed financial semantics

Accessibility labels must preserve the canonical distinctions:

- negative Income = Income correction/deduction;
- negative Expense = rebate/correction;
- transfer = transfer, not Expense merely because source Account decreases;
- opening balance = opening balance;
- liability/card display concepts retain their named meaning.

Do not rely on green/red alone.

## 8. TalkBack focus order

For every critical screen, verify focus moves in task order rather than raw layout accident.

Examples:

### Composer

```text
kind
amount
Account
Category / destination
financial date
optional fields
Evidence
Save
```

### Daily

```text
top navigation/date controls
summary if exposed
transaction list in chronological visual order
floating/primary add action
```

Use focus grouping only when default traversal is demonstrably wrong.

## 9. Custom chart semantics

Charts cannot be image-only truth.

Provide accessible summaries/drill-down alternatives that expose:

- period;
- series/category label;
- exact amount/percentage where meaningful;
- selection state;
- empty/unavailable reason.

A TalkBack user must be able to obtain the financial insight without interpreting geometry/color.

## 10. Large text matrix

Test at system font scale up to the supported Android accessibility range practical for the app, including at least a 200% class scenario.

At large text:

- no required amount/control is clipped beyond recovery;
- buttons remain operable;
- composer fields remain reachable;
- dialogs/sheets scroll when necessary;
- bottom navigation does not hide the only route to a feature;
- Account/Category selectors remain distinguishable;
- charts provide non-chart alternatives.

Do not reduce font size locally to "make it fit" below system intent.

## 11. Display size / compact width

Test large font with enlarged display density on a compact phone.

This catches layouts that pass font scaling alone but fail once effective content width shrinks.

## 12. Touch targets

Interactive targets should provide at least the platform-recommended accessible hit area, ordinarily 48dp x 48dp or larger for touch.

Custom tiny icons may have larger invisible hit targets without visually bloating the UI.

Adjacent targets must not overlap ambiguously.

## 13. Color and contrast

Verify:

- text/background contrast;
- icons/non-text affordances;
- selected/unselected states;
- Income/Expense/Transfer distinctions;
- error/warning/success states;
- disabled states.

Financial meaning must use text/icon/shape/state in addition to color.

## 14. Gesture alternatives

Any action available only through swipe/long-press/drag must have an accessible alternative when required for a critical journey.

Examples:

- delete/edit contextual actions;
- Account reorder if supported;
- date navigation;
- transaction actions;
- chart selection.

A hidden gesture cannot be the sole way to perform a required task.

## 15. Keyboard/focus input

On Android form factors supporting hardware keyboard:

- Tab/Shift+Tab reaches interactive controls coherently;
- Enter/Space activates expected controls;
- text fields handle Next/Done actions;
- Escape/Back behavior follows platform/navigation policy;
- focus is visibly indicated;
- custom components are focusable when they are operable.

Do not add desktop-only shortcut complexity to Android unless useful.

## 16. IME and numeric input

Transaction amount entry must work with expected numeric keyboard/input behavior.

Test:

- decimal separator locale behavior;
- negative amount entry where allowed by canonical contract;
- next/done actions;
- keyboard covering lower fields/actions;
- large text + IME simultaneously;
- validation announcement.

Never coerce negative Income to positive as an input convenience.

## 17. Switch Access / scanning

Spot-check the full critical path with Switch Access or equivalent scanning input.

Ensure:

- actionable elements are discoverable;
- focus order is sane;
- custom gestures have actions;
- modal sheets/dialogs do not trap focus incorrectly.

## 18. Voice Access friendliness

Controls should have visible, unique text labels where practical so voice control can target them naturally.

Icon-only controls need meaningful semantics.

## 19. Error semantics

Validation and failure states must announce:

- what failed;
- what the user can do next;
- whether financial state changed.

Examples:

```text
Save rejected: amount missing
Restore validation failed: current Household unchanged
Backup publication failed: local encrypted snapshot retained
```

Do not rely on toast-only ephemeral errors for critical operations.

## 20. Security accessibility

PIN/biometric surfaces require careful semantics without leaking secrets.

- PIN digits are not read aloud as ordinary text unless platform secure-field behavior dictates safe handling;
- biometric fallback remains discoverable;
- lockout/throttle state is announced;
- sensitive-operation fresh-auth prompts identify the operation generically without exposing private finance detail on lock screen.

## 21. Backup/restore accessibility

File/document picker integration is partly provider-owned, but PFETL-owned pre/post states must be accessible.

Confirmation dialogs must clearly identify destructive restore semantics and recovery outcome.

## 22. Evidence accessibility

Evidence browser/preview must expose:

- filename/display label when appropriate;
- type/status;
- linked subject;
- Save Original action;
- preview unsupported/corrupt/degraded distinction;
- image description only when meaningful metadata exists; do not fabricate semantic descriptions of arbitrary receipts.

## 23. Motion sensitivity

Honor system reduced-motion/animation-scale behavior where applicable.

Essential state changes may still occur, but decorative motion should reduce/disable appropriately.

Do not make financial understanding depend on watching an animation complete.

## 24. Automated Compose semantics tests

Add assertions for critical components/screens:

- labels/roles/states;
- unique critical actions;
- error semantics;
- selected state;
- heading/group semantics where useful;
- no duplicate ambiguous icon-only actions;
- test tags must not replace user-facing semantics.

Automated semantics tests complement, not replace, TalkBack/manual testing.

## 25. Accessibility Scanner / analysis tools

Run current Android accessibility analysis tooling on representative screens.

Classify findings:

```text
TRUE_DEFECT
FALSE_POSITIVE_WITH_RATIONALE
NON_BLOCKING_POLISH
```

Do not auto-dismiss contrast/target warnings merely because they are tool-generated.

## 26. Screenshot matrix

Capture RC-candidate evidence for at least:

```text
light / normal text
dark / normal text
light / large text
dark / large text
compact width
error state
empty state
```

for the highest-risk screens: Daily, composer, selector, Accounts, analytics, Evidence, Settings/Backup.

## 27. Performance interaction

Accessibility fixes must not reintroduce major Phase-197 regressions.

Examples:

- avoid generating giant concatenated semantics strings for thousands of off-screen rows;
- semantics should be attached per visible lazy item;
- chart accessibility alternative should not materialize unnecessary full-history UI state.

Rerun impacted critical benchmarks.

## 28. Defect severity

Classify:

```text
A11Y_P0 = cannot complete critical financial/recovery/security journey
A11Y_P1 = severe ambiguity, inaccessible required control, clipped financial truth
A11Y_P2 = material friction with workaround
A11Y_P3 = polish
```

RC requires:

```text
open A11Y_P0 = 0
open A11Y_P1 = 0
```

## 29. Manual certification log

For each critical journey record:

```text
journey ID
mode/device/font scale
PASS/FAIL
observed focus/announcement issue
defect ID if any
evidence reference
```

## 30. Explicit non-goals

This phase does not:

- make Windows the target of Android accessibility certification;
- change domain semantics;
- redesign all visuals for aesthetic preference;
- replace standard Android accessibility services;
- guarantee every third-party document provider's accessibility.

## 31. Completion checklist

- [ ] All critical journeys pass standard touch.
- [ ] All critical journeys pass TalkBack or documented equivalent path.
- [ ] No open A11Y_P0/P1.
- [ ] Large text + compact width remain operable.
- [ ] Critical controls meet touch-target expectations.
- [ ] Financial meaning never depends on color alone.
- [ ] Gesture-only critical actions have alternatives.
- [ ] Keyboard/focus path tested on supported Android form factor.
- [ ] Switch Access spot-check passes.
- [ ] Security and restore prompts are accessible without leaking secrets.
- [ ] Automated semantics suite passes.
- [ ] Accessibility analysis findings triaged.
- [ ] Impacted performance benchmarks remain within hard budgets.

## 32. Handoff

Phase 199 receives a functionally correct, performant and accessibility-certified Android candidate. Its job is final product-quality certification of visual hierarchy, theme fidelity, motion and haptics. Phase 199 may refine presentation, but it cannot reintroduce inaccessible contrast, motion, tiny targets, semantic ambiguity or performance regressions merely for visual spectacle.
