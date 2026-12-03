# Phase 106 - Account Summary Analytics

**Target release:** `v0.7.0`  
**Expected effort:** 4 focused hours  
**Previous:** Phase 105 - Budget Analytics Summary  
**Next:** Phase 107 - Upcoming Obligations Preview  
**Risk:** Medium - must stay separate from M7 account workspaces  
**Runtime behavior change:** Yes - account contribution summary appears in Statistics  
**Schema/persistence change:** Read queries only

## 1. Outcome

Add a lightweight account-dimension analytical summary answering:

```text
Which accounts carried recognized income/expense activity in this Statistics period?
How much recognized flow is attributable to each account?
```

It is deliberately **not** an account balance screen.

## 2. Boundary with M7

M7 Phases 109-117 own:

- Accounts overview balances;
- assets/liabilities totals;
- account detail shell;
- Daily/Monthly/Annual account workspaces;
- credit/debit specialized workspaces;
- account analytics drill-down.

Phase 106 must not prebuild those screens.

## 3. Read model

Use Phase-099 contributions and group the selected metric by `accountId`.

```kotlin
data class AccountAnalyticsRow(
    val accountId: AccountId,
    val accountLabel: String,
    val groupLabel: String?,
    val classification: AccountClassification,
    val amountMinor: Long,
    val shareBasisPoints: Int?,
    val transactionCount: Int,
)
```

This value means **recognized analytical activity**, not current balance.

## 4. Account attribution

- normal INCOME/EXPENSE -> transaction `accountId`;
- card expense -> credit-card Account, regardless of recognition date;
- debit-card expense -> funding Account because that is canonical ledger owner;
- installment/automation -> whatever canonical Account owns the materialized transaction;
- transfer-as-expense -> source Account where outflow occurred, while the policy-target destination remains provenance;
- transfer fee -> fee expense Account.

Do not attribute a transfer-as-expense contribution to both source and destination.

## 5. Currency

Summary is for the currently selected Statistics currency. An Account with another denomination is absent unless an eligible contribution in the selected currency exists according to canonical transaction facts.

No balance conversion occurs.

## 6. Visibility/lifecycle

Archived/hidden Accounts with historical contribution remain visible in historical analytics with an archived label/state.

`includeInTotals` from Phase 021 is an Accounts-overview policy, not permission to erase historical analytical activity unless a specific reporting policy says so. Do not reuse it blindly here.

## 7. UI

Add an Account breakdown section accessible from Statistics, for example:

```text
Accounts
HDFC Bank          ₹18,400
Cash                ₹5,200
Credit Card         ₹3,100
...
```

Group label may be secondary text. Show metric/period context prominently so the number is not mistaken for balance.

## 8. Interaction

Tapping an Account row in M6 may:

- apply a typed Account filter to the existing Search/drill-through surface; or
- navigate to a minimal account-contribution list owned by M6.

Do **not** route into an unfinished M7 workspace before Phase 109 exists.

Once M7 is implemented later, that route may be upgraded explicitly.

## 9. Percentage semantics

Share is relative to positive metric denominator where meaningful. Negative expense activity caused by rebates must remain signed; if denominator rules make share invalid, show amount without fabricated percentage.

## 10. Performance

Use one grouped account query/result, not one Stats query per Account. Test 75+ accounts and 50k+ physical transactions.

## 11. Required tests

```text
income_groups_by_canonical_account
expense_groups_by_canonical_account
debit_card_expense_attributes_to_funding_account
card_expense_attributes_to_card_account
transfer_as_expense_attributes_once_to_source
fee_attributes_to_fee_account
archived_account_history_remains_visible
row_amounts_sum_to_metric_total_when_share_domain_is_complete
no_account_balance_query_is_used
```

## 12. Accessibility

Every row says metric context + account + amount. Do not rely on asset/liability color. Archived status is textual.

## 13. Files in scope

Shared grouped account analytics query/use case; Android summary section/screen; tests/goldens.

## 14. Non-goals

No current balance, net worth, statement payable, account editing, account transaction tabs, account annual charts or M7 navigation shell.

## 15. Completion checklist

- [ ] Account rows represent analytical activity, never balance.
- [ ] Attribution rules are explicit for card/debit/transfer policy cases.
- [ ] Historical archived accounts remain explainable.
- [ ] Group query is bounded and reconciles to metric total where applicable.
- [ ] M7 scope remains untouched.

## 16. Commit

`feat(analytics): add account contribution summary`

## 17. Handoff to Phase 107

Phase 107 may add a future-looking preview, but it must remain derived from card/installment/automation intent and may not persist future ledger transactions.
