# Phase 193 - Live-Screenshot UX Flow and Modernization Audit

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 192 - Behavioral Workflow Parity Audit  
**Next:** Phase 194 - Production Money Manager Replacement Gate  
**Risk:** High - technically correct but unpleasant replacement  
**Release result:** PFETL's live Android product is audited against the complete Money Manager reference-screen corpus and its own premium design system, with required workflows preserved, obvious legacy UX weaknesses intentionally improved, and no unresolved usability defect that would drive the user back to Money Manager.

## 1. Outcome

Certify **daily-use UX fitness** before declaring Money Manager replacement readiness.

Phase 192 proved the jobs exist.

Phase 193 asks:

```text
Are those jobs discoverable, fast, coherent and pleasant enough
that PFETL can actually become the user's daily finance app?
```

This is not a pixel-copy exercise.

## 2. Reference corpus authority

The supplied corpus contains 38 Money Manager screenshots covering the live product's major surfaces.

Observed groups include:

```text
Daily ledger
Expense/Income/Transfer composer
Google/backup notice state
Category selector
Account selector
Installment entry
Repeat frequency
Bookmarks
Calendar
Monthly summary
Total/Budget summary
Note empty state
compound filters
Search
Statistics/category distribution
Category trend/detail
Accounts overview
Account Daily/Monthly/Annual views
Configuration
Account Groups
Add Account
Transfer-Expense setting
Card expenses display config
Income Category settings
Expense Category settings
Subcategory setting
Budget Setting
Passcode/Biometrics
General configuration
Settings hub
Backup/restore
Style theme
```

At implementation time, keep the private corpus outside routine repository requirements unless policy allows local test references.

## 3. Modernization principle

Money Manager is the **behavioral benchmark**, not the visual ceiling.

For every reference flow, classify PFETL's live experience:

```text
KEEP_JOB_IMPROVE_FLOW
KEEP_JOB_KEEP_FLOW
PFETL_ALREADY_BETTER
INTENTIONAL_DIFFERENCE
BLOCKING_UX_GAP
```

Do not recreate dated interaction simply to look familiar.

## 4. UX audit dimensions

Score qualitatively with evidence across:

```text
information hierarchy
discoverability
interaction count
input efficiency
visual clarity
financial-state clarity
error prevention
recovery/undo clarity
accessibility
large text
one-hand usability
keyboard/IME behavior
motion/haptic appropriateness
performance/perceived latency
privacy/security messaging
```

No single composite numeric score can override a blocking defect.

## 5. Capture live PFETL evidence

For each critical workflow, capture current PFETL screenshots or screen recordings from a representative Android device/emulator configuration.

Minimum device states:

```text
compact phone portrait
light theme
dark theme
200% font / large text where practical
reduced motion where applicable
```

If adaptive layouts materially change on wider Android windows, include that state too.

## 6. Daily ledger audit

Reference observations:

- dense transaction list;
- date/day grouping;
- Income/Expense totals at top;
- bottom navigation;
- prominent add action;
- transaction rows carry category/account/description context.

PFETL audit must ensure:

- financial hierarchy reads instantly;
- date grouping is stronger, not noisier;
- amount signs/colors remain semantically consistent and accessible;
- transfer/opening-balance semantics are visually distinct;
- tap targets are comfortable;
- add transaction is reachable one-handed;
- long descriptions do not destroy scanability;
- large histories scroll smoothly.

## 7. Transaction composer audit

Reference composer uses top kind tabs and a compact form with Date, Amount, Category, Account, Note/Tag/Description and Save/Continue actions.

PFETL should preserve fast intent selection while improving:

- amount prominence;
- input order;
- selector ergonomics;
- IME next/done flow;
- validation placement;
- clear primary/secondary actions;
- prevention of accidental duplicate save;
- continuous-entry flow where enabled.

Do not bury Category/Account selection behind multiple generic dialogs.

## 8. Category selector audit

Reference uses a hierarchical list with expandable/navigable category levels.

PFETL success criteria:

- hierarchy legible;
- selected parent/child context visible;
- search/recent options do not obscure taxonomy;
- historical Categories cannot be selected accidentally for new entries;
- large trees remain fast;
- back behavior is predictable;
- touch targets and text scale remain usable.

## 9. Account selector audit

Reference selector can become very long for many Accounts.

PFETL must improve scanability through the canonical grouped Account picker:

- clear group headers;
- meaningful balance/behavior metadata only when helpful;
- search/recent/favorites if earlier phases support them;
- disabled/archived states understandable;
- card/debit distinctions not reliant on color alone.

## 10. Notice/error dialog audit

Reference corpus includes a backup/photo notice modal.

PFETL dialogs must avoid generic interruption where inline guidance works better.

For blocking/security/recovery events:

- title states the problem;
- body states consequence and next action;
- primary action is explicit;
- destructive action is clearly distinguished;
- no fear-heavy copy for recoverable conditions;
- accessibility focus enters/leaves dialog correctly.

## 11. Installment audit

Reference installment surface is visually sparse and number-entry oriented.

PFETL should make installment semantics clearer:

```text
count
schedule/period
first date
exact total
per-installment preview
remainder handling
card-cycle effect where applicable
```

The user should not need to infer how rounding/remainder works.

## 12. Repeat/automation audit

Reference presents a long frequency list.

PFETL may modernize with grouped presets/custom schedule if consistent with canonical recurrence model.

Audit:

- common frequencies fast;
- custom rules understandable;
- next occurrence preview;
- pause/disable state;
- no ambiguity between repeat template and already-posted transaction.

## 13. Bookmark/template audit

Reference Bookmarks screen is sparse.

PFETL should make templates visibly reusable and editable without looking like completed financial transactions.

Audit empty state, populated state, apply/edit/delete actions and prefill clarity.

## 14. Calendar audit

Reference month calendar is information-dense with financial totals inside day cells.

PFETL modernization should balance density and readability:

- selected day obvious;
- days with activity discoverable;
- Income/Expense semantics accessible without tiny unreadable numbers;
- month navigation obvious;
- jump-to-today available;
- add-in-date-context convenient;
- large text does not collapse the calendar beyond usability.

## 15. Monthly summary audit

Reference monthly list exposes Income, Expense and Total by month.

PFETL should provide stronger hierarchy and drill-down without decorative chart overload.

Audit:

- current month/year context;
- comparison readability;
- signed corrections represented correctly;
- tap row -> detail;
- skeleton/loading/empty states.

## 16. Total/Budget audit

Reference Total view combines Budget and categorized Expense summaries.

PFETL may separate concerns into clearer cards/surfaces, but must preserve quick answers:

```text
How much came in?
How much went out?
What is left/position?
Which Categories drive Expense?
How am I tracking to Budget?
```

Audit visual prioritization by user decision value.

## 17. Search/filter audit

Reference search uses a dedicated screen plus a filter selector with multiple dimensions.

PFETL modernization goals:

- search field reachable immediately;
- active filter chips/summary visible;
- filter count clear;
- Amount range input exact;
- Account/Category/Tag selectors reuse canonical components;
- clear-all is obvious but not destructive to underlying data;
- result context explains why an item matched when useful.

## 18. Analytics audit

Reference category distribution uses a colorful radial/pie visualization plus ranked category list; category detail shows a trend line and transaction list.

PFETL should not copy a chart just because Money Manager has one.

Audit whether each visualization answers a financial question efficiently.

Required:

- accessible legend/labels;
- exact values available beyond geometry;
- ranked list synchronized with chart;
- period control obvious;
- drill-down path short;
- trend chart not distorted by signed corrections;
- no gratuitous animation.

## 19. Accounts overview audit

Reference has dense grouped Account lists with Assets/Liabilities/Total at top.

PFETL should improve:

- section hierarchy;
- asset/liability distinction;
- raw balance vs card outstanding clarity;
- group collapsibility only if useful;
- scanability across many Accounts;
- long Account names;
- inactive/archived treatment;
- net position context.

## 20. Account Daily/Monthly/Annual audit

Reference Account workspace offers explicit Daily/Monthly/Annually tabs with deposit/withdrawal/total/balance values.

PFETL should preserve the time-scale mental model and improve:

- period switcher;
- balance evolution visibility;
- deposit vs withdrawal semantics;
- drill-down;
- card-specific information;
- dense desktop-equivalent information without making Android cramped.

## 21. Configuration information architecture

Reference Configuration is a long list of settings domains.

PFETL must avoid reproducing a "settings warehouse".

Audit grouping around user jobs, for example:

```text
Accounts & Categories
Budgets & Automation
Appearance & Entry
Currency & Periods
Security
Backup & Recovery
Migration / Diagnostics
```

Exact grouping follows repository/UI authority, but discoverability must be tested by task, not by memorized location.

## 22. Account Group management audit

Reference group list uses delete/edit/reorder affordances and a separate add form.

PFETL audit:

- reorder affordance only if ordering matters;
- destructive actions protected;
- group type understandable;
- drag handles accessible;
- empty states;
- Account-count context where useful;
- historical consequences explained before archive/delete.

## 23. Add Account audit

Reference Add Account is extremely compact.

PFETL should be clearer about:

- Account type/behavior;
- group;
- currency;
- opening balance semantics;
- optional description;
- card/debit specialized fields.

Opening balance must look like a starting position, not ordinary Income.

## 24. Transfer-expense setting audit

Reference screen explains transfer-expense behavior in a long paragraph then lists Accounts.

PFETL should improve comprehension with concise policy explanation, examples and per-Account control where required.

Financial consequence must be understandable before toggling.

## 25. Card-expense display audit

Reference modal offers alternate card expense display configurations.

PFETL should expose only settings that have clear user value and maintain the semantic distinction among purchase Expense, card payment and statement display.

Avoid labels that suggest changing historical truth when only presentation changes.

## 26. Category-management audit

Reference Income/Expense Category settings are long editable lists with subcategory switch.

PFETL should improve:

- hierarchy visibility;
- edit/reorder ergonomics;
- active/historical distinction;
- prevention of wrong-kind parent moves;
- search for large trees;
- clear create-child action.

## 27. Budget-setting audit

Reference Budget screen is list-heavy with category amounts.

PFETL should show:

- total/period context;
- amount editing affordance;
- progress/actual where appropriate;
- category hierarchy;
- no ambiguity between configured amount and spent amount.

## 28. Passcode/biometric audit

Reference security UI is simple toggles/options.

PFETL's stronger security architecture should still feel simple.

Audit:

- enable PIN ceremony;
- confirm/change PIN;
- biometric enrollment/availability messaging;
- fallback path;
- auto-lock setting language;
- fresh-auth prompts;
- backup passphrase clearly separate;
- no security implementation jargon in normal UI.

## 29. General settings audit

Reference general configuration exposes many preference rows.

PFETL should prefer sensible defaults and only surface controls that have demonstrated value.

Audit each retained setting for:

```text
clear label
current value visible
safe default
immediate or clearly communicated apply behavior
no hidden financial semantic change
```

## 30. Backup/restore audit

Reference Backup screen mixes automated Drive backup, local backup/restore, email/export/import and reset actions.

PFETL should make durability hierarchy clearer:

```text
Backup status
Backup Now & Publish
Automatic backup
Restore from Snapshot
Export/Import utilities
Danger zone / reset
```

Audit:

- last success/failure visible;
- provider permission failures actionable;
- restore warnings clear;
- snapshot includes Evidence expectation clear;
- destructive reset separated visually and semantically;
- no implication that Google Drive is live database storage.

## 31. Theme audit

Reference supports System/Dark/Light.

Audit PFETL:

- all three if planned;
- financial semantic colors meet contrast;
- charts adapt correctly;
- surface elevation/containers coherent;
- system bars/edge-to-edge correct;
- screenshots remain visually intentional in both themes.

## 32. Motion and haptics

Phase 006/007 established motion/haptic language.

Audit critical flows for:

- transitions reinforce hierarchy;
- predictive back behaves naturally;
- success haptics not overused;
- destructive/validation feedback meaningful;
- reduced-motion disables/reduces nonessential animation;
- no animation delays transaction entry.

Phase 199 will perform final premium certification; this phase blocks only defects severe enough to undermine replacement UX.

## 33. Accessibility

At minimum test:

- TalkBack labels/order for primary flows;
- 200% font on ledger/composer/search/accounts/settings;
- touch target minimums;
- semantic states not color-only;
- chart values available to assistive technology;
- keyboard focus where Android hardware keyboard paths exist;
- dialogs/sheets announce correctly;
- dynamic content updates are not noisy.

Any core workflow unusable at large text is blocking.

## 34. Performance perception

A functionally complete UX that stalls is not replacement-ready.

Audit perceived latency for:

```text
cold/warm open
ledger scroll
open transaction composer
open Category picker
open Account picker
search
analytics period switch
Account detail period switch
settings navigation
snapshot status
```

Phase 195-197 owns final benchmark hardening, but obvious jank/blocking latency must be fixed or explicitly block beta.

## 35. Screenshot-diff philosophy

Use screenshot regression infrastructure to protect PFETL's own design system.

Do **not** make Money Manager screenshots the golden images PFETL must match pixel-for-pixel.

Useful comparison artifact:

```text
reference job/surface
reference screenshot ID
PFETL live screenshot ID
what is preserved
what is intentionally improved
remaining issue
result
```

## 36. UX gap severity

```text
UX-P0
financially misleading / destructive / unusable core flow

UX-P1
required daily workflow materially harder or confusing enough to prevent replacement

UX-P2
polish issue safe for M16

UX-P3
cosmetic preference / optional enhancement
```

Phase 194 requires zero open UX-P0/P1.

## 37. Deliverable

Produce a local `UxParityAudit` artifact containing:

- all 38 reference screenshots indexed;
- mapped PFETL surface/workflow;
- classification;
- live PFETL evidence reference;
- accessibility notes;
- blocking/nonblocking gaps;
- final recommendation.

Do not commit private Money Manager screenshots unless explicitly approved.

## 38. Manual critical-journey run

Perform a full daily-use session on Android:

```text
unlock
-> Daily ledger
-> add Expense
-> add Income
-> transfer
-> search
-> Calendar
-> analytics
-> Account detail
-> Budget
-> attach/view Evidence
-> settings/security status
-> Backup Now
-> return to ledger
```

Record friction points immediately.

No step should require hidden developer knowledge.

## 39. Completion checklist

- [ ] All 38 reference screens are indexed to a PFETL job/surface or explicit non-applicable classification.
- [ ] Daily ledger/composer/selectors are replacement-ready.
- [ ] Calendar/monthly/search/analytics/account flows are coherent and efficient.
- [ ] Settings architecture is discoverable without cloning a settings jungle.
- [ ] Security and backup UX explain PFETL's stronger model clearly.
- [ ] Light/dark/large-text critical states are usable.
- [ ] No core semantic state relies on color alone.
- [ ] No open UX-P0/P1 remains.
- [ ] Money Manager screenshots are reference evidence, not PFETL pixel goldens.
- [ ] Phase 199 polish items are separated from beta-blocking defects.

## 40. Handoff

Phase 194 is the M15 release gate. It consumes the structural, financial, durability, workflow and UX certification artifacts from Phases 186-193, verifies they all refer to one unchanged candidate Household/build, runs the final replacement drill and decides whether `v1.0.0-beta.1` may be cut.
