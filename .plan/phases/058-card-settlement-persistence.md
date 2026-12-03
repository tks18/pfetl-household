# Phase 058 - Card Settlement Persistence

**Target release:** `v0.4.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 057 - Credit Card Purchase Presentation  
**Next:** Phase 059 - Manual Card Settlement Experience  
**Risk:** Very High  
**Runtime behavior change:** A payment can be explicitly recorded as settlement of a card statement  
**Schema/persistence change:** Yes - add card-settlement provenance linked to canonical `TransferPair`

## 1. Outcome

Persist card settlement as **provenance around the existing transfer aggregate**, never as a new financial transaction kind.

A manual/automatic card payment is:

```text
payment Account
    TRANSFER_OUT  -amount

card liability Account
    TRANSFER_IN   +amount
```

plus an explicit durable link stating that this `TransferPair` applies to a specific `CardStatementKey`.

## 2. Why explicit provenance is required

The source backup contains transfers into and out of credit-card accounts for multiple purposes. Therefore:

```text
TRANSFER_IN to card
```

is not sufficient evidence that the transfer is a bill settlement.

PFETL must never infer settlement from direction/description/amount/date alone in production logic.

## 3. Settlement identity

```kotlin
@JvmInline
value class CardSettlementId(val value: String)

data class CardSettlement(
    val settlementId: CardSettlementId,
    val statementKey: CardStatementKey,
    val transferPairId: TransferPairId,
    val status: CardSettlementStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
)

enum class CardSettlementStatus {
    ACTIVE,
    VOIDED,
}
```

The statement key is deterministic, but the settlement itself has stable identity because multiple payments may apply to one statement.

## 4. Persistence shape

Conceptually:

```sql
CREATE TABLE card_settlement (
    settlement_id TEXT PRIMARY KEY NOT NULL,
    card_profile_id TEXT NOT NULL,
    statement_closing_date TEXT NOT NULL,
    transfer_pair_id TEXT NOT NULL UNIQUE,
    status TEXT NOT NULL,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY(card_profile_id) REFERENCES credit_card_profile(profile_id),
    FOREIGN KEY(transfer_pair_id) REFERENCES transfer_pair(transfer_pair_id)
);
```

Do not persist statement balance/payable snapshots here.

## 5. Create settlement command

```kotlin
data class CreateCardSettlementCommand(
    val statementKey: CardStatementKey,
    val paymentAccountId: AccountId,
    val cardAmount: MoneyAmount,
    val paymentAmount: MoneyAmount,
    val exchangeRateFact: ExchangeRateFact? = null,
    val financialDate: LocalDate,
)
```

For same-currency cards, `paymentAmount == cardAmount`.

For cross-currency settlement, use Phase 035 transfer exchange-fact rules. Never fetch or guess a rate inside settlement service.

## 6. Validation

Before creating:

- profile exists;
- statement key is valid for profile;
- payment Account exists and is not the card Account;
- payment Account can participate in transfer;
- card Account is `LIABILITY + CREDIT_CARD`;
- amounts are positive magnitudes;
- financial date is strictly after statement close for settlement against that closed statement;
- currency/rate facts satisfy canonical TransferService rules.

B1 allows partial and multiple settlements.

Do not require settlement amount to equal remaining due.

## 7. Transaction boundary

Creation must be atomic from user perspective:

```text
create canonical TransferPair
+ persist CardSettlement link
```

A crash/failure must not leave an unlinked duplicate transfer on retry.

Preferred implementation uses one database transaction if the service/repositories share the same SQLDelight DB boundary.

If architectural layering prevents one transaction, introduce deterministic idempotency/provenance before shipping rather than relying on “unlikely failure”.

## 8. Transfer direction

For same-currency settlement magnitude 4000:

```text
payment Account TRANSFER_OUT
entered +4000
delta -4000

card Account TRANSFER_IN
entered +4000
delta +4000
```

Card raw balance becomes less negative, so outstanding decreases by 4000 automatically.

No liability-specific sign special case is allowed.

## 9. Statement payable interaction

After active settlement creation:

```text
remainingStatementDue
= statementBalanceAtClose
- SUM(card-side settlement deltas after close)
```

The statement-close value remains unchanged.

## 10. Multiple settlements and overpayment

Permit:

```text
statement 10000
payment 3000
payment 7000
```

and even deliberate overpayment if canonical transfer validation permits it:

```text
statement 10000
payment 12000
remaining -2000 credit
```

Do not silently cap transfer amount to current due.

UI may warn before overpayment later.

## 11. Cross-currency settlement

The card-side amount is the amount that reduces card liability and statement due.

The payment-account amount may differ.

Persist exchange provenance on the TransferPair using Phase 035, not on the card settlement link.

The settlement link answers **why this transfer exists**, while transfer facts answer **how amounts convert**.

## 12. Repository/application API

Create:

```text
CardSettlementRepository
CreateCardSettlementUseCase
```

Repository queries:

```text
getBySettlementId
getByTransferPairId
listForStatement
listForCard/date range
insert/updateStatus
```

No direct UI access to SQLDelight.

## 13. Idempotency

A client retry must not create multiple settlement transfers.

Use a caller/application idempotency key if the existing transfer service supports one. Otherwise add a settlement creation token whose uniqueness can be enforced at persistence boundary.

Button-disable-only duplicate prevention is insufficient.

## 14. Void semantics groundwork

Normal deletion is not hard delete.

Phase 061 owns full correction behavior, but persistence must support retaining:

```text
CardSettlement status = VOIDED
TransferPair/legs      = VOIDED
```

with identities preserved.

## 15. Files/symbols in scope

### Create

- CardSettlement domain/status/id;
- SQLDelight table + migration + queries;
- repository adapter;
- create-settlement use case;
- atomic/idempotency tests.

### Modify

- composition roots;
- Phase 056 settlement reader adapter to consume real active settlement links.

### Explicitly do not modify

- statement balance persistence (none);
- TransactionKind;
- TransferPair sign mechanics;
- recognition policy;
- card purchase persistence.

## 16. Required tests

```text
same_currency_settlement_creates_one_pair_two_legs
payment_leg_is_negative_on_payment_account
card_leg_is_positive_on_liability_account
settlement_decreases_outstanding_exactly
settlement_reduces_remaining_due_not_statement_close_balance
partial_settlement_allowed
multiple_settlements_allowed
overpayment_remains_signed_credit
non_card_destination_rejected
payment_account_equal_card_rejected
settlement_on_or_before_close_rejected
cross_currency_uses_transfer_exchange_fact
same_retry_does_not_duplicate_transfer_pair
link_and_transfer_are_atomic
```

## 17. Failure injection

Inject failure:

```text
before TransferPair write
after OUT leg
before IN leg
after TransferPair complete but before settlement link
```

The final durable state after retry must be either:

```text
no settlement aggregate
```

or:

```text
exactly one valid TransferPair
+ exactly one ACTIVE CardSettlement link
```

Never an orphan payment transfer created solely by retry ambiguity.

## 18. Manual DB proof

Create one 40% partial settlement and inspect:

- one settlement row;
- one TransferPair;
- exactly two transfer legs;
- stable identities;
- card delta positive;
- payment delta negative;
- statement remaining due reduced by card-side amount.

## 19. Non-goals

No settlement UI, auto settlement, settlement editing, statement reassignment, payment reminders or minimum due.

## 20. Completion checklist

- [ ] Settlement is provenance around canonical TransferPair.
- [ ] Settlement is never inferred from arbitrary card transfers.
- [ ] Statement key and TransferPair are durably linked.
- [ ] Partial/multiple settlement is supported.
- [ ] Cross-currency settlement delegates conversion to Transfer mechanics.
- [ ] Retry cannot duplicate the financial transfer.
- [ ] Statement-close balance is never persisted/mutated by settlement.
- [ ] Void-capable lifecycle exists for Phase 061.

## 21. Handoff to Phase 059

Phase 059 may expose explicit manual settlement actions using this use case and must show exact due/outstanding effects without creating a second payment path.
