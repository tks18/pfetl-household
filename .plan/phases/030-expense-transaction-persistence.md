# Phase 030 — Expense Transaction Persistence

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 029  
**Next:** Phase 031  
**Risk:** Medium  

## 1. Outcome

Add canonical ordinary expense persistence using the same transaction table/repository and Phase-027 sign policy. This phase must extend, not fork, the income persistence architecture.

## 2. Why this phase follows Phase 029

Income persistence and entry exist. TransactionRecord supports EXPENSE with positive entered amount -> negative account delta. Negative expense is still deferred to Phase 031.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Money Manager observed DO_TYPE 1 corresponds to expense classification. Household uses canonical EXPENSE and explicit category-kind validation.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

MODIFY existing transaction application/repository/SQL seams to support EXPENSE. Prefer a shared create-posted-transaction orchestration with kind-specific commands/policies only where it reduces duplication without erasing semantics. Do not create `ExpenseTransactionRepository` parallel to `TransactionRepository`.

## 5. Files and symbols in scope

Application validation: active account, matching currency, active/selectable EXPENSE category, entered amount > 0 in this phase. Derived delta must be `-enteredAmountMinor` with checked arithmetic. Persist atomically and immediately affect Phase-023 balance.

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract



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

Tests: +100 expense stores entered +100/delta -100; balance decreases exactly; income category rejected; zero/negative rejected in this phase; duplicate ID/failure rollback; income path regression remains green; income and expense list filters return correct kinds; migration equivalence. Manual DB proof with one income then one expense and exact balance arithmetic.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 029.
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

## 13. Handoff to Phase 031

Phase 031 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
