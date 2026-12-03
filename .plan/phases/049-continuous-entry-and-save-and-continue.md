# Phase 049 - Continuous Entry and Save and Continue

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 048  
**Next:** Phase 050 - Unified Income Expense Transfer Editor Shell  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Implement deliberate continuous-entry behavior (`Save & Continue`) so multiple transactions can be recorded rapidly without accidental duplicate submission or surprising field carry-over.

## 2. Product rule

`Save` persists and exits/returns according to navigation context. `Save & Continue` persists once, confirms success, then creates a **new draft** using a documented carry-forward policy.

The carry-forward policy must be explicit, conservative and kind-aware. Recommended initial behavior:
- transaction kind: keep;
- date/time: refresh to now unless user explicitly chose a historical date and product decision says retain;
- account: keep when useful;
- category: keep only if this meaningfully speeds repeated entry and is not surprising;
- amount: clear;
- description/payee/memo: clear by default;
- tags: clear by default;
- transfer destination: consider clear to avoid accidental repeated transfers.

Choose the final policy in code/tests and document it in the phase implementation. Do not make every field configurable yet.

## 3. Exactly-once save state

ViewModel must have an explicit saving state/token so rapid taps cannot create duplicates. Both Save actions route through the same financial service and differ only in post-success draft/navigation behavior.

Failure leaves the current draft intact and does not advance to a new draft.

## 4. UI

Use one primary Save action plus a clearly subordinate continuous-entry affordance consistent with Material 3. Avoid two equally loud full-width buttons if that harms hierarchy. Confirmation haptic occurs only after successful persistence.

## 5. Tests

- double-tap Save & Continue creates one transaction;
- failed save preserves exact draft;
- successful save creates fresh TransactionId/draft identity;
- carry-forward policy matches documented field matrix for income, expense and transfer;
- amount never accidentally carries if policy says clear;
- transfer source/destination carry behavior is safe;
- templates + Save & Continue compose without reusing transaction identity;
- back after successful continue exits only the new empty/dirty state according to Phase-051 policy later.

## 6. Manual proof

Record five expenses in sequence and compare interaction count/time against exiting/reopening entry each time. Then record two transfers and prove the carry-forward policy cannot accidentally repeat the first transfer with one blind tap.

## 7. Non-goals

No batch import, spreadsheet entry, voice entry, barcode/SMS automation or recurring schedule.

## 8. Completion checklist

- [ ] Save and Save & Continue share one financial write path.
- [ ] Duplicate submission is structurally prevented.
- [ ] Carry-forward policy is explicit and tested.
- [ ] Failure never destroys draft state.
- [ ] Continuous entry is measurably faster in manual QA.

## 9. Commit

`feat(android): add continuous transaction entry`

## 10. Handoff to Phase 050

Phase 050 may now unify the mature income/expense/transfer experiences behind one editor shell without merging their financial services.
