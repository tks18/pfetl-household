# Phase 123 - Evidence Browse and Metadata Experience

**Target release:** `v0.9.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 122 - Android Evidence Picker and Import Experience  
**Next:** Phase 124 - Evidence Preview and Save-Original  
**Risk:** Medium read-model + navigation integration  
**Runtime behavior change:** Retained evidence inventory becomes inspectable  
**Schema/persistence change:** Read indexes only if query-plan evidence requires them

## 1. Outcome

Create a fast Android evidence browsing experience over `EvidenceItem`/`EvidenceLink` metadata without reading canonical BLOB chunks for ordinary list rendering.

Users must be able to answer:

```text
What evidence is retained?
What is it called?
How large is it?
What is it linked to?
When/how was it imported?
Is its canonical payload healthy?
```

## 2. Navigation placement

Register an `Evidence` destination in the app’s secondary/More navigation surface using existing adaptive navigation architecture.

Do **not** add another always-visible primary bottom-nav destination merely because M8 exists.

Evidence also remains reachable contextually from:

- Transaction Detail;
- Transfer Detail;
- Account workspace.

## 3. Global evidence read model

Define a UI-independent read model such as:

```text
EvidenceBrowseRow
  evidenceItemId
  displayFilename
  declared/detected media type
  byteSize
  importedAt
  payloadState
  linkCount
  primary subject summary?
  sourceKind
```

No chunk BLOB is loaded for this row.

## 4. Paging

Use deterministic keyset paging:

```text
imported_at_epoch_ms DESC
evidence_item_id DESC
```

Do not use large OFFSET scans.

The query should join only metadata needed for rows and aggregate link count efficiently.

## 5. Filters

M8 browse supports bounded filters:

```text
subject type: Transaction / Transfer / Account / Unlinked
media family: Image / PDF / Text / Other
payload health: Ready / Corrupt / Needs attention
import date range
```

Do not add full-text document-content search.

Filename search may be included if index/query evidence shows it remains simple and bounded; otherwise defer.

## 6. Subject-linked list

Contextual lists use the same canonical row model with subject scope:

```text
Transaction Detail -> evidence linked to TransactionId
Transfer Detail    -> evidence linked to TransferPairId
Account Detail     -> evidence linked to AccountId
```

Do not duplicate separate attachment repositories per feature.

## 7. Metadata detail screen

Selecting an Item opens metadata detail showing:

```text
filename
media type(s)
byte size
SHA-256
imported time
source kind
linked subjects
payload health
last verified time if present
```

Source URI/path provenance is hidden by default behind an advanced/provenance section and never required to access bytes.

## 8. Subject summary resolution

Display friendly link labels by resolving canonical subject identity through Household read models:

```text
Transaction -> description/payee + date + amount context
Transfer    -> source -> destination + date
Account     -> account name
```

If subject resolution unexpectedly fails, show:

```text
Broken link
<type + canonical ID>
```

not a fabricated label.

Phase 125 owns repair classification.

## 9. Unlinked Items

Items with zero links are visible under `Needs attention` / Unlinked.

This is essential recovery UX for Phase-121 retained-but-unlinked outcomes.

Do not hide them as implementation garbage.

## 10. Corrupt payload visibility

If Payload is `CORRUPT`, list/detail clearly shows:

```text
Evidence integrity issue
Preview unavailable until repaired/re-imported
```

Metadata remains viewable.

Do not silently omit corrupt items.

## 11. Duplicate payload presentation

Two Items sharing one Payload remain two rows because they are distinct import/provenance occurrences.

Metadata may show a subtle internal fact such as `Stored once; shared retained content` only if useful for diagnostics. Normal users should not need to understand content-addressed storage.

## 12. Evidence count in existing screens

Transaction/Transfer/Account detail may show:

```text
Evidence 3
```

using a count query, not loading all Item metadata merely to render count.

Tap routes to subject-scoped Evidence list.

## 13. Empty states

Global empty:

```text
No retained evidence yet
Add evidence from a transaction, transfer or account.
```

Subject empty:

```text
No evidence attached
[Add evidence]
```

Unlinked empty:

```text
No retained evidence needs linking.
```

Avoid alarming integrity language when there is simply no data.

## 14. Loading/failure states

Differentiate:

- metadata query loading;
- evidence DB unavailable;
- Household subject-resolution failure;
- payload CORRUPT state;
- link broken state.

Metadata browse failure must not affect financial screens beyond the evidence surface/count affordance.

## 15. Read-model query ownership

Expected queries:

```text
paged global Items
paged Items by subject
count Items by subject
Item metadata by ID
links by Item
unlinked Items
Items by payload health
```

Chunk table must not appear in ordinary browse queries.

## 16. Query-plan proof

On a generated metadata corpus of at least 10k Items:

- global keyset page uses intended index;
- subject list uses link index then Item lookup efficiently;
- count-by-subject avoids BLOB access;
- unlinked query does not scan chunk BLOBs;
- scrolling does not trigger N+1 subject queries per row.

Batch subject-summary lookups or denormalized presentation mapping only where justified by measured evidence.

## 17. UX hierarchy

Evidence row prioritizes:

```text
filename
linked subject / source context
size + type + date
health state only when attention needed
```

SHA-256 is metadata detail, not list noise.

## 18. Accessibility

Rows expose one coherent TalkBack description including:

- filename;
- type;
- size;
- linked subject summary;
- health attention if applicable.

Hash is selectable/copyable in metadata but not read automatically as 64 individual characters unless user focuses it.

Support 200% font and landscape/adaptive layouts.

## 19. Screenshot/golden matrix

Capture:

- global list normal;
- subject-scoped list;
- unlinked attention row;
- corrupt payload row;
- metadata detail;
- long Unicode filename;
- multiple links;
- empty state;
- dark/light;
- large font.

## 20. Tests

Add:

- read-model mapper tests;
- deterministic paging tests with equal timestamps;
- broken subject resolution;
- shared payload/multiple Items;
- unlinked detection;
- CORRUPT display mapping;
- no chunk-query assertion where practical;
- navigation from Transaction/Transfer/Account detail;
- restart stability.

## 21. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/browse/
shared/.../feature/evidence/data/
androidApp/.../evidence/browse/
androidApp/.../navigation/
transaction/transfer/account detail evidence affordances
screenshot + UI tests
```

## 22. Explicitly do not modify

Do not add:

- payload preview/rendering;
- Save Original;
- metadata editing;
- document-content extraction;
- tags/categories for evidence;
- deletion/garbage collection policy;
- Windows evidence browser.

## 23. Completion checklist

- [ ] global Evidence destination is secondary, not primary-nav clutter
- [ ] browse rows do not read BLOB chunks
- [ ] keyset paging is deterministic
- [ ] subject-linked browse reuses one read model
- [ ] unlinked Items are visible
- [ ] corrupt evidence remains inspectable
- [ ] broken subject link is explicit
- [ ] 10k-item query-plan proof passes
- [ ] contextual evidence counts use count queries
- [ ] accessibility/goldens pass
- [ ] repository is green and commit-ready

## 24. Handoff to Phase 124

Phase 124 adds byte-consuming actions to the metadata surfaces: safe preview for supported formats and Save Original for all verified retained evidence.
