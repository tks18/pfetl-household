# Phase 032 — Expense Entry Experience

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 031  
**Next:** Phase 033  
**Risk:** Low–Medium  

## 1. Outcome

Build the production Android EXPENSE entry flow, including explicit support for rebates/corrections, while reusing the proven Income entry architecture and M0 interaction standards.

## 2. Why this phase follows Phase 031

Income entry is production-shaped; ordinary and negative expense semantics are persisted. Dedicated category/account/tag/rich text pickers remain later phases.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Expense entry is the highest-frequency daily workflow. It must be faster than a generic CRUD form and must make the sign/rebate behavior understandable without forcing the user to think in ledger deltas.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

CREATE:
- expense Route/Screen/ViewModel/UiState/Action files beside income
- expense previews/goldens/UI tests

MODIFY:
- transaction navigation/add action to expose Expense
- shared reusable entry components only when genuinely common

DO NOT MODIFY:
- transfer UI
- card/installment controls
- evidence/repeat
- tag chips
- analytics

## 5. Files and symbols in scope

The amount field accepts normal positive expense entry and an intentional negative value for rebate/correction. UI labels the negative state clearly (for example contextual helper text such as “Rebate / correction”) without changing transaction kind. Never ask the user to enter a positive refund and flip it invisibly. Category selector shows EXPENSE categories only; account selector shows eligible active accounts.

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Preserve the same unidirectional state architecture as Income but do not force a giant generic `TransactionEntryViewModel<T>` abstraction. Share small components/policies where behavior is truly identical. Expense semantic color may differ, but accessibility cannot rely on color alone. Confirmation haptic after successful save; validation errors are inline and announced.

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

Tests: positive expense save, negative rebate save, zero rejected, wrong category impossible through UI state and rejected by service if forced, duplicate tap guarded, service failure preserves state, Save & continue behavior matches income where intended, 200% font/IME, dark/light screenshots including rebate state. Manual proof: create +100 expense and -25 rebate from UI, inspect balance and stored kind/deltas; verify back/discard and predictive back.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 031.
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

## 13. Handoff to Phase 033

Phase 033 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
