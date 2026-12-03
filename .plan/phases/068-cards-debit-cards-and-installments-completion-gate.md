# Phase 068 - Cards, Debit Cards and Installments Completion Gate

**Target release:** `v0.4.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 067 - Installment Entry and Plan Experience  
**Next:** Phase 069 - Household Period Engine  
**Risk:** Critical milestone certification  
**Schema/persistence change:** No planned schema changes; defect fixes only

## Outcome

Certify M3 as a coherent extension of the canonical ledger before budgets and automation depend on it. This gate covers the entire Phase-053 through Phase-067 chain, not only the last debit/installment features.

Release target after successful gate: `v0.4.0`.

## Deterministic certification fixture

Create a synthetic household containing:

- one normal ASSET bank Account;
- one secondary ASSET Account;
- one LIABILITY + CREDIT_CARD Account with close day 31 and due day 10;
- one debit-card instrument linked to the bank Account;
- expense + rebate on direct bank Account;
- debit-card expense + rebate;
- card purchase, card rebate and statement settlement;
- partial card settlement followed by another settlement;
- auto-settlement-enabled statement;
- normal-account installment with `10,000 / 3` uneven allocation;
- debit-card installment;
- credit-card installment spanning multiple statement cycles with one occurrence exactly on close date;
- edited future installment schedule after at least one materialized occurrence;
- cancelled future installment;
- one materialization crash/retry case;
- one manual-vs-auto settlement race.

Use fake clock/IDs and synthetic names/amounts only.

## Financial reconciliation matrix

### Debit card

Prove:

```text
one debit-card expense
= one canonical EXPENSE
= delta only on funding Account
= zero financial delta on instrument Account
```

Rebate remains EXPENSE and reverses funding delta according to Phase 031.

Changing the debit-card profile after posting does not reinterpret historical Account ownership.

### Credit card

For every card event prove:

```text
rawBalance = SUM(POSTED account_delta_minor)
outstanding = -rawBalance
netWorthContribution = rawBalance
```

Certify separately:

```text
currentOutstanding
statementBalanceAtClose
remainingStatementDue
```

with purchases after close and payments after close.

Settlement must remain transfer-like movement and never add lifetime expense.

### Installments

For every plan:

```text
SUM(all scheduled occurrence amounts) == plan total
```

For the materialized subset:

```text
SUM(materialized linked transaction entered amounts)
== SUM(materialized occurrence amounts)
```

Every occurrence has at most one linked TransactionId.

Future SCHEDULED rows are not included in account balance, expense analytics or card statements.

## Exact scenario proofs

### Uneven allocation

```text
10,000 / 3 -> 3,334 + 3,333 + 3,333
```

No minor unit lost/created.

### Month-end

```text
Jan 31 -> Feb 28/29 -> Mar 31
```

No anchor drift.

### Card statement placement

An occurrence on statement close date is included in that cycle according to Phase 054. An occurrence the next day is in the next cycle.

### Future edit

After occurrence #1 posts, edit remaining plan:

- posted TransactionId unchanged;
- posted amount/date unchanged unless separately edited through transaction editor;
- future schedule gets explicit new revision/identity;
- total cannot be set below committed amount.

### Cancel

- materialized transaction remains POSTED;
- future occurrences CANCELLED;
- no later materialization.

## Retry and concurrency gates

Inject failure at these points:

1. before installment transaction write;
2. after transaction write but before occurrence acknowledgement;
3. duplicate/concurrent reconciliation of same occurrence;
4. debit-card provenance write failure;
5. card settlement link write failure;
6. manual settlement between auto worker read and commit.

Required outcomes:

```text
zero duplicate financial transactions
zero duplicate TransferPairs
zero orphan occurrence provenance
zero orphan settlement provenance
old valid truth or new valid truth, never half-state
```

## Database integrity

Run/assert:

- foreign keys enabled and clean;
- one active debit-card profile per instrument;
- no self-linked debit-card profile;
- unique installment `(plan, revision, ordinal)` or equivalent identity;
- at most one transaction per installment occurrence;
- settlement uniqueness/provenance constraints from Batch 07;
- no future scheduled installment represented as TransactionRecord;
- VOIDED financial rows excluded by canonical POSTED predicate;
- no new card/debit/installment transaction kinds.

## Query/read-model reconciliation

Pick representative events and prove identity across:

```text
Transaction Detail
Account balance query
Card statement read model
Installment plan detail
Settlement detail
```

No read model may derive a different transaction or transfer identity from the same event.

## Android product gate

On a physical Android device complete:

1. configure debit card + funding Account;
2. enter debit-card expense and rebate;
3. enter card purchase and inspect statement/outstanding;
4. make partial manual settlement;
5. create `10,000 / 3` installment and verify exact preview;
6. materialize/post first installment;
7. edit remaining future schedule;
8. cancel remaining future schedule;
9. create card installment spanning close date;
10. verify Transaction Detail links/provenance.

Validate light/dark, TalkBack, 200% font, predictive back and process restoration for installment draft.

## Performance sanity

Using a synthetic history substantially larger than the current 1,355-row Money Manager backup, ensure:

- account balance remains DB-aggregated;
- card statement query does not scan/render all history in Compose;
- installment plan detail loads bounded plan/occurrence rows;
- no one-query-per-occurrence N+1 path in certification scenarios.

Do not invent arbitrary millisecond SLOs without measurement. Record baseline measurements for later performance phases.

## Release gate

`v0.4.0` may be marked complete only when all financial, retry, DB-integrity and physical-device gates pass with no waived correctness issue.


## Completion checklist

- [ ] Credit-card liability/outstanding equations reconcile exactly.
- [ ] Statement close vs current outstanding vs remaining due are independently correct.
- [ ] Manual/automatic settlement remains transfer movement, not expense.
- [ ] Debit-card purchase/rebate affects funding Account only.
- [ ] Debit-card relink does not reinterpret history.
- [ ] Installment allocation is exact and month-end stable.
- [ ] Future occurrences never appear in ledger before materialization.
- [ ] Exactly-once crash/concurrency tests produce no duplicate expense.
- [ ] Editing/cancelling protects materialized history.
- [ ] Card installment uses normal card statement/recognition engine.
- [ ] DB/FK/provenance checks pass.
- [ ] Android accessibility/manual flows pass.
- [ ] `v0.4.0` release can be cut without waived mandatory gates.

## Handoff to the next phase

Phase 069 may now treat ordinary transactions, transfers, cards, debit-card routing and installments as certified ledger capabilities. Household periods/budgets must consume canonical posted financial truth rather than reimplement any M3 accounting rule.
