# Phase 027 — Canonical Transaction Sign and Validation Model

**Target release:** development milestone release per `.plan/README.md`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 026  
**Next:** Phase 028  
**Risk:** Medium  

## 1. Outcome

Freeze the canonical transaction vocabulary and sign rules before any income/expense row is persisted. This phase is the semantic contract that all later transaction, transfer, opening-balance, card and migration phases must consume.

## 2. Why this phase follows Phase 026

Accounts, currencies, exact money, category trees and tags exist. Opening balance already uses a minimal ledger record from Phase 022; this phase reconciles that seam into the final canonical transaction contract without changing opening-balance financial behavior.

The previous phase handoff is the inherited-state authority. If the repository contradicts it, stop and reconcile the plan before inventing a parallel design.

## 3. Evidence and current anchors

Money Manager physically distinguishes DO_TYPE 0 income, 1 expense, 3/4 transfer legs and 7 opening balance. Household must preserve the financial meanings but not copy numeric source codes into the domain.

Private Money Manager values are archaeology evidence only. Do not copy real names, amounts or transaction text into fixtures, screenshots or logs.

## 4. Target state

Define `TransactionKind = INCOME | EXPENSE | TRANSFER_OUT | TRANSFER_IN | OPENING_BALANCE`. Canonical `TransactionRecord` separates `enteredAmountMinor` from signed `accountDeltaMinor`. For B1: income entered amount must be positive and delta positive; ordinary expense entered amount positive and delta negative; negative expense rebate is introduced deliberately in Phase 031; transfer rules arrive in 033; opening balance may be signed and delta equals entered amount. Category requirements are kind-specific: income requires INCOME category, expense requires EXPENSE category, transfer/opening balance do not require fake categories.

## 5. Files and symbols in scope

CREATE/MODIFY:
- `feature/transactions/domain/TransactionKind.kt`
- `TransactionRecord.kt`
- `TransactionPolicy.kt` or narrowly named validator/calculator
- transaction IDs in foundation if not already present
- reconcile Phase-022 opening-balance seam
- common tests

DO NOT MODIFY:
- income/expense SQL creation queries
- transaction entry UI
- transfer pair model
- card/installment behavior

Use the exact repository paths established by earlier phases. If an approved rename exists, extend the equivalent seam and record it in the handoff; do not create a second architecture.

## 6. Detailed design and implementation contract

Conceptual record fields: transactionId, kind, financialDate, optional local time, accountId, enteredAmountMinor, accountDeltaMinor, currency, optional categoryId, optional memo/description placeholders already authorized by README, createdAt/updatedAt, lifecycle/provenance fields as needed. Currency must match account currency for ordinary income/expense in B1. Financial date is authoritative and timezone changes must not move it.

Implement pure policy functions that validate kind/category/account/currency and derive expected delta. Persistence must later reject a record whose stored delta disagrees with policy. Avoid a mutable transaction object whose kind can be changed arbitrarily after persistence; editing kind should be a controlled application operation later.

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

Tests form a truth table for every currently supported kind: income +100 -> +100 delta; expense +100 -> -100; opening +100 -> +100; opening -50 -> -50; income with expense category rejected; expense with income category rejected; transfer category absent; zero amount policy explicitly decided (reject normal income/expense); currency mismatch rejected. Phase 031 will add the negative-expense row to this truth table.

All fixtures are synthetic. Run `verifyFast`; run migration/visual gates when this phase changes those surfaces.

## 10. Compatibility and non-goals

- Preserve every invariant established through Phase 026.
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

## 13. Handoff to Phase 028

Phase 028 may assume the Outcome and Target State above are implemented and verified, and nothing listed as a non-goal has been pulled forward. The handoff should record any approved path rename or architecture amendment; otherwise the next phase reads the repository directly.
