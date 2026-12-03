# Phase 181 - MMBAK Credit, Debit and Installment-State Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 180 - MMBAK Transfer Fee Group Migration  
**Next:** Phase 182 - MMBAK Budgets, Tags and Remaining Used State Migration  
**Risk:** Specialized state migration  
**Release result:** Card/debit specialized state is initialized from confirmed source fields and canonical migrated ledger; unused installment schema does not manufacture installment plans.


## 1. Outcome

Finish specialized Account/card/debit state that depends on transactions now being available. Do not duplicate Phase 176 profile identity work.

## 2. Credit-card state

Use migrated canonical card Account + `CreditCardProfile` to recompute current outstanding and statement/payable read models from canonical transactions. Do **not** import a source cached balance as canonical truth.

Source close/due anchors already mapped in Phase 176 remain profile input.

## 3. Statement reconstruction

For each card:

```text
migrated EXPENSE card purchases
migrated rebates
migrated transfers into card liability
migrated opening balance if any
→ canonical raw balance / statement engine
```

If source has a displayed/cached card amount field, it is reconciliation evidence only. Phase 190 later proves parity.

## 4. Settlement provenance

A transfer into a credit-card Account is **not automatically** a `CardSettlement` merely because of direction. Use only source evidence that can prove the source operation is a card payment/settlement. The supplied backup contains transfer traffic in card-related contexts but direction alone was previously proven insufficient.

If source MMBAK does not carry a reliable settlement-to-statement key, migrate the transfer as a normal TransferPair and let reconciliation/reporting show outstanding movement without fabricating a `CardSettlement` link.

## 5. Recognition policy

Source `IS_TRANS_EXPENSE`/relevant account setting may initialize the canonical card/transfer reporting policy only where its meaning was confirmed by Phase 176. Do not derive recognition policy from transaction patterns.

## 6. Debit-card state

The supplied latest reference has zero Accounts in the confirmed Debit Card source group. Therefore:

- no private reference debit-card usage provenance is invented;
- synthetic tests validate source-group/link mapper;
- a future backup with debit-card Accounts requires valid funding Account link before canonical specialized state is committable.

## 7. Installment source fields

`INOUTCOME` contains:

```text
CARDDIVIDMONTH
cardDivideUid
CARD_DIVIDE_MONTH_STR
```

but the supplied latest backup has **zero rows with non-default/non-empty installment linkage**.

Therefore M14 does not infer `InstallmentPlan` from empty/default columns. `REPEATTRANSACTION` is also empty and is unrelated to installment plan creation.

## 8. Future installment MMBAK

If another source backup contains non-default installment evidence, unsupported encodings are surfaced as `INSTALLMENT_SOURCE_ENCODING_UNPROVEN` until separately archaeologized. Do not guess plan total/count/anchor from partial fields.

This may leave ordinary card Expense transactions migrated correctly while specialized installment provenance remains unresolved.

## 9. Auto-pay

Auto-pay preference may be migrated only when source flag + valid payment Account/profile satisfy Phase-060 prerequisites. Migration never immediately executes an automatic settlement.

On first app start after migration, WorkManager reconciliation sees canonical state normally; migration must avoid creating a duplicate settlement for historical due dates.

## 10. Tests

- card outstanding derived from migrated ledger, not copied cache;
- close/due profile survives migration;
- transfer direction alone never creates CardSettlement;
- supplied fixture creates zero InstallmentPlans;
- synthetic installment source encoding without authority is flagged, not guessed;
- synthetic debit card requires valid funding link;
- auto-pay not enabled when payment Account unresolved;
- specialized read models reconcile to canonical ledger.

## 11. Completion checklist

- [ ] Cards remain liability Accounts with derived outstanding.
- [ ] No shadow card ledger imported.
- [ ] Settlement links require evidence, not direction heuristic.
- [ ] Empty installment schema produces zero plans.
- [ ] Debit behavior remains evidence-bounded.
- [ ] Historical migration cannot trigger new financial operations automatically.

## 12. Data ownership after migration

After M14, specialized state ownership remains exactly where earlier milestones placed it:

```text
CreditCardProfile -> Account/card domain
CardStatement     -> derived read model
CardSettlement    -> explicit proven settlement provenance only
DebitCardProfile  -> instrument/funding relationship
InstallmentPlan   -> only when actual plan evidence is proven
```

Do not persist source-derived statement balance/outstanding caches merely to simplify reconciliation.

## 13. Source field matrix

Create an explicit migration matrix documenting for each specialized source column:

```text
source column
observed/non-observed
canonical destination
validation rule
provenance-only vs mapped
```

At minimum cover:

```text
CARD_DAY_FIN
CARD_DAY_PAY
IS_TRANS_EXPENSE
IS_CARD_AUTO_PAY
cardAssetUid
CARDDIVIDMONTH
cardDivideUid
CARD_DIVIDE_MONTH_STR
```

A column with no observed non-default values cannot silently become canonical behavior.

## 14. Historical card transaction classification

Card purchases are already canonical EXPENSE transactions on a liability Account. Do not create `CARD_PURCHASE` transaction kinds or copy source card-specific transaction fields into a shadow table.

Rebates remain signed EXPENSE corrections. Transfers remain TransferPairs. This phase only initializes specialized read/profile/provenance state around those canonical records.

## 15. Startup/reconciliation boundary

After migration commit, background automation must begin from canonical current state without replaying historical source operations. Explicitly mark imported historical auto-pay/automation provenance so WorkManager evaluates only due/current canonical obligations under the Phase-060/082 eligibility rules.

The first post-migration worker run must be covered by a test ensuring no duplicate historical settlement/materialization appears.

## 16. Failure taxonomy

```text
CARD_PROFILE_INCOMPLETE
CARD_PAYMENT_LINK_UNPROVEN
SETTLEMENT_PROVENANCE_UNPROVEN
DEBIT_PROFILE_UNOBSERVED_FIXTURE
INSTALLMENT_SOURCE_ENCODING_UNPROVEN
AUTO_PAY_NOT_SAFE_TO_ENABLE
```

Unsupported specialized state is visible in migration review while ordinary underlying ledger rows may still be valid.

## 17. Manual acceptance

For private credit-card Accounts, inspect statement close/due configuration and recomputed outstanding against canonical balances. Confirm zero InstallmentPlans are created and no source cached balance is written to the Account table.

## 18. Non-goals

No reconciliation sign-off here; M15 owns parity. No reverse engineering of unused installment/repeat enum values. No synthetic debit-card history. No historical auto-pay execution.


## 19. Handoff

Phase 182 can now migrate the remaining actually used non-ledger source state while leaving empty/unsupported feature tables untouched.
