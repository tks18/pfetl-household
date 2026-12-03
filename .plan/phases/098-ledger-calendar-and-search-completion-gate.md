# Phase 098 - Ledger, Calendar and Search Completion Gate

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 097 - Search and Compound Filter Experience  
**Next:** Phase 099 - Stats Period and Metric Read Model  
**Risk:** High  

## 1. Outcome

Certify M5 as one coherent read/navigation subsystem before Household Analytics begins. Phase 098 proves Daily, Calendar, Daily Notes, Monthly, Total, and Search agree on canonical identity and financial inclusion while remaining performant on realistic history.

Target milestone: `v0.6.0`.

## 2. Certification fixture

Create one deterministic synthetic corpus containing at least:
- 50k+ physical transaction rows across multiple years;
- dense and sparse days;
- same-timestamp rows;
- opening balances;
- income;
- ordinary expense;
- negative expense rebates;
- same-currency and cross-currency transfers;
- transfer fee;
- credit-card purchases and partial settlements;
- debit-card-routed purchases;
- installment materializations;
- automation materializations;
- archived account/category/tag references;
- unresolved historical category provenance;
- multiple currencies;
- Daily Notes on representative dates;
- searchable common and rare text.

The generator is test/benchmark support only.

## 3. Identity equation

For every sampled event:
```text
Daily LedgerItemId
= Monthly LedgerItemId
= Calendar day drill-down LedgerItemId
= Search result LedgerItemId
= Total drill-through LedgerItemId
= Transaction Detail identity
```

For a transfer, all of those equal one `TransferPairId` while detail still resolves both physical leg IDs.

## 4. Financial reconciliation

For every sampled date/month/range and currency:
```text
SUM Daily income        = Calendar income
SUM Daily expense       = Calendar expense
Monthly complete totals = Calendar month totals
Total-range totals      = trusted reference aggregation
```

Rules must prove:
- rebate reduces expense;
- opening balance excluded from income/expense;
- transfer excluded from income/expense;
- fee expense included;
- card settlement excluded;
- installment/automation rows follow canonical kind once.

## 5. Daily navigation gate

Test rapid previous/next swipe, date picker, leap day, year boundary, process recreation, and stale-query cancellation. No row from date A may appear under date B after asynchronous races.

## 6. Calendar gate

Prove one bounded month aggregate query, correct weekday grid, month navigation race safety, mixed-currency honesty, and day drill-down reconciliation.

## 7. Daily Notes gate

Prove one note per LocalDate, update identity, clear behavior, dirty-back protection, no effect on any financial aggregate, and bounded month note-presence lookup. Transaction search must not accidentally return Daily Note text.

## 8. Monthly gate

Traverse every page of a transaction-heavy month and prove no duplicate/skip. Union of Daily identities across the month must equal Monthly identity set.

## 9. Total gate

For All Time and multiple custom ranges prove:
- totals from complete SQL aggregation, never loaded-page rows;
- category/account drill-through reconciles exactly;
- account flow is not mislabeled balance;
- no fake cross-currency grand total;
- no M6 chart/trend logic was introduced.

## 10. Search gate

Prove:
- incremental index == full rebuild result set;
- text, structured, and compound filters;
- query injection safety;
- transfer pair appears once;
- deterministic ranking tie-break;
- stale queries cannot replace new results;
- keyset traversal no duplicate/skip.

## 11. Performance/query-plan gate

Benchmark at minimum:
- cold first Daily page;
- Daily next page;
- sustained Daily fling;
- Calendar month aggregate/switch;
- Monthly first/next page;
- Total All-Time aggregate;
- common text search;
- rare text search;
- compound search;
- transaction write + search-index maintenance.

Use `EXPLAIN QUERY PLAN` for critical SQLDelight queries. No vanity nanosecond SLA. Require bounded indexed work, no main-thread DB access, smooth target-device interaction, and recorded baselines with regression headroom.

## 12. Failure/race injection

Inject:
- late Daily page after date switch;
- late Calendar result after month switch;
- late Monthly page after month switch;
- late Total result after range change;
- late Search result after new query;
- search-index update failure;
- Daily Note save failure.

Required outcome: old valid state or explicit error/retry, never mismatched screen context or corrupted financial truth.

## 13. Accessibility/visual gate

On representative physical Android device(s):
- light/dark themes;
- TalkBack;
- 200% font;
- reduced motion;
- Daily/Calendar/Monthly/Total/Search screenshot goldens;
- semantic amount/type labels independent of color.

## 14. Database integrity gate

Prove:
- foreign keys clean;
- one Daily Note per date;
- search index has no orphan logical references;
- VOIDED transactions excluded consistently;
- transfer projection does not duplicate legs;
- no derived balance/summary cache became authoritative.

## 15. Release gate

M5 passes only when:
```text
one canonical ledger truth
+ one logical identity vocabulary
+ consistent financial inclusion
+ bounded indexed read queries
+ stable navigation
+ accessible Android surfaces
```

all hold simultaneously.

Do not mark Phase 098 complete with waived mandatory identity/reconciliation gates.

## 16. Completion checklist

- [ ] Cross-surface identity equation passes.
- [ ] Daily/Calendar/Monthly/Total financial reconciliation passes.
- [ ] Daily Notes are financially inert.
- [ ] Search rebuild/incremental equivalence passes.
- [ ] Large-history paging has no duplicate/skip.
- [ ] Query plans and target-device performance are recorded.
- [ ] Accessibility/visual gates pass.
- [ ] Failure/race injection converges safely.
- [ ] `v0.6.0` release ledger may be marked complete.

## 17. Handoff to Phase 099

Phase 099 may introduce Stats Period and Metric read models for M6 analytics. It may reuse canonical transaction inclusion/query primitives, but it must not derive analytics by scraping Daily/Monthly/Total UI read models. M6 gets explicit aggregate methodology over canonical financial truth.
