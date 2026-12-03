# Phase 168 - Windows Transactions, Search and Calendar

**Target release:** `v0.14.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 167 - Premium Windows Navigation and Layout Shell  
**Next:** Phase 169 - Windows Accounts Workspace  
**Risk:** Cross-surface identity/parity  
**Release result:** Windows provides fast read-only Daily/Monthly/Calendar/Search transaction exploration with the same identities and financial semantics as Android M5.

## 1. Outcome
Populate the desktop Transactions workspace using existing canonical read/query contracts rather than desktop-specific SQL/business rules.

Required surfaces:

```text
Daily
Monthly
Calendar
Search
Transaction / Transfer detail
```

## 2. Reuse M5 authority
Preserve exactly:

- Phase 085 logical `LedgerItemId`;
- deterministic keyset ordering;
- transfer collapse to `TransferPairId`;
- Phase 088 Calendar aggregates;
- Phase 092 Monthly query semantics;
- Phase 096 Search query grammar/index behavior;
- Phase 097 typed compound filters;
- Phase 049 detail identity.

Windows does not fork these rules.

## 3. Desktop Transactions layout
Wide layout may use:

```text
filter/date/search controls
──────────────────────────
ledger/search list | detail pane
```

At narrower widths, detail may replace the list with explicit Back behavior.

## 4. Daily workspace
Support:

- selected `LocalDate`;
- Previous/Next day;
- date picker;
- Today shortcut relative to Windows local date;
- grouped rows for that date;
- keyset paging if needed;
- keyboard selection.

The selected date is accounting `LocalDate`, not reinterpretation of historical timestamps in current timezone.

## 5. Daily row projection
Rows display canonical human-facing values:

```text
description/payee
Account/category
entered amount semantics
logical kind badge
currency
```

Do not display raw `account_delta_minor` as if it were always a user-entered signed amount.

## 6. Transfer row
One transfer row shows:

```text
source Account
source amount
destination Account
destination amount
cross-currency context where applicable
fee indicator
```

Identity remains `TransferPairId`.

## 7. Detail pane
Detail read model is the same canonical model as Android:

- Transaction identity/status;
- Account/category;
- description/payee;
- tags;
- financial date/time;
- transfer legs/FX/fee;
- unresolved historical category state;
- evidence count/link to Phase-171 Evidence context where available.

No Edit/Delete actions.

## 8. Monthly workspace
Selected calendar month, not Household custom financial month.

Use Phase-092 semantics and show chronological ledger browsing rather than M6 analytics.

Paging/order must match shared query contract.

## 9. Calendar aggregate
One month request returns one aggregate result set.

Do not issue one SQL query per calendar cell.

Cell semantics preserve Phase 088:

```text
income
expense net of rebates
transfers excluded from household income/expense
opening balances excluded
fees included as expense
```

Multi-currency values remain separated unless an already-certified conversion context is explicitly available.

## 10. Calendar interaction
Selecting a day opens the same logical ledger identities as Daily.

Cross-surface invariant:

```text
Calendar drill-down LedgerItemId
=
Daily LedgerItemId
```

## 11. Search
Desktop search uses Phase-096 indexed engine.

Searchable fields remain:

```text
description
payee
Account label
Category label
tags
transfer counterpart
```

No raw text-to-SQL path.

## 12. Compound filters
Expose desktop-friendly controls for:

- date range;
- kinds;
- Accounts;
- Categories;
- Tags;
- currency-qualified amount range.

Filter state is typed and translated to the existing search contract.

## 13. Search result identity
Opening a Search result resolves the exact same detail identity as Daily/Monthly/Calendar.

For transfers:

```text
one search result
→ TransferPairId
```

not two physical-leg results unless the user is in an Account-scoped view where account movement semantics explicitly differ.

## 14. Keyset paging
Do not introduce desktop `OFFSET` paging for deep history.

Preserve deterministic cursor fields from M5.

Desktop list virtualization must request additional pages without re-sorting financial identity in UI code.

## 15. Stale request handling
Rapidly changing:

- date;
- month;
- search text;
- filters;

must reject stale query results.

Use request generation/cancellation semantics similar to Android, adapted for desktop coroutines.

## 16. Keyboard workflow
Support:

```text
Ctrl+F       focus search
Enter        open selected result/detail
Up/Down      navigate list
PageUp/Down  move list efficiently
Esc          return/clear transient detail/filter dialog
```

Do not require mouse for core browsing.

## 17. Large-history performance
Test at least the M5 large-history corpus scale.

Measure:

- cold first page;
- next page;
- sustained scroll;
- Calendar month query;
- common search;
- rare search;
- compound search.

No main UI-thread database work.

## 18. Error behavior
A query failure:

- does not close the snapshot session automatically;
- keeps last stable selection where safe;
- offers retry;
- sanitizes raw database path/error messages.

Database-integrity/session-fatal failures route to snapshot/session error handling.

## 19. Empty states
Differentiate:

```text
no transactions on date
no search matches
filter excludes all results
snapshot has no history
```

Do not show generic `No data` everywhere.

## 20. Accessibility
Rows expose semantic descriptions including:

```text
kind
amount + currency
label
Account/category context
```

Color is never the only income/expense discriminator.

At 200% Windows scaling, list/detail remains usable.

## 21. Expected blast radius

```text
desktopApp/.../feature/transactions/
desktopApp/.../feature/search/
desktopApp/.../feature/calendar/
desktopApp/.../component/
```

Shared query code should only change if a genuine missing read contract is discovered and must remain platform-neutral.

## 22. Automated tests
At minimum:

1. Daily IDs match M5 oracle;
2. Monthly IDs match Daily for same events;
3. Calendar drill-down IDs match Daily;
4. Search IDs match detail identity;
5. transfer appears once globally;
6. rebate reduces Expense aggregates;
7. opening balance excluded from Calendar income/expense;
8. multi-currency Calendar never silently adds currencies;
9. keyset paging has no duplicates/gaps;
10. stale query responses are rejected;
11. compound filters match shared oracle;
12. no mutation service is required;
13. keyboard navigation works;
14. 50k+ history performance fixture remains responsive.

## 23. Manual QA
Open a representative snapshot and browse:

- busy Daily date;
- empty date;
- month boundary;
- cross-currency transfer;
- rebate;
- Calendar day drill-down;
- common/rare searches;
- Account/category/tag filters;
- keyboard-only detail navigation.

Compare sampled identities/totals with Android/shared test oracle.

## 24. Non-goals
Do not add:

- editing;
- saved search mutation;
- bulk actions;
- new financial analytics;
- Daily Note editing;
- Android UI reuse.

## 25. Completion checklist
- [ ] Daily/Monthly/Calendar/Search are implemented.
- [ ] All surfaces use canonical shared identities.
- [ ] Transfers collapse correctly in global ledger.
- [ ] Search uses indexed typed query engine.
- [ ] Keyset paging remains deterministic.
- [ ] Keyboard/mouse/accessibility work.
- [ ] Large-history checks pass.
- [ ] No mutation path exists.
- [ ] Repository is green and committable.

## 26. Handoff to Phase 169
Phase 169 may now implement Account-centric views, where transfer movement is intentionally account-relative rather than global-ledger collapsed semantics.
