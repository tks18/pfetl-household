# Phase 026 — Tags and Transaction Tagging Foundation

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 025  
**Next:** Phase 027  
**Risk:** Low–Medium  

## 1. Outcome

Introduce stable user-defined tags and the many-to-many transaction-tag relation as an orthogonal labeling system. This phase creates the data model only; tag selection UX remains Phase 042.

## 2. Why this phase follows Phase 025

Phases 024-025 provide category classification. No canonical transaction table exists until Phase 027, so this phase may create the tag entity now but must coordinate the join table so it becomes active only once TransactionId persistence exists.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

The supplied Money Manager backups have TAG rows but transaction-tag usage is effectively empty for the user's current data. Therefore we preserve the useful capability without reverse-engineering unsupported source enum behavior.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Tag is not a category and carries no income/expense kind. Define `TagId`, display name, sort order, lifecycle/selector visibility. Tags may be attached to any future transaction kind that the application allows. Use a single `transaction_tag` join table once the transaction FK exists; do not store comma-separated IDs or JSON arrays on transactions.

## 5. Files and symbols in scope

CREATE:
- `feature/categories/domain/Tag.kt` or dedicated `feature/tags/` package consistent with repository convention
- TagRepository + SQLDelight adapter
- `Tag.sq`
- tag tests

PREPARE but do not prematurely activate:
- transaction-tag schema migration can be deferred to Phase 027 if FK ordering requires it

DO NOT MODIFY:
- income/expense entry screens
- category hierarchy
- analytics filters
- MMBAK tag migration

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Tag names are normalized/non-empty; IDs stable across rename; archive removes from selection but preserves historical links. Duplicate-name policy should be case-insensitive within active tags to avoid visually indistinguishable chips. The repository exposes list selectable, get by ID, create, rename/reorder, archive/restore. Phase 027 will own the final join FK because it owns `transaction_record`.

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

Tests: rename preserves ID; archive preserves retrieval; duplicate normalized active name rejected; no category dependency; ordering stable. Handoff must state whether `transaction_tag` was deferred to 027 and why.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 025.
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

## 13. Handoff to Phase 027

Phase 027 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
