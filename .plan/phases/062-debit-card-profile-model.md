# Phase 062 - Debit Card Profile Model

**Target release:** `v0.4.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 061 - Card Settlement Editing and Edge Cases  
**Next:** Phase 063 - Debit Card Purchase Semantics  
**Risk:** Medium: account-role modeling  
**Schema/persistence change:** Yes - debit-card profile relation

## Outcome

Introduce an explicit debit-card instrument profile without creating a second balance-bearing ledger account. At phase end Household can answer which funding Account a debit card represents, while all financial balance remains on that funding Account.

## Source evidence and boundary

Money Manager exposes `cardAssetUid` and account/card configuration in `ASSETS`. Treat those fields as migration evidence only. They do not define canonical identity or accounting behavior.

The canonical discriminator is already available from Phase 020:

```text
Account.behavior = DEBIT_CARD
```

A debit-card Account is therefore a selectable payment instrument. Its linked funding Account remains the ledger owner.

## Target contracts

```kotlin
@JvmInline value class DebitCardProfileId(val value: String)

data class DebitCardProfile(
    val id: DebitCardProfileId,
    val debitCardAccountId: AccountId,
    val fundingAccountId: AccountId,
    val lifecycle: LifecycleState,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

Initial invariants:

```text
debitCardAccountId != fundingAccountId
DebitCard Account.behavior == DEBIT_CARD
DebitCard Account.classification == ASSET
funding Account is financially active
funding Account.behavior != DEBIT_CARD unless a later explicit chained-instrument design is approved
funding currency == debit-card display currency in V1
one active profile per debit-card Account
```

Do not infer a debit-card profile from account names, groups or source columns at runtime.

## Persistence

Create a dedicated SQLDelight table conceptually equivalent to:

```sql
CREATE TABLE debit_card_profile (
    profile_id TEXT PRIMARY KEY,
    debit_card_account_id TEXT NOT NULL UNIQUE,
    funding_account_id TEXT NOT NULL,
    lifecycle TEXT NOT NULL,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (debit_card_account_id) REFERENCES account(account_id),
    FOREIGN KEY (funding_account_id) REFERENCES account(account_id),
    CHECK (debit_card_account_id <> funding_account_id)
);
```

Use project adapters/types rather than copying SQL literally if repository conventions differ.

Required queries:

```text
findByDebitCardAccountId
findActiveByDebitCardAccountId
listActiveProfiles
insert
updateFundingAccount
setLifecycle
```

## Application services

Define focused operations such as:

```text
CreateDebitCardProfile
ChangeDebitCardFundingAccount
ArchiveDebitCardProfile
GetDebitCardProfile
```

Changing the funding account changes only **future debit-card routing**. It must not move or rewrite historical transactions that were posted to the previous funding account.

## Account lifecycle interactions

- Archiving the debit-card Account prevents new debit-card selection.
- Archiving the funding Account makes the profile unusable for new spending until relinked.
- Historical transactions remain queryable against the original funding Account.
- Do not cascade-delete a profile merely because an Account becomes hidden from selectors.

## Files/symbols in scope

### Create
- debit-card profile domain contract
- repository port + SQLDelight adapter/table/queries
- application services above
- tests for compatibility/lifecycle constraints

### Modify
- Account validation only where needed to enforce the Phase-020 behavior matrix
- composition root bindings

### Do not modify
- Account raw-balance formula
- Expense sign policy
- credit-card profile/statement tables
- TransactionKind
- transfer persistence

## Tests

Required unit/integration tests include:

1. valid ASSET + DEBIT_CARD profile linked to active funding Account;
2. self-link rejected;
3. credit-card Account rejected as debit-card instrument;
4. currency mismatch rejected in V1;
5. second active profile for same card rejected;
6. archived funding Account blocks new usage but not historical reads;
7. relinking changes future routing only;
8. migration/source mapping may preserve `cardAssetUid` as provenance without making it canonical identity.


## Completion checklist

- [ ] Debit-card profile has its own stable typed ID.
- [ ] Debit-card instrument is not treated as an independent ledger balance.
- [ ] Funding Account ownership and currency constraints are enforced.
- [ ] Relinking cannot rewrite posted history.
- [ ] DB uniqueness and FK behavior are tested.
- [ ] No source-field/name heuristic determines canonical debit-card behavior.

## Handoff to the next phase

Phase 063 inherits an explicit debit-card -> funding-account relationship and may define purchase routing without inventing persistence or balance semantics.
