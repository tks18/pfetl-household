# Phase 053 - Credit Card Profile Model

**Target release:** `v0.4.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 052 - Transaction Entry Experience Completion Gate  
**Next:** Phase 054 - Credit Card Billing-Cycle Engine  
**Risk:** High  
**Runtime behavior change:** Credit-card accounts become a first-class supported account behavior  
**Schema/persistence change:** Yes - add `credit_card_profile`

## 1. Outcome

Introduce `CreditCardProfile` as the only card-specific extension of an existing `Account`. A credit card remains an Account with:

```text
classification = LIABILITY
behavior       = CREDIT_CARD
```

The profile owns billing-policy and payment-configuration fields only. It does not own balance, purchases, statements, settlements, analytics or installment rows.

At phase end the system can safely persist and retrieve card configuration without changing the canonical transaction model certified by Phase 052.

## 2. Why this phase exists here

Phase 020 froze liability algebra. Phase 023 made raw account balance the sum of canonical deltas. Phases 027-052 certified ordinary EXPENSE persistence and editing. Card work must extend those foundations rather than create a second financial universe.

The Money Manager backup contains card-shaped fields on `ASSETS`, including `CARD_DAY_FIN`, `CARD_DAY_PAY`, `IS_CARD_AUTO_PAY`, `IS_TRANS_EXPENSE` and `cardAssetUid`. The latest backup contains two clearly named credit-card accounts with non-default close/payment policies:

```text
HDFC Credit Card   close 21 / due 10
ICICI Credit Card  close  2 / due 19
```

Many non-card accounts also carry default-looking `1`/`1` day values. Therefore these source columns are migration evidence, not a reliable canonical card discriminator.

## 3. Inherited authority

Phase 020:

```text
LIABILITY + CREDIT_CARD is valid
ASSET     + CREDIT_CARD is invalid

rawBalanceMinor                = SUM(account_delta_minor)
signedOutstandingMinor         = -rawBalanceMinor
netWorthContributionMinor      = rawBalanceMinor
```

Phase 021 owns account lifecycle and selector visibility.

Phase 023 owns balance queries.

Phase 052 guarantees ordinary Income/Expense/Transfer create-detail-edit flows are stable.

Do not redefine any of those contracts here.

## 4. Target domain contract

```kotlin
@JvmInline
value class CreditCardProfileId(val value: String)

data class CreditCardProfile(
    val profileId: CreditCardProfileId,
    val accountId: AccountId,
    val statementClosingDay: DayOfMonthAnchor,
    val paymentDueDay: DayOfMonthAnchor,
    val defaultPaymentAccountId: AccountId?,
    val autoSettlementEnabled: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

Use the existing injected `IdGenerator` and clock.

`CreditCardProfileId` is separate from `AccountId` even if the first persistence implementation uses a 1:1 unique account relation. This keeps profile identity explicit for later statement/settlement provenance.

### `DayOfMonthAnchor`

Validated integer 1..31. It is an anchor policy, not a concrete calendar date. Phase 054 owns normalization for February and short months.

## 5. Invariants

A persisted profile is valid only when:

- referenced Account exists;
- Account classification is `LIABILITY`;
- Account behavior is `CREDIT_CARD`;
- Account is not historically destroyed;
- one active profile exists per Account;
- closing and due anchors are 1..31;
- default payment Account, when configured, exists;
- default payment Account is not the card Account itself;
- default payment Account is eligible to fund a transfer at execution time;
- `autoSettlementEnabled=true` requires `defaultPaymentAccountId`.

Do not infer card behavior from AccountGroup name, source `ASSETGROUP.TYPE`, `CARD_DAY_FIN`, or the presence of a linked source account.

## 6. Persistence contract

Create a dedicated SQLDelight table conceptually equivalent to:

```sql
CREATE TABLE credit_card_profile (
    profile_id TEXT PRIMARY KEY NOT NULL,
    account_id TEXT NOT NULL UNIQUE,
    statement_closing_day INTEGER NOT NULL,
    payment_due_day INTEGER NOT NULL,
    default_payment_account_id TEXT,
    auto_settlement_enabled INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY(account_id) REFERENCES account(account_id),
    FOREIGN KEY(default_payment_account_id) REFERENCES account(account_id),
    CHECK(statement_closing_day BETWEEN 1 AND 31),
    CHECK(payment_due_day BETWEEN 1 AND 31),
    CHECK(default_payment_account_id IS NULL OR default_payment_account_id <> account_id)
);
```

Names must follow the repository's actual SQLDelight conventions at implementation time.

Do not add card columns to `account`.

## 7. Repository and application boundaries

Create a narrow repository port supporting:

```text
getByProfileId
getByAccountId
listProfiles
insert
updateConfiguration
```

Normal UI/application code must use a `CreditCardProfileService` / use-case boundary to validate cross-aggregate Account rules before persistence.

Do not expose raw SQLDelight generated types above the data layer.

## 8. Account conversion policy

This phase may support attaching a card profile only when the Account is already `LIABILITY + CREDIT_CARD`.

Do not silently convert:

```text
ASSET + STANDARD
→ LIABILITY + CREDIT_CARD
```

inside profile creation.

If a future migration needs to correct a wrongly classified imported account, that is an explicit migration/correction workflow, not ordinary Settings UI behavior.

## 9. Payment-account lifecycle behavior

If the configured default payment Account is later archived or made ineligible:

- keep the stored reference for historical/configuration visibility;
- auto settlement must become ineligible;
- do not silently redirect to another account;
- manual settlement must require the user to select an eligible account.

Do not null historical configuration merely because the linked account becomes archived.

## 10. Source migration seam

The future Money Manager importer may map:

```text
CARD_DAY_FIN     -> statementClosingDay
CARD_DAY_PAY     -> paymentDueDay
cardAssetUid     -> candidate defaultPaymentAccountId
IS_CARD_AUTO_PAY -> candidate autoSettlementEnabled
```

but only after independently establishing that the source Account maps to canonical `LIABILITY + CREDIT_CARD`.

Source numeric/string values remain migration provenance; they are not copied as canonical enums.

## 11. Files/symbols in scope

### Create

- card domain profile/value types under the existing account/card domain package;
- profile repository port;
- SQLDelight schema/queries and data adapter;
- create/update profile application service;
- focused repository/domain tests.

### Modify

- composition roots to wire the profile repository/service;
- Account configuration surface only if needed to attach/edit the profile after the underlying Account is already typed as a card.

### Explicitly do not modify

- canonical `TransactionKind`;
- transaction sign policy;
- `account_delta_minor` derivation;
- Account balance engine;
- transfer persistence;
- category/tag model;
- statement/payable calculations;
- analytics recognition;
- installment model.

## 12. Implementation sequence

1. Add `DayOfMonthAnchor` validation.
2. Add `CreditCardProfileId` and `CreditCardProfile`.
3. Add SQLDelight schema + migration.
4. Add repository adapter and round-trip tests.
5. Add service validation against Account classification/behavior.
6. Add default payment-account validation.
7. Add configuration edit path using the service.
8. Verify fresh schema and migrated schema are equivalent.
9. Re-run all Account/transaction foundation tests.

## 13. Required tests

Domain/service tests:

```text
liability_credit_card_accepts_profile
asset_credit_card_is_rejected
standard_liability_cannot_receive_card_profile_without_explicit_conversion
closing_day_1_and_31_are_valid
closing_day_0_and_32_are_rejected
due_day_1_and_31_are_valid
auto_settlement_requires_default_payment_account
payment_account_cannot_equal_card_account
one_profile_per_card_account
archived_payment_account_makes_auto_settlement_ineligible_without_retargeting
```

Persistence tests:

```text
profile_round_trip_is_exact
profile_account_unique_constraint_holds
fresh_and_migrated_schema_match
foreign_keys_are_enabled
profile_delete_is_not_used_to_delete_financial_history
```

## 14. Manual proof

On a development build:

1. create/prepare one `LIABILITY + CREDIT_CARD` account;
2. attach close day 31 and due day 10;
3. select a different payment account;
4. persist and relaunch;
5. verify exact values return;
6. archive the payment account;
7. verify profile remains visible but auto settlement is marked unavailable rather than redirected.

## 15. Non-goals

No billing-cycle dates, statement calculations, purchases, settlement creation, auto-pay worker, card-specific analytics or installment logic.

## 16. Completion checklist

- [ ] Credit-card identity is `Account.behavior == CREDIT_CARD`, never inferred from source fields.
- [ ] Card Account classification is always `LIABILITY`.
- [ ] Card configuration lives outside the base Account row.
- [ ] One Account has at most one active card profile.
- [ ] Day anchors are validated but not yet resolved into dates.
- [ ] Auto settlement requires an explicit payment account.
- [ ] Linked account lifecycle cannot trigger silent retargeting.
- [ ] Existing transaction/balance semantics remain unchanged.
- [ ] Migration and repository tests are green.

## 17. Handoff to Phase 054

Phase 054 may assume a validated persisted profile exists and must turn its day-of-month anchors into deterministic statement windows and due dates without changing persistence or ledger truth.
