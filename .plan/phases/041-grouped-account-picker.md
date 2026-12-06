# Phase 041 - Grouped Account Picker

**Expected effort:** 3-4 focused hours
**Previous:** Phase 040 - Hierarchical Category Picker
**Next:** Phase 042 - Tag Picker and Tag Chips
**Risk:** Medium
**Runtime behavior change:** Yes
**Schema/persistence change:** No

## 1. Outcome

Build the canonical account-selection experience for transaction entry. The picker must expose grouped, eligible accounts with useful balance/currency context while keeping account eligibility rules in the application/domain layer rather than in Compose.

Expose the Phase 039 fee in transfer creation and editing through the shared account and expense category pickers.

## 2. Inherited state

- account groups, account lifecycle, selector visibility and balance queries exist from Phases 018-023;
- income/expense/transfer services already validate account semantics;
- transfer entry needs source and destination pickers with same-account exclusion;
- Phase 040 established the sheet/navigation interaction pattern.

## 3. Target state

One reusable picker supports these roles:

```text
INCOME_DESTINATION
EXPENSE_SOURCE
TRANSFER_SOURCE
TRANSFER_DESTINATION(excluding source)
TRANSFER_FEE_PAYER
```

The role is converted to an application query/policy. Compose receives already-eligible rows.

Each row may show:
- account name;
- group label where useful;
- currency;
- current balance using canonical formatter;
- behavior hint only when meaningful (for example card/debit later).

## 4. Files and symbols in scope

### Create
- `shared/.../account/application/AccountSelectionRole.kt`
- `shared/.../account/application/ListSelectableAccounts.kt`
- `androidApp/.../transaction/account/AccountPickerSheet.kt`
- picker state/tests/previews

### Modify
- income, expense and transfer editor account-field wiring
- transfer fee draft, existing-fee loading, validation feedback, and command wiring
- account read repository only for a focused selectable-account query

### Do not modify
- account lifecycle or include-in-totals policy
- balance arithmetic
- card/debit behavior not yet implemented
- account settings UI
- transfer service validation

## 5. Eligibility rules

The picker is not the authority. The application query must exclude archived or non-selectable accounts and may exclude a supplied account ID for transfer destination. `includeInTotals=false` does **not** make an account unselectable. These concepts remain independent.

Do not filter accounts merely because balance is zero or negative.

## 6. Grouping and ordering

Respect persisted account-group/account ordering. Do not alphabetically reshuffle unless the domain explicitly has no order. Empty groups are omitted. The current selection remains visible even if its group is lower in the sheet.

## 7. UX contract

- search is deferred; the initial hierarchy/grouping must work well;
- balance is secondary text, never the tap target;
- currency ambiguity must be impossible;
- transfer destination picker visibly excludes the selected source rather than allowing a late same-account error;
- switching transfer source invalidates a destination only when the destination becomes illegal;
- account selection uses one confirmation haptic.

### Transfer fee entry

- Offer an optional **Add fee** section in transfer create and edit. Collect a positive amount, paying account, and expense category. The fee inherits the transfer’s financial date.
- Use the grouped picker for the fee-paying account and the Phase 040 picker with `CategoryKind.EXPENSE`. Either transfer account or another eligible account may pay the fee.
- Label the amount in the paying account’s currency. Require amount re-entry if changing the paying account changes the currency.
- Load the current fee in edit mode. Use the Phase 039 create command to attach a fee and `TransferFeeChange.Keep`, `Set`, or `Remove` on edit. Apply changes on save. Include the fee in dirty-draft and discard behavior, and preserve its inputs on failure.

## 8. Implementation sequence

1. Introduce typed `AccountSelectionRole`.
2. Implement application-level selectable-account query.
3. Prove role filtering in shared tests.
4. Build grouped picker UI using established sheet components.
5. Add balance/currency secondary presentation.
6. Wire income, expense and transfer editors.
7. Add transfer source->destination exclusion behavior.
8. Wire fee creation, editing, and removal into the transfer editor.
9. Add previews and UI tests.

## 9. Tests

- archived account excluded for new entry;
- `visibleInSelectors=false` excluded;
- `includeInTotals=false` still selectable when otherwise eligible;
- transfer destination excludes current source;
- changing source updates destination eligibility deterministically;
- account group order is stable;
- balance formatting uses account currency;
- no account row computes balance in Compose;
- 200% font and TalkBack expose name, group/currency and balance coherently.
- Create transfers with and without fees, update an existing fee, and remove it on save.
- Cancel an edit or removal and verify the persisted fee is preserved.
- Exercise different fee and source currencies, paying-account currency changes, and fee validation failures.

## 10. Manual proof

Use synthetic accounts across at least three groups and two currencies. Exercise income, expense and transfer pickers, including negative/zero balances and a hidden account. Verify no invalid account can be chosen through UI, while domain validation still remains active underneath.

In the Demo ledger, save a transfer with a fee paid from an account in another currency. Reopen and edit the fee, discard one removal attempt, then save a removal and verify the fee is voided and remains linked in history.

## 11. Non-goals

No account creation/editing from the picker, favorites, account search, card-specific payment UI, or account analytics.

## 12. Completion checklist

- [ ] Account eligibility is application-owned.
- [ ] All three transaction flows use the shared picker.
- [ ] Transfer source/destination exclusion is correct.
- [ ] The transfer editor creates, edits, and removes fees through the Phase 039 aggregate.
- [ ] Grouping/order/balance/currency context are correct.
- [ ] Accessibility and visual states pass.

## 13. Commit

`feat(android): add transaction account picker`

## 14. Handoff to Phase 042

Phase 042 may assume category and account selection are production-ready. It may add tag selection without changing either picker or transaction classification.
