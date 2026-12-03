# Phase 052 - Transaction Entry Completion Gate

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 051  
**Next:** Phase 053 - Credit Card Account Model  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Certify the complete transaction-entry product surface built in Phases 029-051 as fast, visually cohesive, accessible, resilient and financially safe. This is a **gate phase**, not a place to add speculative features.

Phase 053 may begin only when this gate passes without waived mandatory defects.

## 2. Scope under certification

```text
Unified editor
├── Income
├── Expense
└── Transfer

Shared interaction systems
├── amount
├── category picker
├── account picker
├── tags
├── description / payee / memo
├── autocomplete
├── date/time
├── field visibility/order
├── templates/bookmarks
├── Save & Continue
├── type switching
└── draft/back/recreation
```

## 3. Financial regression matrix

Create synthetic accounts/categories/tags and prove at minimum:
- income increases exactly one account by entered amount;
- expense decreases exactly one account;
- negative expense rebate increases account while remaining EXPENSE;
- transfer creates exactly one pair + two legs;
- same-account transfer rejected;
- cross-currency transfer retains explicit historical amounts/rate;
- template/app preferences never bypass financial validation;
- entry-only text/tag/date changes do not alter amount/account delta unexpectedly.

Inspect SQLite directly for representative rows. UI success is not enough.

## 4. UX journey matrix

Time/observe these representative journeys on a physical Android device:
1. simple cash expense;
2. salary income;
3. same-currency transfer;
4. cross-currency transfer;
5. expense using template;
6. five expenses with Save & Continue;
7. edit historical transaction and cancel;
8. process recreation with dirty draft.

Do not set an artificial millisecond SLA without evidence. Record interaction counts and obvious friction. Any repeated unnecessary modal or extra navigation step should be treated as a product defect.

## 5. Visual certification

Review light, dark and dynamic color where supported. Capture/approve golden states for:
- all three transaction kinds;
- validation errors;
- picker open states;
- keyboard-visible state;
- long category/account/text values;
- 200% font;
- empty suggestion/template states;
- save-in-progress and save-failed.

Look specifically for inconsistent spacing, competing primary actions, clipped financial numbers, low-contrast secondary text, excessive animation and sheet stacking.

## 6. Accessibility certification

- TalkBack traversal follows visual/semantic order;
- every icon-only action has a meaningful label;
- touch targets meet established minimums;
- 200% font remains usable without hidden Save/amount controls;
- keyboard/IME navigation is logical;
- reduced motion removes nonessential transitions;
- errors are announced and associated with fields.

## 7. Performance certification

Use the Phase-013 benchmark harness where applicable. Measure cold/warm editor open and representative scroll/input journeys. Profile only if there is visible/jank evidence. No database query or formatting work should run repeatedly in Compose recomposition.

Use Baseline Profile coverage for the critical open-entry/save journey if the harness is ready and the profile is stable enough to be useful.

## 8. Failure and resilience drill

Prove:
- database write failure leaves draft recoverable;
- rapid double Save cannot duplicate;
- picker data refresh does not crash editor;
- archived referenced entity becomes explicit validation issue;
- process recreation restores draft;
- predictive back never bypasses dirty protection;
- transfer partial write is impossible.

## 9. Allowed fixes

This phase may fix defects inside the transaction-entry subsystem discovered by certification. It must not pull credit-card, installment, automation, evidence, calendar or analytics work forward.

If certification reveals a fundamental financial-contract defect, stop and amend the owning earlier phase/README rather than papering over it in UI.

## 10. Completion checklist

- [ ] Financial regression matrix passes with direct persistence proof.
- [ ] All representative daily journeys are comfortable on physical Android hardware.
- [ ] Required golden states are reviewed, not blindly updated.
- [ ] TalkBack / 200% font / reduced-motion gates pass.
- [ ] No duplicate-submit, draft-loss or partial-write defect remains.
- [ ] No known Sev-1/Sev-2 transaction-entry defect is waived.
- [ ] `verifyFast`, relevant visual tests and targeted device tests are green.

## 11. Commit

Use focused defect commits as needed, then a final certification commit only if repository conventions warrant it. Do not hide unrelated cleanup inside the gate.

## 12. Handoff to Phase 053

Phase 053 may assume PFETL Household has a production-quality daily transaction-entry surface for ordinary income, expense and transfer. Credit-card behavior may now extend the account/transaction model, but it must reuse this editor architecture rather than creating a parallel card-entry application.
