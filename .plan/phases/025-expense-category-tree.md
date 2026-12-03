# Phase 025 — Expense Category Tree

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 024  
**Next:** Phase 026  
**Risk:** Low–Medium  

## 1. Outcome

Add the expense-category hierarchy using the same canonical category table and repository contracts, without cloning the income implementation into a parallel subsystem.

## 2. Why this phase follows Phase 024

Phase 024 has introduced the shared Category model/table/repository and has proven income roots/children plus archive semantics.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Money Manager category TYPE 1 is used by all resolved observed expense references in the supplied backup. The source also contains historical/unresolved references, so expense categories need the same stable-history behavior as income categories.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Extend the existing category contracts to support `CategoryKind.EXPENSE`. Do not create `ExpenseCategory` as a second entity/table. Income and expense are classification kinds over one Category concept, while repository queries remain kind-specific to prevent accidental cross-selection.

## 5. Files and symbols in scope

MODIFY:
- `CategoryKind.kt`
- existing `CategoryRepository.kt`
- existing `SqlDelightCategoryRepository.kt`
- `Category.sq`
- focused category tests

CREATE only if needed:
- expense-specific fixture/test file

DO NOT MODIFY:
- transaction persistence
- category picker UI
- budget model
- analytics
- migration implementation

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Add kind-filtered selectable root/child queries and creation validation. A category may never change kind after creation once persisted; changing Income -> Expense would rewrite historical meaning. If a user concept changes meaning, create a new category and archive the old one. Parent and child must share kind. Names need only be unique within the sibling set if the UX requires it; do not impose global uniqueness across all categories.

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

Tests: expense root/child creation; same visible name allowed across income vs expense if desired; parent-kind mismatch rejected; kind mutation unsupported; archive/restore; income queries never return expense rows and vice versa; historical get-by-ID works for archived rows. Manual proof with Food -> Restaurants and an identically named income category in another kind.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 024.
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

## 13. Handoff to Phase 026

Phase 026 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
