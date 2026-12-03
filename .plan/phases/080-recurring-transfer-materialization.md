# Phase 080 - Recurring Transfer Materialization

**Target release:** `v0.5.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 079  
**Next:** Phase 081 - Repeat Schedule Editor and Future Preview  
**Risk:** Very High  
**Runtime behavior change:** Automatic transfer occurrences create one canonical TransferPair  
**Schema/persistence change:** Adds one-to-one automation provenance to transfer aggregate

## 1. Outcome

Materialize `AutomationIntent.Transfer` through the existing TransferService while preserving the one logical occurrence -> one TransferPair invariant.

## 2. Aggregate invariant

One automation occurrence produces:

```text
AutomationOccurrence
        -> TransferPairId
             -> TRANSFER_OUT transaction
             -> TRANSFER_IN transaction
```

There is never one occurrence per leg.

The occurrence stores `materialized_transfer_pair_id`; transaction-level automation provenance may exist for tracing but uniqueness is owned by occurrence -> pair.

## 3. Same-currency transfer

Build the existing `CreateTransferCommand` with:
- source account;
- destination account;
- positive source amount;
- due date as financial date;
- description/tags if supported.

All validation remains in TransferService.

## 4. Cross-currency transfer

Automation may only create a cross-currency transfer if the rule contains deterministic historical facts required by Phase 035 semantics.

Do **not** look up a live FX rate at execution time unless the product explicitly defines such dynamic-rate automation in a later phase. B1 recurring transfers should store either:
- explicit source + destination amounts; or
- explicit exact rate with deterministic rounding policy;
according to the existing TransferService command.

If the stored facts are insufficient, rule creation must have been rejected in Phase 077.

## 5. Idempotency and crash recovery

Add/extend one-to-one provenance:

```text
automation_occurrence_id UNIQUE -> transfer_pair_id UNIQUE
```

On retry:
- query pair by occurrence provenance;
- if found, verify source/destination/date facts;
- mark occurrence MATERIALIZED;
- never call createTransfer again.

Failure injection must cover crash after both legs commit but before occurrence ack.

## 6. Transfer fee

Do not automatically synthesize transfer fees from a recurring transfer unless the automation intent explicitly includes a fee and the existing transfer fee service supports atomic linkage.

If fee automation is not already part of `CreateTransferCommand`, defer it rather than creating a third hidden write path.

Document the B1 choice in the phase implementation.

## 7. Required tests

```text
same_currency_occurrence_creates_one_pair_two_legs
cross_currency_occurrence_preserves_explicit_exchange_fact
source_equals_destination_rejected_before_write
retry_returns_existing_pair
crash_after_pair_commit_before_ack_no_duplicate_pair
broken_source_or_destination_reference_writes_nothing
pair_date_equals_occurrence_due_date
account_balances_match_manual_transfer_equivalent
```

## 8. Manual proof

Seed recurring transfer due today. Run materializer twice. Inspect DB:
- one occurrence;
- one TransferPair;
- two physical legs;
- balances moved once.

## 9. Non-goals

No transfer scheduling UI, WorkManager, live FX provider or batch future transaction creation.

## 10. Completion checklist

- [ ] One occurrence maps to one pair.
- [ ] TransferService remains the only financial writer.
- [ ] Cross-currency facts are deterministic.
- [ ] Retry/crash recovery is duplicate-safe.
- [ ] Balance equivalence to manual transfer is tested.

## 11. Commit

`feat(automation): materialize recurring transfers safely`

## 12. Handoff to Phase 081

All automation intent kinds can now materialize through canonical services. Phase 081 may expose rule creation/editing and preview, but preview must remain non-financial and never pre-create transactions.
