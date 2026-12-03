# Phase 053 - Credit Card Profile and Account Contract

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 052  
**Next:** Phase 054  
**Risk:** Medium  
**Runtime behavior change:** Credit-card accounts become a typed supported behavior  
**Schema/persistence change:** Yes - `credit_card_profile`

## 1. Outcome

Introduce `CreditCardProfile` as the canonical card-specific extension of an existing `Account`. A credit card remains an Account classified as a liability; billing day, payment day, payment account and auto-pay configuration live in a separate profile rather than bloating the base account row.

## 2. Why this phase exists here

Phase 052 certified ordinary transaction entry. Card work may now extend Account behavior without changing the transaction editor architecture. The Money Manager source stores `CARD_DAY_FIN`, `CARD_DAY_PAY`, `IS_CARD_AUTO_PAY` and `cardAssetUid` on `ASSETS`; those fields are forensic evidence for behavior, not a schema to copy.

## 3. Inherited state

Phases 018-023 provide account groups, Account identity, liability classification, lifecycle and balance calculation. Phases 027-032 provide EXPENSE transactions. No card-specific canonical table or service exists yet.

## 4. Target state

```text
Account(kind = CREDIT_CARD, classification = LIABILITY)
        1 : 0..1
CreditCardProfile
  accountId
  statementClosingDay
  paymentDueDay
  paymentAccountId?
  autoPayEnabled
```

`CreditCardProfile` exists only for CREDIT_CARD accounts. It does not own balance, purchases or settlements.

## 5. Files and symbols in scope

### Create
- `shared/.../account/domain/CreditCardProfile.kt`
- `shared/.../account/application/port/CreditCardProfileRepository.kt`
- `shared/.../account/data/SqlDelightCreditCardProfileRepository.kt`
- `shared/src/commonMain/sqldelight/.../CreditCardProfile.sq`
- focused common/database tests

### Modify
- Account behavior vocabulary from Phase 020 only as needed to make `CREDIT_CARD` explicit
- composition roots

### Explicitly do not modify
- `transaction_record` sign semantics
- settlement/transfer services
- analytics recognition
- installment tables
- transaction editor UI

## 6. Detailed design

### Profile invariants
- `account_id` is both PK and FK to Account. One card account has at most one profile.
- referenced Account must have CREDIT_CARD behavior and LIABILITY classification. Enforce in application validation; use DB constraints where SQLite can express them safely.
- `statementClosingDay` and `paymentDueDay` are day-of-month policies, not concrete dates. Accept 1..31. Later billing-cycle logic defines short-month behavior.
- `paymentAccountId` is optional initially, must not equal the card account, and must reference an active account when configured.
- `autoPayEnabled=true` requires a payment account.
- deleting/archiving the payment account must not silently orphan an enabled auto-pay profile.

### Persistence
Suggested columns: `account_id TEXT PRIMARY KEY`, `statement_closing_day INTEGER NOT NULL`, `payment_due_day INTEGER NOT NULL`, `payment_account_id TEXT NULL`, `auto_pay_enabled INTEGER NOT NULL DEFAULT 0`, timestamps/version if already standard. Add indexes only for actual lookup paths.

### Source separation
Do not persist Money Manager names such as `CARD_DAY_FIN` or `cardAssetUid`. Those belong only to the future migration adapter.

## 7. Implementation sequence

1. Add card profile domain type and validation.
2. Add SQLDelight table/queries and migration.
3. Implement repository CRUD/read-by-account.
4. Wire repository in Android composition root; Windows remains read-only.
5. Add account-archive/payment-account integrity checks at the narrowest existing application seam.
6. Run migration equivalence and repository tests.

## 8. Required tests and proof

- profile accepted for CREDIT_CARD liability account; rejected for cash/bank/debit accounts;
- days 1 and 31 accepted, 0/32 rejected;
- auto-pay without payment account rejected;
- payment account == card account rejected;
- repository round-trip exact;
- migrated schema equals fresh schema;
- existing ordinary account and transaction tests remain green.

## 9. Non-goals / do not pull forward

Do not compute statements, create card purchases, create settlements, implement auto-pay execution, add installment behavior, or build card UI.

## 10. Completion checklist

- [ ] `CreditCardProfile` is separate from base Account.
- [ ] Card/liability compatibility is enforced.
- [ ] Billing/payment policy fields are validated.
- [ ] Payment-account/auto-pay invariants are tested.
- [ ] Migration and repository tests pass.
- [ ] No transaction or analytics semantics changed.

## 11. Handoff to Phase 054

Phase 054 may assume a persisted, typed credit-card profile exists with closing-day and due-day policy, but no concrete billing-cycle dates are yet computed.
