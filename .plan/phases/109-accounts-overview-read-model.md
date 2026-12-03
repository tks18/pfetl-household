# Phase 109 - Accounts Overview Read Model

**Target release:** `v0.8.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 108 - Analytics Experience and Accessibility Gate  
**Next:** Phase 110 - Accounts Overview Experience  
**Risk:** High - first account-centric aggregate surface  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Create the canonical read-side model for the Accounts workspace. The overview must answer, from already-certified account and ledger truth:

```text
What Accounts exist and how are they grouped?
What is each balance-bearing Account worth right now?
How much asset position and liability outstanding is included in overview totals?
What is the signed net position per currency?
Which rows are instruments rather than independent balances?
```

The overview is a projection, not a stored balance system. It must never add an `account.balance` column, card-specific shadow balance, or UI-owned total.

## 2. Inherited authority

The phase consumes without reinterpretation:

- Phase 018 AccountGroup identity/order; groups are organization only, never accounting classification;
- Phase 019 Account identity/currency;
- Phase 020 `AccountClassification`, `AccountBehavior`, raw-balance sign language;
- Phase 021 `ACTIVE/ARCHIVED`, `visibleInSelectors`, `includeInTotals` independence;
- Phase 023 `AccountPosition` and batch balance queries;
- Phase 053-061 credit-card profile/outstanding/payable semantics;
- Phase 062-064 debit-card instrument/funding-account semantics;
- Phase 017 exact FX facts, while **not** inventing a main/base currency preference before Phase 134.

## 3. Source/workflow evidence

The inspected Money Manager corpus shows an Accounts top-level surface with:

- asset, liability and total headers;
- configured AccountGroup sections;
- Account rows under each group;
- credit-card rows with both payable and outstanding concepts;
- accounts denominated in more than one currency;
- account detail navigation from the overview.

The source backup contains 20 AccountGroup rows and 75 Account rows. `ASSETGROUP.TYPE`, account names, and source card columns remain migration evidence only. Canonical classification/behavior comes from Household's typed Account model.

## 4. Balance-bearing versus instrument rows

Define overview row role explicitly:

```kotlin
sealed interface AccountOverviewRole {
    data object BalanceBearing : AccountOverviewRole
    data class DebitCardInstrument(
        val fundingAccountId: AccountId,
    ) : AccountOverviewRole
}
```

Rules:

- `STANDARD` and `CREDIT_CARD` Accounts are balance-bearing;
- `DEBIT_CARD` Account is a selectable instrument with no independent ledger balance;
- a debit-card instrument row may show its linked funding Account label/status, but never a fabricated instrument balance;
- if a debit profile is broken/archived, return an explicit degraded instrument state rather than silently treating the card as a normal Account.

Do not infer role from AccountGroup.

## 5. Account row contract

Conceptually:

```kotlin
data class AccountOverviewRow(
    val accountId: AccountId,
    val groupId: AccountGroupId,
    val name: String,
    val currency: CurrencyCode,
    val classification: AccountClassification,
    val behavior: AccountBehavior,
    val lifecycle: LifecycleState,
    val includeInTotals: Boolean,
    val role: AccountOverviewRole,
    val rawBalance: MoneyAmount?,
    val classificationAmount: MoneyAmount?,
    val netWorthContribution: MoneyAmount?,
    val creditCardStatus: CreditCardOverviewStatus?,
)
```

For `DebitCardInstrument`, the three financial amount fields are `null`, not zero.

For a liability Account, `classificationAmount` is Phase-023 signed outstanding:

```text
raw -5_000 -> outstanding +5_000
raw +300   -> outstanding -300 credit
```

Do not absolute-value or clamp.

## 6. Credit-card summary seam

An overview credit-card row may include:

```kotlin
data class CreditCardOverviewStatus(
    val currentOutstanding: MoneyAmount,
    val remainingStatementDue: MoneyAmount?,
    val statementDueDate: LocalDate?,
)
```

These values come from Phase 056. The overview does not recompute statement membership or settlement allocation.

`remainingStatementDue` and `currentOutstanding` are different concepts and must never be collapsed into one generic `balance` field.

## 7. Group projection

Return configured AccountGroups in `sortOrder`, with child Accounts in Account `sortOrder` then stable AccountId tie-break.

```kotlin
data class AccountGroupOverview(
    val groupId: AccountGroupId,
    val name: String,
    val rows: List<AccountOverviewRow>,
    val includedTotalsByCurrency: List<GroupCurrencyTotals>,
)
```

Group is presentation organization only. A group may technically contain Accounts of different classifications/currencies. Therefore group aggregates are currency-separated and classification-aware.

`includedTotalsByCurrency` includes only balance-bearing child Accounts with `includeInTotals=true`.

An excluded Account still appears and remains individually accurate; it carries an explicit `excludedFromOverviewTotals` presentation state.

## 8. Top-level total equations

For each currency independently:

```text
assetPosition
= SUM(rawBalance)
  for included balance-bearing ASSET Accounts

liabilityOutstanding
= SUM(-rawBalance)
  for included balance-bearing LIABILITY Accounts

netPosition
= SUM(rawBalance)
  for all included balance-bearing Accounts
```

Therefore:

```text
netPosition = assetPosition - liabilityOutstanding
```

with signed liability credit naturally handled.

Do not clamp negative asset balances or liability credits.

## 9. Multi-currency boundary

Phase 134 has not yet introduced the Main/Sub-Currency Settings experience. M7 therefore must **not** silently pick a main currency or use the newest FX fact to fabricate one global scalar.

Return:

```kotlin
data class AccountsOverviewTotals(
    val byCurrency: List<AccountCurrencyTotals>,
)
```

UI may show a single hero trio when exactly one included currency is present. With multiple included currencies it must show currency-separated totals or a clearly labeled multi-currency state.

Later Phase 134 may add an explicit main-currency converted projection using exact dated rate facts. That is a future amendment, not hidden behavior now.

## 10. Visibility and lifecycle

- `visibleInSelectors` does not control Accounts overview visibility; it only controls selector eligibility.
- active Accounts appear by default even if hidden from selectors;
- archived Accounts are not in the default overview but remain queryable through an explicit archived-history mode/filter added by the experience if useful;
- archived Accounts remain eligible for historical account detail reads;
- `includeInTotals=false` excludes only aggregate overview totals; it does not erase the Account row or historical ledger.

## 11. Repository/query boundary

Create one account-overview repository/use case that performs bounded batch reads:

```kotlin
interface AccountsOverviewRepository {
    suspend fun loadOverview(asOf: LocalDate): AccountsOverviewReadModel
}
```

Implementation responsibilities:

1. load active group/account metadata in bounded queries;
2. fetch all relevant raw balances in one Phase-023 batch query;
3. resolve credit-card overview status in a bounded/grouped manner, not one statement query per card;
4. resolve debit-card profile links in one bounded read;
5. map Account positions once;
6. compute per-currency group/top totals with checked arithmetic.

No N+1 balance query per Account.

## 12. Index/query-plan contract

Use the existing balance indexes first. Add new indexes only with measured query-plan evidence.

On a fixture with at least 100 Accounts and 50k+ physical transaction rows, inspect:

- Account/group metadata scan;
- batch as-of balance query;
- credit-card summary lookup;
- debit-card profile lookup.

Do not cache financial balances in DataStore/Compose to make the overview faster.

## 13. Files and symbols in scope

### Create

- shared Accounts overview read models;
- overview repository/use case;
- SQLDelight read queries only if existing Phase-023 queries are insufficient;
- credit/debit overview projection mapper;
- reference-oracle/integration tests.

### Modify

- composition roots for overview repository;
- Phase-023 batch query adapter only if a bounded extension is required.

### Explicitly do not modify

- Account raw-balance formula;
- Account classification/behavior enums;
- card statement/settlement methodology;
- debit-card posting semantics;
- main-currency settings;
- Android UI/navigation (Phase 110).

## 14. Implementation sequence

1. Freeze overview row/total contracts and equations in tests.
2. Build balance-bearing versus instrument projection.
3. Add bounded metadata/balance/profile reads.
4. Add credit-card summary seam from Phase 056.
5. Aggregate groups and top totals per currency with checked arithmetic.
6. Verify `includeInTotals` and archived/selector visibility behavior.
7. Inspect query plans on large fixture.
8. Prove no UI/persistence-side balance cache is introduced.

## 15. Required tests

```text
asset_total_is_sum_of_included_asset_raw_balances
liability_total_is_sum_of_negated_included_liability_raw_balances
net_position_equals_sum_of_raw_balances
liability_credit_remains_signed
include_in_totals_false_row_remains_visible_but_not_aggregated
selector_hidden_active_account_remains_in_overview
archived_account_is_excluded_from_default_overview_but_history_readable
debit_card_instrument_has_no_balance_fields
credit_card_uses_phase056_outstanding_and_due
mixed_currencies_are_never_summed
batch_queries_do_not_scale_n_plus_one_with_account_count
```

## 16. Non-goals

No account detail UI, account editing/settings, account charts, global main-currency conversion, net-worth engine, investment valuation engine, or Windows UI.

## 17. Completion checklist

- [ ] Balance-bearing and instrument rows are distinct typed states.
- [ ] Asset/liability/net equations are frozen and currency-safe.
- [ ] `includeInTotals` has exactly one overview meaning.
- [ ] Credit-card outstanding and payable remain distinct.
- [ ] Debit cards never acquire fake balances.
- [ ] Overview data is loaded with bounded queries.
- [ ] No cross-currency scalar is fabricated.

## 18. Handoff

Phase 110 may render this model and navigate into account detail, but it cannot calculate balances, statement due, group totals, or currency conversion in Compose.
