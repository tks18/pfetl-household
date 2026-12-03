# Phase 083 - Automation History and Attention UX

**Target release:** `v0.5.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 082  
**Next:** Phase 084 - Periods, Budgets and Automation Completion Gate  
**Risk:** Medium-High  
**Runtime behavior change:** Users can inspect automation history and resolve confirmation/failure attention  
**Schema/persistence change:** Read queries only unless explicit user-action timestamps are missing from occurrence schema

## 1. Outcome

Build the operational product surface for automation: rule status, occurrence history, pending confirmations, retryable/terminal failures and explicit approve/skip actions.

The UI is a projection of persisted occurrence state. Notification/WorkManager state is never used as truth.

## 2. Read models

Define bounded read projections:

```kotlin
data class AutomationRuleSummary(...)
data class AutomationOccurrenceRow(
    val occurrenceId: AutomationOccurrenceId,
    val ruleId: AutomationRuleId,
    val dueDate: LocalDate,
    val state: AutomationOccurrenceState,
    val attemptCount: Int,
    val materializedRef: MaterializedRef?,
    val attentionReason: AttentionReason?,
)
```

Queries:
- active/paused rules ordered by next due;
- pending confirmation occurrences;
- failed retryable/terminal occurrences;
- history for one rule with paging;
- recent automation activity.

Do not load unbounded full history.

## 3. Confirmation actions

For `PENDING_CONFIRMATION` expose:

```text
APPROVE
EDIT_AND_APPROVE
SKIP
```

Approve:
- atomically claims/materializes through existing Phase-079/080 service;
- exactly-once semantics remain.

Edit and approve:
- opens a normal transaction draft initialized from rule intent/due date;
- user edits;
- save through normal transaction service with occurrence provenance;
- occurrence becomes MATERIALIZED;
- rule itself is unchanged unless user separately edits rule.

Skip:
- transition to SKIPPED;
- no ledger transaction;
- terminal.

Dismiss/back does not skip.

## 4. Failure attention

`FAILED_RETRYABLE` row offers Retry Now if appropriate. This calls the same claim/materialize use case.

`FAILED_TERMINAL` shows actionable reason, e.g. archived account/category. Provide navigation to rule edit when possible. Do not keep retrying automatically.

Error text must avoid exposing stack traces.

## 5. Android screens

Recommended hierarchy:

```text
Automation
  Pending attention card/count
  Rules list
    Active
    Paused
  Recent activity

Rule detail
  schedule summary
  next due preview
  occurrence history
  edit / pause / archive
```

Reuse Material 3 list/cards and status chips from existing design system.

## 6. Notifications

If notification permission exists, post one notification per pending-confirmation occurrence or a grouped summary according to Android best practice.

Notification actions may include Approve/Skip only if action handling can safely call the same application use cases and preserve authentication/security requirements. If app security requires unlock before financial writes, notification tap should deep-link to the pending item rather than silently approve while locked.

Denying notification permission must not lose attention state; in-app pending list remains authoritative.

Use stable notification IDs derived from occurrence ID so retries update rather than duplicate notifications.

## 7. Security interaction

Respect PIN/biometric architecture planned/implemented elsewhere. Do not invent a bypass path for background confirmation. Automatic rules are pre-authorized by rule configuration; confirmation-required rules require the app's normal authenticated user action if security is enabled.

## 8. Required tests

Shared/application:

```text
approve_pending_materializes_once
approve_twice_returns_existing_result
skip_creates_no_transaction
edit_and_approve_uses_edited_command_but_does_not_mutate_rule
retryable_retry_success_updates_materialized
terminal_failure_cannot_retry_without_rule_change
```

Android:
- pending count/list;
- approve/skip action state;
- app locked path;
- notification permission denied;
- stable notification update;
- occurrence history paging;
- dark/light/200% font/TalkBack.

## 9. Manual acceptance

Physical device scenario:
1. create confirmation-required expense due today;
2. run reconciliation;
3. verify pending row and notification if allowed;
4. dismiss notification, prove occurrence remains pending;
5. approve in app, prove one expense;
6. create another and skip, prove zero expense;
7. break a rule reference and prove actionable terminal failure.

## 10. Non-goals

No email/SMS alerts, server notifications, AI repair suggestions or bulk approve of many financial writes in B1.

## 11. Completion checklist

- [ ] In-app persisted state is authoritative.
- [ ] Approve/edit/skip routes through canonical services.
- [ ] Notification permission is optional.
- [ ] Lock/security policy is respected.
- [ ] History is paged.
- [ ] Attention states are actionable and accessible.

## 12. Commit

`feat(android): add automation history and attention experience`

## 13. Handoff to Phase 084

All M4 capabilities now exist. Phase 084 must certify them together under custom periods, carry/override math, missed workers, retries, confirmations and exact ledger reconciliation before `v0.5.0` may be cut.
