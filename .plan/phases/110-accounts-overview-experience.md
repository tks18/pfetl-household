# Phase 110 - Accounts Overview Experience

**Target release:** `v0.8.0`
**Expected effort:** 4-5 focused hours
**Previous:** Phase 109 - Accounts Overview Read Model
**Next:** Phase 111 - Account Detail Shell and Scoped Query Contract
**Risk:** Medium - information-dense financial surface
**Runtime behavior change:** Yes
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Build the Android Accounts top-level experience over the Phase-109 read model. The screen must make asset/liability position, group organization, Account identity, exclusions, and card/instrument states understandable without teaching the user Household's persistence model.

## 2. Screen hierarchy

Conceptual compact layout:

```text
Accounts
┌ Assets ──────┐ ┌ Liabilities ┐ ┌ Net ──────┐
│ ₹ ...        │ │ ₹ ...       │ │ ₹ ...    │
└──────────────┘ └─────────────┘ └───────────┘

Bank Accounts                         ₹ ...
  HDFC Bank                           ₹ ...
  SBI Bank                            ₹ ...

Credit Cards
  HDFC ...          Due ₹...     Outstanding ₹...

Debit Cards
  Debit Card A      Linked to HDFC Bank
```

When multiple included currencies exist, replace the misleading single hero scalar with currency-separated cards/chips/sections. Never hide the fact that totals are not directly additive.

## 3. UI state

```kotlin
data class AccountsOverviewUiState(
    val asOfDate: LocalDate,
    val totals: AccountsOverviewTotals,
    val groups: List<AccountGroupOverviewUi>,
    val isRefreshing: Boolean,
    val archivedMode: Boolean,
    val error: AccountsOverviewError?,
)
```

Actions include:

```text
Refresh
OpenAccount(AccountId)
ToggleArchivedMode
Retry
OpenAccountSettings (route only if destination exists later)
```

No financial arithmetic in ViewModel/Composable.

## 4. Amount presentation

Use Phase-005 exact financial formatting.

For liabilities:

```text
Outstanding ₹5,000
```

is preferred over exposing raw balance `-₹5,000`.

A liability credit must remain explainable, e.g.:

```text
Credit ₹300
```

rather than `Outstanding -₹300` if the latter is confusing. The presentation mapper may choose the label, but must preserve the signed underlying projection.

## 5. `includeInTotals` presentation

An Account excluded from overview totals remains visible and is marked textually/semantically, for example:

```text
Excluded from totals
```

Do not reduce opacity so far that accessibility suffers and do not rely on color alone.

Group subtotals and hero totals must reconcile to Phase-109 `includeInTotals` membership exactly.

## 6. Debit-card instrument row

A debit-card row must not display `₹0` as though the card had a zero financial balance.

Show instrument semantics instead:

```text
Debit Card A
Linked account: HDFC Bank
```

A broken/archived funding link shows an explicit attention state.

Tapping the instrument routes to the specialized workspace defined in Phase 115 once available; until then the navigation contract may point at the generic account detail shell with an instrument-state placeholder, but never at the funding account silently.

## 7. Credit-card row

Where available show both:

```text
Amount due
Current outstanding
```

with due date/attention cue only when meaningful. Do not label one as the other.

Tap opens the same AccountId through the account-detail route; specialized rendering activates by behavior in Phase 115.

## 8. Navigation contract

One stable route:

```kotlin
AccountDetailRoute(accountId: AccountId)
```

No route passes mutable balance numbers or account names as authority. Detail re-queries by AccountId.

Predictive back returns to the same scroll/group state where practical.

## 9. Archived mode

Default view contains active Accounts. If archived-mode affordance is included, it is a deliberate secondary action and clearly labels archived rows.

Archived mode is for historical access, not restoration/editing. Account mutation remains future Settings scope.

## 10. Adaptive layout

Compact: vertically grouped list.

Wide: use list-detail or wider group cards where it improves scanability. Do not simply stretch one enormous column.

The selected account may occupy a detail pane only after Phase 111 provides the detail contract; this phase may prepare the adaptive navigation seam without pulling detail implementation forward.

## 11. Accessibility

Required:

- TalkBack announces group, account, role/classification, amount/state and exclusion badge;
- asset/liability meaning is not color-only;
- credit-card due/outstanding labels are distinct in semantics;
- 200% font does not clip financial values or force unreadable horizontal scrolling;
- 48dp targets;
- group headings are traversal landmarks where Compose semantics allow;
- debit instrument's linked Account is announced as relationship, not as its balance.

## 12. Motion/haptics

Use quiet list motion. A group/account tap may use standard semantic transition into detail. No animated counting of financial totals. Refresh does not buzz. Selection/confirm haptic only where already defined by Household semantic haptic system.

## 13. Screenshot/golden matrix

At minimum:

```text
single-currency asset/liability overview
multi-currency overview
credit-card due + outstanding
liability credit
excluded-from-totals account
broken debit-card profile
archived mode
light/dark
compact/wide
200% font representative state
```

## 14. Files/symbols in scope

Create Accounts route/screen/ViewModel/state/actions, presentation mappers, reusable group/account row components if not already available, previews/goldens/UI tests.

Modify navigation graph and top-level nav destination only.

Do not modify financial queries or Account persistence from UI code.

## 15. Required tests

```text
tapping_account_routes_by_stable_account_id
single_currency_hero_totals_match_read_model
multi_currency_state_never_renders_one_fake_combined_total
excluded_account_badge_is_visible_and_accessible
debit_card_instrument_does_not_render_zero_balance
credit_card_due_and_outstanding_are_not_swapped
archived_mode_is_explicit
refresh_preserves_valid_old_state_during_transient_failure_where_policy_allows
```

## Debug demo acceptance

Use the seeded groups, INR/USD assets, and liability to verify group and net positions and open Account Detail when available. Add excluded-account and card/instrument examples through their owning services if the current fixtures cannot exercise the corresponding account states.

## 16. Manual acceptance

On a physical Android device:

1. open Accounts with a long grouped corpus;
2. scroll rapidly and return without state corruption;
3. inspect asset, liability, card, debit-instrument and excluded rows;
4. rotate/resize or use representative wide emulator;
5. enable TalkBack and 200% font;
6. open an Account and back, verifying stable navigation context.

## 17. Non-goals

No account editing, reorder UI, balance conversion setting, card settlement mutation, charts, or Windows implementation.

## 18. Completion checklist

- [ ] Accounts overview is a pure render of Phase-109 truth.
- [ ] Multi-currency behavior is honest.
- [ ] Card/debit special states are understandable.
- [ ] Accessibility/goldens pass.
- [ ] Stable AccountId navigation is wired.

## 19. Handoff

Phase 111 owns the reusable account-detail shell and scoped queries. Phase 110 must not create one-off per-screen account query logic.
