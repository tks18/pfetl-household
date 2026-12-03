# Phase 014 - Windows Desktop Design and Interaction Baseline

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 013  
**Next:** Phase 015 - SQLDelight Two-Database Platform Gate  
**Risk:** Medium  
**Runtime behavior change:** Windows placeholder app becomes an intentional read-only desktop product shell  
**Schema/persistence change:** None

## 1. Outcome

Replace the minimal Phase-001 desktop window with the first intentional PFETL Household Windows shell: desktop-scale navigation, theme/typography alignment, keyboard/focus behavior and placeholder workspaces that clearly communicate read-only companion status.

This phase establishes Windows interaction/design rules only. It does not connect to SQLite or snapshots; Phase 015 will prove read-only persistence technology separately.

## 2. Why this phase exists before SQLDelight

The Windows companion is not merely a database viewer. Its product shell and read-only identity should exist before persistence arrives so Phase 015 can test database access behind a known platform boundary rather than letting the database driver dictate UI architecture.

Android UI remains primary and richer. Windows shares product semantics and brand, not Android composables.

## 3. Inherited state

Phase 013 guarantees:

- `desktopApp` launches a minimal Compose Desktop window;
- `shared` remains UI-free and JVM-consumable;
- Android design system exists independently;
- no persistence or financial features exist.

## 4. Desktop product contract

Windows is a read-only companion from its first meaningful shell.

The shell should visibly support future workspaces:

```text
Overview
Transactions
Accounts
Analytics
Evidence
```

Do not expose Settings that imply financial mutation. Device-local presentation/preferences may come later.

The current placeholders must state that data will be read from a verified Household snapshot in later phases rather than showing fake finance data.

## 5. Layout model

Use desktop-first composition:

```text
persistent navigation rail/sidebar
+ top context/header region where useful
+ resizable content canvas
```

Do not reuse Android bottom navigation.

Minimum behavior:

- sensible initial window size;
- minimum usable window size that prevents catastrophic clipping;
- navigation remains usable as window narrows;
- content width does not stretch text/metrics absurdly across ultrawide windows;
- future list-detail panes have a clear place to evolve, but are not implemented yet.

## 6. Theme and visual relationship to Android

Windows should feel like the same PFETL Household product while respecting Compose Desktop conventions.

Share conceptual values:

- typography hierarchy;
- semantic income/expense colors;
- spacing rhythm;
- shape philosophy;
- calm/premium visual character.

Do **not** make `desktopApp` depend on Android UI token classes. If useful, extract platform-neutral primitive token values only when they genuinely belong in `shared`; otherwise define desktop presentation tokens that intentionally mirror the product language.

Do not force Android dynamic color onto Windows.

## 7. Keyboard, mouse and focus contract

From this phase onward Windows must be usable without touch.

Required:

- Tab/Shift+Tab traverses visible actionable controls in logical order;
- navigation items show focus indication;
- Enter/Space activates focused navigation as appropriate;
- pointer hover may enhance affordance but never reveal the only action;
- scroll wheel works naturally in content regions;
- no Android-style long-press requirement;
- focus remains visible against light/dark surfaces.

Do not add global keyboard shortcuts yet except standard platform/window behavior.

## 8. Read-only visual semantics

The shell should not contain disabled edit buttons everywhere. Read-only should be a **product mode**, not a forest of greyed-out mutation controls.

Future detail surfaces simply omit editing actions. Where the distinction matters, a subtle “Read-only companion” status/help affordance may explain that Android is authoritative.

Do not display scary warning banners on every screen.

## 9. Files in scope

### Create/modify

Under `desktopApp/...`:

- root `Main`/application window composition;
- desktop theme/tokens;
- navigation model and sidebar/rail;
- placeholder workspace surfaces;
- focus/keyboard tests where supported;
- desktop preview/test harness if the current Compose Desktop setup supports it cleanly.

### Explicitly do not modify/create

- Android UI packages;
- SQLDelight drivers/schema;
- snapshot acquisition/decryption;
- Windows Hello/DPAPI;
- financial domain models;
- mutation repositories/use cases;
- desktop account/transaction feature screens.

## 10. Implementation sequence

1. Inspect the current minimal desktop entry point from Phase 001.
2. Define the five future workspace destination identities locally to desktop presentation.
3. Build persistent desktop navigation and content shell.
4. Add desktop theme/typography/spacing values without importing Android UI.
5. Add honest placeholder surfaces describing future read-only content.
6. Verify resize/minimum-size behavior.
7. Verify keyboard focus/traversal/activation.
8. Test light/dark appearance if desktop theme supports both at this stage.
9. Confirm `shared` remains free of Compose UI unless a truly platform-neutral non-UI token extraction was explicitly justified.

## 11. Required tests/manual proof

Prove:

```text
launch -> Overview placeholder visible
click/keyboard navigation -> each workspace selected
Tab traversal -> visible and logical
resize narrow -> navigation/content remain usable
resize wide -> content does not become unreadably stretched
Android UI dependency -> absent from desktop
mutation action/use case -> none exists
```

Manually test on the actual Windows environment, not only JVM unit tests.

## 12. Accessibility baseline

Desktop-specific certification comes later, but establish now:

- visible focus;
- keyboard operation;
- text scaling does not immediately break shell layout;
- color is not sole indicator of selected navigation;
- semantic labels are meaningful where Compose Desktop accessibility APIs support them.

Record any Compose Desktop/Windows accessibility limitation discovered rather than hiding it.

## 13. Non-goals

Do not:

- create Android-like bottom navigation;
- add database access;
- add snapshot file picker;
- add Windows security integration;
- add charts;
- implement feature detail panes;
- share Android composables across platforms.

## 14. Completion checklist

- [ ] Windows has an intentional desktop-scale Household shell.
- [ ] Five future read-only workspaces have honest placeholders.
- [ ] Keyboard/focus/pointer behavior is usable.
- [ ] Narrow/wide resize behavior is coherent.
- [ ] Desktop visually belongs to PFETL Household without copying Android layout.
- [ ] No mutation or persistence work was pulled forward.
- [ ] Android and shared module boundaries remain intact.
- [ ] Desktop launch/manual QA passes on Windows.

## 15. Commit

```text
feat(desktop): establish household companion shell
```

## 16. Handoff to Phase 015

Phase 015 may assume both platform shells are real enough to host technology proofs, while `shared` still contains only foundation/architecture contracts and no database schema. Phase 015 must now prove the two-SQLite/SQLDelight architecture on Android and JVM/Windows before any financial domain phase is allowed to begin.
