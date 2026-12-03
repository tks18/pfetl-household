# Phase 047 - Transaction Template Domain

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 046 - Input Order, Continuous Entry and IME Flow  
**Next:** Phase 048 - Bookmarks and Template UX  
**Risk:** Medium-High  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Introduce the canonical transaction template/bookmark domain and persistence model. A template captures reusable entry intent; it is **not** a transaction, scheduled rule or copied ledger row.

## 2. Conceptual model

```text
TransactionTemplate
  templateId
  name
  transactionKind
  accountId? / sourceAccountId? / destinationAccountId?
  categoryId?
  amountMinor?          optional by policy
  currency context
  description?
  payee?
  tagIds
  createdAt / updatedAt
  sortOrder
```

Description/payee may be captured. Long-form notes are not part of the template contract in this milestone.

Date/time is deliberately not persisted as a literal transaction date. Applying a template uses the current draft date/time unless the future product explicitly adds relative-date behavior.

Transfer templates may store source/destination and cross-currency entry defaults but must never store a persisted `TransferPairId`.

## 3. Persistence

Add dedicated template tables/queries in `household.db`, including a normalized tag relation if tags are supported. Foreign-key behavior must protect historical configuration changes: deleting/archiving an account/category must not silently cascade-delete templates unless the product explicitly chooses that lifecycle.

Prefer validation/status that marks a template unavailable when a required referenced entity is no longer selectable.

## 4. Application API

Create explicit use cases:
- create template from draft;
- update template metadata/defaults;
- list ordered templates;
- delete template;
- resolve template into a **draft patch**, not a transaction.

No repository API should directly “create transaction from template”. Transaction creation still goes through existing services and validation.

## 5. Validation

- template name non-empty and bounded;
- kind-specific account/category constraints;
- amount optional, but if present follows canonical money rules;
- no duplicate tag relation;
- no opening-balance template;
- no fee row template;
- template cannot bypass archived/non-selectable entity validation when applied.

## 6. Implementation sequence

1. Define template aggregate/value rules.
2. Add SQLDelight schema/migration and repository.
3. Add create/update/delete/list use cases.
4. Add draft-resolution policy.
5. Add lifecycle tests for archived referenced entities.
6. Do not add Android management UI yet.

## 7. Tests

- income/expense/transfer templates round-trip;
- applying never reuses TransactionId/TransferPairId;
- template with amount omitted remains valid;
- current date/time is not overwritten by stored historical date;
- archived account/category produces explicit unavailable/invalid resolution, not silent substitution;
- delete template does not delete any transaction/category/account/tag;
- tag links round-trip.

## 8. Completion checklist

- [ ] Template is a separate aggregate from transaction and automation.
- [ ] Persistence and lifecycle rules are explicit.
- [ ] Resolution returns draft data only.
- [ ] No financial write can bypass existing transaction services.

## 9. Commit

`feat(transactions): add transaction template domain`

## 10. Handoff to Phase 048

Phase 048 may assume templates can be safely stored/resolved and may build the bookmark/template interaction surfaces.
