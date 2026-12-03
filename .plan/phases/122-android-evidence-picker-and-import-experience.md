# Phase 122 - Android Evidence Picker and Import Experience

**Target release:** `v0.9.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 121 - Recoverable Cross-Database Evidence Link Protocol  
**Next:** Phase 123 - Evidence Browse and Metadata Experience  
**Risk:** High Android I/O + UX integration  
**Runtime behavior change:** Users can import retained evidence  
**Schema/persistence change:** No new canonical schema expected

## 1. Outcome

Expose canonical evidence import on Android using Storage Access Framework document selection and the Phase-119/121 streaming attach pipeline.

The experience must support normal receipt/document attachment without turning provider URIs into durable storage dependencies.

## 2. Product entry points

Initial M8 import surfaces:

```text
Transaction Detail -> Add evidence
Transfer Detail    -> Add evidence
Account workspace  -> Add evidence
```

For new transaction entry, evidence may be selected as pending UI intent only if the implementation can preserve provider access safely through financial save. The canonical sequence remains:

```text
financial transaction saved first
then evidence imported + linked
```

If that cannot be made robust with the active Android APIs, the editor should route to Add Evidence immediately after successful save rather than pretending both databases saved atomically.

## 3. Picker API

Use Android Storage Access Framework through Activity Result APIs, preferably `OpenDocument` / `OpenMultipleDocuments` as supported by the actual Compose/activity stack.

Do not build a custom filesystem browser.

The picker must accept broad financial-document types rather than only images:

```text
images
PDF
text-like documents
other files as opaque evidence
```

Unknown MIME type is allowed.

## 4. Provider URI semantics

A selected `content://` URI is temporary source access, not canonical evidence.

Import immediately streams bytes into `household_evidence.db`.

If provider grants persistable read permission and the import workflow needs it across lifecycle/process boundaries, take it narrowly and release it after success/failure. Do not depend on permanent provider permission once bytes are retained.

## 5. Multiple selection

Support multi-select where Android provider allows it.

Each selected source becomes a distinct `EvidenceItem` even if several deduplicate to one Payload.

Display per-item progress/result instead of one opaque global spinner.

## 6. Import state model

Define explicit UI state, for example:

```text
Idle
Selecting
Queued(items)
Importing(current, bytesRead, totalBytes?)
PartiallyCompleted(results)
Completed(results)
Failed(actionable reason)
Cancelled
```

One failed document must not erase successfully imported siblings.

## 7. Progress

When provider size is known:

- show determinate progress;
- show friendly byte count;
- keep progress monotonic.

When unknown:

- show indeterminate progress;
- still show bytes processed if useful.

Do not fake `100%` from provider metadata before Phase-119 finalization completes.

## 8. Cancellation

User cancellation from picker creates nothing.

User cancellation during streaming:

- propagates coroutine cancellation;
- stops current import;
- leaves/cleans STAGING state according to Phase 119;
- does not unlink previously successful evidence Items;
- returns UI to a recoverable state.

## 9. Large document UX

Import must continue without freezing Compose.

For long-running evidence:

- screen remains navigationally safe according to current app architecture;
- progress survives configuration change through ViewModel/state holder;
- do not keep Activity/Composable references inside retention service;
- process death may require retry unless URI permission/intention is durably recoverable;
- never claim background durability that has not been implemented.

## 10. Storage preflight UX

Map typed retention failures to actionable messaging:

```text
Not enough app storage
Document provider stopped responding
Permission lost
Document changed while reading
Evidence database unavailable
Import cancelled
```

Do not show raw SQLite/Java exception text to user.

## 11. Metadata capture

From provider query capture when available:

```text
display name
MIME type
size hint
last-modified hint
source URI provenance
```

These are provenance hints only.

Do not delay import if optional metadata is unavailable.

## 12. Source mutation race

If a provider changes/replaces bytes while being read, canonical truth is exactly the bytes consumed and hashed during the successful stream.

If provider throws or truncates unexpectedly, import fails rather than trusting the pre-read size hint.

## 13. Attach result UX

On success show concise confirmation:

```text
Evidence retained
<filename>
<size>
```

If payload deduplicated, do not confuse user with implementation wording unless helpful. It remains a distinct Item attachment.

## 14. Retained-but-unlinked UX

If bytes/Item succeeded but link failed:

```text
Document retained, attachment not linked
Retry linking
View retained evidence
```

Do **not** say import failed and encourage re-importing the bytes blindly.

This state must route into Phase-123 browse/metadata and Phase-125 repair.

## 15. New-transaction integration

If transaction editor exposes Evidence affordance before first save:

- pending selection is presentation intent only;
- no EvidenceLink may point to unsaved draft identity;
- after financial save, attach to returned canonical `TransactionId`;
- if attachment fails, show `Transaction saved; evidence needs attention`;
- Save & Continue must not accidentally attach prior draft evidence to the next transaction.

Add explicit tests for that last case.

## 16. Edit integration

Existing transaction edit does not re-import or rewrite attached evidence.

Evidence affordance in detail/edit routes to evidence list or add flow.

Changing transaction fields preserves links by stable ID.

## 17. Transfer integration

Transfer evidence selection attaches to `TransferPairId`.

UI must not ask user which transfer leg to attach to.

## 18. Account integration

Account evidence is available from account detail/specialized workspace secondary actions.

Archiving Account does not remove evidence.

## 19. Navigation and visual hierarchy

Use existing Material 3 patterns:

- secondary action/button/icon with semantic label;
- bottom sheet or full-screen progress for multi-item import as appropriate;
- clear file rows with status icons/text;
- no modal dialog that blocks indefinitely during 100MB import.

Evidence attachment should feel subordinate to financial entry, not become the editor’s dominant visual element.

## 20. Accessibility

Every picker/import control must support:

- TalkBack action labels;
- progress semantics;
- non-color-only success/failure state;
- 200% font without clipped filename/action;
- reduced motion;
- focus recovery after returning from system picker.

Long filenames must ellipsize visually while full accessible text remains available.

## 21. Privacy

Do not render full private URI/path strings in normal UI.

Show user-facing source/provider name only if useful.

Logs use IDs and failure class, not document contents.

## 22. Screenshot/golden matrix

Capture at minimum:

- no evidence / Add Evidence action;
- single import progress;
- multi-import mixed progress;
- retained-but-unlinked warning;
- storage failure;
- long filename;
- dark/light;
- large font;
- reduced motion where visuals differ.

## 23. Instrumentation tests

Use a test `ContentProvider`/document source to prove:

- known-size import;
- unknown-size import;
- permission loss;
- truncated stream;
- 100MB generated stream without UI/main-thread freeze;
- multi-select with one failure;
- configuration change mid-import;
- cancellation;
- duplicate-byte imports create distinct Items sharing one Payload.

## 24. Transaction journey test

End-to-end:

```text
create Expense
open detail
Add evidence
pick PDF/image
import
return to detail
see evidence count
restart app
open transaction
same evidence still linked
```

Also test new-transaction post-save attachment failure where financial transaction remains valid.

## 25. Create/modify

Expected areas:

```text
androidApp/.../evidence/
androidApp/.../feature/transactions/
androidApp/.../feature/accounts/
androidApp/.../navigation/
shared/.../feature/evidence/application/
androidApp/src/androidTest/.../evidence/
androidApp/src/screenshotTest/.../evidence/
```

## 26. Explicitly do not modify

Do not add:

- camera capture;
- OCR;
- annotation/editing;
- background upload/cloud sync;
- MIME-specific canonical transformations;
- evidence search by extracted document text;
- financial rollback when evidence import fails.

## 27. Completion checklist

- [ ] SAF picker replaces custom file browsing
- [ ] selected bytes stream directly to canonical retention
- [ ] URI/path is not durable storage dependency
- [ ] multi-select is safely isolated per Item
- [ ] progress/cancellation are explicit
- [ ] retained-but-unlinked state is represented honestly
- [ ] new transaction saves financial truth before linking evidence
- [ ] transfer attaches to TransferPairId
- [ ] account attachment survives archive
- [ ] 100MB import remains responsive
- [ ] accessibility/screenshot matrix passes
- [ ] repository is green and commit-ready

## 28. Handoff to Phase 123

Phase 123 receives real user-imported evidence. It must make the retained inventory browsable and metadata inspectable without loading payload BLOBs merely to render lists.
