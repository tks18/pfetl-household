# Phase 190 - Cards, Debit Cards, Installments, Budgets and Currency Reconciliation

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 189 - Transfer, Fee and Opening-Balance Reconciliation  
**Next:** Phase 191 - Evidence and Snapshot Recovery Reconciliation  
**Risk:** High - specialized finance semantics  
**Release result:** PFETL certifies the migrated specialized Money Manager state that sits above the base ledger: card/debit relationships, statement-cycle projections, observed installment state, budgets, tags where applicable, and main/sub-currency semantics, without inventing behavior from empty source tables.

## 1. Outcome

Prove that the migrated Household's specialized finance configuration is semantically usable, not merely structurally present.

This phase covers:

```text
credit-card Account behavior
credit-card billing/payment-cycle facts
debit-card funding relationships
installment-related migrated facts where actually observed
budgets and budget amounts
currency identity/main/sub roles and exact rates
remaining specialized used state from M14
```

It explicitly does **not** create canonical automation/repeat/installment rules from source tables that are empty or semantically unproven.

## 2. Coverage discipline

M14 froze four source coverage classes:

```text
MAPPED_USED
OBSERVED_EMPTY
UNSUPPORTED_NONEMPTY
PROVENANCE_ONLY
```

Phase 190 certifies those classifications.

Rules:

```text
MAPPED_USED
-> canonical state must reconcile

OBSERVED_EMPTY
-> no canonical user rule/state may be invented

UNSUPPORTED_NONEMPTY
-> replacement certification blocks until resolved or explicitly scoped out by authority

PROVENANCE_ONLY
-> source fact may be retained without pretending PFETL implements equivalent behavior
```

## 3. Account behavior foundation

Base Account raw balances are already certified by Phase 187.

Phase 190 certifies the behavior/profile layer above them.

Required semantic categories include, according to earlier authority:

```text
Asset
Liability
Credit Card
Debit Card / payment instrument
```

Do not change raw ledger sign to make the specialized UI convenient.

## 4. Credit-card truth layers

Keep these distinct:

```text
current outstanding
statement balance
remaining statement due
```

They may coincide in simple cases but are different read-model facts.

Certification must never use one as a fallback for another silently.

## 5. Credit-card Account classification

For every source Account mapped by M14 as a credit card, certify:

- canonical Account classification/behavior profile is `CREDIT_CARD` or the repository-equivalent type;
- raw balance remains liability-style signed ledger truth;
- billing/payment cycle settings map only when source semantics were proven;
- card display does not use `abs()` to rewrite persistence;
- card-specific read models operate from the same underlying Account movements already certified.

## 6. Billing-cycle facts

Where Money Manager source fields were mapped, certify the expected canonical representation of facts such as:

```text
statement/closing day
payment/due day
recognized card period/month semantics
```

Use the exact M3/M14 contracts rather than parsing raw source columns again.

Boundary tests must include:

- month with fewer days than configured day if earlier contract defines clamping;
- year transition;
- purchase before/after statement boundary;
- payment before/after due boundary.

## 7. Statement balance reconciliation

For representative migrated cards, compute expected statement membership from canonical transactions using production billing-cycle logic.

Then prove:

```text
statement balance
= exact sum of statement-cycle eligible canonical movements
```

according to the earlier card semantics.

Do not include ordinary funding transfers as new purchase Expense merely because they settle the card.

## 8. Remaining statement due

Reconcile:

```text
remaining statement due
```

against statement balance and qualifying payments/credits under the canonical policy.

It must not simply equal current outstanding by default.

Add test cases where:

```text
current outstanding != statement balance != remaining due
```

so accidental aliasing cannot pass.

## 9. Card autopay/source metadata

Source fields such as auto-pay/card-recognition metadata are mapped only to canonical behavior that M14 explicitly established.

If a source field is implementation metadata with no PFETL domain equivalent:

```text
PROVENANCE_ONLY
```

is acceptable.

Do not build hidden automation to mimic an opaque source flag.

## 10. Debit-card funding semantics

Debit cards are payment instruments linked to a funding Account.

They do not own an independent financial balance.

Certify for each mapped debit-card relationship:

```text
instrument -> one valid funding Account
instrument transaction use -> movement belongs to funding Account
no independent debit-card ledger balance exists
```

A debit-card label/UI object must never create a second Account balance.

## 11. Debit/credit relationship integrity

Where source `cardAssetUid` or related proven field produces canonical links, validate through M14 provenance:

- target exists;
- target behavior is compatible;
- no cyclic/self funding relationship unless explicitly allowed by prior contract;
- rerun does not duplicate relationship;
- archived funding Account remains historically resolvable.

## 12. Installment boundary

The planning authority distinguishes:

- PFETL's canonical installment capability;
- Money Manager source schema capability;
- actually observed source data.

The supplied reference backup does not justify inventing active installment plans merely because installment-related columns/tables exist.

Phase 190 MUST certify **absence** where M14 classified source installment rule state as `OBSERVED_EMPTY`.

## 13. Installment transaction facts

If migrated transaction rows contain proven installment-related facts such as card divide identifiers/month strings, validate only the M14-mapped canonical facts.

Do not reverse-engineer a persistent future schedule from historical row annotations unless the owning phase explicitly did so.

## 14. Canonical installment math

For PFETL-native installment behavior that is part of replacement workflow, retain the earlier exact allocation contract:

```text
total installment amount
-> deterministic per-installment allocation
-> remainder allocated by documented rule
-> sum(instalments) == exact original total
```

This phase may run regression checks against that capability, but does not reinterpret empty source data as imported schedules.

## 15. Budget source oracle

Both approved private fixtures contain:

```text
BUDGET        2 rows
BUDGET_AMOUNT 2 rows
```

M14 owns how source budget/amount/target/period fields map to canonical Budget state.

Phase 190 certifies that exact committed mapping.

## 16. Budget identity and target resolution

For each migrated Budget:

- stable source UID maps to stable canonical BudgetId;
- Budget target resolves to the expected canonical Category/aggregate target per M14;
- period semantics are valid;
- exact amount uses canonical Money;
- deleted/inactive source lifecycle follows M14 policy;
- later snapshot with unchanged budget source does not duplicate/update spuriously.

## 17. Budget progress reconciliation

Run production BudgetProgress queries against the migrated history.

Prove:

```text
budget configured amount = migrated exact amount
budget period = migrated period semantics
actual contribution = canonical eligible Expense/Income contribution policy
remaining/used values = production formula
```

Do not calculate budget progress from Account outflow indiscriminately.

Transfers/opening balances should follow the budget policy established earlier, not a reconciliation-specific shortcut.

## 18. Budget summary/detail consistency

For each reference Budget:

```text
summary actual
= sum(detail eligible contributions)
```

and exact configured amount matches canonical persistence.

Mismatch is blocking even if the Budget is not frequently used by the user, because migration claimed the state was supported.

## 19. Tags and remaining used state

M14 Phase 182 also covered Tags and other observed used state.

The approved fixture contains:

```text
TAG = 2
```

Certify stable Tag identity and any actual transaction-tag associations that M14 mapped.

Do not infer unused tag behavior from schema alone.

## 20. Currency source oracle

Both approved fixtures contain:

```text
CURRENCY = 2
```

Certify:

- stable source Currency identity;
- canonical currency code/identity according to M14;
- main currency role;
- sub/secondary visibility role where mapped;
- decimal precision metadata where authoritative;
- exact rate facts if M14 mapped them;
- no floating-point money arithmetic introduced by reconciliation.

## 21. Main/sub currency semantics

Money Manager UI/screens prove a main/sub-currency configuration capability.

PFETL need not clone field naming, but must preserve the required behavior:

```text
Account native currency remains explicit
main/base currency is selected intentionally
converted summaries use exact exchange-rate facts
native Account balances are never rewritten into base currency
```

## 22. Exchange-rate reconciliation

Where a source rate was mapped, compare exact canonical rate representation to the proven M14 value.

Do not compare formatted decimal strings.

If source precision cannot be represented under the canonical exact-rate contract without loss, certification must fail rather than round silently.

## 23. Multi-currency totals

For Account/analytics summaries that convert into main currency:

- use production FX policy;
- use the correct as-of/period rule;
- retain native values for drill-down;
- certify converted total and component membership separately.

A matching grand converted total cannot hide a wrong native Account amount, which Phase 187 already certified.

## 24. Specialized reconciliation report

Add typed check families:

```text
CARD_CLASSIFICATION
CARD_STATEMENT_BALANCE
CARD_REMAINING_DUE
CARD_CYCLE_FACTS
DEBIT_FUNDING_LINK
INSTALLMENT_SOURCE_COVERAGE
INSTALLMENT_EXACT_ALLOCATION
BUDGET_IDENTITY
BUDGET_AMOUNT
BUDGET_PROGRESS
TAG_IDENTITY
CURRENCY_IDENTITY
CURRENCY_ROLE
EXCHANGE_RATE_FACT
```

Every check binds to the Phase-186 candidate state.

## 25. UX cross-check

Money Manager screenshot corpus proves user-visible workflows around:

- Accounts/cards;
- card recognition/settings;
- budgets;
- main/sub currency;
- installment input where eligible.

Phase 190 checks semantic capability and representative read models.

Phase 192 certifies full behavioral workflow parity and Phase 193 certifies UX quality/modernization.

## 26. Failure semantics

Blocking examples:

- source credit card mapped as ordinary asset Account;
- statement balance aliases raw balance incorrectly;
- remaining due aliases statement balance despite payments;
- debit card owns an independent duplicate ledger;
- invented installment schedules from empty source state;
- Budget amount/period/target mismatch;
- exact-rate loss/rounding;
- main currency role incorrect;
- supported mapped Tag relationship missing.

## 27. Automated tests

Required tests include:

- credit-card raw balance remains signed;
- statement membership around cycle boundary;
- current outstanding/statement/remaining-due distinct case;
- card payment does not duplicate Expense;
- debit card uses funding Account balance only;
- invalid funding link fails;
- empty source repeat/installment state creates no canonical schedule;
- exact installment remainder allocation for PFETL-native capability;
- two reference Budget identity cases with sanitized values;
- budget progress summary/detail equality;
- two Currency identity/role cases;
- exact FX rate round trip;
- multi-currency native-vs-base separation;
- Tag identity stable on rerun;
- stale candidate invalidates report.

## 28. Private-fixture gate

Against the later migrated candidate:

- all M14-mapped credit/debit behavior profiles reconcile;
- no extra card/debit ledger is created;
- source-observed empty rule tables create zero invented canonical automation/installment rules;
- both Budget rows and both BudgetAmount rows reconcile to the intended canonical state;
- both Currency rows reconcile with stable identity and roles;
- both Tag rows reconcile according to their used-state mapping;
- every specialized supported state reaches zero unexplained structural/monetary delta.

## 29. Manual QA

On Android:

1. open representative credit-card Account;
2. inspect current outstanding, statement balance and remaining due;
3. inspect a funding/payment interaction and confirm Household Expense is not duplicated;
4. inspect a debit-card-linked funding Account;
5. open Budget settings and analytics for migrated Budgets;
6. open currency settings and converted summary surfaces;
7. inspect installment UI and confirm no imported schedule appears when source evidence did not establish one.

## 30. Completion checklist

- [ ] Specialized Account behavior preserves raw ledger truth.
- [ ] Card current/statement/remaining-due semantics are distinct and correct.
- [ ] Debit cards do not own duplicate balances.
- [ ] Empty source feature tables do not create invented state.
- [ ] Migrated Budgets reconcile in persistence and progress queries.
- [ ] Tags/remaining used state reconcile only where source actually used them.
- [ ] Currency identities/roles/rates use exact contracts.
- [ ] Multi-currency summaries preserve native truth.
- [ ] All specialized checks bind to the same candidate Household.

## 31. Handoff

Phase 191 moves from financial semantics to durability. It certifies Evidence retention and the coordinated two-database snapshot/restore system using the same migrated candidate, proving that the Money Manager replacement can survive backup, restore and corruption/failure drills without changing reconciled financial truth.
