# Phase 049 - Transaction Detail Read Model

**Target release:** `v0.3.0`
**Expected effort:** 3-4 focused hours
**Previous:** Phase 048 - Bookmarks and Template UX
**Next:** Phase 050 - Transaction Detail Screen
**Risk:** Medium-High
**Runtime behavior change:** Yes, read-side only
**Schema/persistence change:** No

## 1. Outcome

Create one canonical read model for opening any transaction from entry confirmation/history surfaces without letting Android reconstruct financial meaning from raw tables.

The read model must preserve aggregate identity and expose enough typed context for the later detail screen and editing router.

## 2. Architectural boundary

```text
household.db
   ↓ SQLDelight query / repository
application read use case
   ↓
TransactionDetail
   ↓
Android detail screen
```

Compose never joins transaction/category/account/tag tables or infers transfer/card semantics itself.

## 3. Detail identity

Use a typed target:

```kotlin
sealed interface TransactionDetailRef {
    data class Single(val transactionId: TransactionId) : TransactionDetailRef
    data class Transfer(val transferPairId: TransferPairId) : TransactionDetailRef
}
```

A transfer is one logical user operation. Opening either physical leg must resolve to the same `TransferPairId` detail identity.

Do not make the UI guess transfer pairing by looking for another row.

## 4. Read model

Conceptually:

```kotlin
data class TransactionDetail(
    val ref: TransactionDetailRef,
    val kind: TransactionDetailKind,
    val financialDate: LocalDate,
    val localTime: LocalTime?,
    val status: TransactionStatus,
    val description: String?,
    val payee: String?,
    val tags: List<TagLabel>,
    val financial: FinancialDetail,
    val provenance: DetailProvenance
)
```

Use typed sub-models rather than one bag of nullable fields.

### Income / Expense

Expose:

- TransactionId;
- settled entered amount + account currency;
- optional owned `TransactionExchangeFact` provenance (`foreignAmount`, `accountAmount`, `exactRate`, `rateDirection`, `derivation`, `roundingDeltaMinor`) when recorded in a foreign currency;
- account label/ID;
- category label/ID or explicit unresolved historical category state;
- account delta for diagnostics/detail if product wants it, but do not present raw sign confusingly to users;
- rebate/correction presentation for negative EXPENSE;
- lifecycle status.

### Transfer

Expose one aggregate projection:

- TransferPairId;
- OUT and IN TransactionIds;
- source/destination account IDs/labels;
- source/destination amount + currency;
- exact FX fact/provenance when cross-currency;
- linked fee expense if present;
- transfer-as-expense reporting policy status as policy metadata only;
- common date/time/status.

## 5. Historical-label behavior

Archived categories/accounts/tags remain renderable by their stable identities.

If imported historical category provenance is unresolved, return an explicit state such as:

```text
Historical category unavailable
source id: ... (diagnostic/provenance only)
```

Do not silently relabel it as `Other`.

## 6. Query ownership

Prefer bounded SQLDelight queries that retrieve detail in a small predictable number of calls.

Avoid:

```text
load TransactionRecord
then Compose asks repository for Account
then Category
then each Tag
then counterpart transfer leg
```

N+1 presentation queries are forbidden.

Exact implementation may use:

- one query for single transaction core + joins;
- one tag query;
- one aggregate transfer query + linked fee/tag query;

provided the query count is bounded and tested.

## 7. Read-only guarantee

The Phase-049 use case exposes no mutation method.

Opening detail must not:

- mark transaction read;
- normalize old rows;
- repair missing category;
- recompute/persist balance;
- update timestamps.

## 8. Files and symbols

### Shared/application

- `TransactionDetailRef`;
- `TransactionDetail` and typed financial sub-models;
- `GetTransactionDetail` use case/port;
- mapper from SQL/query rows.

### Data

- SQLDelight detail queries;
- repository implementation;
- query tests.

### Android

No full screen yet. Only route contract/previews if required to prove type transport.

## 9. Tests

- income detail returns exact stable IDs/labels/money;
- cross-currency income and expense preserve stored `TransactionExchangeFact` provenance (`foreignAmount`, `accountAmount`, `exactRate`) without consulting global rates;
- expense rebate is still kind EXPENSE with signed entered amount;
- unresolved historical category is explicit, not substituted;
- archived category/account renders historical label;
- transfer opened from OUT leg and IN leg resolves same TransferPairId;
- transfer detail contains both physical leg IDs;
- linked fee represented separately as EXPENSE;
- cross-currency transfer preserves stored exact amounts/rate provenance;
- VOIDED detail remains inspectable;
- fetching detail performs no write;
- query count remains bounded.

## 10. Manual database proof

Seed one income, ordinary expense, rebate, same-currency transfer, cross-currency transfer and fee. Fetch each detail and compare every identity/money field against direct SQLite rows.

## 11. Non-goals

No screen layout, editing, deletion, notes, ledger paging, monthly/calendar views or card-specific extensions not yet implemented.

## 12. Completion checklist

- [ ] One typed detail identity handles single transactions and transfer aggregates.
- [ ] Read model exposes canonical meaning without UI reconstruction.
- [ ] Historical archived/unresolved references remain explicit.
- [ ] Transfer detail is one logical aggregate with both leg IDs.
- [ ] Query count is bounded and read-only.

## 13. Handoff to Phase 050

Phase 050 may render `TransactionDetail` directly. It must not reach around the read model into repositories to fill missing presentation data.
