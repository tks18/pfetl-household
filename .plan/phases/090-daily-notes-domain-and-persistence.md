# Phase 090 - Daily Notes Domain and Persistence

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 089 - Calendar Experience  
**Next:** Phase 091 - Daily Notes Experience  
**Risk:** Medium  

## 1. Outcome

Introduce the Money Manager-style Daily Note capability as a separate date-keyed domain. A Daily Note is contextual journaling for a calendar date, not a transaction Memo and not financial truth.

## 2. Canonical distinction

```text
Transaction.description -> short transaction label
Transaction.payee       -> optional counterparty
DailyNote                -> long-form note for one LocalDate
```

Do not reintroduce `memo` on `transaction_record`.

## 3. Domain contract

```kotlin
@JvmInline value class DailyNoteId(val value: Uuid)

data class DailyNote(
    val id: DailyNoteId,
    val date: LocalDate,
    val text: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

B1 rule: at most one active Daily Note per LocalDate. Blank/whitespace-only content is equivalent to deleting/clearing the note through the application service.

## 4. Persistence

Dedicated table, conceptually:
```text
daily_note
  id              TEXT PK
  financial_date  TEXT NOT NULL UNIQUE
  text            TEXT NOT NULL
  created_at      TEXT NOT NULL
  updated_at      TEXT NOT NULL
```

No FK to transaction. No financial amount/account/category columns.

## 5. Application services

Provide explicit:
- `GetDailyNote(date)`;
- `SaveDailyNote(date, text)` preserving identity on update;
- `ClearDailyNote(date)` non-financial delete/clear semantics.

Transaction write services must not know Daily Notes exist.

## 6. Atomicity and limits

Save one note in one DB transaction. Apply a practical text-length bound to prevent accidental giant payloads; choose the bound in code/tests and surface validation rather than truncating silently.

## 7. Search boundary

Phase 096 transaction search does not automatically include Daily Notes. They are date journal content, not transaction text. A later product decision may add a dedicated Daily Note search mode.

## 8. Repository contract

```kotlin
interface DailyNoteRepository {
    suspend fun get(date: LocalDate): DailyNote?
    suspend fun upsert(note: DailyNote)
    suspend fun delete(date: LocalDate)
    suspend fun datesWithNotes(range: ClosedRange<LocalDate>): Set<LocalDate>
}
```

The range query exists specifically to support bounded calendar note indicators without N+1 reads.

## 9. Migration/schema rules

The table is non-financial. A migration failure must roll back cleanly and must not alter `transaction_record`. Foreign-key configuration is irrelevant because DailyNote intentionally has no financial FK.

## 10. Files/symbols in scope

Create DailyNote domain/application models, repository port, SQLDelight table/queries, data repository, use cases, migrations, and repository tests. Modify shared composition root only.

## 11. Implementation sequence

1. Define ID/entity and text validation.
2. Add table + migration.
3. Add single-date and range-presence queries.
4. Add save/clear use cases.
5. Verify financial-query regression suite unchanged.

## 12. Non-goals

No attachments, Markdown engine, transaction linkage, reminders, encryption redesign, or note search in M5.

## 13. Required tests

- one note per date;
- update preserves DailyNoteId and createdAt;
- clear removes/empties according to chosen repository contract;
- note does not affect ledger counts/balances/budgets;
- leap-day note works;
- process/database restart retains text;
- oversized input fails explicitly;
- no transaction schema mutation.

## 14. Completion checklist

- [ ] DailyNote is separate from transaction text.
- [ ] Date uniqueness is enforced.
- [ ] Save/update identity semantics are tested.
- [ ] Financial queries remain unchanged.

## 15. Handoff

Phase 091 may expose this date-keyed note alongside Daily/Calendar. It cannot reinterpret notes as transaction metadata.
