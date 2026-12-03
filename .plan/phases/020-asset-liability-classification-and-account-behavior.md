# Phase 020 - Asset/Liability Classification and Account Behavior

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 019  
**Next:** Phase 021 - Account Visibility, Include-in-Totals and Historical Lifecycle  
**Risk:** High  
**Runtime behavior change:** Accounts gain explicit financial classification/behavior semantics  
**Schema/persistence change:** Yes - account classification/behavior columns or normalized profile discriminator

## 1. Outcome

Separate **what an account is financially** from **how it is grouped visually**. Add explicit asset/liability classification and a bounded behavior discriminator that later phases can extend with credit/debit profiles.

## 2. Why group kind is insufficient

A custom group name/type must not determine accounting sign. Grouping is presentation/organization; classification is financial semantics. Likewise a CREDIT_CARD group hint does not itself contain closing/payment behavior.

## 3. Target model

```text
AccountClassification = ASSET | LIABILITY
AccountBehavior = STANDARD | CREDIT_CARD | DEBIT_CARD
```

B1 starts deliberately small. Savings, cash, bank, loan etc. can be represented through group + classification unless they require distinct financial mechanics. Do not create an enum for every Money Manager source TYPE.

Rules:
- classification determines how account balance contributes to net asset/liability summaries later;
- behavior determines eligibility for specialized profile records later;
- group kind may suggest defaults in UI but never silently overrides stored classification/behavior;
- changing classification is a deliberate configuration operation and does not rewrite transactions.

## 4. Persistence

Extend Account schema via migration with non-null classification/behavior for new rows. Because existing rows may exist from Phase 019 tests/dev data, migration must choose an explicit safe transitional default (`ASSET`, `STANDARD`) and tests must prove it. This default is development-schema compatibility, not Money Manager migration logic.

Use CHECK constraints. Do not add credit-card closing/payment fields here.

## 5. Application policy

Create validation policy for allowed group-kind/behavior combinations only where truly invalid. Avoid over-constraining custom groups. Example: CREDIT_CARD behavior may live in any group if user deliberately configures it; group kind is not identity.

## 6. Tests

- asset vs liability round-trip;
- standard/credit/debit behavior round-trip;
- invalid persisted enum rejected loudly;
- group change does not alter classification;
- classification change preserves account ID and transactions (none yet);
- migration gives documented defaults to existing Phase-019 rows;
- no card profile fields added.

## 7. Non-goals

No balance sign calculation yet, no account totals, no card/debit linked-account behavior, no transfer-as-expense, no UI.

## 8. Completion checklist

- [ ] Classification is independent of group.
- [ ] Behavior is independent of group.
- [ ] Source ASSETGROUP numeric TYPE is not copied as domain enum.
- [ ] Migration is explicit and tested.
- [ ] Specialized card data remains deferred.
- [ ] `verifyFast` passes.

## 9. Handoff to Phase 021

Phase 021 may assume Account has identity, group, currency, classification and behavior. It must separate lifecycle, selector visibility and inclusion in Accounts totals rather than collapsing them into one hidden/deleted flag.
