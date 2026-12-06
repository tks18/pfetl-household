# Phase 085 - Daily Ledger Read Model

**Target release:** `v0.6.0`
**Expected effort:** 2-4 focused hours
**Previous:** Phase 084 - Periods, Budgets and Automation Completion Gate
**Next:** Phase 086 - Daily Ledger Experience
**Risk:** High

## 1. Outcome

Create the canonical read-side contract for one-day transaction browsing. This phase owns logical ledger identity, deterministic ordering, keyset pagination, transfer collapsing, historical-label projection, and the SQLDelight query boundary used by the Daily experience and reused by later M5 surfaces.

The read model is not another accounting layer. Every displayed amount and identity comes from canonical transaction, transfer, account, category, tag, card, installment, and automation facts already certified through Phase 084.

## 2. Inherited authority

The following are frozen before this phase:
- `account_delta_minor` semantics from Batch 03 v2;
- `TransactionKind`, `POSTED/VOIDED`, signed expense/rebate semantics from Batch 04 v2;
- `TransferPairId` and two-leg transfer persistence from Batch 05;
- transaction-detail identities from Batch 06 v2;
- card/installment provenance from Batches 07-08 v2;
- automation provenance from Batch 09 v2.

Daily browsing must consume those facts, not reinterpret them.

## 3. Canonical logical identity

Define:
```kotlin
sealed interface LedgerItemId {
    data class Transaction(val transactionId: TransactionId) : LedgerItemId
    data class Transfer(val transferPairId: TransferPairId) : LedgerItemId
}
```

A normal transaction produces one `Transaction` item. A transfer pair produces one logical `Transfer` item even though persistence retains two transaction legs.

## 4. Daily ledger item

Conceptually:
```kotlin
data class DailyLedgerItem(
    val id: LedgerItemId,
    val financialDate: LocalDate,
    val occurredAt: Instant?,
    val kind: LedgerDisplayKind,
    val enteredAmount: MoneyAmount,
    val foreignExchangeProvenance: TransactionExchangeFact? = null,
    val primaryAccount: AccountSummary,
    val counterpartAccount: AccountSummary?,
    val category: HistoricalCategoryLabel?,
    val description: String?,
    val payee: String?,
    val tags: List<TagLabel>,
    val badges: Set<LedgerBadge>,
    val detailRef: TransactionDetailRef,
)
```

`LedgerDisplayKind` and `LedgerBadge` are read-model vocabulary only. They do not create new financial kinds.

## 5. Transfer projection

The global Daily ledger shows a transfer once. The projection must still retain:
- `TransferPairId`;
- source and destination AccountIds;
- both physical TransactionIds;
- both account deltas;
- source and destination exact money;
- cross-currency fact reference when present;
- linked fee identity when present.

Do not discard these details merely because the row is visually compact.

## 6. Ordering and cursor

Canonical descending order:
```text
financial_date DESC,
occurred_at DESC NULLS LAST,
stable_sort_id DESC
```

`stable_sort_id` must be deterministic for both single transactions and logical transfers. Use a stable persisted identity, never list position.

Keyset cursor stores the complete final visible sort tuple. Do not use OFFSET pagination for long history.

## 7. Query contract

```kotlin
interface DailyLedgerQueryRepository {
    suspend fun page(
        date: LocalDate,
        after: DailyLedgerCursor?,
        limit: Int,
    ): DailyLedgerPage
}
```

Phase 085 supports one financial date only. Compound filters belong to Phase 097.

## 8. SQLDelight responsibilities

Create a dedicated read query rather than composing N+1 repository calls. Required properties:
- only `status = POSTED` participates;
- single transactions and logical transfers share one deterministic result contract;
- current labels are joined where resolvable;
- archived labels remain readable;
- unresolved historical category state is explicit;
- tags are fetched without per-row database queries;
- query plan is inspectable.

Candidate indexes must be justified by `EXPLAIN QUERY PLAN`, especially around `(financial_date, occurred_at, transaction_id)` and transfer-pair joins.

## 9. Display amount rules

Daily uses entered financial meaning, not raw account delta as the visible amount:
- INCOME `+100` displays income `100`;
- EXPENSE `+100` displays expense `100`;
- rebate EXPENSE `-25` displays rebate/correction `25` with explicit rebate semantics;
- cross-currency INCOME/EXPENSE displays the settled account-currency amount plus optional foreign-currency provenance (`foreignAmount` and settled `exactRate` from `transaction_exchange_fact`) without consulting mutable rate tables;
- transfer shows source/destination amounts without inventing a single mixed-currency scalar;
- opening balance is labeled opening balance, never income.

## 10. Files in scope

### Create
- Daily ledger application read models;
- query repository port;
- SQLDelight query and mapper;
- paging/cursor tests;
- representative query-plan test fixture.

### Modify
- shared composition root;
- schema migration only for measured index needs.

### Explicitly do not modify
- transaction write services;
- transfer/card/installment/automation persistence;
- transaction detail domain;
- Android UI;
- analytics formulas.

## 11. Required tests

Prove:
- one TransferPair -> one Daily item;
- physical transfer leg IDs remain recoverable;
- rebate remains EXPENSE;
- opening balance never appears as income;
- archived account/category labels render;
- unresolved historical category does not crash or remap;
- equal timestamps order deterministically;
- cursor traversal has no duplicate/skip;
- inserting a newer row between page requests does not corrupt the remaining cursor chain;
- no per-row SQL round trips.

## 12. Manual proof

Seed at least 200 mixed transactions across several dates. Traverse one busy date in pages of 25 and prove all logical IDs appear exactly once and in stable order after restart.

## 13. Completion checklist

- [ ] Daily logical identity is canonical.
- [ ] Transfers collapse only in projection.
- [ ] Keyset paging is deterministic.
- [ ] Historical labels are safe.
- [ ] Query plan is inspected.
- [ ] No financial write path changed.

## 14. Handoff

Phase 086 may render this read model. It must not reproduce joins, transfer collapsing, amount-sign interpretation, or paging logic inside Compose.
