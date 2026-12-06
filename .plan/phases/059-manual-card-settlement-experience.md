# Phase 059 - Manual Card Settlement Experience

**Target release:** `v0.4.0`
**Expected effort:** 3-4 focused hours
**Previous:** Phase 058 - Card Settlement Persistence
**Next:** Phase 060 - Automatic Card Settlement Rule
**Risk:** Medium
**Runtime behavior change:** Android can explicitly settle a closed card statement
**Schema/persistence change:** None

## 1. Outcome

Add the Android flow for reviewing a closed statement and creating a manual settlement through the Phase 058 use case. The UX must make the distinction between statement due, current outstanding and pending-cycle activity obvious before the user commits money movement.

## 2. Entry points

Provide settlement action from the card account/statement surface when:

- a closed statement exists;
- remaining statement due is positive or the user explicitly chooses to make an additional payment;
- at least one eligible payment Account exists.

Do not hide historical statements merely because remaining due is zero.

## 3. Settlement sheet/screen state

Suggested state:

```kotlin
data class ManualSettlementUiState(
    val statementKey: CardStatementKey,
    val statementBalance: MoneyDisplay,
    val alreadySettled: MoneyDisplay,
    val remainingDue: MoneyDisplay,
    val currentOutstanding: MoneyDisplay,
    val paymentAccountOptions: List<AccountPickerItem>,
    val selectedPaymentAccountId: AccountId?,
    val cardAmountInput: MoneyInputState,
    val paymentAmountInput: MoneyInputState,
    val exchangeRateInput: ExchangeRateInputState?,
    val financialDate: LocalDate,
    val isSubmitting: Boolean,
    val validation: SettlementValidationState,
)
```

UI state is presentation only. Canonical validation remains in the application service.

## 4. Default values

Default selected payment Account to the profile's configured `defaultPaymentAccountId` only if it is currently eligible.

If unavailable:

- leave selection empty;
- explain why the configured default cannot be used;
- never silently pick another account.

Default settlement amount to positive remaining due when remaining due > 0.

If remaining due <= 0, default to empty/zero and require deliberate user entry.

## 5. Exact amount semantics

Same-currency settlement shows one amount field.

Cross-currency settlement must expose both:

```text
amount reducing card liability
amount leaving payment account
```

plus exact exchange-rate provenance according to Phase 035.

Do not show one ambiguous “amount” and infer the other silently.

## 6. Review before commit

Before save, summarize:

```text
From: Payment Account
To:   Credit Card
Card statement: closing date
Payment date
Card-side amount
Payment-account amount
FX/rate if applicable
Projected remaining due after payment
Projected current outstanding after payment
```

Projection is informational. Final values must reload from persisted truth after save.

## 7. Overpayment UX

If entered card amount exceeds positive remaining due:

- allow the operation if application validation permits it;
- show an explicit overpayment/credit warning;
- require deliberate confirmation;
- do not clamp the amount.

## 8. Save path

```text
ManualSettlementScreen
→ CreateCardSettlementUseCase
→ TransferService + CardSettlementRepository
→ success
→ reload statement/outstanding read model
```

Do not call TransferService directly from ViewModel.

## 9. Duplicate-submit behavior

Rapid repeated taps must converge to at most one settlement aggregate for the same user submission token.

The ViewModel may disable the button, but persistence/application idempotency remains authoritative.

## 10. Success behavior

After success:

- close or transition the settlement editor;
- refresh statement/current balance;
- show resulting settlement in statement activity/history;
- preserve the created `CardSettlementId`/TransferPair identity for detail navigation.

Do not optimistically mutate balances as if persisted before the use case returns success.

## 11. Failure behavior

On validation failure:

- keep all user-entered fields;
- show field/global error;
- do not create partial financial state.

On transient DB failure:

- preserve draft;
- allow retry using the same submission/idempotency token when appropriate.

Never fallback to zero due/outstanding because a read failed.

## 12. Historical statement browsing

A statement with settlements should show:

```text
statement balance
settlement rows with date/account/amount
remaining due
```

Tapping settlement opens detail/correction affordances reserved for Phase 061.

## 13. Accessibility

TalkBack strings must distinguish:

```text
Statement balance
Already paid
Remaining due
Current outstanding
```

Do not use color alone to distinguish owed vs credit.

Large font must not truncate account/amount semantics.

## 14. Files/symbols in scope

### Create/modify

- manual settlement route/screen/view model;
- card statement settlement action;
- payment-account picker integration;
- settlement history presentation;
- UI tests/goldens.

### Explicitly do not modify

- settlement persistence math;
- billing cycle engine;
- transaction sign policy;
- auto settlement;
- generic transfer editor.

## Debug demo acceptance

Seed a card profile, funding account, a closed statement with an amount due, and pending-cycle activity through the owning services. In PFETL Demo, compare the displayed balances, settle the statement, and reopen it to see the recorded settlement. Reset the demo to repeat the walkthrough.

## 15. Required tests

```text
remaining_due_prefills_amount
eligible_default_payment_account_prefills
ineligible_default_is_not_silently_replaced
overpayment_shows_confirmation
same_currency_save_uses_one_exact_amount
cross_currency_requires_both_amounts_and_rate_fact
rapid_double_submit_creates_one_settlement
failure_preserves_draft
success_reloads_persisted_statement
credit_statement_does_not_auto_prefill_negative_payment
```

## 16. Physical-device journey

1. create card purchases yielding a closed statement;
2. open statement;
3. start settlement;
4. make partial payment;
5. verify statement due reduces and current outstanding reduces;
6. make second payment;
7. verify both settlements are visible;
8. attempt overpayment and verify warning;
9. rotate/process-recreate before save and confirm draft restoration behavior;
10. use TalkBack and 200% font.

## 17. Non-goals

No background auto payment, settlement editing, reminders, payment scheduling, minimum due, bank connectivity or statement export.

## 18. Completion checklist

- [ ] Manual settlement always uses the Phase 058 use case.
- [ ] UI distinguishes statement due from current outstanding.
- [ ] Default payment account never silently retargets.
- [ ] Partial and multiple payments work.
- [ ] Overpayment is explicit rather than clamped.
- [ ] Duplicate submit is safe.
- [ ] Accessibility and failure-state preservation are covered.

## 19. Handoff to Phase 060

Phase 060 may automate the same settlement use case under an explicit rule. It must never introduce a second financial-payment implementation.
