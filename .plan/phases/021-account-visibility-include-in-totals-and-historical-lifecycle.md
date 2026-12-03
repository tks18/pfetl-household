# Phase 021 - Account Visibility, Include-in-Totals and Historical Lifecycle

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 020  
**Next:** Phase 022 - Opening Balance Persistence and Semantics  
**Risk:** High  
**Runtime behavior change:** Adds account presentation/reporting lifecycle policies  
**Schema/persistence change:** Yes - account visibility/total-inclusion fields

## 1. Outcome

Model three concepts independently:

```text
lifecycle          ACTIVE | ARCHIVED
visibleInSelectors Boolean
includeInTotals    Boolean
```

This prevents the common mistake of using one `hidden`/`deleted` flag for unrelated behavior.

## 2. Product semantics

- `ARCHIVED`: no longer normally mutable/selectable for new activity, but historical rows remain valid and readable.
- `visibleInSelectors=false`: active account may be intentionally hidden from routine pickers without ceasing to exist.
- `includeInTotals=false`: account remains fully functional but is excluded from Accounts-overview aggregate totals where the user chooses.

None of these changes deletes ledger history or changes account classification.

## 3. Persistence/application design

Extend Account with explicit booleans for selector visibility and totals inclusion. Existing Phase-020 rows migrate to `true/true`.

Application queries must be named by intent rather than one generic `listVisible()`:

```text
listForTransactionSelection()
listForAccountsOverview()
listHistoricalIncludingArchived()
```

This makes later UI/reporting behavior auditable.

## 4. State-transition rules

- archive => automatically unavailable for new-transaction selectors;
- unarchive does not silently overwrite the user's explicit totals-inclusion preference;
- `includeInTotals=false` does not hide transaction history or exclude account from financial reconciliation;
- selector visibility does not affect balances or analytics unless a later screen explicitly asks for visible-only presentation.

## 5. Tests

Cover the truth table across active/archived, selector visibility and totals inclusion. Specifically prove:
- hidden-but-active account still fetchable and balance-eligible;
- excluded-from-total account still accepts historical reads;
- archive excludes new selection;
- archive does not delete row;
- unarchive preserves explicit total-inclusion setting;
- account-overview query honors includeInTotals only at aggregation/presentation boundary;
- migration defaults existing rows safely.

## 6. Forensic/migration posture

Money Manager source lifecycle/visibility metadata will be interpreted in Phase 175/176. Do not guess source flag mappings now. This phase defines the canonical destination semantics only.

## 7. Non-goals

No Accounts UI, balances, opening balances, deletion UI, card behavior or Money Manager mapping.

## 8. Completion checklist

- [ ] Three concerns are independent in model and persistence.
- [ ] Named queries communicate intent.
- [ ] Archival is non-destructive.
- [ ] Totals exclusion cannot corrupt reconciliation truth.
- [ ] Truth-table tests pass.
- [ ] `verifyFast` passes.

## 9. Handoff to Phase 022

Phase 022 may assume accounts have stable financial/presentation semantics but no financial balance exists yet. It must introduce opening balance as a ledger event, not an Account field.
