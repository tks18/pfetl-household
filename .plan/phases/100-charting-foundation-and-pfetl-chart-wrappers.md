# Phase 100 - Charting Foundation and PFETL Chart Wrappers

**Target release:** `v0.7.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 099 - Stats Period and Metric Read Model  
**Next:** Phase 101 - Income Analytics Experience  
**Risk:** Medium - new visualization dependency and accessibility surface  
**Runtime behavior change:** Yes - reusable charts become available to Android analytics  
**Schema/persistence change:** Build/dependency changes only; no financial schema change

## 1. Outcome

Establish one PFETL-owned charting layer for M6. Analytics screens should consume stable PFETL components rather than importing a third-party chart API directly.

The default rendering engine is **Vico 3.x stable** because it supports Compose Multiplatform and both cartesian and pie-style chart APIs. Pin a stable release in the repository version catalog that compiles with the active Kotlin/Compose toolchain. Do not use a beta/RC merely because it is newer.

If the stable Vico line cannot pass the compatibility gate below, stop and amend this phase before selecting another library.

## 2. Architectural boundary

```text
Analytics read models (Long minor units / basis points)
                ↓
PFETL chart data adapters
                ↓
PFETL chart composables
                ↓
Vico rendering implementation
```

Only the chart package may import Vico.

Screens such as Income/Expense/Category/Budget must depend on PFETL wrappers and PFETL chart models, not Vico classes.

Do not put Compose UI in the `shared` module. The chart implementation lives in `androidApp`; later desktop charting may reuse conceptual models but owns its own UI adapter.

## 3. Dependency compatibility gate

Before building wrappers:

1. add the stable Vico dependency to the version catalog/build script;
2. compile Android debug and tests;
3. render one cartesian line chart and one pie/donut-style chart in a disposable preview/test surface;
4. confirm no dependency conflict with Material 3, Compose BOM/toolchain, Kotlin or minSdk;
5. confirm release build/R8 does not fail;
6. remove the disposable surface once wrappers are proven.

The phase does not continue with a broken dependency graph.

## 4. Exact-money boundary

Financial read models remain integer minor units.

Vico may require floating-point coordinates internally. Conversion is permitted **only inside the rendering adapter**:

```text
Long exact analytical value
→ normalized/render-only numeric coordinate
→ chart pixels
```

No chart-derived `Double` value may flow back into financial totals, percentages, budgets or domain logic.

Tooltip/marker text always formats the original exact value from the PFETL chart datum rather than round-tripping the rendered coordinate.

## 5. PFETL chart model contracts

Create small presentation models, for example:

```kotlin
data class PfTrendPoint(
    val xKey: String,
    val label: String,
    val valueMinor: Long,
)

data class PfCategorySlice(
    val key: String,
    val label: String,
    val valueMinor: Long,
    val shareBasisPoints: Int?,
)
```

Models carry already-computed facts. They do not know repositories, periods, card recognition or category trees.

## 6. Required wrappers

Create PFETL components for at least:

```text
PfTrendLineChart
PfCategoryDistributionChart
PfRankedBarChart (horizontal or vertical based on accessibility/layout proof)
PfChartLegend
PfChartMarker / selected-value callout
PfChartEmptyState
PfChartErrorState
```

Do not build a general dashboard DSL.

## 7. Category distribution rules

Pie/donut rendering cannot represent negative values honestly.

The wrapper therefore accepts only non-negative slices. Screens must pass an already-valid slice set.

If an expense metric contains categories with zero/negative net values because rebates exceed purchases, those rows remain visible in the ranked list, while the distribution chart either:

- omits non-positive slices and labels that fact; or
- yields an explicit non-chartable state if no positive denominator remains.

The chart wrapper itself does not silently call `abs()`.

## 8. Trend rules

Line charts receive ordered points with explicit labels. The wrapper must not infer calendar spacing from index alone when the model provides dates/month keys.

Missing bucket and zero bucket are distinct inputs. If the query says a bucket exists with zero, render zero. If the query omits a bucket unexpectedly, do not invent interpolation.

## 9. Theme contract

Charts use PFETL Material theme tokens, not hard-coded third-party defaults.

Requirements:

- light and dark themes;
- semantic Income/Expense distinction;
- categorical palette with sufficient contrast;
- no meaning by color alone;
- chart grid/axis text respects typography/density system;
- account/category colors are presentation tokens, never persisted financial meaning.

## 10. Motion contract

Use the application's motion scheme from Phase 006.

- first-render/selection transitions may animate when motion is enabled;
- period switching should not perform decorative long animations;
- reduced-motion preference disables nonessential chart animation;
- data changes must not animate from misleading historical values.

## 11. Accessibility contract

Do **not** rely on the chart library alone for screen-reader accessibility.

Every analytical chart has a semantic textual companion:

- total/period context;
- ranked rows or accessible point list;
- selected marker value;
- content descriptions that state label + amount + share where relevant.

TalkBack users must be able to understand the same analytical facts without exploring raw canvas geometry.

At 200% font, the chart may reduce plot area but must not clip the companion totals/list.

## 12. Interaction contract

Support only interactions required by M6:

- tap/select category slice/bar;
- tap/select trend point;
- horizontal trend scrolling only when data exceeds readable width;
- stable selected item identity across recomposition;
- callback returns PFETL key/date bucket, never a Vico object.

No pinch-to-zoom requirement in M6 unless implementation proves it materially improves the targeted trend views.

## 13. Screenshot/preview matrix

Provide previews/goldens for:

```text
light + dark
positive category distribution
single category
many categories
negative/zero-category companion rows
trend with 1 point
trend with 12 points
large value labels
200% font
reduced motion state
empty state
```

Use synthetic amounts and names only.

## 14. Performance

Charts must not allocate/rebuild large data objects on every frame.

Memoize presentation mapping by immutable input. Test with at least:

- 12 monthly points;
- 90 daily points;
- 30 ranked categories.

Do not push thousands of raw transactions into a chart component; aggregate before rendering.

## 15. Files in scope

### Android create/modify

- version catalog/build dependency entry;
- `presentation/components/chart/` or equivalent;
- PFETL chart models/adapters/wrappers;
- previews/goldens/tests.

### Shared

No Compose/chart dependency.

### Explicitly do not modify

- financial query logic from Phase 099;
- transaction/category/budget schema;
- navigation destinations beyond a temporary isolated test if necessary.

## 16. Required tests

```text
vico_stable_dependency_compiles_with_current_toolchain
wrapper_exposes_no_vico_type_to_screen_contract
exact_money_text_uses_original_long_value
negative_slice_is_not_abs_converted
reduced_motion_disables_nonessential_animation
selected_category_callback_returns_pfetl_key
selected_trend_callback_returns_bucket_key
chart_has_accessible_textual_companion
light_dark_goldens_match
```

Add a source/import architecture test if practical that prevents analytics feature packages from importing Vico directly.

## 17. Manual acceptance

On a representative Android device:

1. inspect line and distribution charts in light/dark;
2. enable TalkBack and navigate textual companions;
3. set 200% font;
4. enable reduced motion;
5. rotate/adapt width if supported by the app shell;
6. select chart elements and verify callbacks identify the expected PFETL key.

## 18. Non-goals

No business metrics, generic dashboard builder, chart export, Windows charts, 3D/pseudo-3D charts, custom OpenGL renderer or user-selectable chart themes.

## 19. Completion checklist

- [ ] Stable Vico dependency passes compatibility gate.
- [ ] Vico is hidden behind PFETL chart wrappers.
- [ ] Financial calculations remain integer/exact outside rendering.
- [ ] Required line/distribution/ranked wrappers exist.
- [ ] Reduced motion and theme contracts hold.
- [ ] Charts have equivalent textual accessibility.
- [ ] Goldens and interaction tests pass.

## 20. Commit

`feat(analytics): add PFETL chart foundation`

## 21. Handoff to Phase 101

Phase 101 may compose Income analytics from Phase-099 read models and Phase-100 wrappers. It must not add screen-local aggregation math.
