# Phase 095 - Total Summary Experience

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 094 - Total Summary Query Foundation  
**Next:** Phase 096 - Search Query Engine  
**Risk:** Medium  

## 1. Outcome

Build the Total surface over Phase 094 with date-range selection, per-currency totals, basic category/account breakdowns, and safe drill-through.

## 2. UX

Provide:
- All time / bounded date range selector;
- income, expense, net summary cards;
- simple ranked category totals;
- simple account flow totals;
- explicit mixed-currency presentation.

No charts are required in M5.

## 3. Drill-through

Selecting a category/account total opens a ledger/search-style result list using a typed filter/query spec, not by passing a precomputed list of TransactionIds from the UI.

The resulting rows preserve canonical `LedgerItemId` and detail routing.

## 4. Labels

Never label account flow totals as account balances. Never label net cashflow as net worth. Financial names must match the actual query.

## 5. State/actions

ViewModel state includes range preset/custom range, summary, loading/error, and drill-through effect. Range changes use generation/cancellation so late All-Time results cannot overwrite a newer custom range.

## 6. Files/symbols in scope

Create Total route/screen/ViewModel, summary cards, breakdown lists, range sheet, previews/goldens/UI tests. Modify navigation to open Search/filter results from drill-through seeds.

## 7. Implementation sequence

1. Render per-currency summary cards.
2. Add date-range state and stale-result protection.
3. Add category/account lists.
4. Add typed drill-through effects.
5. Add mixed-currency/empty/error states.
6. Verify labels against financial meaning.

## 8. Non-goals

No charts, saved reports, export, AI insights, net-worth card, or analytical narrative.

## 9. Required tests

- UI totals exactly equal Phase-094 model;
- changing date range cancels stale aggregate result;
- category drill-through result set reconciles to category total;
- account drill-through result set reconciles to account flow total;
- mixed currency cannot render one fake grand total;
- empty range has explicit zero/empty state.

## 10. Manual acceptance

Compare All Time, one calendar year, and one custom range against trusted SQL/reference fixture. Drill into at least one income category, expense category, and account.

## 11. Completion checklist

- [ ] Total screen is descriptive, not analytical.
- [ ] Drill-through is typed and identity-safe.
- [ ] Labels match financial meaning.
- [ ] Mixed currencies remain explicit.

## 12. Handoff

Phase 096 introduces indexed transaction search. Search must return the same logical ledger identities as Daily/Monthly drill-through.
