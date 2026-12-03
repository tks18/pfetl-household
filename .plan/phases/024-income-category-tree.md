# Phase 024 — Income Category Tree

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 023  
**Next:** Phase 025  
**Risk:** Low–Medium  

## 1. Outcome

Create the canonical income-category hierarchy and persistence model used by future income entry, analytics and Money Manager migration. This phase owns category identity, hierarchy, ordering and historical lifecycle for income categories only. It does not build the category picker UI.

## 2. Why this phase follows Phase 023

Phase 023 guarantees exact currency/money types, accounts, opening-balance ledger semantics and a balance engine. No general transaction model or category persistence exists yet.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

The later Money Manager backup contains category TYPE 0 rows referenced by observed income transactions. Historical source data also demonstrates that category rows and parent relationships can change over time, and some transaction category references no longer resolve against the current category table. The canonical model must therefore preserve historical references instead of treating category configuration as disposable UI state.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Category is a stable financial-classification entity, not a display string. Define `CategoryId`, `CategoryKind.INCOME`, optional `parentCategoryId`, display name, sort order, lifecycle and selector visibility. Restrict the hierarchy to two levels for B1: root and one child level, matching the workflow we need without inventing an arbitrary tree engine. A child must have the same kind as its parent. Root has no parent. Referenced categories are archived/hidden rather than hard-deleted.

## 5. Files and symbols in scope

CREATE:
- `shared/.../feature/categories/domain/Category.kt`
- `shared/.../feature/categories/domain/CategoryKind.kt`
- `shared/.../feature/categories/application/port/CategoryRepository.kt`
- `shared/.../feature/categories/data/SqlDelightCategoryRepository.kt`
- `shared/src/commonMain/sqldelight/household/Category.sq`
- focused common/database tests

MODIFY:
- Household SQLDelight schema/migration registration created in Phase 015
- shared composition root only enough to expose the repository

DO NOT MODIFY:
- Android transaction entry
- expense categories
- transaction table
- tags
- analytics
- MMBAK migration code

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Persist one `category` table capable of holding both kinds later, but Phase 024 creates and exercises INCOME rows only. Use stable text UUID key; kind as constrained text; parent ID nullable self-reference with `ON DELETE RESTRICT`; normalized non-empty name; explicit sort order; lifecycle state; selector visibility. Add indexes for `(kind, lifecycle, sort_order)` and parent lookup only if query plans justify them. Repository methods should include observe/list selectable income roots, list children, get by ID, create, rename/reorder, archive and restore. Do not expose raw SQLDelight rows.

Validation cases: blank name rejected; child of expense kind impossible in this phase; self-parent rejected; parent must exist and be active enough for new selection; hard delete of a referenced/historical category is not an application operation. Renaming/reordering changes current presentation only and must not alter transaction history later.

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

Tests must prove: stable ID survives rename; root/child ordering; child cannot cross kind; self-parent rejected; archive removes from selectable query but `getById` still resolves; restoring works; FK prevents unsafe deletion; migration fresh/upgrade equivalence. Manual proof: create Salary -> Bonus hierarchy, archive Bonus, verify it disappears from selectable children but remains addressable by ID.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 023.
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

## 13. Handoff to Phase 025

Phase 025 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
