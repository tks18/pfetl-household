# Phase 086 - Daily Ledger Experience

**Target release:** `v0.6.0`
**Expected effort:** 2-4 focused hours
**Previous:** Phase 085 - Daily Ledger Read Model
**Next:** Phase 087 - Daily Date Navigation and Swipe Behavior
**Risk:** Medium

## 1. Outcome

Build the Android Daily transaction surface on top of Phase 085. The screen must feel fast enough for the app's primary daily-use loop while preserving canonical identities and edit/detail routing from Batch 06.

## 2. Screen state

Conceptually:
```kotlin
data class DailyLedgerUiState(
    val date: LocalDate,
    val items: ImmutableList<DailyLedgerItem>,
    val nextCursor: DailyLedgerCursor?,
    val isInitialLoading: Boolean,
    val isAppending: Boolean,
    val error: UiError?,
)
```

The ViewModel owns paging state. Compose renders it.

## 3. Row contract

Each row shows, as applicable:
- transaction/transfer icon or semantic marker;
- category or transfer counterpart;
- description/payee fallback;
- account context;
- signed semantic amount presentation (plus secondary foreign-currency pill/caption when `foreignExchangeProvenance` is present);
- compact provenance badges only when useful;
- stable accessibility description.

Do not expose raw `account_delta_minor` as the user-facing amount.

## 4. Day grouping

This screen represents exactly one `financialDate`. It must not group by device-local conversion of `occurredAt`. Phase 045 made `financialDate` authoritative.

## 5. Interactions

- tap item -> existing Transaction Detail route through `detailRef`;
- edit/delete continue through Batch 06 services from detail, not ad-hoc row actions;
- floating/primary add action opens unified transaction editor for the selected date;
- pull/explicit refresh restarts the cursor chain cleanly;
- appending is triggered by bounded prefetch and cannot issue duplicate page requests.

## 6. Empty/error/loading

Provide separate states for:
- no transactions on this date;
- initial read failure;
- append failure with already loaded content retained;
- retry.

Do not replace an append failure with an empty screen.

## 7. Performance

Use stable `LedgerItemId` keys. Keep money/date formatting outside high-frequency recomposition where practical. No DB access from Composables.

## 8. Files in scope

Create/modify Android Daily route, screen, ViewModel, row composables, previews, UI tests, screenshot/golden tests. Do not add filters, calendar logic, Monthly/Total summaries, or new persistence.

## 9. Application/UI boundary

Create a `DailyLedgerViewModel` that owns `selectedDate`, page generation, cursor, loading/error state, and navigation effects. The ViewModel depends on an application query use case/port, not SQLDelight directly.

Suggested actions:
```kotlin
sealed interface DailyLedgerAction {
    data object Refresh : DailyLedgerAction
    data object LoadNextPage : DailyLedgerAction
    data class OpenItem(val id: LedgerItemId) : DailyLedgerAction
    data object AddTransaction : DailyLedgerAction
}
```

The route owns navigation effects. The screen owns no repository coroutine.

## 10. Files/symbols in scope

### Create
- Daily ledger route/screen/ViewModel;
- reusable `DailyLedgerRow` only if it remains presentation-only;
- previews and screenshot fixtures.

### Modify
- Android navigation graph;
- composition root/ViewModel factory;
- existing transaction-entry route only to accept a preselected date when that contract already exists.

### Explicitly do not modify
- SQL query semantics from Phase 085;
- transaction detail contracts from Phase 049/050;
- transaction write services;
- search/filter architecture.

## 11. Implementation sequence

1. Wire first-page load and states.
2. Render logical rows with stable keys.
3. Route tap to existing detailRef.
4. Add append paging with in-flight guard.
5. Add refresh generation reset.
6. Add add-transaction date prefill.
7. Add empty/error/retry states.
8. Run accessibility and large-list visual checks.

## 12. Non-goals

No swipe/date navigation yet, no calendar, no search field, no long-form notes, no inline financial editing.

## 13. Required tests

- one transfer renders once and taps to Transfer detail;
- rebate presentation is distinguishable from ordinary expense;
- opening balance label is explicit;
- append does not duplicate rows;
- retry preserves loaded rows;
- stable keys survive refresh;
- add transaction receives selected financial date;
- TalkBack conveys amount + type + label without relying on color;
- 200% font remains usable.

## Debug demo acceptance

Open Daily in PFETL Demo. Verify categorized income, ordinary and rebate expenses, and the paired transfer through the read model. Include both a populated recent date and an empty date. Add fixture records through the repositories if the existing date or kind coverage is insufficient.

## 14. Manual acceptance

On a physical Android device: open a busy date, fling through multiple pages, open/edit one transaction, return, refresh, and verify identity/order remain stable.

## 15. Completion checklist

- [ ] Daily screen consumes only Phase-085 read contracts.
- [ ] Detail/edit routing reuses Batch 06.
- [ ] Paging state is race-safe.
- [ ] Empty/error/accessibility states are complete.

## 16. Handoff

Phase 087 may add date navigation around this screen. It must not clone the Daily ledger state per date or preload unbounded history.
