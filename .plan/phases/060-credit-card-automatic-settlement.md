# Phase 060 - Credit Card Automatic Settlement

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 059  
**Next:** Phase 061  
**Risk:** High  
**Runtime behavior change:** Eligible card statements can be settled automatically on due date  
**Schema/persistence change:** Minimal execution/idempotence state if required

## 1. Outcome

Implement card auto-pay orchestration for profiles with `autoPayEnabled`, using Android persistent scheduling and the same settlement service as manual payment.

## 2. Why this phase exists here

The source model contains an auto-pay concept. Household should support it only after manual settlement is proven, so background execution cannot become a second accounting engine.

## 3. Inherited state

Phase 053 stores auto-pay/payment account configuration; Phase 058 provides idempotent settlement; Phase 059 proves manual UX. WorkManager infrastructure is available from Android foundations but recurring transaction automation has not yet been generalized.

## 4. Target state

On/after a statement due date, Android can identify an unpaid eligible statement and invoke the canonical settlement service exactly once. Missed execution after reboot/offline state retries safely.

## 5. Files and symbols in scope

### Create
- card auto-pay worker/orchestrator
- scheduling adapter around WorkManager
- execution result/status model sufficient for UI later
- tests with fake clock/scheduler

### Modify
- profile service to reschedule when auto-pay config changes
- Android composition root

### Do not modify
- settlement accounting
- generic recurring transaction engine
- Google Drive/backup workers

## 6. Detailed design

### Scheduling
WorkManager timing is inexact; treat due date as eligibility boundary, not a guaranteed minute. Worker checks authoritative DB state when it runs.

### Idempotence
The settlement service/database uniqueness remains the final guard. Worker retries must be safe. Never mark success before settlement commit.

### Preconditions
Skip/refuse with explicit status when payment account is missing/archived, statement already paid, no amount due, or required account currency behavior unsupported. Do not silently choose another account.

### Security/background
Auto-pay is an explicitly enabled financial automation. It must not require foreground biometric interaction once configured; configuration changes later may require app authentication in the security milestone.

## 7. Implementation sequence

1. Define eligibility evaluator.
2. Implement worker calling canonical settlement service.
3. Schedule/cancel on profile changes.
4. Add fake-clock tests for due/not-due/already-paid.
5. Add retry/idempotence tests.
6. Test reboot/reschedule behavior where practical.

## 8. Required tests and proof

- worker before due date performs no write;
- due unpaid statement settles once;
- retry after success creates nothing;
- transient failure retries;
- archived payment account produces actionable failure, no fallback;
- disabling auto-pay cancels future scheduling without changing prior settlements.

## 9. Non-goals / do not pull forward

Do not build generic recurrence, notifications beyond minimal actionable status, card interest/fees, or exact-time alarm infrastructure.

## 10. Completion checklist

- [ ] Auto-pay reuses manual settlement service.
- [ ] Due-date eligibility is deterministic.
- [ ] Retries are idempotent.
- [ ] Missing/invalid payment account never causes guessed behavior.
- [ ] Schedule updates follow profile changes.
- [ ] Manual settlement remains fully usable.

## 11. Handoff to Phase 061

Phase 061 may certify the entire ordinary credit-card subsystem and must stop if any balance/recognition/payment invariant fails.
