# Phase 096 - Search Query Engine

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 095 - Total Summary Experience  
**Next:** Phase 097 - Search and Compound Filter Experience  
**Risk:** High  

## 1. Outcome

Create fast deterministic transaction search over canonical ledger text and structured transaction facts. Search is read-only infrastructure and must not embed user text into raw SQL.

## 2. Search corpus

Index normalized text derived from established transaction-facing fields:
- description;
- payee;
- current/historical account label;
- current/historical category label;
- tag labels;
- transfer counterpart label where useful.

Daily Notes are explicitly excluded in M5 transaction search because they are date journal content, not transaction text.

## 3. Search normalization

Define one deterministic normalizer used for index maintenance and query input: Unicode-safe case folding, whitespace normalization, and bounded punctuation handling. Do not add fuzzy/AI semantic matching.

## 4. Indexed persistence

Prefer SQLite FTS5 when supported by the chosen SQLDelight/SQLite targets. If a platform constraint prevents identical FTS support, document and prove the bounded alternative before coding a divergent search engine.

Index rows must map back to canonical logical identity. Transfer pair returns one logical search result, not both legs.

## 5. Maintenance

Create/edit/void/tag changes update the search surface transactionally or through a deterministic repairable mechanism. Provide a full rebuild command/use case for recovery/migration verification.

Rebuilding the index must never change financial rows.

## 6. Result model

Search returns:
```text
LedgerItemId
TransactionDetailRef
financialDate
matched display fields/snippet metadata
stable rank
stable secondary ordering
```

FTS rank ties use deterministic financialDate/stable ID ordering.

## 7. Security

User text is bound as query parameters/FTS query syntax through a bounded parser. Reject or escape unsupported operators. Never concatenate raw user text into SQL.

## 8. Search repository contract

```kotlin
interface LedgerSearchRepository {
    suspend fun page(
        spec: LedgerSearchSpec,
        after: SearchCursor?,
        limit: Int,
    ): SearchPage
    suspend fun rebuildIndex(): SearchIndexRebuildResult
}
```

The repository exposes domain/application models only, not raw FTS rows.

## 9. Index ownership

Index maintenance belongs beside transaction persistence/data adapters, but write services must not start knowing FTS syntax. Use a small index-maintenance port or transactional repository implementation.

## 10. Files/symbols in scope

Create search normalizer/parser, search models/cursor/page, repository port, FTS schema/queries, maintenance adapter, rebuild use case, and tests. Modify transaction/tag persistence only at the narrow index-maintenance seam.

## 11. Implementation sequence

1. Freeze normalizer/parser with adversarial tests.
2. Define logical result identity.
3. Add FTS schema and rebuild path.
4. Add incremental maintenance.
5. Add paged search query/ranking.
6. Prove rebuild/incremental equivalence and query safety.

## 12. Non-goals

No semantic/vector search, OCR, Daily Note search, saved searches, or fuzzy AI matching.

## 13. Required tests

- description/payee/account/category/tag search;
- transfer appears once;
- rebate/card/installment/automation provenance does not alter identity;
- archived labels searchable where indexed policy says so;
- punctuation/case/whitespace normalization stable;
- query injection payload cannot become SQL;
- incremental index equals full rebuild result;
- voided transaction excluded;
- write + index update failure has documented recovery behavior;
- common/rare term performance on large fixture.

## 14. Completion checklist

- [ ] Search is indexed, not full-history Kotlin filtering.
- [ ] One normalizer owns indexing/query behavior.
- [ ] Results use canonical logical identity.
- [ ] Full rebuild is deterministic.
- [ ] Raw SQL injection is impossible through search text.

## 15. Handoff

Phase 097 may combine text search with typed filters. It must compose query constraints at the data/query layer rather than intersecting large result sets in Compose.
