# Phase 176 - MMBAK Account Behavior, Credit and Debit Link Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 175 - MMBAK Accounts, Groups and Currency Migration  
**Next:** Phase 177 - MMBAK Categories and Historical Reference Preservation  
**Risk:** Financial classification migration  
**Release result:** Source account/group behavior is converted into explicit canonical classification/behavior/profile contracts with ambiguous or unobserved cases surfaced for review instead of guessed.


## 1. Outcome

Interpret the source Account taxonomy after structural identity exists. Numeric source `ASSETGROUP.TYPE` remains provenance; this phase is the only place allowed to translate confirmed source semantics into canonical behavior.

## 2. Confirmed taxonomy

For the supplied schema/live UI, source Group types correspond to concepts such as Bank Account, Credit Card, Debit Card, Savings, Loan, Prepaid/Top-up, Overdraft, Insurance, Cash, Others and legacy investment groupings. Custom groups commonly use TYPE 0.

Do not create canonical enums mirroring all source codes.

## 3. Mapping table

Maintain one explicit migration mapping table in source adapter code, conceptually:

```text
source semantic        classification   behavior
normal/cash/bank/etc   ASSET            STANDARD
loan/overdraft         LIABILITY        STANDARD
credit card            LIABILITY        CREDIT_CARD
debit card             ASSET            DEBIT_CARD instrument contract
```

Custom/unknown TYPE values default only when corroborated by the source group semantics defined in the mapping authority; otherwise emit `ACCOUNT_BEHAVIOR_REVIEW_REQUIRED`.

## 4. Credit-card profile

For confirmed credit-card Accounts create `CreditCardProfile` using:

```text
CARD_DAY_FIN  -> statement close anchor
CARD_DAY_PAY  -> payment due anchor
cardAssetUid  -> candidate payment Account
IS_CARD_AUTO_PAY -> candidate auto-pay state
```

Validate day anchors through the Phase-054 billing engine rather than parsing arbitrary integers into profile state.

The later reference contains five Accounts in the credit-card group; four have non-default close/due days and resolve `cardAssetUid` to an existing bank Account, while one empty/system-looking row has no transactions and default-like fields. **Do not silently drop the empty row.** Import it with explicit review if profile fields are insufficient for a production credit-card profile.

## 5. Payment-account link

`cardAssetUid` is a source link, not canonical identity. Resolve via Phase-174/175 mapping.

Blocking/review conditions:

- target UID missing;
- target resolves to self;
- target is not a balance-bearing Account;
- target currency/profile combination violates canonical card rules.

Do not invent a payment Account.

## 6. Debit-card profile

Source Group TYPE for Debit Card is confirmed by source taxonomy/live UX, but the supplied latest reference contains **zero actual Accounts in that group**. Therefore the mapper is implemented and unit-tested synthetically but private-reference certification must report `0 observed debit-card Accounts` rather than claiming a real fixture.

For a debit-card source row:

- canonical Account behavior becomes `DEBIT_CARD`;
- `cardAssetUid` is interpreted as candidate funding Account only if it resolves and satisfies Phase-062 rules;
- missing/invalid funding link is review-blocking;
- debit instrument never gains an independent ledger balance.

## 7. Loans/overdrafts and custom groups

Known liability-like source group types map to `LIABILITY + STANDARD` only where the source taxonomy is confirmed. A custom TYPE 0 group is **not** automatically liability because its name happens to contain a word such as "loan". Names are display text, not financial classifiers.

Ambiguous custom groups remain review issues with a proposed default only if the migration UX makes the decision explicit.

## 8. Transfer-as-expense source flag

`IS_TRANS_EXPENSE` is preserved as source provenance and mapped to the canonical reporting policy only where its meaning is confirmed by the Money Manager account setting workflow. It never changes ledger transaction kind.

No source flag may cause a transfer to be imported as EXPENSE.

## 9. Auto-pay source flag

`IS_CARD_AUTO_PAY` may initialize the canonical auto-settlement preference only after a valid card profile and payment Account exist. If the source says auto-pay but the payment link is invalid, migrate the profile with auto-pay disabled + blocking attention rather than create unsafe scheduled behavior.

## 10. Local divergence on later import

Account behavior/classification is high-risk metadata. A later source snapshot that proposes a behavior/classification change after PFETL local edits is always `CONFLICT_REVIEW`; do not automatically flip ASSET↔LIABILITY or STANDARD↔CARD.

## 11. Tests

- known bank/cash-like source maps ASSET+STANDARD;
- known loan/overdraft maps LIABILITY+STANDARD;
- credit card maps LIABILITY+CREDIT_CARD;
- valid card days/profile link map exactly;
- invalid day is review-blocking;
- missing `cardAssetUid` for a real configured card is surfaced;
- empty/system-looking card Account is not deleted automatically;
- synthetic debit card routes funding link and has no ledger balance;
- unknown group type cannot be guessed from Account name;
- auto-pay never enables without valid payment target.

## 12. Manual acceptance

Private dry-run should report credit-card candidates and zero observed debit-card Accounts without exposing names in logs. Review UI may show names only while the user is actively reviewing migration.

## 13. Completion checklist

- [ ] Canonical behavior uses typed PFETL enums, not source numbers.
- [ ] Card profile fields pass canonical validators.
- [ ] Payment/funding links resolve through provenance mappings.
- [ ] Debit cards remain instruments.
- [ ] Ambiguous Accounts cannot silently choose classification.
- [ ] Source reporting/auto-pay flags cannot alter ledger semantics.

## 14. Create / modify / do not modify

Create a migration-only `MmbakAccountBehaviorMapper` (or equivalent) whose output is a typed candidate such as:

```kotlin
data class AccountBehaviorMigrationCandidate(
    val accountId: AccountId,
    val classification: AccountClassification,
    val behavior: AccountBehavior,
    val creditCardProfile: CreditCardProfileDraft?,
    val debitCardProfile: DebitCardProfileDraft?,
    val sourceReportingPolicy: SourceReportingPolicyCandidate?,
    val issues: List<MigrationIssue>,
)
```

Use existing Account/profile application services for canonical validation. Do not introduce source TYPE into `AccountClassification` or `AccountBehavior` enums.

Do not modify statement/outstanding engines, settlement persistence, debit routing or WorkManager logic.

## 15. Behavior mapping ownership

Put the source-code→canonical-behavior table in one migration source module with exhaustive tests. UI code never switches on raw `ASSETGROUP.TYPE`.

The mapping table must distinguish:

```text
CONFIRMED
CONFIRMED_BUT_UNOBSERVED_IN_PRIVATE_FIXTURE
AMBIGUOUS_REVIEW_REQUIRED
UNSUPPORTED
```

so a future source type cannot accidentally fall through to ASSET+STANDARD.

## 16. Profile update transaction

For each mapped Account, classification/behavior + specialized profile creation/update must commit atomically in `household.db`. A credit-card Account cannot be left as `CREDIT_CARD` with a half-created invalid profile because a later statement-day write failed.

On later snapshot re-import, profile metadata updates obey local-divergence detection. Financial history is never rewritten to accommodate a profile change.

## 17. Failure taxonomy

At minimum:

```text
UNKNOWN_ACCOUNT_GROUP_TYPE
AMBIGUOUS_ACCOUNT_CLASSIFICATION
INVALID_CARD_CLOSE_DAY
INVALID_CARD_DUE_DAY
CARD_PAYMENT_ACCOUNT_UNRESOLVED
CARD_PAYMENT_ACCOUNT_SELF_REFERENCE
DEBIT_FUNDING_ACCOUNT_UNRESOLVED
DEBIT_FUNDING_ACCOUNT_INVALID
AUTO_PAY_WITHOUT_VALID_PAYMENT_ACCOUNT
LOCAL_ACCOUNT_BEHAVIOR_DIVERGENCE
```

Severity is blocking whenever downstream transaction balance semantics would differ based on the unresolved classification.

## 18. Manual acceptance matrix

Inspect one source example from each actually observed behavior class in the private backup without writing names to logs. Confirm:

- ordinary balance-bearing Accounts receive expected ASSET/STANDARD mapping;
- each configured credit card has close/due/payment-link candidate;
- empty/system-looking credit-card row is surfaced for review rather than discarded;
- private reference reports zero observed debit-card Accounts;
- unknown/custom groups do not get classified from display name heuristics.

## 19. Performance

Behavior mapping is O(Account count) with indexed Group/Account mapping lookup. Do not query the source Group table once per Account; load the bounded 20-group mapping or use indexed join/query projection.


## 20. Handoff

Phase 177 can now map Category history independently; Phase 178 may rely on final Account classification when deriving account deltas/opening-balance semantics.
