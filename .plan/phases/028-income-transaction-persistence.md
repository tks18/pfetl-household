# Phase 028 — Income Transaction Persistence

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 027  
**Next:** Phase 029  
**Risk:** Medium  

## 1. Outcome

Implement the first canonical user-created transaction persistence path: create/read/update/archive income records atomically in `household.db`, with balance impact derived from Phase 027 rather than recomputed ad hoc.

## 2. Why this phase follows Phase 027

Phase 027 freezes TransactionRecord/sign/category rules. No Android income editor exists yet.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Income is DO_TYPE 0 in the source, but this phase implements the canonical `INCOME` behavior, not source-code compatibility.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Create an application service/use case that accepts a validated command, resolves account/category, derives delta through TransactionPolicy, generates ID/time through injected foundations, and persists one row. Repository owns SQL translation only. A successful income immediately appears in account balance queries because Phase 023 sums account deltas.

## 5. Files and symbols in scope

CREATE:
- transaction application command/use case/service for income creation
- `TransactionRepository.kt`
- `SqlDelightTransactionRepository.kt`
- `Transaction.sq`
- schema migration for final transaction_record if Phase 022 used a temporary seam
- income persistence tests

MODIFY:
- composition root
- balance query tests
- transaction_tag FK if deferred from Phase 026

DO NOT MODIFY:
- Android entry UI
- expense persistence
- transfers/cards/automation

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

SQL constraints should protect stable ID, known kind, non-null account/date/currency, and safe lifecycle. Category FK uses RESTRICT. Store exact integer amounts. Application transaction validates account exists/active for new posting, category exists/selectable and kind INCOME, account currency matches, amount > 0. Archive/delete policy must preserve financial history; B1 should prefer archival/soft lifecycle for posted records rather than physical deletion until the later editing/deletion phases define semantics.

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

Tests: create income changes balance by exact amount; wrong category kind rejected with no row; archived account cannot receive new income; currency mismatch rejected; duplicate transaction ID rejected; failure before commit leaves no row; get/list maps back to domain exactly; transaction tag join remains empty by default; migration tests. Manual DB proof with synthetic account/category and balance before/after.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 027.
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

## 13. Handoff to Phase 029

Phase 029 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
