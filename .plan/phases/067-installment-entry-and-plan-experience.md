# Phase 067 - Installment Entry and Plan Experience

**Target release:** `v0.4.0`
**Expected effort:** 2-3 focused hours
**Previous:** Phase 066 - Installment Schedule Materialization and Editing
**Next:** Phase 068 - Cards, Debit Cards and Installments Completion Gate
**Risk:** Medium-high: communicating future financial intent
**Schema/persistence change:** No new financial schema expected

## Outcome

Provide an Android installment workflow that makes the exact future schedule understandable before commit and makes posted-vs-future editing consequences explicit afterward.

## Entry integration

Installment is an option within eligible EXPENSE entry, not a top-level transaction kind.

Suggested interaction:

```text
Expense
  amount total
  account / card / debit-card instrument
  category
  financial date
  description/payee
  Installments [Off]
       ↓ on
  number of installments
  first occurrence date
       ↓
  exact schedule preview
       ↓
  Create plan
```

When installments are enabled, ordinary "Save Expense now" must not accidentally post the entire plan total plus scheduled occurrences. The command changes from immediate Expense creation to `CreateInstallmentPlan`.

## Schedule preview authority

The UI must call the same Phase-065 allocation/date engine used by persistence. It may not duplicate the math in Compose.

Preview rows show:

```text
#1   Jan 31   ₹3,334
#2   Feb 28   ₹3,333
#3   Mar 31   ₹3,333
Total          ₹10,000
```

The total shown must reconcile exactly.

## Plan detail

Plan screen/read model includes:

- total intended amount;
- materialized/committed amount;
- remaining scheduled amount;
- account/payment instrument;
- category;
- plan lifecycle/revision;
- each occurrence date/amount/state;
- link from MATERIALIZED occurrence to Transaction Detail;
- explicit indicator if a posted transaction was later voided/corrected.

## Editing UX

Before applying a change, show impact:

```text
Already posted: 2 installments / ₹6,667
Future:         1 installment  / ₹3,333
```

Editing controls affect future intent only unless user separately opens a posted transaction.

When a requested total is below committed amount, disable confirmation and explain why. Do not silently reduce historical transactions.

Changing Account/category/date/count shows regenerated **future preview before save**.

## Cancellation UX

Cancel action must say that posted installments remain in history and only future scheduled occurrences stop. Require deliberate confirmation when future value remains.

No destructive "delete whole plan and transactions" action.

## Credit-card presentation

For card plans, preview may show expected statement placement only if it uses the Phase-054 billing engine. Treat it as derived preview, not persisted statement truth.

## Debug demo acceptance

Provide a supported installment account and an in-progress plan in PFETL Demo. Enter a new plan and verify the installment schedule in the plan experience.

## Accessibility/manual QA

Cover:

- uneven 3-way allocation;
- Jan-31 schedule through February/March;
- normal Account, debit-card instrument and credit-card Account targets;
- edit after first occurrence materialized;
- cancel with future occurrences;
- TalkBack status of MATERIALIZED/SCHEDULED/CANCELLED;
- 200% text and narrow device layout;
- process recreation while editing plan draft;
- screenshot/golden for preview, partially posted plan, cancellation confirmation, invalid edit below committed amount.


## Completion checklist

- [ ] Installment creation replaces immediate full-total Expense posting.
- [ ] Preview and persistence use the same schedule engine.
- [ ] Exact amounts/dates are visible before commit.
- [ ] Posted vs future amounts are unmistakable during edit/cancel.
- [ ] Materialized rows link to canonical Transaction Detail.
- [ ] Card statement preview, if shown, uses the certified billing engine.
- [ ] Accessibility and process-restoration cases pass.

## Handoff to the next phase

Phase 068 inherits complete credit-card, debit-card and installment behavior and can certify the entire M3 milestone as one financial system.
