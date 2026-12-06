# Phase 036 - Transfer Entry Experience

**Expected effort:** 2-3 hours
**Previous:** Phase 035
**Next:** Phase 037 - Transfer Editing and Atomic Replacement
**Risk:** Medium/High - high-frequency financial UI
**Runtime behavior change:** Android users can create transfers
**Schema/persistence change:** none expected

## 1. Outcome

Add the production Android transfer-entry flow using the form, selector, motion, haptic and accessibility contracts established in M0. The screen is a presentation of `TransferService`; it does not calculate ledger signs or write SQL.

## 2. Inherited state

The service already validates source/destination, account lifecycle, amount, currency and cross-currency facts. The UI must surface those failures clearly and prevent obvious invalid submission early, but the service remains authoritative.

## 3. Target interaction

The transaction editor's Transfer mode must provide:

```text
Transfer
Source account
Destination account
Source amount
Destination amount / rate when currencies differ
Financial date
optional existing canonical text fields
Save
Save & Continue where the shared entry contract supports it
```

For same-currency accounts, show one amount field and derive equal leg amounts. For different currencies, reveal the bounded cross-currency control only after both accounts are selected.

## 4. Files in scope

### Create/modify
- transfer route/screen/view-model/state/action files under `androidApp/.../feature/transactions/`;
- transfer-specific selector/composable pieces only if the shared components cannot express the interaction cleanly;
- previews and screenshot/UI tests.

### Reuse
- `HouseholdMoneyField`;
- account selector sheet;
- date controls already established by income/expense entry;
- motion/haptics/accessibility contracts;
- `TransferService`.

### Do not modify
- transfer SQL/domain rules to make UI easier;
- account/category models;
- fees/edit/delete;
- tags/templates/repeat/installments;
- analytics.

## 5. UI state model

State should distinguish:
- selected source/destination;
- account currencies;
- source amount text/parsed value;
- cross-currency destination amount or rate input;
- date;
- dirty state;
- submitting state;
- field-level validation;
- terminal success/error effect.

Do not store canonical `MoneyAmount` as a formatted string. Parse at the ViewModel/application boundary using existing money input rules.

## 6. Interaction rules

- selecting source removes it from valid destination choices;
- changing source/destination currency recomputes which amount controls are visible, but never silently overwrites already-entered cross-currency values without clear state handling;
- Save is disabled during submission and duplicate taps cannot create two transfers;
- service validation errors map to the relevant field/surface;
- successful save uses one semantic confirmation haptic and concise motion;
- back with dirty state follows the established discard-confirmation contract;
- IME flow moves amount -> next relevant control and never traps focus behind a sheet.

## 7. Visual design

Transfer should be visually distinct through hierarchy/iconography, not a circus of colors. Source and destination should read as a directional pair. Use Material 3 Expressive where it clarifies hierarchy; keep the high-frequency amount/account interaction quiet and fast.

Required preview/golden states:
- empty same-currency;
- populated same-currency;
- cross-currency controls visible;
- validation error;
- submitting;
- dark theme;
- representative 200% font/wide state where existing visual infrastructure supports it.

## 8. Accessibility

TalkBack must announce source/destination roles, account names/balances through existing safe display models, amount currency, errors and Save state. Direction cannot rely on arrows/color alone. Predictive back and sheet dismissal must remain coherent.

## Debug demo acceptance

From PFETL Demo, use the production form to post a same-currency transfer between Main Checking and Emergency Savings. Add a valid cross-currency sample through the Phase 035 service or rate repository if INR/USD fixtures need further facts, then verify both the available-rate and missing-rate paths. Preserve the existing paired transfer for later list and detail QA.

## 9. Tests

Required ViewModel/UI tests:
- source cannot be destination;
- same-currency shows one amount path;
- cross-currency reveals correct fields;
- invalid amount blocks/returns field error;
- service failure shown without clearing user input;
- duplicate Save while submitting produces one service call;
- success clears/navigates according to Save vs Save & Continue contract;
- dirty back confirmation;
- screenshot states above.

Manual device proof: create one same-currency and one cross-currency synthetic transfer, then inspect both account balances and the paired transaction detail.

## 10. Non-goals

No edit/delete/fee UI, no templates, no scheduling, no evidence, no transfer analytics.

## 11. Completion checklist

- [ ] Transfer creation is fast and understandable on a physical/emulated Android device.
- [ ] UI delegates all financial construction to `TransferService`.
- [ ] Same/cross-currency flows are unambiguous.
- [ ] Duplicate submission is prevented.
- [ ] Accessibility, predictive back, IME and screenshot gates pass.

## 12. Commit

`feat(android): add transfer entry experience`

## 13. Handoff to Phase 037

Phase 037 may assume users can create valid transfers and the app can load a pair as a logical aggregate. It must add edit semantics while preserving pair identity and atomicity.
