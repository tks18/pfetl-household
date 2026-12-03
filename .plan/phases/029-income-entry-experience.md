# Phase 029 — Income Entry Experience

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 028  
**Next:** Phase 030  
**Risk:** Low–Medium  

## 1. Outcome

Build the first production-quality Android financial-entry screen for INCOME, using the M0 design/form/navigation system and the Phase-028 income use case. The goal is a fast daily workflow, not a demo form.

## 2. Why this phase follows Phase 028

Income persistence is proven. Category/account selectors exist as data contracts but the dedicated hierarchical picker phases 040/041 have not yet happened, so this phase may use bounded reusable selection sheets based on the Phase-010 selector contract without implementing the later richer picker features.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

The live Money Manager workflow demonstrates rapid amount/date/category/account entry and minimal ceremony. Household should preserve that speed while using Material 3 Expressive hierarchy, better state handling and accessibility.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

CREATE:
- `android/feature/transactions/income/IncomeEntryRoute.kt`
- `IncomeEntryScreen.kt`
- `IncomeEntryViewModel.kt`
- `IncomeEntryUiState.kt`
- `IncomeEntryAction.kt`
- previews and focused UI tests/goldens

MODIFY:
- navigation graph only to expose Add Income from the shell
- AndroidAppGraph to inject use case/read dependencies

DO NOT MODIFY:
- expense UI
- transfer editor
- tag picker/chips (Phase 042)
- evidence/repeat/installment controls
- rich memo/payee autocomplete (043-044)

## 5. Files and symbols in scope

UiState owns amount text + parsed validity, financial date, selected account summary, selected income category summary, optional minimal text field if already canonical, saving flag and validation errors. Actions are field changes, open account/category selector, select item, save, save-and-continue, dismiss error/back. One-shot effects handle navigation/snackbar only. Never pass SQLDelight rows to UI.

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Layout: clear Income semantic accent, large money field as primary focus, date, category and account selector rows, then optional minimal text. Use bottom sheets for current selectors. Keyboard should progress amount -> next meaningful field; Save unavailable while invalid; saving disables duplicate submission. `Save & continue` resets amount/category/text according to input preference while retaining date/account only if the phase explicitly chooses and tests that behavior. Back with unsaved edits asks for discard only when data would be lost.

Motion/haptics: quiet field interactions; confirmation haptic only after successful persistence; no haptic on each selector tap. Accessibility: amount has meaningful label/error, selected account/category announced, error focus/announcement, 200% font and IME do not obscure Save. Screenshots: empty/default, valid filled, validation error, saving, dark theme; compact at minimum.

## 7. Implementation sequence

1. Run the inherited fast verification gate and inspect the current schema/contracts.
2. Write the phase-specific domain/behavior tests before broad implementation where the rule is finance-sensitive.
3. Implement the smallest domain/application change that makes the target contract explicit.
4. Add or modify SQLDelight schema/query/migration only when this phase owns persistence.
5. Wire the existing composition root; do not introduce a new DI framework.
6. Add Android presentation only when this phase explicitly owns UI.
7. Run focused tests, then inherited verification gates.
8. Perform the manual proof below and inspect persisted state when relevant.
9. Review the diff against the Do-not-modify/non-goal boundaries before committing.

## 8. Failure paths and edge cases

The implementation must fail explicitly rather than defaulting money, category, account, currency or identity values. Invalid state must not leave partial persisted rows. Historical identities must remain resolvable after current configuration changes. Any overflow, missing FK, invalid lifecycle or incompatible classification discovered by this phase is an application/domain failure, not a reason to coerce data silently.

Phase-specific cases are included in the design and test contract above.

## 9. Tests and manual proof

Tests: ViewModel validation, no duplicate save on rapid taps, service failure retains entered state and surfaces actionable error, successful save emits navigation/reset effect, selector cancellation preserves state, back dirty/clean behavior. Manual proof on emulator/physical device: enter synthetic income entirely by touch and keyboard, verify DB/balance, repeat via Save & continue, verify predictive back and dark mode.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 028.
- Do not pull transfer, card, installment, automation, evidence, backup, migration or analytics implementation forward unless explicitly named above.
- Do not redesign the M0 design system or M1 money/account contracts to make this phase easier.
- Do not add speculative abstractions for hypothetical users/platforms.

## 11. Completion checklist

- [ ] The target state in Section 4 exists in the real repository.
- [ ] Every phase-specific invariant/test described above passes.
- [ ] No out-of-scope subsystem was modified.
- [ ] `verifyFast` is green and any owned migration/visual gate is green.
- [ ] Manual proof was performed with synthetic data.
- [ ] Repository is buildable, reviewable and commit-ready.
- [ ] No private Money Manager data leaked into source/tests/artifacts.

## 12. Commit

Use one or two semantic commits reflecting the actual behavior, not the phase number alone.

## 13. Handoff to Phase 030

Phase 030 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
