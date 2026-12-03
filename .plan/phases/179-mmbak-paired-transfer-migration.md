# Phase 179 - MMBAK Paired Transfer Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 178 - MMBAK Income, Expense, Rebate and Opening-Balance Migration  
**Next:** Phase 180 - MMBAK Transfer Fee Group Migration  
**Risk:** Aggregate identity reconstruction  
**Release result:** Every valid Money Manager transfer group becomes exactly one canonical TransferPair with two stable physical legs, preserving source group provenance and rejecting heuristic pairing.


## 1. Outcome

Migrate source transfer groups using `txUidTrans` as the only pairing authority.

Later reference:

```text
161 non-empty txUidTrans groups
161 DO_TYPE 3 rows
161 DO_TYPE 4 rows
```

Every observed group contains exactly one type 3 and one type 4.

## 2. Never pair heuristically

Forbidden pairing signals:

- same date;
- same amount;
- adjacent rowids;
- same description;
- source transaction UID similarity.

Only shared non-empty `txUidTrans` establishes the aggregate.

## 3. Canonical identities

For each group reserve:

```text
source entity kind TRANSFER_GROUP + txUidTrans
→ TransferPairId

INOUTCOME.uid(type3)
→ TRANSFER_OUT TransactionId

INOUTCOME.uid(type4)
→ TRANSFER_IN TransactionId
```

Preserve all three mappings. `txUidTrans` is not equal to either leg UID and never becomes canonical TransferPairId directly.

## 4. Group validation

A committable group must have:

- exactly two rows;
- one DO_TYPE 3;
- one DO_TYPE 4;
- both source Accounts resolvable;
- no same Account self-transfer unless canonical model explicitly supports it and source evidence proves it;
- coherent source grouping/currency/date fields;
- exact source amounts parseable.

Any malformed group is one blocking aggregate issue, not two independently imported transactions.

## 5. Account direction

Source type 3 maps to canonical `TRANSFER_OUT`; type 4 maps to `TRANSFER_IN` according to the confirmed reference grouping. Validate the source Account/counterpart fields and canonical Account mappings rather than infer direction from sign.

## 6. Same-currency reference behavior

The supplied reference's 161 transfer groups are all between source Accounts using the same source currency. Therefore private-reference certification covers same-currency equality only.

For same-currency:

```text
abs(out entered amount)
==
abs(in entered amount)
```

according to the exact canonical transfer magnitude contract. A mismatch is blocking.

## 7. Cross-currency future backups

The canonical model supports cross-currency TransferPair + exact rate facts, but the supplied MMBAK fixture has zero cross-currency transfer groups. Therefore do not invent a mapping for `IN_ZMONEY`, `AMOUNT_ACCOUNT` or rate direction solely from unused/ambiguous columns.

If a future MMBAK contains cross-currency transfer evidence not covered by a proven mapping, dry-run must report `UNSUPPORTED_CROSS_CURRENCY_TRANSFER_SOURCE_ENCODING` rather than manufacture an FX fact.

## 8. Date/time

Both legs must resolve to the same logical transfer financial date unless source evidence explicitly proves a supported boundary case. If dates disagree, aggregate is review/blocking. Do not independently shift legs.

## 9. Descriptions

Canonical Transfer may present source description provenance, but do not require two leg descriptions to be identical. Prefer the aggregate/editor's canonical transfer description policy. Preserve raw text in migration observation for reconciliation if needed.

## 10. Atomic commit

`TransferPair` + both leg `TransactionRecord`s + three provenance mappings commit atomically inside `household.db` using the already-certified Transfer repository/service invariants.

Never insert one leg first and plan to "fix" the other later.

## 11. Idempotence/conflict

Rerunning the same group reuses Pair and leg IDs. Any later source mutation to leg Account, amount, date, currency or membership hard-conflicts. A new transfer group inserts normally.

Longitudinal reference proves 146 groups in earlier backup and 161 later, with 15 new groups and no removed old transfer UIDs.

## 12. Tests

- exact 3+4 group maps to one Pair;
- source group UID not confused with transaction UID;
- malformed 3+3 / 4+4 / singleton / triple group blocks;
- same-currency mismatch blocks;
- synthetic unsupported cross-currency source emits typed issue;
- commit failure between rows rolls back Pair + both legs + mappings;
- earlier→later import creates only 15 additional Pairs;
- rerun creates zero duplicates.

## 13. Completion checklist

- [ ] Pairing uses only txUidTrans.
- [ ] Exactly one OUT + one IN per canonical Pair.
- [ ] Leg and Pair identities remain stable across imports.
- [ ] Same-currency amount invariant is exact.
- [ ] Unsupported FX source encoding fails safely.
- [ ] Aggregate commits atomically.

## 14. Handoff

Phase 180 may now attach source fee groups to an already mapped TransferPair and create the fee Expense exactly once.
