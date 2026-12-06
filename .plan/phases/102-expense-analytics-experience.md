# Phase 102 - Expense Analytics Experience

**Target release:** `v0.7.0`
**Expected effort:** 5 focused hours
**Previous:** Phase 101 - Income Analytics Experience
**Next:** Phase 103 - Category Drill-Down Query and Trend
**Risk:** High - expense policies are richer than income
**Runtime behavior change:** Yes - Expense Statistics becomes production-ready
**Schema/persistence change:** None beyond focused read/index fixes

## 1. Outcome

Build the production **Expense Statistics** experience over the Phase-099 `EXPENSE` analytical contribution contract.

The screen must explain net recognized expense without corrupting rebates, transfer-as-expense or card recognition timing.

## 2. Reuse the Statistics shell

Use the same period/currency/navigation shell as Phase 101. Do not fork a second statistics navigation implementation.

Income/Expense switching preserves period kind and selected date/range. Preserve selected currency if valid in the destination metric; otherwise choose the only available currency or require explicit selection.

## 3. Expense state additions

Expense state includes the Phase-099 result plus explanatory values:

```text
recognized expense total
deferred card expense amount
positive category rows
zero/negative category rows
transfer-as-expense bucket if present
unresolved historical bucket if present
```

Deferred amount is not added to the recognized total.

## 4. Signed expense display

Expense analytical amounts remain signed:

```text
ordinary expense +100
rebate           -25
net expense      +75
```

Do not call `abs()` on category totals.

A category may legitimately be negative for a period when rebates/corrections exceed purchases.

## 5. Distribution chart rule

Pie/donut distribution uses only positive slices because negative geometry would be misleading.

If positive category total exists:

- render positive slices;
- keep zero/negative categories in the ranked textual list;
- display an explanatory “credits/rebates reduce net expense” row when relevant.

If no positive slice exists, show a non-chartable/credit-dominant state and the signed list. Never fabricate an all-positive chart.

## 6. Deferred card recognition explanation

When `deferredMinor != 0` for a settlement-time card policy:

show a compact explanatory state such as:

```text
₹X card expense is deferred until statement settlement
```

This is information, not a second total.

Tapping the explanation may open a small details sheet describing the active policy; do not navigate to fake expense rows.

## 7. Transfer-as-expense bucket

The special reporting contribution from Phase 039 appears as a distinct analytics bucket, not a canonical Category.

It:

- participates in total recognized expense;
- may participate in positive distribution;
- drills through using `TransferPairId` logical identities;
- is never editable as if it were an Expense Category.

## 8. Root category ranking

Real expense categories follow root roll-up semantics from Phase 099.

Sort signed amounts descending. Negative categories naturally appear below positive categories unless product sorting explicitly groups credits; do not hide them.

## 9. Period behavior

Same four modes as Income:

```text
Weekly
Monthly (HouseholdMonth)
Annually (calendar year)
Period (custom)
```

Changing a card recognition policy can legitimately reinterpret prior statistics. The UI does not claim historical report immutability when the profile-level policy changes.

## 10. Drill-through

Tapping a real category routes to Phase 104 with `StatsMetric.EXPENSE`.

Special buckets use their typed `AnalyticsCategoryKey` and may show transaction/transfer evidence without category hierarchy.

For settlement-time card facts, drill-through later must show both:

```text
recognized on: settlement completion date
original financial date: purchase/rebate date
```

so the user can understand why a November purchase appears in December-recognized expense.

## 11. Expense total vs M5 Total

M5 Total is a bounded parity summary. M6 Expense is the analytical surface and may use configured recognition policy/household periods.

Do not assume M5 Total and M6 Statistics must match when their period boundary or card-recognition semantics intentionally differ. Where they use the same range and same policy contract, they must reconcile.

## 12. Accessibility

- positive expense, rebate/credit and deferred states have text labels independent of color;
- TalkBack reads signed amount correctly;
- chart companion includes non-positive categories omitted from pie geometry;
- transfer-as-expense bucket is described as reporting classification;
- 200% font keeps category names and amounts usable.

## 13. Performance

No per-category SQL loop. One metric result drives the top-level screen.

Test periods with:

- many categories;
- settlement-time card history;
- transfer-as-expense contributions;
- rebates;
- 50k+ transaction corpus.

## 14. Required tests

```text
rebate_reduces_expense_total
negative_category_is_not_abs_converted
negative_category_remains_in_ranked_list
pie_omits_nonpositive_slice_with_explanation
all_nonpositive_expense_has_no_fake_pie
transfer_as_expense_bucket_counted_once
transfer_fee_not_double_counted
deferred_card_amount_not_added_to_recognized_total
settled_card_contribution_uses_recognition_date
period_switch_is_stale_result_safe
```

## Debug demo acceptance

Extend the Phase 101 demo history with multiple expense categories, a rebate and a comparable prior period. Verify signed totals and drill-down from the live Expenses Statistics surface.

## 15. Manual acceptance

Build a fixture containing ordinary expense, rebate, transfer-as-expense, fee, transaction-time card and unsettled/settled deferred card expense. Reconcile every displayed total manually to Phase-099 contributions.

## 16. Files in scope

Android Expense Statistics content/state/tests plus shared shell refinements. Query changes only if a real integration defect is proven.

## 17. Non-goals

No expense forecasting, merchant analytics, automatic “essential/nonessential” classification, anomaly detection or budget mutation.

## 18. Completion checklist

- [ ] Expense screen respects signed expense semantics.
- [ ] Non-positive categories are represented honestly.
- [ ] Deferred card amount is visible but not double-counted.
- [ ] Transfer-as-expense is a typed reporting bucket.
- [ ] Category drill-through key is stable.
- [ ] Accessibility/goldens/large-history switching pass.

## 19. Commit

`feat(analytics): add expense statistics experience`

## 20. Handoff to Phase 103

Phase 103 may query a selected analytical category/bucket across time. It must use the same Phase-099 contribution semantics so trend totals reconcile with the top-level Statistics result.
