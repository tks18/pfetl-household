# Phase 020 - Asset/Liability Classification and Account Behavior

**Target release:** `v0.2.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 019 - Account Domain and Persistence  
**Next:** Phase 021 - Account Visibility, Include-in-Totals and Historical Lifecycle  
**Risk:** Critical  
**Runtime behavior change:** Accounts gain explicit financial classification and bounded behavior; canonical signed-ledger semantics are frozen  
**Schema/persistence change:** Yes - adds Account classification/behavior columns

## 1. Outcome

Separate three concepts that must never be conflated:

```text
AccountGroup          presentation / organization
AccountClassification financial position: ASSET | LIABILITY
AccountBehavior        bounded mechanics: STANDARD | CREDIT_CARD | DEBIT_CARD
```

This phase also freezes the **canonical account ledger coordinate** that all later transaction phases must use.

## 2. Why this phase is critical

The authority audit found a dangerous ambiguity:

- ordinary expense on an asset account naturally produces negative delta;
- credit-card purchase increases debt;
- liability outstanding is usually presented as a positive number owed;
- net worth needs liabilities to reduce value.

If those concepts are not separated, later card phases can accidentally flip signs twice or maintain a second balance convention.

This phase is the single mathematical authority for account sign semantics.

## 3. Canonical enums

```kotlin
enum class AccountClassification {
    ASSET,
    LIABILITY,
}

enum class AccountBehavior {
    STANDARD,
    CREDIT_CARD,
    DEBIT_CARD,
}
```

Do not create behavior variants for Cash, Savings, Bank or Loan unless they require distinct financial mechanics. A loan can be `LIABILITY + STANDARD` until a future loan-specific subsystem genuinely needs more.

## 4. Compatibility matrix

Freeze initial allowed combinations:

```text
ASSET     + STANDARD      allowed
LIABILITY + STANDARD      allowed
LIABILITY + CREDIT_CARD   allowed
ASSET     + DEBIT_CARD    allowed

ASSET     + CREDIT_CARD   rejected
LIABILITY + DEBIT_CARD    rejected
```

If a future product requirement proves one rejected combination valid, amend this phase/architecture first rather than silently broadening it.

## 5. Canonical signed ledger coordinate

This is the most important invariant in Batch 03:

> **`account_delta_minor` is the signed change in the owner's economic position for that account. Positive improves the owner's position; negative worsens it.**

Therefore future examples are:

```text
Asset account:
  income +100          -> delta +100
  expense 100          -> delta -100
  transfer out 100     -> delta -100
  transfer in 100      -> delta +100

Liability account:
  credit-card purchase 100 -> delta -100
  liability fee 10          -> delta -10
  settlement/payment 40     -> delta +40
  rebate/credit 15           -> delta +15
```

The **raw account balance** is always:

```text
rawBalanceMinor = SUM(account_delta_minor)
```

No classification-specific sign flip occurs inside the sum.

## 6. Classification projections

Classification changes **presentation/projection**, not ledger storage.

For an ASSET account:

```text
positionAmountMinor = rawBalanceMinor
netWorthContributionMinor = rawBalanceMinor
```

For a LIABILITY account:

```text
signedOutstandingMinor = -rawBalanceMinor
netWorthContributionMinor = rawBalanceMinor
```

Interpretation:

```text
raw liability balance -5000
-> signed outstanding +5000 (owed)
-> net-worth contribution -5000

raw liability balance +300
-> signed outstanding -300 (credit/overpayment)
-> net-worth contribution +300
```

Do **not** clamp outstanding to zero in domain. A liability account can legitimately have a credit balance. UI may later distinguish “owed” vs “credit balance”.

## 7. Critical anti-invariant

Never do both:

```text
persist liability deltas with reversed sign
AND
flip sign again because classification == LIABILITY
```

There is only one stored signed ledger coordinate. Classification projection happens once at read/presentation boundaries.

## 8. Persistence migration

Add non-null fields to Account through a monotonic migration:

```sql
classification TEXT NOT NULL CHECK(classification IN ('ASSET','LIABILITY'))
behavior TEXT NOT NULL CHECK(behavior IN ('STANDARD','CREDIT_CARD','DEBIT_CARD'))
```

Because existing Phase-019 rows may exist in migration tests, choose a safe expand/backfill/contract path rather than rewriting migration history. For example:

1. add nullable/temporary defaults if SQLite migration requires;
2. backfill synthetic preexisting rows to explicit known test fixture classification;
3. enforce final logical non-null contract in latest schema.

Do not let a blanket default silently classify real migrated user accounts later. Money Manager import is not happening here.

## 9. Domain validation

Create one validator/factory for compatibility matrix. Do not duplicate checks in Compose, SQL mapper and service independently.

Conceptual API:

```text
AccountFinancialProfile(classification, behavior)
```

or equivalent validated pair.

Repository rejects invalid persisted values on mapping rather than substituting STANDARD.

## 10. Mutation policy

Before any financial transaction exists, classification/behavior correction may be allowed through an explicit use case.

Once an Account has any ledger record:

> **classification is immutable through normal user editing.**

Reason: changing ASSET -> LIABILITY changes the meaning of position/outstanding projections for all history.

Behavior mutation rules:

- STANDARD -> CREDIT_CARD/DEBIT_CARD is deferred to profile-owning phases and only if those phases define safe conversion;
- Phase 020 should not expose a generic behavior update that bypasses profile creation;
- CREDIT_CARD/DEBIT_CARD -> STANDARD later must be profile-aware and history-safe.

For B1 here, creation requires final classification/behavior pair; routine mutation APIs remain absent.

## 11. Account creation change

Phase-019 `CreateAccount` now requires:

```text
classification
behavior
```

and validates compatibility.

Group still has no bearing on this validation.

Examples intentionally allowed:

```text
Group "Credit Cards" + ASSET/STANDARD  // odd label but accounting remains explicit
Group "Cash" + LIABILITY/STANDARD      // odd label but not silently corrected
```

UI can guide later. Domain follows typed fields.

## 12. Files and symbols in scope

### Create

- classification/behavior enums;
- validated financial-profile helper if useful;
- migration + SQLDelight mappings;
- profile compatibility tests;
- signed-ledger-semantics documentation/tests.

### Modify

- Account domain;
- CreateAccount command/use case;
- Account persistence queries/mappers;
- test builders/fixtures.

### Explicitly do not modify

- AccountGroup schema;
- visibility/totals/lifecycle policy;
- transaction table;
- balance cache/engine;
- credit-card profile fields;
- debit-card linked-account fields;
- Android screens.

## 13. Implementation sequence

1. Add pure-domain compatibility matrix tests.
2. Add `AccountClassification`, `AccountBehavior` and validated pair.
3. Update Account/CreateAccount contract.
4. Add migration and SQL mapping.
5. Add invalid persisted-value failure tests.
6. Add architecture tests proving AccountGroup is not consulted for classification/behavior.
7. Add executable algebra tests for the signed ledger convention even though TransactionRecord arrives in Phase 022. Use pure delta examples only, not persistence.
8. Update README/architecture comments only where needed to make this phase the canonical sign authority.

## 14. Required algebra tests

These are mandatory and must use integer minor units:

```text
asset_income_delta_improves_position
asset_expense_delta_reduces_position
liability_purchase_delta_is_negative
liability_payment_delta_is_positive
liability_raw_minus_5000_projects_outstanding_plus_5000
liability_raw_plus_300_projects_signed_outstanding_minus_300
net_worth_contribution_always_equals_raw_balance
classification_projection_does_not_mutate_raw_balance
```

## 15. Required persistence/application tests

```text
asset_standard_account_created
liability_standard_account_created
liability_credit_card_account_created
asset_debit_card_account_created
asset_credit_card_rejected
liability_debit_card_rejected
group_name_does_not_infer_classification
invalid_db_enum_fails_mapping
routine_classification_update_api_absent
routine_behavior_update_api_absent
fresh_schema_matches_migrated_schema
```

## 16. Manual proof

Create four synthetic Accounts using allowed combinations and inspect DB values. Then demonstrate the sign table above with a pure test/diagnostic fixture:

```text
rawBalance = -5000 liability
outstanding = +5000
netWorthContribution = -5000
```

No transaction rows are created yet.

## 17. Non-goals

No account visibility, include-in-totals, archive lifecycle, opening balance, balance aggregation, credit-card billing profile, debit-card linked funding account, account overview or net-worth aggregation across currencies.

## 18. Completion checklist

- [ ] Group, classification and behavior are independent concepts.
- [ ] Allowed classification/behavior matrix is DB/domain tested.
- [ ] `account_delta_minor` semantic is documented as owner economic-position change.
- [ ] Raw balance sign never depends on classification.
- [ ] Liability outstanding projection is exactly `-rawBalance`.
- [ ] Net-worth contribution is exactly `rawBalance` in account currency.
- [ ] Liability credit balances remain representable.
- [ ] Classification cannot be casually mutated after ledger history begins.
- [ ] No card/debit profile implementation is pulled forward.

## 19. Commit boundary

```text
feat(accounts): freeze classification behavior and balance sign semantics
```

## 20. Handoff to Phase 021

Phase 021 may add lifecycle, selector visibility and include-in-totals policy. None of those fields may change raw balance, signed outstanding, classification, behavior or net-worth contribution semantics frozen here.
