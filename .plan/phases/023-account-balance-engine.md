# Phase 023 - Account Balance Engine

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 022  
**Next:** Phase 024 - Income Category Tree  
**Risk:** Critical  
**Runtime behavior change:** Introduces authoritative derived account-balance reads from ledger deltas  
**Schema/persistence change:** No new table expected; query/index changes allowed

## 1. Outcome

Create the first authoritative balance engine: account balance is **derived financial state**, never a mutable stored total.

At this phase only opening-balance transactions exist, but the query/service must be designed so later INCOME, EXPENSE, TRANSFER_IN and TRANSFER_OUT rows contribute through their persisted `account_delta_minor` without rewriting the engine.

## 2. Balance invariant

For an account at an optional as-of date:

```text
balance = SUM(transaction_record.account_delta_minor)
          for that account
          where financial_date <= asOf
          and record is financially active
```

The engine does not branch on transaction kind to re-derive signs. Sign semantics are established when each transaction is created. This prevents duplicated accounting logic across reports.

No `account.balance` column, cache table or trigger-maintained total in B1.

## 3. Asset/liability semantics

Raw account balance is ledger-native and does not flip sign merely because classification is LIABILITY. Classification affects higher-level assets/liabilities/net-worth presentation later.

This phase returns:

```text
AccountBalance(accountId, MoneyAmount, asOfDate?)
```

with the account's own currency. It does not sum unlike currencies.

## 4. Query design

Add SQLDelight queries for:
- current balance for one account;
- balances for a set/all accounts grouped by account ID;
- balance as of financial date;
- optional opening-balance contribution diagnostics for tests.

Add index on `(account_id, financial_date)` if query plan/expected usage justifies it. Do not add speculative indexes for categories/types not yet present.

Use SQL `COALESCE(SUM(...),0)` carefully and map to exact Long minor units. Overflow behavior must be considered: SQLite SUM may exceed Kotlin Long assumptions; tests should establish supported bounds and fail visibly rather than silently wrap in Kotlin.

## 5. Application service

Create `AccountBalanceService` / read port that:
- loads Account currency;
- executes aggregate query;
- returns exact MoneyAmount;
- offers batch balances to avoid N+1 account-overview queries later;
- has no UI formatting responsibility.

Do not create an analytics framework.

## 6. Interaction with account policies

`includeInTotals` does **not** alter an individual account's balance. It only affects future aggregate overview totals.

`visibleInSelectors` does not alter balance.

Archived accounts retain historical/current derived balance and remain queryable.

## 7. Implementation sequence

1. Write pure expectations from opening-balance records.
2. Add aggregate SQL queries and inspect generated types.
3. Implement repository/read-model mapping.
4. Implement single and batch balance service.
5. Test active/hidden/excluded/archived account behavior.
6. Add as-of-date tests.
7. Inspect query plan/index need with representative synthetic rows.
8. Run `verifyFast` and DB tests.

## 8. Tests

- account with no ledger rows => zero in account currency;
- positive/negative opening balance => exact balance;
- hidden account balance unchanged;
- includeInTotals=false account balance unchanged;
- archived account remains balance-queryable;
- as-of date before opening => zero;
- as-of date on/after opening => opening amount;
- batch query returns all requested accounts without per-account SQL loop;
- currencies remain per-account; no cross-currency sum;
- no mutable balance column exists;
- synthetic multiple ledger deltas sum exactly, preparing for later transaction kinds.

## 9. Manual proof

Using synthetic data only, create three accounts with different opening states, inspect `transaction_record`, run current and as-of balance queries, and prove the returned minor units equal direct ledger sums. Then toggle visibility/totals/archive flags and prove individual balance is unchanged.

## 10. Non-goals

No Accounts overview UI, cross-account total, net worth, currency conversion, income/expense rows, transaction list, caching or performance benchmark beyond query sanity.

## 11. Completion checklist

- [ ] Balance is derived solely from persisted account deltas.
- [ ] No mutable balance field/cache exists.
- [ ] Single + batch + as-of queries are deterministic.
- [ ] Account presentation/lifecycle flags do not corrupt individual balance.
- [ ] Exact currency/minor-unit semantics are preserved.
- [ ] Query/index behavior is understood.
- [ ] Tests and `verifyFast` pass.

## 12. Handoff to Phase 024

M1 financial foundations are complete. Phase 024 may assume exact money/rates, account groups/accounts, independent account policies, opening-balance ledger records and a generic delta-based balance engine exist. It can introduce the income category tree without redesigning any of these foundations.
