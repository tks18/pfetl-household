# Phase 064 - Debit Card Entry and Usage Experience

**Target release:** `v0.4.0`
**Expected effort:** 2-3 focused hours
**Previous:** Phase 063 - Debit Card Purchase Semantics
**Next:** Phase 065 - Installment Plan Financial Model
**Risk:** Medium: UX routing clarity
**Schema/persistence change:** No new financial schema

## Outcome

Make debit cards feel native in the existing expense editor without teaching the UI a second accounting model.

## Picker presentation

The Account picker may show eligible debit-card instruments alongside direct ledger Accounts. Each debit-card row must make the funding relationship understandable without visual clutter, for example:

```text
Debit Card •••• 1234
funded by Primary Bank
```

Do not display debit card as having an independent spendable balance unless a future derived read model intentionally shows the linked funding Account balance.

## Typed selection state

Use a typed selection model, e.g.:

```kotlin
sealed interface ExpenseAccountSelection {
    data class Direct(val accountId: AccountId) : ExpenseAccountSelection
    data class DebitCard(val instrumentAccountId: AccountId) : ExpenseAccountSelection
}
```

The ViewModel submits the typed selection to the application resolver from Phase 063. It does not substitute funding Account IDs itself.

## Editor behavior

- normal amount/category/date/payee/description behavior remains Phase 046 authority;
- debit-card selection does not introduce extra required financial fields;
- if selected profile becomes invalid before Save, show actionable validation and retain draft;
- Save & Continue may preserve instrument using the existing carry-forward policy;
- edit mode loads the historical payment instrument if one was recorded, even if the profile is now archived;
- an archived historical instrument is displayable but cannot be selected for a new transaction without explicit restoration/relink.

## Detail presentation

Transaction Detail should display both concepts when provenance exists:

```text
Paid with: Debit Card •••• 1234
Posted to: Primary Bank
```

This is presentation only. Search/ledger phases later may choose a concise representation, but canonical detail remains unambiguous.

## Error/empty states

Cover:

- no configured debit cards;
- debit card with missing funding Account;
- archived funding Account;
- profile relinked after historical purchase;
- currency mismatch discovered before save.

## Debug demo acceptance

Provide a debit card linked to a seeded funding account in PFETL Demo. Post through the normal expense form and verify the funding account receives the balance delta.

## Accessibility and device acceptance

Required:
- TalkBack announces instrument and funding Account distinctly;
- 200% font does not truncate the financial relationship beyond comprehension;
- keyboard/IME and predictive back retain draft semantics;
- screenshot/golden coverage for direct Account vs debit-card selection, invalid link, edit of historical instrument;
- physical Android test creates a debit-card expense and verifies funding Account balance changed while instrument did not.


## Completion checklist

- [ ] Debit cards appear through typed selection, not Account-ID substitution in Compose.
- [ ] Funding relationship is understandable in picker/detail UI.
- [ ] Invalid profile retains draft and blocks save.
- [ ] Historical instrument remains displayable after relink/archive.
- [ ] Save & Continue/edit reuse existing transaction services.
- [ ] Accessibility and physical-device flow pass.

## Handoff to the next phase

Debit-card routing and UX are complete. Phase 065 can introduce installment planning independently of payment-instrument UX.
