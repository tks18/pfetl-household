# Phase 027 — Canonical Transaction Sign and Validation Model

**Target release:** `v0.2.0`  
**Expected effort:** 4–5 focused hours  
**Previous:** Phase 026 — Tags and Transaction Tagging Foundation  
**Next:** Phase 028 — Income Transaction Persistence  
**Risk:** High — financial semantic freeze  
**Runtime behavior change:** Expands the opening-balance ledger skeleton into the canonical transaction contract  
**Schema/persistence change:** Yes — reconciles `transaction_record`, adds category/lifecycle seams and final indexes

## 1. Outcome

Freeze the transaction vocabulary, sign algebra, category requirements, lifecycle semantics, and persistence shape that all later income, expense, transfer, card, installment, automation, migration, ledger, budget, and analytics work must consume.

This phase is the **transaction semantic authority**.

If a later feature needs a different sign convention, that later phase is wrong unless this phase is deliberately amended.

## 2. Inherited financial algebra

Phase 020/023 already froze:

```text
rawAccountBalanceMinor
= SUM(account_delta_minor) for financially active rows
```

For liabilities:

```text
liabilityOutstandingMinor = -rawAccountBalanceMinor
netWorthContributionMinor = rawAccountBalanceMinor
```

Therefore every new TransactionKind must express its effect through `accountDeltaMinor` without special-casing the balance engine.

## 3. Source evidence

Observed source transaction vocabulary:

```text
DO_TYPE 0 -> income   (180 rows)
DO_TYPE 1 -> expense  (804 rows)
DO_TYPE 3 -> transfer out leg  (161 rows)
DO_TYPE 4 -> transfer in leg   (161 rows)
DO_TYPE 7 -> opening balance   (49 rows)
```

Source numeric codes are migration provenance only. They never enter the canonical enum.

Resolved classification evidence:

```text
income rows resolve to income categories
expense rows resolve to expense categories
```

## 4. Canonical vocabulary

```kotlin
enum class TransactionKind {
    INCOME,
    EXPENSE,
    TRANSFER_OUT,
    TRANSFER_IN,
    OPENING_BALANCE,
}

enum class TransactionStatus {
    POSTED,
    VOIDED,
}
```

Do **not** add:

```text
REFUND
REBATE
CARD_PURCHASE
CARD_PAYMENT
INSTALLMENT
AUTOMATED
```

Those are semantics/provenance around existing canonical financial kinds.

## 5. Canonical TransactionRecord

Evolve the Phase-022 skeleton toward:

```kotlin
data class TransactionRecord(
    val id: TransactionId,
    val kind: TransactionKind,
    val status: TransactionStatus,
    val financialDate: LocalDate,
    val occurredAt: LocalDateTime?,
    val accountId: AccountId,
    val currency: CurrencyCode,
    val categoryId: CategoryId?,
    val enteredAmountMinor: Long,
    val accountDeltaMinor: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
    val voidedAt: Instant?,
)
```

Names may adapt to repository convention, but the semantic fields must remain distinct.

### `enteredAmountMinor`

User/business amount in the transaction's financial meaning.

### `accountDeltaMinor`

Signed effect on the owning Account raw ledger balance.

Never derive display sign later by guessing from account classification.

## 6. Sign matrix

The canonical matrix is:

| Kind | Entered amount | Account delta | Category |
|---|---:|---:|---|
| INCOME | non-zero signed | `entered` | required INCOME |
| EXPENSE | `> 0` ordinary | `-entered` | required EXPENSE |
| EXPENSE | `< 0` rebate/correction | `-entered` = positive | required EXPENSE |
| TRANSFER_OUT | `> 0` | `-entered` | none |
| TRANSFER_IN | `> 0` | `+entered` | none |
| OPENING_BALANCE | signed | `entered` | none |

Zero is invalid for every user-created financial transaction in B1. Phase 022 may keep an explicit zero opening row for migration/provenance if already frozen there; normal creation UI should not create meaningless zero movement unless that phase's contract explicitly allows it.


### Signed income correction

Fresh M14 archaeology found legitimate Money Manager `DO_TYPE=0` rows with negative amounts representing income-side deductions/corrections. Canonical INCOME therefore accepts any non-zero signed entered amount:

```text
INCOME +100 -> delta +100
INCOME  -25 -> delta  -25
```

The Category remains `CategoryKind.INCOME`; do not translate a negative source INCOME into EXPENSE merely to satisfy UI assumptions. Analytics sums signed INCOME contributions. Normal positive income and negative income correction are two signs of the same financial kind, just as normal EXPENSE and rebate are signed variants of EXPENSE.

### Checked negation

`-Long.MIN_VALUE` overflows. Every `-entered` rule must use checked arithmetic and reject values that cannot be represented.

## 7. Asset/liability examples

The same EXPENSE rule works for both classifications.

### Asset purchase

```text
Cash account raw balance   +10,000
Expense entered             +1,000
account delta               -1,000
new raw balance              9,000
```

### Liability/card purchase later

```text
Card raw balance                  0
Expense entered              +5,000
account delta                -5,000
raw balance                  -5,000
outstanding                   5,000
```

No card-specific balance formula is needed.

### Expense rebate later

```text
Expense entered              -500
account delta                 +500
```

For an asset account that increases cash; for a card liability it reduces amount owed. The classification does not alter the delta formula.

## 8. Category validation

Application/domain rules:

```text
INCOME  -> category required and kind = INCOME
EXPENSE -> category required and kind = EXPENSE
TRANSFER_OUT -> category must be absent
TRANSFER_IN  -> category must be absent
OPENING_BALANCE -> category must be absent
```

### Physical schema seam for historical migration

`category_id` should remain physically nullable.

Why: the supplied source already contains 49 historical category references that do not resolve today. User-created INCOME/EXPENSE must be strict, but later migration must be able to preserve unresolved source provenance without fabricating fake canonical categories.

Do not weaken normal application validation merely because the physical column is nullable.

## 9. Transaction lifecycle

Introduce explicit non-destructive lifecycle:

```text
POSTED -> financially active
VOIDED -> historically retained, excluded from balances/analytics unless explicitly requested
```

No ordinary hard-delete application use case.

Void transition must retain:

- TransactionId;
- original kind;
- original account/category;
- amounts;
- financial date;
- created timestamp.

Phase 023 balance queries must be modified in this phase to include only `POSTED` rows.

## 10. SQLDelight schema evolution

Reconcile the Phase-022 `transaction_record` table, conceptually adding:

```text
status
category_id nullable
voided_at nullable
```

Do not destroy/recreate opening-balance history in-place without a migration proof.

Required FKs:

```text
account_id -> account RESTRICT
category_id -> category RESTRICT
```

Currency contract remains compatible with Account currency.

Required indexes should support:

```text
(account_id, status, financial_date)
(kind, status, financial_date)
(category_id, status, financial_date)
```

Inspect actual Phase-023 indexes and avoid duplicates.

## 11. Tag association activation

If Phase 026 deferred `transaction_tag`, activate it now against the final transaction PK.

Association writes must eventually occur inside the same application transaction as transaction create/update when tags are supplied. The first tagged user-entry UX is later, so this phase only proves persistence integrity.

## 12. Domain policy API

Use a narrowly named pure policy rather than UI arithmetic:

```kotlin
interface TransactionPolicy {
    fun validateAndDerive(
        kind: TransactionKind,
        enteredAmountMinor: Long,
        account: Account,
        category: Category?,
    ): DerivedTransactionSemantics
}

data class DerivedTransactionSemantics(
    val accountDeltaMinor: Long,
)
```

The policy may validate account currency compatibility only when a MoneyAmount/CurrencyCode is included in the command. It must not query repositories itself.

## 13. Files in scope

### Create/modify

```text
TransactionKind
TransactionStatus
TransactionRecord
TransactionPolicy / pure validator
Transaction.sq
transaction_tag relation if deferred
balance SQL from Phase 023 to filter POSTED
focused domain/schema/migration tests
```

### Do not modify

- income/expense Android screens;
- TransferPair model;
- card profile;
- installment plan;
- automation;
- analytics.

## 14. Implementation sequence

1. Write the complete sign-matrix tests first.
2. Add TransactionStatus and category seam to domain record.
3. Implement pure derivation with checked arithmetic.
4. Evolve SQLDelight schema through migration.
5. Update Phase-023 balance queries to filter POSTED.
6. Activate transaction-tag relation if deferred.
7. Add invalid category/kind tests.
8. Add asset/liability examples using the same policy.
9. Prove opening-balance rows migrate without semantic change.
10. Run full financial-foundation regression suite.

## 15. Required tests

```text
income_signed_amount_derives_same_signed_delta
income_zero_rejected
income_negative_rejected
expense_positive_derives_negative_delta
expense_negative_derives_positive_delta
expense_zero_rejected
expense_long_min_value_rejected
transfer_out_positive_derives_negative_delta
transfer_in_positive_derives_positive_delta
opening_balance_delta_equals_entered
income_requires_income_category
expense_requires_expense_category
income_with_expense_category_rejected
expense_with_income_category_rejected
transfer_with_category_rejected
opening_balance_with_category_rejected
voided_transaction_excluded_from_balance
posted_transaction_included_in_balance
asset_and_liability_use_same_expense_delta_formula
opening_balance_rows_survive_schema_migration
fresh_schema_matches_migrated_schema
```

## 16. Manual proof

Using synthetic records only:

1. create an asset Account and liability Account fixture;
2. derive +1000 income into asset;
3. derive +250 expense from asset -> delta -250;
4. derive +5000 expense on liability -> delta -5000;
5. verify liability outstanding projection = +5000 through Phase-020 math;
6. derive -500 expense rebate -> delta +500;
7. mark one row VOIDED and prove balance changes without physical deletion;
8. inspect migrated opening-balance row and confirm amounts unchanged.

## 17. Non-goals

- persistence application services for user income/expense;
- UI;
- transfer pairing;
- fee semantics;
- card statements;
- migration of source data;
- analytics.

## 18. Completion checklist

- [ ] TransactionKind vocabulary is frozen.
- [ ] TransactionStatus is non-destructive.
- [ ] entered vs delta semantics are explicit.
- [ ] All sign rules use checked arithmetic.
- [ ] Category-kind rules are enforced in domain/application policy.
- [ ] Physical nullable category seam does not weaken user-created strictness.
- [ ] Balance engine filters POSTED rows.
- [ ] Opening-balance semantics survive migration.
- [ ] Tag relation has an enforced FK if active.
- [ ] Full regression suite is green.

## 19. Handoff to Phase 028

Phase 028 may persist user-created INCOME by resolving Account/Category and calling this exact policy. It must not calculate `accountDeltaMinor` independently and must not create an income-specific repository/table.
