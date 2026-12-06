# Phase 057 - Credit Card Purchase Presentation

**Target release:** `v0.4.0`
**Expected effort:** 3-4 focused hours
**Previous:** Phase 056 - Card Outstanding and Payable Engine
**Next:** Phase 058 - Card Settlement Persistence
**Risk:** Medium
**Runtime behavior change:** Android can present card purchases and card-specific context without a second transaction editor
**Schema/persistence change:** None

## 1. Outcome

Integrate credit-card purchase behavior into the existing transaction-entry/detail experience and add a card account surface that clearly distinguishes:

```text
current outstanding
closed statement balance
remaining statement due
pending-cycle activity
```

A card purchase remains an ordinary canonical EXPENSE.

## 2. Product principle

Do not create a “Credit Card Transaction” editor.

The existing Expense flow is authoritative:

```text
Expense editor
→ Account picker
→ CREDIT_CARD account
→ canonical CreateExpense service
```

Card-specific UI is contextual presentation around the same transaction.

## 3. Account picker behavior

A `LIABILITY + CREDIT_CARD` account is eligible for Expense entry when active/visible according to existing account policy.

Picker rows may use a card icon/label, but must not alter financial meaning.

When a card Account is selected, optional helper context may show:

```text
current outstanding
next close date
payment due date for latest closed statement
```

These are read-only hints from the card engines.

## 4. Card purchase save path

Save remains:

```text
Expense UI
→ CreateExpenseCommand
→ canonical Expense service
→ TransactionPolicy
→ TransactionRepository
```

The card UI does not compute `accountDeltaMinor`.

For entered +100:

```text
TransactionKind.EXPENSE
entered +100
card delta -100
```

## 5. Detail presentation

When Transaction Detail opens an EXPENSE whose Account has card behavior/profile, add a card context section showing:

```text
Card account
Statement closing date containing purchase
Statement due date
Recognition-policy label if useful
```

Do not persist statement key onto the transaction merely for display; derive it from financial date + billing engine.

## 6. Rebate presentation

Negative card EXPENSE continues to use Phase 031 semantics.

UI should label it clearly as rebate/correction while preserving:

```text
kind = EXPENSE
entered negative
card delta positive
```

It belongs to a statement cycle using the same date rules as a positive purchase.

## 7. Card account screen/read state

Introduce a card-specific account-details presentation composed from existing read services.

Suggested `CreditCardUiState`:

```text
profile/account summary
currentOutstanding
latestClosedStatement
remainingStatementDue
pendingCycleActivity
recent card activity
loading/error states
```

Do not store these amounts in ViewModel mutable state as independent truth; they are loaded projections.

## 8. Card amount labels

Avoid raw accounting signs in user labels.

If:

```text
signedOutstanding +5000
```

show:

```text
Outstanding ₹5,000
```

If:

```text
signedOutstanding -300
```

show:

```text
Credit balance ₹300
```

Do not show “Outstanding -₹300” unless a technical/debug view explicitly asks for signed values.

Likewise remaining statement due below zero should be presented as overpayment/credit.

## 9. Closed vs current cycle hierarchy

The screen must visually separate:

```text
Latest statement
  statement balance
  payments applied
  remaining due
  due date

Current cycle
  activity since close
  next close date

Overall
  current outstanding
```

Do not imply pending-cycle purchases are already part of the closed bill.

## 10. Editing purchase

Edit routes to Phase 051 Unified Transaction Editing UX.

Changing:

```text
amount
financial date
category
card account
```

must update canonical transaction truth while preserving TransactionId.

Moving a purchase across statement boundaries is allowed if the ordinary editor permits the date change; statement membership then recomputes automatically because it is derived.

## 11. Moving between bank and card accounts

If an EXPENSE is edited from asset Account to card Account or vice versa, the same TransactionId remains and the canonical delta remains EXPENSE sign semantics.

The affected old/new Account balances must reflect the update atomically through existing edit service behavior.

Do not create/void a second card row.

## 12. Empty/error/loading states

Provide explicit states for:

- profile missing/inconsistent;
- no closed statement yet;
- credit balance;
- no recent purchases;
- card profile read failure;
- statement query failure.

Do not silently display zero when a query fails.

## 13. Files/symbols in scope

### Create/modify

- card Account presentation screen/components/view model;
- Expense Account picker decoration/context;
- Transaction Detail card context section;
- UI read-model adapters;
- screenshots/goldens and Compose UI tests.

### Explicitly do not modify

- transaction table/schema;
- TransactionKind;
- sign policy;
- card statement math;
- settlement persistence;
- recognition calculation.

## Debug demo acceptance

Make a valid credit card and a purchase from an open cycle available in PFETL Demo. Verify card selection, expense posting and the cycle presentation with the real card policy.

## 14. Required UI tests

```text
card_account_is_selectable_in_expense_editor
saving_card_expense_calls_same_create_expense_service
card_expense_detail_derives_statement_context
rebate_renders_as_rebate_not_income
credit_balance_uses_credit_label
pending_purchase_not_shown_as_closed_statement_due
query_failure_not_rendered_as_zero
edit_purchase_preserves_transaction_id
```

## 15. Accessibility/visual proof

Cover:

- light/dark;
- default and 200% font;
- TalkBack labels for outstanding/due/credit;
- long account names;
- large exact amounts;
- statement due vs credit balance states;
- reduced motion where motion is used.

## 16. Physical-device journey

1. open Expense entry;
2. choose card Account;
3. create purchase before close;
4. confirm card outstanding increases;
5. open transaction detail and verify statement context;
6. edit date across close boundary;
7. verify statement context changes without new TransactionId;
8. create negative EXPENSE rebate and verify liability decreases.

## 17. Non-goals

No settlement action yet, no autopay, no statement PDF, no card rewards, no installment UI, no card-specific transaction persistence.

## 18. Completion checklist

- [ ] Card purchase uses ordinary Expense persistence.
- [ ] UI clearly separates closed statement, current cycle and overall outstanding.
- [ ] Credit/overpayment states are human-readable without changing domain sign.
- [ ] Transaction Detail derives statement context.
- [ ] Purchase editing preserves canonical identity.
- [ ] No duplicated card ledger or statement-membership field exists.
- [ ] Accessibility/goldens cover card-specific states.

## 19. Handoff to Phase 058

Phase 058 may now create explicit bill-settlement provenance by linking a canonical TransferPair to a `CardStatementKey`. It must preserve transfer identities and card liability algebra.
