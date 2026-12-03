# Phase 045 - Date and Time Entry Controls

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 044  
**Next:** Phase 046 - Configurable Field Visibility and Input Ordering  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** No

## 1. Outcome

Make transaction date/time entry fast, precise and consistent across income, expense and transfer, including “now”, explicit date selection, explicit time selection and editing historical transactions.

## 2. Domain boundary

The editor must distinguish:
- the financial/event timestamp stored on the transaction;
- system creation/update timestamps used for audit/ordering.

Changing transaction date/time must never rewrite creation identity or TransactionId.

Use the canonical clock/time types established in M0. Store a timezone-safe representation according to README architecture; UI formatting follows device/user locale without changing stored instant/local financial semantics.

## 3. Android interaction

Primary entry defaults to the current financial date/time from injected clock. The visible control should be compact; tapping opens Material date/time surfaces. Provide a fast “Now” reset where useful.

Editing a historical transaction starts from persisted date/time, not current time.

Keyboard entry should not be blocked by modal date controls. Predictive back dismisses the active picker before leaving the editor.

## 4. Files and symbols

Create reusable transaction date/time field/picker adapters in Android. Modify draft state and mapping only if current draft still carries a primitive timestamp. Do not build calendar ledger views here.

## 5. Edge cases

Explicitly decide/test:
- midnight boundaries;
- locale 12/24-hour presentation;
- DST/offset behavior if device zone changes;
- future dates (allowed or rejected according to product rule);
- seconds precision: likely normalize to minute precision for manual entry unless canonical model already requires seconds.

Do not let UI formatting strings become persisted values.

## 6. Tests

- injected clock makes default deterministic;
- editing preserves persisted timestamp;
- date-only change preserves selected time;
- time-only change preserves date;
- process/recomposition preserves picker result;
- locale formatting does not alter stored value;
- predictive back dismisses picker first;
- transaction timestamp edit leaves amount/account/category/identity unchanged.

## 7. Manual proof

Enter transactions for today, yesterday and a historical month; edit time only; switch device 12/24-hour format if available; verify list ordering and persisted values remain correct.

## 8. Non-goals

No recurring schedule, calendar screen, semantic period engine, timezone travel reconciliation or batch date editing.

## 9. Completion checklist

- [ ] One temporal-entry contract serves all transaction types.
- [ ] Stored value is independent of display formatting.
- [ ] Historical edit semantics are correct.
- [ ] Picker/back/accessibility behavior passes.

## 10. Commit

`feat(android): standardize transaction date and time entry`

## 11. Handoff to Phase 046

Phase 046 may assume all core fields have stable controls and may make their visibility/order configurable without changing domain meaning.
