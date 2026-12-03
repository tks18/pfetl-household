# Phase 043 - Description, Memo and Payee Model and UX

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 042  
**Next:** Phase 044 - Autocomplete and Recent Suggestions  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Define and implement the canonical human-readable text model for transactions: description, memo/note and payee/counterparty semantics. Replace ambiguous UI labels with explicit domain meaning before autocomplete is introduced.

## 2. Evidence and design decision

Money Manager exposes multiple text surfaces, while the user's historical usage does not depend heavily on every legacy field. Household must not clone ambiguous source columns blindly. Canonical fields are defined by purpose:

```text
description   short transaction label shown in lists/search
memo          optional longer private note/context
payee         optional counterparty/person/merchant/source
```

Do not introduce `memo2`, message-macro fields or SMS raw text in this phase.

## 3. Files and symbols

### Shared
- extend `TransactionRecord`/draft contracts with nullable bounded text values;
- add value normalization/validation helpers only where they protect invariants;
- SQLDelight migration/queries for the canonical fields.

### Android
- editor fields and layout;
- detail/list presentation only enough to prove meaning.

### Do not modify
- search ranking;
- autocomplete;
- SMS ingestion;
- templates;
- evidence OCR;

## 4. Contract design

Use nullable/empty-normalized semantics consistently. Persist absence as `NULL`, not a mixture of `''` and whitespace. Trim outer whitespace on save while preserving meaningful internal/newline content in memo.

Set deliberate length limits high enough for real use but bounded to prevent pathological UI/storage behavior. Limits belong in shared domain validation, not only `maxLength` in Compose.

`description` is the primary list/search label. `payee` is not a category. `memo` must never be parsed to derive financial behavior.

## 5. UI hierarchy

Daily entry should remain fast:
- description is visible by default according to settings later owned by Phase 046;
- payee and memo may use compact optional expansion if that best preserves speed;
- memo uses multiline input and IME behavior appropriate for notes;
- labels must remain stable across income/expense/transfer.

## 6. Persistence migration

Add only canonical text columns. Migration must preserve existing synthetic/test rows. Update insert/update/select mappings once; do not add a parallel metadata table for these universal fields.

## 7. Implementation sequence

1. Define value semantics and limits in shared domain.
2. Add schema migration and query mapping.
3. Update create/edit services and round-trip tests.
4. Add editor fields using Phase-010 form standards.
5. Add list/detail rendering of description/payee where appropriate.
6. Add dark/light/long-text/200%-font previews.

## 8. Tests

- whitespace-only normalizes to null;
- outer whitespace trimmed;
- over-limit values rejected by shared validation;
- multiline memo round-trips exactly after normalization;
- description/payee/memo edits preserve TransactionId and financial fields;
- text changes do not alter account balance/category/tags;
- SQLite migration preserves prior transaction rows;
- TalkBack announces labels and current values correctly.

## 9. Completion checklist

- [ ] Three text concepts have distinct documented meanings.
- [ ] Domain validation and SQL mapping agree.
- [ ] Existing financial behavior is unchanged.
- [ ] Entry UI remains compact and usable.
- [ ] Tests prove text-only edits cannot change financial truth.

## 10. Commit

`feat(transactions): add canonical description memo and payee fields`

## 11. Handoff to Phase 044

Phase 044 may use these canonical fields to provide suggestions. It must not change their persisted meaning.
