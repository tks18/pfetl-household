# Phase 043 - Description and Payee Model

**Target release:** `v0.3.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 042 - Tag Picker and Tag Chips  
**Next:** Phase 044 - Autocomplete and Recent-Value Suggestions  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Freeze the canonical short-form human-readable text model for transactions before suggestions, templates, detail and editing are built.

At phase end every ordinary canonical transaction may carry two optional bounded text values:

```text
description
payee
```

There is deliberately **no canonical long-form memo field in Batch 06**.

Long-form notes are a separate product concern owned later by the Daily Notes milestone. Do not create `memo`, `note`, `memo2`, message-macro or SMS-text columns on `transaction_record` in this phase.

## 2. Why this phase exists

The legacy Money Manager experience exposes several text-like concepts, but the user's actual workflow does not rely on its Memo feature. Copying every legacy field would make Household carry overlapping semantics indefinitely.

Household therefore separates:

```text
description
    short user-authored transaction label
    primary human-readable label in lists/details/search

payee
    optional counterparty / merchant / employer / person / source
    never financial classification

future Daily Note
    separate long-form note capability
    not stored on transaction_record here
```

This phase removes ambiguity before autocomplete and templates start depending on the fields.

## 3. Inherited financial invariants

Phases 027-039 already own financial truth:

- text cannot determine `TransactionKind`;
- text cannot determine account/category/tag identity;
- text cannot alter `enteredAmountMinor` or `accountDeltaMinor`;
- transfer pairing is explicit through `TransferPairId`;
- transaction lifecycle is `POSTED | VOIDED`;
- editing text later must preserve financial identities unless the user explicitly edits those financial fields through their owning services.

## 4. Canonical value contracts

Use dedicated validated value types or equivalent shared validation rather than raw unrestricted strings at application boundaries.

Conceptually:

```kotlin
@JvmInline
value class TransactionDescription private constructor(val value: String)

@JvmInline
value class PayeeName private constructor(val value: String)
```

Required normalization:

1. trim leading/trailing whitespace;
2. collapse absence/whitespace-only to `null`;
3. preserve meaningful internal spacing;
4. reject control characters that cannot be safely rendered/serialized;
5. enforce deliberate bounded lengths in shared code;
6. never lowercase persisted display text merely for search/suggestion matching.

Choose explicit length limits and test them. The exact number is less important than one shared authority used by Android and persistence.

## 5. Persistence contract

Add nullable columns to the canonical transaction table:

```text
description TEXT NULL
payee      TEXT NULL
```

Do not add:

```text
memo
note
search_text
merchant_json
metadata_blob
```

The migration must preserve all existing transaction identities, financial values, transfer links, tags and lifecycle states.

Persist absence as SQL `NULL`, not a mixture of `NULL`, empty string and whitespace.

## 6. Repository / application changes

Update canonical transaction mappings exactly once.

Creation commands for income/expense/transfer may accept the two optional values. They remain optional and are validated before persistence.

Text-only edits introduced later must have a narrow application operation rather than reconstructing a transaction from a UI row.

Do not create a `DescriptionRepository` or `PayeeRepository`.

## 7. Android contract

All three editor modes may expose:

```text
Description
Payee
```

Interaction requirements:

- description is the primary short label;
- payee is optional and visually secondary;
- both use single-line or bounded compact input appropriate to their purpose;
- neither blocks basic entry when omitted;
- neither field changes amount/category/account automatically;
- labels remain stable across income/expense/transfer;
- keyboard actions move through the configured field order established later in Phase 046.

Do not add a multiline Memo control.

## 8. Search and future-note boundary

Phase 044 may derive local suggestions from description/payee history.

Later search may index these fields.

Later Daily Notes may introduce a separate long-form note table/entity keyed by transaction/date according to its own approved design.

This phase must not pre-empt that design with a nullable `memo` column.

## 9. Files and symbols in scope

### Create or modify in shared

- short text value/validation contracts;
- transaction create/edit command fields;
- transaction mapper/domain record fields;
- focused validation tests.

### Modify in data

- SQLDelight transaction migration;
- insert/update/select mappings;
- migration tests.

### Modify in Android

- Income/Expense/Transfer editor fields;
- previews/tests only for these fields.

### Explicitly do not modify

- search ranking/indexing;
- transaction notes;
- SMS ingestion;
- category/account prediction;
- templates beyond compile fixes deferred to Phase 047;
- evidence/vault work.

## 10. Implementation sequence

1. Define normalization and bounded value contracts.
2. Add `description` and `payee` columns through one migration.
3. Update canonical transaction row mapping.
4. Thread the fields through create commands without changing financial validation.
5. Add editor inputs using existing form components.
6. Prove text-only persistence round-trip.
7. Add regression tests proving financial fields remain unchanged.
8. Remove any old Batch-06 plan assumption that a canonical Memo exists.

## 11. Required tests

### Domain

- whitespace-only description -> null;
- whitespace-only payee -> null;
- outer whitespace trimmed;
- over-limit values rejected;
- valid Unicode round-trips;
- text does not influence transaction kind/sign validation.

### Persistence

- pre-migration transaction survives unchanged;
- nullable values round-trip;
- edit description only preserves TransactionId and every financial field;
- edit payee only preserves TransactionId and every financial field.

### Android

- fields display existing values during edit;
- error state retains typed value;
- IME labels/actions are sensible;
- 200% font and TalkBack remain usable;
- no multiline Memo UI appears.

## 12. Manual proof

On Android create one income, one expense and one transfer with description/payee values. Reopen them and inspect SQLite directly.

Prove that changing only either text field changes no account delta, category, tags, pair identity or lifecycle.

## 13. Non-goals

No long-form notes, Memo parity, SMS parsing, merchant intelligence, autocomplete, templates, transaction search, OCR or AI classification.

## 14. Completion checklist

- [ ] Description and payee have one documented meaning each.
- [ ] No canonical long-form Memo is introduced.
- [ ] SQL uses nullable normalized columns only for these two fields.
- [ ] Text-only changes cannot change financial truth.
- [ ] Android presents the fields consistently across transaction kinds.
- [ ] Migration and UI tests pass.

## 15. Commit boundary

Prefer one semantic persistence/domain commit and one Android wiring commit if repository state makes that cleaner. Do not mix later autocomplete/template work into this phase.

## 16. Handoff to Phase 044

Phase 044 may use persisted description/payee history for deterministic local suggestions. It must not create a second text vocabulary or reintroduce Memo under another name.
