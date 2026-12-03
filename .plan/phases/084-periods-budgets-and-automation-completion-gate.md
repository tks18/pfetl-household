# Phase 084 - Periods, Budgets and Automation Completion Gate

**Target release:** `v0.5.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 083  
**Next:** Phase 085 - Ledger Read Model and Paged Query Contract  
**Risk:** Critical certification gate  
**Runtime behavior change:** None except defects repaired to satisfy certification  
**Schema/persistence change:** None unless a failing mandatory gate reveals a real defect; any repair must be documented

## 1. Outcome

Certify the entire M4 subsystem as one coherent financial/product unit:

```text
Household periods
+ month/week boundaries
+ budget carry-over
+ budget definitions/overrides/progress/settings
+ automation rules
+ occurrence identity
+ income/expense/transfer materialization
+ WorkManager reconciliation
+ history/attention/confirmation
```

No waived mandatory gate. Phase 085 may not begin until this phase is green.

## 2. Certification philosophy

Do not certify each screen in isolation. Use one deterministic seeded history and reconcile every projection back to canonical financial truth.

The phase should create a reusable test fixture builder rather than hard-code Shan's real data.

## 3. Deterministic certification scenario

Use an injected fake clock and synthetic accounts/categories in at least one currency. Include:

### Period policy
- household month starts on day 15;
- week starts Sunday;
- test across February in a leap-year and a non-leap-year;
- include month-start anchor 31 as a separate resolver matrix.

### Transactions
- ordinary expense;
- expense rebate;
- income;
- same-currency transfer;
- transfer fee expense;
- credit-card purchase + settlement if reporting policy influences budget;
- installment occurrence.

### Budgets
- total expense monthly budget;
- category budget;
- one positive-only carry policy;
- one signed carry policy;
- one current-period override;
- archived category still referenced historically.

### Automation rules
- automatic monthly expense on day 31;
- confirmation-required income;
- automatic recurring transfer;
- one paused rule;
- one rule whose reference becomes archived;
- one rule edited for future dates.

### Runtime failures
- app/worker absent across multiple due dates;
- repeated worker wake;
- simulated crash after financial commit before occurrence ack;
- notification permission denied;
- temporary retryable failure;
- terminal validation/reference failure.

## 4. Period gates

Mandatory assertions:

```text
month_start_15 partitions every date exactly once
week_start_sunday partitions every date exactly once
31_anchor_clamps_short_month_and_recovers
leap_day behavior exact
period IDs stable round-trip
next/previous no gaps/overlaps
```

Query the same financial date through month/week resolver and ensure all downstream test expectations use the resolver output, not calendar assumptions.

## 5. Budget financial gates

For each certified period compute an independent reference result in test code using canonical transaction fixtures, then compare repository output exactly.

Assert:
- base amount selection;
- override amount only in target period;
- carry applied after override/base selection;
- positive-only vs signed behavior;
- rebates reduce actual spend;
- income/opening balance excluded;
- ordinary transfer excluded;
- transfer fee included once;
- card purchase recognition follows existing policy exactly;
- settlement never counts as expense;
- installment occurrences count once;
- archived historical category still contributes;
- `remaining = effective - actual` exactly in minor units.

No rounding tolerance for same-currency integer amounts.

## 6. Automation exactly-once gates

For every rule kind:

```text
logical scheduled occurrence count
= persisted unique occurrence count
```

For automatic income/expense:

```text
materialized occurrence count
= transactions carrying automation provenance
```

For transfers:

```text
materialized occurrence count
= TransferPair count carrying automation provenance
and each pair has exactly 2 physical legs
```

Then deliberately run reconciliation/worker multiple times and assert all counts unchanged.

## 7. Crash/retry gate

Simulate:
1. occurrence claimed;
2. financial transaction/pair committed;
3. interruption before occurrence MATERIALIZED ack;
4. reconciliation restarted.

Mandatory result:
- existing transaction/pair is discovered by durable provenance;
- occurrence becomes MATERIALIZED;
- no second transaction/pair;
- account balance changed once.

This is a release-blocking gate.

## 8. Missed-run gate

Advance fake clock across at least three due dates with no worker execution. Then run one reconciliation.

Assert:
- exactly the missing logical occurrences are created;
- automatic ones materialize once;
- confirmation-required ones remain pending;
- paused-interval policy from Phase 081 is honored;
- no occurrence outside rule start/end/max range is created.

## 9. Confirmation/attention gates

- pending confirmation creates zero ledger rows before approval;
- approve -> exactly one financial write;
- second approve -> no duplicate;
- edit-and-approve uses edited transaction facts but leaves rule unchanged;
- skip -> zero financial write and terminal SKIPPED;
- notification dismissal -> still pending;
- notification permission denied -> in-app pending visible;
- terminal failure not retried endlessly.

## 10. Database integrity gates

Run SQLite integrity/FK checks after the scenario.

Assert uniqueness constraints:
- budget override `(budget_id, period_id)`;
- automation occurrence logical key;
- automation provenance one-to-one with transaction/pair.

Assert no orphan occurrence references and no hard-deleted rule/category/account required by history.

## 11. Query/performance gates

Seed a larger synthetic history, e.g.:
- 24-36 months;
- 10k+ transactions;
- 20+ budgets;
- 50+ automation rules with historical occurrences.

Measure:
- selected-period budget progress query;
- automation reconciliation after a small missed window;
- rule/occurrence history page load.

Require no application-side `budgets × all transactions` loop and no one-query-per-occurrence N+1 pattern.

Record query-plan evidence for budget aggregates and key automation lookups.

## 12. Android product gate

Physical device journeys:
1. change month start/week start and inspect budget period labels;
2. create category budget, carry policy and period override;
3. verify progress/remaining after expense and rebate;
4. create monthly day-31 automatic expense and inspect preview;
5. create confirmation-required income;
6. trigger reconciliation;
7. approve one, skip one;
8. inspect automation history;
9. pause/edit/resume rule;
10. background/foreground/reopen app and verify no duplicate postings.

Accessibility:
- TalkBack reads budget actual/effective/remaining;
- automation status chips have semantic labels;
- pending actions have meaningful content descriptions;
- 200% font does not clip money/schedule text;
- dark/light goldens for budget progress, rule editor, pending attention, failure state.

## 13. Failure-injection gate

Inject failures at:
- budget query DB read;
- rule save;
- occurrence insert;
- claim;
- transaction write;
- transfer pair write;
- occurrence ack;
- notification post.

Verify each leaves either previous committed state or a diagnosable retry/terminal occurrence state. No partial financial aggregate is acceptable.

## 14. Documentation and handoff artifacts

The implementation PR/phase notes should record:
- exact chosen automation provenance schema;
- WorkManager cadence/unique work name;
- pause/resume missed-occurrence policy;
- measured performance corpus/results;
- any defect repaired during certification.

Do not add a parallel architecture document unless repository conventions require it; keep canonical code/tests authoritative.

## 15. Release gate for `v0.5.0`

`v0.5.0` may be cut only when:
- every mandatory assertion above passes;
- full common/JVM/Android unit tests pass;
- instrumentation/screenshot tests pass;
- DB migrations from prior schema pass;
- physical-device journeys pass;
- no known duplicate-materialization defect remains;
- repository is green and committable.

## 16. Explicit non-goals

Certification does not add:
- ledger/calendar/search screens from M5;
- predictive budgets;
- cloud scheduling;
- SMS parsing;
- AI suggestions;
- Windows mutation.

## 17. Completion checklist

- [ ] Month/week period matrix certified across leap/short months.
- [ ] Budget actual/carry/override math reconciles exactly.
- [ ] All automation intent kinds materialize through canonical services.
- [ ] Crash-after-write-before-ack produces no duplicate.
- [ ] Missed-run recovery exact.
- [ ] Confirmation/skip/edit flows exact.
- [ ] DB integrity/uniqueness clean.
- [ ] Large-history query plans/performance acceptable.
- [ ] Physical-device UX/accessibility/goldens pass.
- [ ] `v0.5.0` release gates pass without waiver.

## 18. Commit

`test(release): certify periods budgets and automation milestone`

## 19. Handoff to Phase 085

Phase 085 may assume:
- household month/week period resolution is canonical and stable;
- budgets are persistent planning definitions with derived progress only;
- carry and overrides are exact and certified;
- automation rules generate durable unique occurrences;
- automatic income/expense/transfer materialization is exactly-once at financial-result level;
- WorkManager is only a wake-up adapter;
- pending/failed automation state is durable and user-visible;
- no M5 ledger/search read model exists yet.

Phase 085 must build read/query projections over this certified truth. It must not reopen M4 financial methodology.
