# Phase 022 - Opening Balance Persistence and Semantics

**Target release:** `v0.2.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 021 - Account Visibility, Include-in-Totals and Historical Lifecycle  
**Next:** Phase 023 - Account Balance Engine  
**Risk:** Critical  
**Runtime behavior change:** Introduces the first persisted financial ledger records through opening balances  
**Schema/persistence change:** Yes - adds the initial canonical `transaction_record` skeleton

## 1. Outcome

Introduce `OPENING_BALANCE` as a first-class ledger event, not mutable Account metadata.

This phase establishes the minimum TransactionRecord identity/date/account/currency/delta skeleton that later income, expense and transfer phases extend.

It must represent the confirmed Money Manager rule:

> `DO_TYPE = 7` is opening balance and is **not income, expense or transfer**.

## 2. Evidence anchor

The inspected backup contains:

```text
49 rows with DO_TYPE = 7
```

`INOUTCOME` stores them as transaction-like rows with Account and Money fields. PFETL Household follows the transaction-like historical model, while using its own canonical schema/sign semantics.

No migration occurs in this phase.

## 3. Canonical ledger coordinate inherited from Phase 020

Every TransactionRecord stores:

```text
account_delta_minor
```

meaning:

> signed change in the owner's economic position for that account.

For opening balance, the stored delta is the account's **canonical raw book position at the start date**.

Examples:

```text
Asset account starts with ₹10,000 owned:
  account_delta_minor = +1_000_000

Liability account starts with ₹5,000 owed:
  account_delta_minor = -500_000
  signed outstanding projection later = +500_000
```

This is the authoritative internal sign contract.

## 4. Command semantics

No Android UI exists yet. Therefore avoid user-facing ambiguity by making the application command explicit:

```kotlin
data class SetOpeningBalanceCommand(
    val accountId: AccountId,
    val financialDate: LocalDate,
    val rawBookBalance: MoneyAmount,
)
```

`rawBookBalance` is already in canonical ledger sign.

Do **not** name this field `amountOwed` or `displayBalance`.

Future UI for LIABILITY accounts may accept a positive “amount owed” and convert it to negative raw balance before calling this service. That adapter belongs to the future Account UI phase, not here.

## 5. Initial TransactionRecord contract

```kotlin
@JvmInline
value class TransactionId(val value: String)

enum class TransactionKind {
    OPENING_BALANCE,
}

data class TransactionRecord(
    val id: TransactionId,
    val kind: TransactionKind,
    val financialDate: LocalDate,
    val occurredAt: LocalDateTime?,
    val accountId: AccountId,
    val currencyId: CurrencyId,
    val enteredMinorUnits: Long,
    val accountDeltaMinor: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

If the repository already established a more precise event-time type, follow that convention. `financialDate` remains the authoritative household date for balance/as-of semantics.

For OPENING_BALANCE:

```text
enteredMinorUnits = rawBookBalance.minorUnits
accountDeltaMinor = rawBookBalance.minorUnits
```

Do not infer sign from classification during persistence. The caller supplies canonical raw sign.

## 6. SQLDelight schema

Create the table shaped for later extension without adding speculative columns:

```sql
CREATE TABLE transaction_record (
    transaction_id TEXT NOT NULL PRIMARY KEY,
    kind TEXT NOT NULL CHECK(kind IN ('OPENING_BALANCE')),
    financial_date TEXT NOT NULL,
    occurred_at_epoch_ms INTEGER,
    account_id TEXT NOT NULL REFERENCES account(account_id) ON DELETE RESTRICT,
    currency_id TEXT NOT NULL REFERENCES currency(currency_id) ON DELETE RESTRICT,
    entered_minor_units INTEGER NOT NULL,
    account_delta_minor INTEGER NOT NULL,
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL
);
```

Later migrations will expand the `kind` constraint or table strategy. Do not pre-add category, transfer, tags, memo, payee, automation or card columns unless SQLDelight migration mechanics absolutely require a stable nullable column now; if so, document the exception explicitly.

## 7. One-opening-balance invariant

B1 policy:

> At most one OPENING_BALANCE transaction per Account.

Prefer DB enforcement:

```sql
CREATE UNIQUE INDEX ... ON transaction_record(account_id)
WHERE kind = 'OPENING_BALANCE';
```

If SQLDelight/SQLite target compatibility prevents a partial unique index, enforce in one database transaction with a tested query/constraint strategy. Application-only “check then insert” without atomic protection is insufficient.

## 8. Account eligibility

Creation requires:

```text
Account exists
Account.lifecycle == ACTIVE
Money currency == Account.currency
```

`visibleInSelectors` and `includeInTotals` do **not** determine financial eligibility.

Therefore an ACTIVE hidden account can receive an opening balance through explicit application call even though routine UI selectors may hide it later.

Archived Account rejects creation/edit through ordinary mutation service.

## 9. Edit semantics

Provide:

```text
SetOpeningBalance(account without one) -> create
EditOpeningBalance(existing transactionId/accountId) -> update value/date
```

Edit preserves `TransactionId`.

Do not implement edit as delete + insert.

Currency remains Account currency and cannot change.

## 10. Zero opening balance

Choose one explicit policy and freeze it. Recommended:

> Permit zero opening balance only if the user intentionally records one; absence of opening balance and zero opening balance are distinguishable states.

Reason: migration/provenance may need to preserve explicit source evidence even when amount is zero.

Tests must distinguish:

```text
no opening row
opening row with zero delta
```

## 11. Query contract

```text
selectTransactionById(id)
selectOpeningBalanceByAccount(accountId)
insertOpeningBalance(...)
updateOpeningBalancePreservingId(...)
```

Do not create broad transaction-list/search APIs yet.

## 12. Application transaction boundary

`SetOpeningBalance` must perform eligibility + existing-row check + insert atomically enough to prevent duplicate opening rows.

IDs/timestamps come from injected `IdGenerator`/Clock.

Do not let SQL repository generate random identity implicitly.

## 13. Files and symbols in scope

### Create

- TransactionId/TransactionKind/minimal TransactionRecord;
- TransactionRepository port limited to current needs;
- SQLDelight TransactionRecord schema/queries;
- migration;
- Set/EditOpeningBalance application service;
- pure/application/persistence tests.

### Modify

- composition roots;
- Account read port if eligibility lookup needs lifecycle/classification;
- migration test harness.

### Explicitly do not modify

- category tables;
- income/expense/transfer services;
- balance cache/table;
- account UI;
- Money Manager migration importer;
- analytics.

## 14. Implementation sequence

1. Freeze opening-balance sign examples as pure tests first.
2. Define minimal TransactionRecord/Kind/Id.
3. Add SQL schema/FKs/unique opening constraint/index.
4. Add migration + fresh/latest parity.
5. Implement focused repository queries.
6. Implement SetOpeningBalance with Account/currency/lifecycle validation.
7. Implement identity-preserving EditOpeningBalance.
8. Add zero-vs-absent tests.
9. Add opening-balance classification exclusion predicates/tests for future reuse without creating analytics APIs.
10. Run integrity/migration verification.

## 15. Required tests

```text
asset_positive_opening_stores_positive_delta
asset_negative_opening_supported_as_overdraft_position
liability_amount_owed_5000_is_representable_as_raw_minus_5000
liability_raw_minus_5000_not_sign_flipped_on_write
zero_opening_distinct_from_absent
currency_mismatch_rejected
archived_account_rejected
hidden_active_account_allowed_by_explicit_service
second_opening_balance_rejected_atomically
edit_preserves_transaction_id
edit_preserves_account_currency
opening_balance_kind_not_income_expense_transfer
account_fk_restricts_delete
currency_fk_restricts_delete
fresh_schema_matches_migrated_schema
```

## 16. Manual proof

Synthetic only:

1. create ASSET Account and set `+10000` raw minor units;
2. create LIABILITY Account and set `-5000` raw minor units;
3. inspect rows and prove no classification-based sign rewrite occurred;
4. edit liability opening to `-4500` and prove TransactionId unchanged;
5. attempt second opening row and observe DB/application rejection;
6. archive Account and prove row remains readable.

## 17. Non-goals

No account balance aggregation yet, transaction entry UI, category, income/expense, transfer, card settlement, migration, total/net-worth aggregation or opening-balance display UX.

## 18. Completion checklist

- [ ] Opening balance is ledger data, never an Account balance column.
- [ ] Canonical raw sign follows Phase-020 economic-position convention.
- [ ] Liability debt is representable as negative raw balance.
- [ ] At most one opening row per Account is atomically enforced.
- [ ] Edit preserves TransactionId.
- [ ] Zero and absent opening states are distinguishable.
- [ ] Archived history is preserved.
- [ ] Opening balance cannot classify as income/expense/transfer.
- [ ] Migration/FK tests pass.

## 19. Commit boundary

```text
feat(transactions): persist canonical opening-balance ledger records
```

## 20. Handoff to Phase 023

Phase 023 may assume Accounts have zero or one opening ledger record whose `account_delta_minor` already uses canonical sign. It must derive balances by summing deltas and must implement liability/outstanding projections without rewriting stored signs.
