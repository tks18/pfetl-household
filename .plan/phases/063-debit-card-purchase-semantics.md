# Phase 063 - Debit Card Purchase Semantics

**Target release:** `v0.4.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 062 - Debit Card Profile Model  
**Next:** Phase 064 - Debit Card Entry and Usage Experience  
**Risk:** High: financial routing  
**Schema/persistence change:** Minimal - typed payment-instrument provenance only if required

## Outcome

Define the financial meaning of spending or receiving a rebate through a debit card. A debit card changes **how the user selects the payment instrument**, not where financial truth is posted.

## Canonical routing

For an ordinary debit-card expense:

```text
selected Debit Card A
        ↓ resolve profile
Funding Account B
        ↓
CreateExpense(accountId = B, enteredAmountMinor = +X)
        ↓
EXPENSE TransactionRecord
account_delta_minor = -X
```

For a debit-card rebate/correction:

```text
selected Debit Card A
        ↓ resolve profile
Funding Account B
        ↓
CreateExpense(accountId = B, enteredAmountMinor = -X)
        ↓
EXPENSE TransactionRecord
account_delta_minor = +X
```

The debit-card Account itself receives **no financial delta**.

## Payment-instrument provenance

It is useful to remember that the expense was made with Debit Card A even though Account B owns the ledger delta. Add a narrow typed provenance relation only if the transaction model has no existing compatible seam:

```text
TransactionPaymentInstrument
  transactionId
  instrumentAccountId   // must be DEBIT_CARD for this phase
```

Prefer a relation/table over overloading `transaction_record.account_id` or introducing nullable kitchen-sink columns.

The relation is descriptive provenance. It never participates in account balance calculations.

## Application boundary

Create a resolver/use case conceptually equivalent to:

```kotlin
ResolveExpensePostingAccount(selection: AccountSelection): PostingResolution
```

Possible results:

```text
Direct(accountId)
DebitCard(instrumentAccountId, fundingAccountId)
```

The canonical `CreateExpense` service still owns sign/category/status validation. The resolver must not calculate `accountDeltaMinor`.

## Invalid routing

Block before persistence when:

- profile missing/archived;
- funding Account archived/ineligible;
- currency mismatch exists under V1 rules;
- card points to itself;
- selected instrument has unsupported behavior.

Never silently fall back to posting against the debit-card instrument itself.

## Editing semantics

When editing an existing debit-card transaction:

- keeping the same instrument preserves original posting Account unless current edit explicitly re-resolves selection;
- changing Debit Card A to Debit Card C atomically moves financial posting from A's historical funding Account to C's current valid funding Account through Phase-051 edit service;
- changing directly to a normal Account removes debit-card provenance;
- failure leaves the old posted transaction intact.

Do not use current profile linkage to reinterpret historical rows during read operations.

## Tests

Prove with exact balances:

```text
Funding account starts +10,000
Debit-card expense 1,200
=> funding raw balance +8,800
=> instrument financial balance unchanged

Debit-card rebate -200
=> funding raw balance +9,000
=> lifetime expense net = 1,000
```

Also test broken profile, relink-after-history, editing instrument, and rollback on provenance-write failure.


## Completion checklist

- [ ] Debit-card expense posts exactly once to funding Account.
- [ ] Debit-card rebate remains EXPENSE and credits funding Account.
- [ ] Instrument Account receives no financial delta.
- [ ] Historical routing is not reinterpreted after profile relink.
- [ ] Edit/change-instrument path is atomic.
- [ ] Invalid/broken profile cannot fall back silently.

## Handoff to the next phase

Phase 064 may expose debit cards in the Android editor because Phase 063 now owns the financial routing contract.
