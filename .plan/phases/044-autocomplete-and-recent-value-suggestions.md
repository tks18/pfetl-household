# Phase 044 - Autocomplete and Recent-Value Suggestions

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 043 - Description and Payee Model  
**Next:** Phase 045 - Financial Date, Optional Time and Time-Zone Semantics  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Yes

## 1. Outcome

Add local, deterministic autocomplete/recent suggestions for transaction text entry, primarily description and payee, without introducing ML, remote services or hidden transaction mutation.

## 2. Design principle

Suggestions are **entry assistance**, not canonical data. The source of truth remains persisted historical transactions and explicit user selection/typing.

No suggestion may silently fill amount, category or account in this phase.

## 3. Suggestion model

Application query accepts:

```text
field: DESCRIPTION | PAYEE
prefix/query text
transaction kind (optional context)
limit
```

Return deduplicated normalized display strings ordered by a simple deterministic policy such as recent-use first, then frequency as a stable tie-breaker. Exact policy must be implemented once in shared/application code and tested.

Do not create a separate suggestion database unless profiling proves the query cannot meet the entry latency target.

## 4. Privacy

All suggestions are local. Do not log typed text or suggestion contents. No network permission or analytics SDK is introduced.

## 5. Android interaction

- suggestions appear only after meaningful input or focus according to the chosen deterministic threshold;
- selecting a suggestion replaces that field only;
- typing continues normally if ignored;
- keyboard remains open after selection when another field logically follows;
- suggestions never cover the Save action in a way that traps the user;
- reduced motion uses instant/low-motion appearance.

## 6. Implementation sequence

1. Add repository/application distinct-recent text query.
2. Define deterministic ranking and normalization.
3. Add ViewModel suggestion state with cancellation/debounce only if needed for local query churn.
4. Integrate with description and payee fields.
5. Add empty/history/duplicate/long-value tests.
6. Benchmark with a synthetic transaction history large enough to expose obviously bad full-table UI work.

## 7. Tests

- duplicate strings collapse after normalization;
- most recent expected value ranks first under policy;
- query is case-insensitive where intended but returns canonical display text;
- selecting description cannot modify payee/amount/category/account;
- empty history produces no chrome/no error;
- archived/deleted transactions participate only if policy explicitly says so; choose and document one behavior;
- rapid typing does not apply stale results over newer input.

## 8. Non-goals

No merchant intelligence, fuzzy ML ranking, category prediction, amount prediction, SMS parsing or cloud autocomplete.

## 9. Completion checklist

- [ ] Suggestion policy is deterministic and shared-layer owned.
- [ ] UI remains keyboard-friendly and non-blocking.
- [ ] No financial field is auto-mutated.
- [ ] Local privacy boundary is preserved.
- [ ] Focused performance and stale-result tests pass.

## 10. Commit

`feat(transactions): add local text autocomplete`

## 11. Handoff to Phase 045

Phase 045 may assume text entry is efficient and may now standardize temporal entry without changing suggestion semantics.
