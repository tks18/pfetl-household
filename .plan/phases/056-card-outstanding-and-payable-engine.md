# Phase 056 - Card Outstanding and Payable Engine

**Target release:** `v0.4.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 055 - Card Expense Recognition Policies  
**Next:** Phase 057 - Credit Card Purchase Presentation  
**Risk:** Very High  
**Runtime behavior change:** Current outstanding, closed-statement balance and remaining statement due become first-class derived read models  
**Schema/persistence change:** None for statement values; settlement-link schema arrives in Phase 058

## 1. Outcome

Create one deterministic card read engine that derives three intentionally different financial quantities:

```text
currentOutstanding
statementBalanceAtClose
remainingStatementDue
```

The engine must use canonical Account/Transaction truth and the billing-cycle engine. It must not cache or persist statement totals as independent financial truth.

## 2. Why this phase is high risk

Credit-card applications frequently collapse several different concepts into “balance”. PFETL must not.

A purchase after statement close increases current outstanding but does not change the already-closed statement balance. A settlement after close reduces remaining statement due and current outstanding, but does not rewrite the close-date balance.

If these concepts are blurred now, later analytics and auto settlement will be wrong even if the UI looks plausible.

## 3. Inherited algebra

From Phase 023, for the card Account:

```text
rawBalance(asOf)
= SUM(account_delta_minor)
  for POSTED transactions
  where financialDate <= asOf

signedOutstanding(asOf)
= -rawBalance(asOf)
```

Do not add a second credit-card balance formula.

## 4. Statement identity

Use Phase 054's deterministic:

```text
CardStatementKey(profileId, closingDate)
```

A statement is a derived read model, not a persisted invoice row in B1.

## 5. Read models

```kotlin
data class CardStatementSummary(
    val key: CardStatementKey,
    val previousClosingDate: LocalDate,
    val closingDate: LocalDate,
    val dueDate: LocalDate,
    val currency: CurrencyId,
    val statementBalanceAtClose: MoneyAmount,
    val settlementsApplied: MoneyAmount,
    val remainingStatementDue: MoneyAmount,
    val pendingCycleActivity: MoneyAmount,
    val currentOutstanding: MoneyAmount,
)
```

All amounts are signed exact money in the card currency.

## 6. Current outstanding

At `asOf`:

```text
currentOutstanding
= -rawCardBalance(asOf)
```

Examples:

```text
raw -5000 -> outstanding +5000 owed
raw +300  -> outstanding -300 credit balance
```

Never clamp to zero and never use `abs()`.

## 7. Statement balance at close

For a statement closing on `C`:

```text
statementBalanceAtClose
= -rawCardBalance(C)
```

This intentionally includes all prior carried debt/credit and any payments posted on or before `C`.

It is a close-date position snapshot derived from ledger truth.

No later purchase or settlement may mutate this value because those transactions have financial dates after the close.

## 8. Settlement application window

Phase 058 will persist explicit settlement-to-statement links. Until then, the engine contract must define the required query shape:

```text
settlementsApplied(statement, asOf)
= SUM(card-side destination delta)
  for active settlement links to this statement
  where settlement financialDate > statement.close
  and settlement financialDate <= asOf
```

A settlement dated on/before the close is already reflected in `statementBalanceAtClose`; counting it again would double-reduce payable.

## 9. Remaining statement due

Canonical signed formula:

```text
remainingStatementDue
= statementBalanceAtClose
  - settlementsAppliedAfterClose
```

Do not clamp.

Examples:

```text
statement +10000
payments  +4000
remaining +6000 owed

statement +10000
payments +12000
remaining -2000 overpaid/credit
```

UI may label negative remaining due as credit/overpayment, but domain keeps the signed value.

## 10. Pending-cycle activity

For `asOf > close`, derive non-settlement card activity after the close through the current cycle:

```text
pendingCycleActivity
= -SUM(account_delta_minor)
  for POSTED card-account transactions
  after close and <= asOf
  excluding settlement transfer legs
```

This includes purchases, fees and rebates according to their canonical deltas.

It is not the same as remaining statement due.

## 11. Reconciliation identity

For a normal non-pathological case where only explicitly linked settlements are treated as payments, the engine should be able to reconcile:

```text
currentOutstanding(asOf)
=
statementBalanceAtClose
- all card-side settlement deltas after close
+ pendingCycleNonSettlementActivity
+ any other explicitly classified card-account transfer activity
```

Because a card account can participate in transfers that are **not** bill settlement, the engine must not infer settlement by “any TRANSFER_IN to a card”. The real source contains transfers both into and out of a card account for other purposes.

Settlement is explicit provenance, not heuristic classification.

## 12. Query boundaries

Create repository/read ports that can efficiently obtain:

```text
raw card balance as-of date
card-account activity in date range
explicit settlement links for statement/date range
```

Do not load full transaction history into Kotlin and filter there.

Use SQLDelight grouped/range queries and inspect query plans for the expected indexes.

## 13. Card activity classification

The engine may classify rows for presentation as:

```text
PURCHASE_OR_EXPENSE
REBATE_OR_CREDIT
SETTLEMENT
OTHER_TRANSFER_ACTIVITY
OPENING_BALANCE
```

This is a read-model classification only. Do not add new `TransactionKind` values.

## 14. Opening balance interaction

A card opening balance with raw `-5000` means the user already owes 5000. That debt naturally flows into the first close-date statement position.

Do not synthesize a purchase to explain the opening balance.

## 15. Recognition-policy independence

Run the same statement/outstanding fixture under:

```text
TRANSACTION_TIME
LUMP_SUM_AT_SETTLEMENT
```

Every balance/payable value must be identical.

Only reporting-recognition facts from Phase 055 may differ.

## 16. Files/symbols in scope

### Create

- card statement/outstanding read models;
- `CardOutstandingQuery` / repository port as needed;
- `CardStatementQueryService` / engine;
- SQLDelight range/aggregate queries;
- domain/data tests and query-plan tests.

### Modify

- composition root wiring for read service.

### Explicitly do not create

- persisted statement-balance table;
- statement total cache;
- `card_purchase` table;
- inferred settlement heuristic;
- minimum payment/interest model.

## 17. Implementation sequence

1. Add typed read models.
2. Add raw card-balance as-of query reuse from Account balance engine.
3. Add card activity range query.
4. Implement close-date statement balance.
5. Define settlement-link reader contract ready for Phase 058.
6. Implement remaining-due formula against test/fake settlement facts.
7. Implement pending-cycle activity.
8. Add reconciliation/property tests.
9. Inspect query plans on large synthetic history.

## 18. Required scenario tests

```text
opening_debt_flows_into_statement_balance
purchase_before_close_increases_statement
purchase_on_close_increases_statement
purchase_after_close_does_not_change_closed_statement
purchase_after_close_increases_current_outstanding
rebate_before_close_reduces_statement
rebate_after_close_reduces_pending_cycle
settlement_after_close_reduces_remaining_due
settlement_after_close_reduces_current_outstanding
settlement_does_not_mutate_statement_balance_at_close
overpayment_produces_negative_remaining_due
liability_credit_balance_remains_signed
other_transfer_into_card_is_not_inferred_as_settlement
recognition_policy_does_not_change_statement_math
```

## 19. Numerical proof fixture

Given:

```text
opening raw balance          -2000
purchase before close       -8000
rebate before close          +500
-------------------------------
raw at close                -9500
statement balance            9500

settlement after close      +4000
purchase after close        -1200
```

Then:

```text
remaining statement due      5500
current raw balance          -6700
current outstanding           6700
pending non-settlement        1200
```

Every test should reconcile to these exact signed relationships.

## 20. Non-goals

No UI, settlement writes, automatic payment, statement persistence, billing PDF, minimum due, interest, rewards or delinquency.

## 21. Completion checklist

- [ ] Current outstanding is exactly negative raw liability balance.
- [ ] Statement balance is exactly the close-date liability position.
- [ ] Later activity cannot rewrite statement-close balance.
- [ ] Remaining due uses only explicit settlement provenance.
- [ ] Other card transfers are not misclassified as payment.
- [ ] Negative due/outstanding states remain representable.
- [ ] Recognition policy cannot affect card balance math.
- [ ] Query implementation avoids full-history application scans.

## 22. Handoff to Phase 057

Phase 057 may present purchases, statement membership and the three card balance concepts. It must reuse the canonical Expense editor and read engines rather than create card-only transaction persistence.
