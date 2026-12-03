# Phase 031 — Expense Rebate and Correction Semantics

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 030  
**Next:** Phase 032  
**Risk:** Medium  

## 1. Outcome

Extend EXPENSE to support negative entered amounts as rebates/corrections while keeping the record classified as expense for category analytics. This is a semantic phase, not a new transaction kind.

## 2. Why this phase follows Phase 030

Ordinary positive expenses persist and reduce account balance. Analytics UI does not yet exist, but future aggregation must inherit this semantic contract.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Rebates/refunds should reduce spending rather than become income. The canonical model already separates entered amount from account delta specifically to support this.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Update TransactionPolicy: EXPENSE entered > 0 -> negative delta; EXPENSE entered < 0 -> positive delta; zero remains invalid. Keep CategoryKind.EXPENSE requirement. Do not introduce REFUND/REBATE transaction kinds in B1. Preserve the signed entered amount so expense analytics can sum signed expense amounts and naturally net rebates against spending.

## 5. Files and symbols in scope

MODIFY:
- TransactionPolicy/validation
- expense creation command validation
- transaction tests
- balance tests

DO NOT MODIFY:
- income semantics
- category kind
- analytics implementation
- UI beyond any validation contract needed by Phase 032

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Edge cases: `Long.MIN_VALUE` negation must not overflow; use checked arithmetic. A rebate larger than prior spend is still representable and may make a category period net negative; do not silently clamp. Rebate does not require linking to an original transaction in B1. Editing a positive expense into a negative expense later must use the same policy.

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

Tests: expense -25 -> delta +25; kind remains EXPENSE; expense category retained; balance increases; expense aggregation helper/policy sums signed entered values if one exists; zero rejected; overflow rejected visibly; income unaffected. Manual proof with +100 expense then -25 rebate -> net account delta -75 and expense net 75.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 030.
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

## 13. Handoff to Phase 032

Phase 032 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
