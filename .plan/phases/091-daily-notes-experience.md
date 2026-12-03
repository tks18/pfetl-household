# Phase 091 - Daily Notes Experience

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 090 - Daily Notes Domain and Persistence  
**Next:** Phase 092 - Monthly Ledger Query  
**Risk:** Medium  

## 1. Outcome

Add a focused Daily Notes experience reachable from Daily and Calendar for the selected financial date.

## 2. UX

Daily surface shows a note affordance/state for the selected date. Opening it presents a Material 3 editor with:
- date heading;
- multiline text;
- save;
- clear/delete with confirmation when content exists;
- dirty-back protection.

Do not make the note editor part of every transaction editor.

## 3. State

The ViewModel state separates persisted text from editable draft so dirty detection is semantic. Process recreation may restore draft UI state, but only Save writes durable data.

## 4. Calendar integration

Calendar may show a small note-presence indicator returned via a bounded companion query or joined month projection. It must not query one note per day cell.

## 5. Accessibility/privacy

Note contents are private financial-context text. Do not put full note text in accessibility announcements on the calendar grid or notifications. Editor itself remains fully accessible.

## 6. UI state/actions

State tracks selected date, persisted text, draft text, save/clear progress, validation error, and dirty flag. Actions are typed: text change, save, clear request/confirm, back, retry.

## 7. Files/symbols in scope

Create Daily Note route/editor/ViewModel and note-presence indicator. Modify Daily and Calendar only to expose/open the feature. Do not modify transaction editor/detail.

## 8. Implementation sequence

1. Load note by exact LocalDate.
2. Add draft/dirty semantics.
3. Add save and clear confirmation.
4. Add Daily affordance.
5. Add Calendar bounded presence indicator.
6. Add accessibility/privacy tests.

## 9. Non-goals

No note list, full-text note search, rich text, transaction memo compatibility layer, or automatic note creation.

## 10. Required tests

- Daily opens note for exact selected date;
- Calendar indicator matches note presence;
- dirty back asks discard/keep editing;
- blank save follows clear semantics;
- rapid double save does not create duplicate rows;
- large text validation preserves draft;
- note edit never changes ledger rows.

## 11. Completion checklist

- [ ] Daily/Calendar reach the same date-keyed note.
- [ ] Dirty state is explicit.
- [ ] Calendar note presence is bounded-query, not N+1.
- [ ] Notes remain outside transaction domain.

## 12. Handoff

Phase 092 introduces month-wide ledger browsing. It may reuse Daily logical projection but needs its own bounded month query/paging contract.
