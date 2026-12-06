# Phase 052 - Transaction Entry Experience Completion Gate

**Target release:** `v0.3.0`
**Expected effort:** 3-5 focused hours
**Previous:** Phase 051 - Unified Transaction Editing UX
**Next:** Phase 053 - Credit Card Account Model
**Risk:** High, certification gate
**Runtime behavior change:** Defect fixes only
**Schema/persistence change:** None unless an owning earlier phase is amended first

## 1. Outcome

Certify the complete ordinary transaction product built through Phases 024-051 as financially correct, fast to enter, inspectable, editable, accessible and resilient.

This is a hard gate. Phase 053 may begin only after mandatory findings are resolved in their owning phases.

## 2. Authority under certification

```text
Categories / tags        024-026
Sign / lifecycle kernel  027
Income / Expense         028-032
Transfers                033-039
Pickers / short text     040-044
Time / entry flow        045-046
Templates                047-048
Detail                    049-050
Unified editing           051
```

Do not invent new architecture in the gate to hide an earlier defect.

## 3. Canonical semantic matrix

Seed synthetic accounts/categories/tags and prove direct persisted truth for:

### Income

```text
entered +100
account delta +100
POSTED
resolved INCOME category
```

### Cross-currency Income & Expense (including negative correction / rebate)

- foreign-currency input (`USD` -> `INR` account) in both explicit settled-amount and exchange-rate (`HALF_UP`) modes;
- canonical `TransactionRecord` stores settled account currency (`enteredMinorUnits` & `accountDeltaMinor`), while `transaction_exchange_fact` stores `foreignAmount`, `accountAmount`, exact `DIRECT` rate, derivation, and rounding delta;
- negative cross-currency correction/rebate enforces same-sign amounts and preserves `INCOME`/`EXPENSE` kind;
- no current-rate lookup required to reproduce history.

### Ordinary expense

```text
entered +100
account delta -100
POSTED
resolved EXPENSE category
```

### Expense rebate

```text
entered -25
account delta +25
kind EXPENSE
```

### Same-currency transfer

```text
1 TransferPairId
1 OUT leg  delta negative
1 IN leg   delta positive
2 stable TransactionIds
```

### Cross-currency transfer

- explicit source and destination amounts;
- exact historical FX fact/direction/rounding provenance;
- no current-rate lookup required to reproduce history.

### Fee

- separate EXPENSE linked to TransferPair;
- never third transfer leg.

## 4. Identity certification

Prove through create -> detail -> edit -> detail:

```text
Income/Expense TransactionId stable
TransferPairId stable
Transfer OUT TransactionId stable
Transfer IN TransactionId stable
```

Voiding retains those identities and changes lifecycle rather than deleting normal history.

## 5. Detail projection certification

For each representative transaction:

```text
persisted canonical aggregate
        ↓
Phase-049 detail
        ↓
Phase-050 screen
```

must agree on:

- logical identity;
- kind/status;
- entered money;
- accounts;
- category/history state;
- tags;
- description/payee;
- financial date/time;
- `TransactionExchangeFact` foreign amount / exact FX rate provenance for cross-currency Income/Expense;
- transfer legs/FX/fee where applicable.

Android must not need a second repository query to “fix” missing meaning.

## 6. Text/notes boundary certification

Prove canonical transaction row contains only the approved short text concepts:

```text
description
payee
```

No `memo`, `memo2`, Daily Note or SMS raw-text column may have appeared through templates/editor shortcuts.

## 7. Temporal certification

Test:

- date-only row;
- date + time row;
- leap day;
- device zone change after save;
- transfer temporal alignment;
- edit time only;
- edit financial date explicitly.

Historical `financialDate` must never shift because current device zone changes.

## 8. Entry-speed journey matrix

On a physical Android device perform and record friction for:

1. simple cash expense;
2. salary income;
3. cross-currency income and cross-currency expense (settled-amount and rate modes);
4. same-currency transfer;
5. cross-currency transfer;
6. expense from template;
7. five sequential expenses using Save & Continue;
8. transaction detail open (including cross-currency single and transfer rows);
9. edit expense (including FX modification) and cancel dirty changes;
10. edit transfer and save;
11. process recreation with dirty draft.

Treat repeated unnecessary sheets/focus jumps as defects.

## 9. Preference/template safety

Prove:

- hidden optional fields do not alter canonical defaults;
- required field cannot be hidden;
- template resolution patches a draft only;
- applying template never auto-saves;
- stale template never silently substitutes archived account/category;
- Save & Continue reset/carry policy is exact;
- no preference or template can bypass domain validation.

## 10. Failure injection

Inject at least:

- single transaction DB write failure;
- tag-relation write failure;
- transfer update failure between low-level leg operations;
- template lookup failure;
- detail query failure;
- rapid duplicate submit;
- process recreation during dirty edit.

Required result is either original persisted truth or one fully valid new truth. Never a half-written aggregate.

## 11. Database integrity proof

Run/check:

- foreign keys enabled;
- transaction/tag uniqueness;
- `transaction_exchange_fact` owned 1:1 only by `INCOME`/`EXPENSE`, matching `account_currency_id` and same-sign non-zero amounts, and unaffected by mutable global `currency_rate` edits;
- TransferPair -> exactly expected legs;
- linked fee validity;
- no hard-deleted normal history from UI operations;
- no duplicate aggregates from double-save;
- VOIDED rows excluded from canonical balances;
- no orphan tag links/templates.

Inspect representative rows directly, not only repository objects.

## 12. Accessibility / visual gate

Cover light/dark and relevant dynamic color states for:

- income editor (same-currency and cross-currency FX card);
- expense editor including rebate state and cross-currency FX card;
- transfer editor;
- category/account/tag pickers;
- template sheet;
- detail screen single (including FX provenance)/transfer/VOIDED;
- validation/failure states;
- keyboard-visible state;
- 200% font.

TalkBack order, touch targets, icon labels and predictive back must pass.

## 13. Performance gate

Use Phase-013 benchmark infrastructure where useful.

At minimum inspect:

- editor cold/warm open;
- picker opening on realistic category/account counts;
- Save & Continue repeated journey;
- detail load;
- edit load/save.

No full-table work or formatting loops may execute repeatedly during Compose recomposition.

Do not invent a numeric SLA without measured baseline. Record baseline and fix obvious regressions/jank.

## 14. Allowed fixes

Allowed:

- defects inside Phases 024-051;
- missing indexes proven by query plan;
- accessibility/layout fixes;
- transaction entry/detail/edit correctness fixes.

Forbidden:

- credit-card features;
- installment semantics;
- automation;
- Daily Notes;
- ledger/calendar/monthly/total/search surfaces;
- evidence/vault work.

A fundamental contract defect must amend the owning phase before code changes.

## 15. Completion checklist

- [ ] Financial semantic matrix matches direct SQLite truth.
- [ ] All canonical identities survive create/detail/edit/void as specified.
- [ ] Transfer aggregate remains atomic through create/edit/void.
- [ ] Detail read model/screen agree with persistence.
- [ ] Description/payee boundary is clean; no Memo exists.
- [ ] Temporal history is zone-stable.
- [ ] Save & Continue and template journeys are safe and fast.
- [ ] Failure injection leaves no partial aggregate.
- [ ] Accessibility/goldens/device journeys pass.
- [ ] No known Sev-1/Sev-2 ordinary transaction defect is waived.
- [ ] Repository verification and relevant device tests are green.

## 16. Release / handoff

After this gate passes, `v0.3.0` may be cut according to the master release ledger.

Phase 053 may assume a production-quality ordinary Income/Expense/Transfer product with canonical detail and edit routes. Credit-card behavior must extend these contracts rather than introducing a parallel transaction application.
