# Phase 178 - MMBAK Income, Expense, Rebate and Opening-Balance Migration

**Target release:** `v0.15.0`
**Expected effort:** 8-12 focused hours
**Previous:** Phase 177 - MMBAK Categories and Historical Reference Preservation
**Next:** Phase 179 - MMBAK Paired Transfer Migration
**Risk:** Canonical financial-history migration
**Release result:** Non-transfer source ledger rows map deterministically into canonical signed transactions without changing source financial meaning, including negative income corrections, expense rebates and opening balances.


## 1. Outcome

Map source `INOUTCOME` kinds:

```text
DO_TYPE 0 -> INCOME
DO_TYPE 1 -> EXPENSE (except rows reserved as transfer fee by Phase 180)
DO_TYPE 7 -> OPENING_BALANCE
```

The later reference contains 180 / 804 / 49 rows respectively.

## 2. Architecture amendment inherited here

Fresh M14 archaeology found **23 negative DO_TYPE=0 rows** used as income-side deductions/corrections. Phase 027/028/029 and M6 Income analytics are amended in the consolidated authority so INCOME accepts any non-zero signed entered amount:

```text
INCOME +100 -> delta +100
INCOME  -25 -> delta  -25
```

Do not translate negative source INCOME to EXPENSE.

## 3. Exact amount parsing

`ZMONEY` is parsed as `BigDecimal` text and converted to exact Account-currency minor units using that Currency's scale.

Rules:

- reject NaN/Infinity/non-numeric strings;
- reject non-zero precision beyond supported currency scale unless an explicit source-compatible rounding rule is proven;
- reject overflow;
- zero INCOME/EXPENSE is invalid unless source archaeology explicitly proves a meaningful zero row, in which case flag review rather than silently discard.

Never use `Double` as canonical amount.

## 4. INCOME mapping

For DO_TYPE 0:

```kotlin
// Mapped via CategorizedAmountSpec.AccountCurrency(...) for same-currency MMBAK rows
```

```text
kind = INCOME
enteredAmountMinor = signed source amount
accountDeltaMinor = enteredAmountMinor
category kind = INCOME
```

Positive = normal income. Negative = correction/deduction. Source Category identity remains Income.

## 5. EXPENSE mapping

For ordinary DO_TYPE 1 not belonging to the observed transfer-fee aggregate:

```text
kind = EXPENSE
enteredAmountMinor = signed source amount
accountDeltaMinor = checkedNegate(entered)
category kind = EXPENSE
```

For native-currency MMBAK rows, instantiate `CategorizedAmountSpec.AccountCurrency(...)` (no fabricated `TransactionExchangeFact`).

The supplied latest reference contains one negative expense row, which therefore becomes a canonical EXPENSE rebate/correction, not Income.

## 6. Opening balance

Shan explicitly confirmed `DO_TYPE=7` means opening balance. It is excluded from Income/Expense/Transfer analytics and affects Account raw balance.

For source Accounts whose canonical classification is ASSET/standard in the supplied reference, source signed amount maps directly to canonical raw opening balance.

For a future liability Account with source DO_TYPE 7, do **not** assume whether the source stores "amount owed positive" or raw signed balance. If source semantics cannot be corroborated, emit `LIABILITY_OPENING_SIGN_REVIEW_REQUIRED` and block that Account's opening migration until reviewed.

The supplied reference has no DO_TYPE 7 rows on confirmed liability card Accounts, so no private fixture proves a liability-opening encoding.

## 7. Dates

Primary financial date comes from valid source `WDATE` calendar date. `ZDATE` epoch millis is retained as provenance/cross-check.

If `WDATE` is missing/invalid but `ZDATE` is valid, migration may derive a candidate date only through an explicit source-zone policy shown in dry-run. Never reinterpret old dates through today's device zone silently.

## 8. Description/payee/source fields

`ZCONTENT` maps to the canonical short description only within current length/normalization rules. Source fields that cannot be proven as canonical payee/memo semantics remain provenance and do not populate unrelated PFETL fields.

SMS parse/origin fields are not migrated into canonical transaction text merely because columns exist.

## 9. Source deletion flags

`INOUTCOME.IS_DEL` is observed as NULL/0 in supplied rows. Do not invent a delete mapping from undocumented values. Preserve raw lifecycle field and map only confirmed source rows; unsupported lifecycle values become review issues.

## 10. Category constraints

- DO_TYPE 0 requires resolved INCOME category or explicit unresolved historical provenance path;
- DO_TYPE 1 requires resolved EXPENSE category or unresolved path;
- DO_TYPE 7 has no Category.

No category-kind coercion.

## 11. Fee reservation

Before mapping DO_TYPE 1, Phase 180-compatible preclassification identifies any row participating in a non-empty `txUidFee` group. Reserve those rows from ordinary Expense commit so they are created exactly once as transfer-linked fee Expense.

The reference has one fee group with types `3,4,1`.

## 12. Idempotence

Transaction source key is `INOUTCOME.uid`.

Existing mapping + identical financial semantic hash = no-op.

Existing mapping + any change to kind, Account, Category, signed amount, financial date, currency or transfer/fee grouping = `HARD_TRANSACTION_CONFLICT`.

Do not edit migrated financial history on later MMBAK import.

## 13. Transaction semantic hash

Include only financial meaning, for example:

```text
DO_TYPE
account UID
category UID
to-account UID where relevant
signed exact amount
currency UID
financial date
transfer group UID
fee group UID
```

Exclude source sync timestamps and device bookkeeping.

## 14. Tests

- positive income maps +delta;
- negative income maps negative INCOME + negative delta;
- positive expense maps negative delta;
- negative expense maps positive delta while kind stays EXPENSE;
- opening balance maps and stays excluded from income/expense analytics;
- invalid amount/date blocks candidate;
- category-kind mismatch blocks;
- fee row is reserved, not double-imported;
- rerun is idempotent;
- changed existing source financial row hard-conflicts;
- asset opening-balance reconciliation equals source fixture.

## 15. Completion checklist

- [ ] Signed income correction is preserved as INCOME.
- [ ] Rebate is preserved as EXPENSE.
- [ ] Opening balance uses dedicated kind.
- [ ] All amounts are exact minor units.
- [ ] Dates are stable LocalDate semantics.
- [ ] Fee rows are reserved for Phase 180.
- [ ] Financial source mutation never silently edits canonical history.

## 16. Handoff

Phase 179 now owns only DO_TYPE 3/4 transfer rows and can build logical TransferPairs without competing with Phase 178 for row ownership.
