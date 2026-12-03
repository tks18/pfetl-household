# Phase 045 - Financial Date, Optional Time and Time-Zone Semantics

**Target release:** `v0.3.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 044 - Autocomplete and Recent-Value Suggestions  
**Next:** Phase 046 - Input Order, Continuous Entry and IME Flow  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Possibly, only if `occurred_at` representation is not yet sufficient

## 1. Outcome

Freeze temporal semantics for transaction entry so historical finance is controlled by an explicit `financialDate`, while optional time is presentation/order context and can never move a transaction into another financial day because of a later device time-zone change.

At phase end all transaction entry flows use one shared temporal contract.

## 2. Core rule

```text
financialDate
    authoritative accounting date
    LocalDate
    required

occurredTime
    optional local wall-clock time
    used for display / within-day ordering when present

zone provenance
    optional context only when an instant is captured
    never allowed to rewrite financialDate later
```

The domain must never derive historical `financialDate` by repeatedly converting a stored instant through the device's current zone.

## 3. Why this matters

A transaction entered in Chennai on `2026-12-03` must remain financially on `2026-12-03` if the device later travels to another zone.

Likewise a historical imported transaction with only a date does not need a fabricated midnight instant.

## 4. Temporal contract

Use `kotlinx-datetime` shared types or the project-established equivalent.

Conceptually:

```kotlin
data class TransactionTime(
    val financialDate: LocalDate,
    val localTime: LocalTime?,
    val capturedZoneId: String?
)
```

Do not introduce `java.time` into common code if KMP shared code already standardizes on `kotlinx-datetime`.

If the existing TransactionRecord has `occurredAt`, amend its semantics rather than creating two competing time models. The persisted representation must be documented in this phase.

## 5. Clock ownership

Current defaults use the injected application Clock + current TimeZone at draft creation.

The UI must not call `Clock.System.now()` throughout composables.

Default date/time is captured once when a fresh draft is created and remains stable until the user changes it or explicitly starts a new continuous-entry draft.

## 6. Persistence rules

Required persisted authority:

```text
financial_date    ISO local date, required
local_time        optional, normalized precision
zone_id           optional provenance when captured
```

If current schema stores a single timestamp, migrate only when necessary and prove existing rows retain their original financial date.

Do not persist locale-formatted date strings.

## 7. Ordering contract

For rows on the same financial date:

1. rows with explicit time may order by local time according to the later read model;
2. exact tie-breaker must always include stable TransactionId;
3. absence of time must have a deterministic documented position;
4. changing display time-zone cannot change financial date ordering.

This phase does not build ledger paging yet.

## 8. Android controls

The editor presents:

- required date control;
- optional time control;
- clear/remove-time action when time exists;
- current values in locale-appropriate presentation;
- date/time pickers using established Material components.

Requirements:

- date picker returns `LocalDate`;
- time picker returns local wall-clock value;
- keyboard users can navigate past controls;
- predictive back from an open picker dismisses it before editor dirty-back handling;
- TalkBack announces selected date/time meaningfully;
- date control must remain usable at 200% font.

## 9. Editing historical transactions

Editing description/payee/tags must not rewrite date/time.

Changing financial date is an explicit edit and later Phase 051 must route it through canonical transaction editing.

Time-only edit cannot alter financial date.

## 10. Transfer invariant

Both physical legs of one TransferPair share the same canonical financial date and temporal context unless a future explicit cross-day transfer model is approved.

Do not let source/destination leg UI independently edit dates.

## 11. Tests

### Shared

- injected clock determines fresh-draft default;
- explicit `financialDate` survives zone changes;
- leap day accepted;
- invalid dates impossible through typed value;
- optional time round-trips;
- clear time leaves financial date unchanged;
- transfer legs receive identical temporal facts.

### Persistence

- migration preserves existing financial dates;
- date-only row does not acquire fabricated time;
- zone provenance nullable round-trip;
- TransactionId remains stable on temporal edit.

### Android

- date picker applies selected date only;
- time picker applies selected time only;
- process recreation preserves dirty temporal draft;
- 200% font/TalkBack/predictive back pass.

## 12. Manual proof

Create one date-only transaction and one date+time transaction. Change the emulator/device zone and reopen both. Confirm displayed financial dates remain unchanged and direct DB values match the contract.

## 13. Non-goals

No recurring schedule semantics, calendar view, period engine, timezone conversion analytics or background scheduling.

## 14. Completion checklist

- [ ] `financialDate` is explicitly authoritative.
- [ ] Optional time cannot shift financial history.
- [ ] Clock/zone access is injected outside Compose.
- [ ] Transfer legs share one temporal fact.
- [ ] Persistence and UI tests prove zone-stable history.

## 15. Handoff to Phase 046

Phase 046 may now compose amount, selectors, short text and temporal controls into a configurable fast-entry flow. It must treat the temporal contract as immutable authority.
