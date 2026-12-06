# Phase 050 - Transaction Detail Screen

**Target release:** `v0.3.0`
**Expected effort:** 2-3 focused hours
**Previous:** Phase 049 - Transaction Detail Read Model
**Next:** Phase 051 - Unified Transaction Editing UX
**Risk:** Medium
**Runtime behavior change:** Yes
**Schema/persistence change:** No

## 1. Outcome

Build the Android transaction-detail experience on top of Phase 049's read model. The screen is the single human-readable inspection surface used before edit/void actions and later reused from ledger/search/calendar routes.

## 2. Route contract

Route carries a serialized/typed `TransactionDetailRef`, never an ad-hoc set of amount/account/category arguments.

On entry:

```text
route ref
→ ViewModel.load(ref)
→ GetTransactionDetail
→ UiState
```

Process recreation must be able to reload from the stable reference.

## 3. UiState

Use explicit states:

```text
Loading
Content(detail)
NotFound
Failure(retryable message)
```

Do not display a stale previous transaction while another ref is loading.

## 4. Presentation hierarchy

Top area:

- kind/status;
- primary amount presentation;
- description when present;
- financial date/time.

Then context sections appropriate to kind.

### Income/Expense

- account;
- category or unresolved-history state;
- payee;
- tags;
- rebate/correction label when EXPENSE entered amount is negative;
- when `TransactionExchangeFact` is present, display original foreign-currency amount alongside settled account-currency amount and exact historical FX rate without recalculating from mutable global rates.

### Transfer

Display one operation:

```text
Source account   source amount/currency
        ↓
Destination      destination amount/currency
```

plus exact rate/FX fact if cross-currency and linked fee when present.

Do not show two unrelated transaction cards for transfer legs.

## 5. Action contract

Content may expose:

```text
Edit
Void/Delete
```

but action execution is owned by Phase 051 / existing aggregate services.

At this phase buttons may route to established edit/confirmation entry points only where already safe. Do not implement mutation logic inside the screen.

VOIDED rows remain inspectable and must not expose misleading active actions.

## 6. Raw financial signs vs user display

Never display `accountDeltaMinor` as the primary amount merely because it is available.

Examples:

```text
Expense entered +100
user sees Expense ₹100
not raw delta -₹100

Rebate entered -25
user sees Rebate/Correction +₹25 or equivalent clear presentation
kind remains EXPENSE

Liability/card behavior later
must reuse the same display mapping rather than expose negative raw balance semantics directly
```

## 7. Accessibility and layout

- financial numbers use the canonical formatter;
- long account/category/payee values wrap;
- labels/values have semantic grouping;
- TalkBack traversal follows visual order;
- edit/void icon actions have labels;
- 200% font retains all critical information;
- reduced motion avoids decorative transitions;
- edge-to-edge/predictive back use the M0 shell.

## 8. Tests

- route ref reloads after process recreation;
- income/expense/transfer variants render correct fields;
- transfer renders once as aggregate;
- rebate has explicit correction presentation;
- unresolved historical category is understandable and not fabricated;
- VOIDED state is visibly historical and mutation actions are disabled/adjusted;
- loading/not-found/failure states do not leak stale data;
- TalkBack labels primary amount/kind/actions correctly;
- goldens cover light/dark, long labels, 200% font, cross-currency income/expense FX provenance, and transfer FX detail.

## 9. Manual proof

Open representative transactions from a temporary route/development harness if the final ledger does not yet exist. Exercise back, recreation, dark mode and 200% font.

Compare displayed identities and amounts with direct database rows and Phase-049 read output.

## 10. Non-goals

No ledger list, search, calendar, monthly totals, Daily Notes, card statement UI or analytics.

## 11. Completion checklist

- [ ] One route/screen renders all currently supported transaction kinds.
- [ ] Screen consumes only Phase-049 read model for transaction meaning.
- [ ] Transfer appears as one logical operation.
- [ ] Raw sign conventions are translated into clear user presentation.
- [ ] Historical/VOIDED states are safe and understandable.
- [ ] Accessibility/golden/device checks pass.

## 12. Handoff to Phase 051

Phase 051 may route Edit from this screen into the unified editor. It must preserve aggregate identity and reuse the canonical financial services rather than mutating read-model fields directly.
