# Phase 167 - Premium Windows Navigation and Layout Shell

**Target release:** `v0.14.0`  
**Expected effort:** 9-13 focused hours  
**Previous:** Phase 166 - Windows Snapshot Acquisition, Decryption and Staging  
**Next:** Phase 168 - Windows Transactions, Search and Calendar  
**Risk:** Desktop interaction architecture  
**Release result:** Windows has a production-grade desktop shell designed for keyboard/mouse and wide windows, backed only by the active read-only snapshot session.

## 1. Outcome
Create the Windows product shell without copying the Android navigation structure pixel-for-pixel.

Desktop principles:

```text
wide information density
stable navigation
keyboard/mouse first-class
list-detail where useful
resizable windows
visible focus
no mutation affordances
```

## 2. Inherited product boundary
The desktop shell receives only:

```text
Active DesktopSnapshotSession
read/query services
desktop-local preferences
```

If there is no active valid snapshot, feature routes are unavailable and the shell presents the snapshot-open/start experience.

## 3. Top-level information architecture
Initial B1 navigation:

```text
Overview
Transactions
Accounts
Analytics
Evidence
Snapshot
About / Diagnostics
```

Do not add Settings that imply Household mutation.

Desktop-local preferences such as theme/window state may live under a small app/preferences surface.

## 4. Layout contract
Default wide layout:

```text
┌───────────────┬─────────────────────────────┐
│ Navigation    │ Main workspace              │
│               │                             │
│               │ optional list/detail split  │
└───────────────┴─────────────────────────────┘
```

At narrower supported widths, collapse navigation deliberately rather than clipping content.

Do not stretch Android bottom navigation across a desktop window.

## 5. Window sizing
Define sensible bounds:

- minimum supported width/height where content remains usable;
- default first-launch size;
- maximized/restored behavior;
- restore last window bounds only when they remain on a visible monitor.

If monitor topology changed, clamp to the current working area.

## 6. Desktop-local window state
Persist outside Household DBs:

```text
window x/y
width/height
maximized state
selected desktop theme
last top-level route if privacy policy allows
```

Do not persist transient financial selection such as a specific TransactionId as global app state unless there is a clear UX need.

## 7. Navigation state
Use typed desktop destinations, not route-string soup.

Conceptual hierarchy:

```text
DesktopDestination
├── Transactions
├── Accounts
├── Analytics
├── Evidence
├── Snapshot
└── Diagnostics
```

Nested detail selection remains feature-local.

## 8. Keyboard navigation
At minimum support:

```text
Ctrl+O      Open snapshot
Ctrl+F      Focus current workspace search where available
Alt+Left    Back/detail navigation where appropriate
Esc         Close dialog / clear transient detail
Ctrl+L      Lock/clear active snapshot session if exposed as shortcut
```

Do not hijack common Windows shortcuts unexpectedly.

Shortcut definitions must be centralized and testable.

## 9. Focus model
Every interactive control must expose visible keyboard focus.

When navigation changes:

- focus moves predictably to the new workspace heading or primary list;
- opening detail does not trap focus;
- closing a dialog returns focus to the invoking control where practical.

## 10. Mouse behavior
Support:

- hover states;
- pointer cursor where semantically useful;
- single click selection;
- double-click only if it adds clear desktop value and has a keyboard equivalent;
- wheel scrolling;
- horizontal scrolling only where unavoidable.

## 11. List-detail pattern
Transactions, Accounts and Evidence may use desktop list-detail.

Example:

```text
Transactions list | Transaction detail
```

The detail pane must never expose Edit/Delete/Save actions.

## 12. Overview screen
Keep Overview intentionally light in M13.

Useful read-only content may include:

- snapshot date/app version;
- Household high-level per-currency position;
- recent transactions;
- backup/evidence health status.

Do not invent a new analytics methodology. Reuse certified read models.

## 13. Snapshot banner/status
The shell always makes the active snapshot context discoverable:

```text
Snapshot date/time
Snapshot health
Source file name (sanitized)
Evidence HEALTHY/DEGRADED
```

If the snapshot is old, show age without implying it is synchronized/live.

Windows is a snapshot viewer, not a real-time sync client.

## 14. Read-only affordance
The UI should subtly communicate:

```text
Read-only snapshot
```

without covering every page in warnings.

A persistent status affordance in title/status area is sufficient.

## 15. Theme
Desktop theme is device-local.

Initial options:

```text
System
Light
Dark
```

Reuse semantic financial colors from shared/presentation contracts where appropriate, but do not import Android Material theme objects into desktop.

## 16. Typography and density
Desktop typography should support:

- larger analytical canvases;
- dense but readable tables/lists;
- stable tabular numeric alignment;
- locale/currency formatting inherited from canonical formatting rules.

Do not shrink fonts merely to fit more columns.

## 17. Responsive layout
Test representative widths:

```text
minimum supported
1366x768 class
1920x1080 class
large/high-DPI monitor
```

Use available size, not device-category assumptions.

## 18. High DPI
The shell must remain correct under Windows scaling such as:

```text
100%
125%
150%
200%
```

Avoid pixel-hardcoded sizes that clip text under scaling.

## 19. Dialog architecture
Create shared desktop dialog patterns for:

- open snapshot;
- passphrase;
- confirmation-free read-only information;
- error details;
- Save Original destination.

No Android sheet semantics are blindly ported.

## 20. Loading/error/empty states
Every workspace follows typed states:

```text
Loading
Ready
Empty
Error
```

Snapshot/session errors are distinguishable from query errors.

## 21. One-shot effects
Use desktop effects only for true platform actions:

- open system file chooser;
- save file chooser;
- copy diagnostics;
- open external help URL if later approved.

Do not use effects as a substitute for state modeling.

## 22. Privacy in window chrome
Do not put:

```text
Account name
payee
Transaction description
```

in OS taskbar/window title text.

Use a stable title such as:

```text
PFETL Household
```

with non-sensitive snapshot status inside the app window.

## 23. No mutation visual language
Forbidden desktop controls include:

```text
Add transaction
Edit
Delete
Save changes
Attach evidence
Reset
Import workbook
```

Exception: `Save Original` for Evidence is allowed because it writes a copy outside Household state.

## 24. Expected blast radius

```text
desktopApp/.../ui/
desktopApp/.../navigation/
desktopApp/.../feature/overview/
desktopApp/.../preferences/
desktopApp/.../component/
```

Do not modify Android navigation to share UI code.

## 25. UI testing
Automated/screenshot tests cover:

- no-snapshot shell;
- healthy snapshot shell;
- DEGRADED evidence banner;
- narrow/wide layouts;
- light/dark;
- high-DPI/font scaling;
- navigation focus;
- keyboard route changes;
- list-detail skeleton;
- no mutation buttons.

## 26. Manual QA
On Windows 10+ x64:

- resize repeatedly;
- move between monitors/scales if available;
- keyboard-only navigate all shell destinations;
- verify focus rings;
- maximize/restore;
- close/reopen and verify window-state clamp;
- inspect taskbar/window title privacy;
- verify shell clearly indicates snapshot/read-only status.

## 27. Non-goals
Do not implement full:

- Transactions content;
- Accounts content;
- Analytics charts;
- Evidence preview;
- auto-update;
- Windows Hello;
- editing.

## 28. Completion checklist
- [ ] Desktop-specific shell exists.
- [ ] Typed navigation is implemented.
- [ ] Window state is desktop-local.
- [ ] Keyboard/mouse/focus behavior is production-usable.
- [ ] Narrow/wide/high-DPI layouts work.
- [ ] Snapshot/read-only status is visible.
- [ ] No Household mutation affordances exist.
- [ ] Android UI code is not reused improperly.
- [ ] Accessibility/screenshot tests pass.
- [ ] Repository is green and committable.

## 29. Handoff to Phase 168
Phase 168 may now fill the Transactions workspace using the already-certified M5 read models and desktop list-detail interaction patterns.
