# Phase 124 - Evidence Preview and Save-Original

**Target release:** `v0.9.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 123 - Evidence Browse and Metadata Experience  
**Next:** Phase 125 - Evidence Deduplication, Orphan Scan and Integrity Hardening  
**Risk:** High file-format + external-output boundary  
**Runtime behavior change:** Users can inspect supported evidence and export verified originals  
**Schema/persistence change:** None expected

## 1. Outcome

Add two byte-consuming user actions over canonical retained evidence:

```text
Preview supported formats
Save Original for every verified payload
```

Both must flow through Phase-120 reconstruction/verification. No preview/export path is allowed to bypass canonical hash/size verification.

## 2. Preview support matrix

M8 supports bounded native preview for:

```text
JPEG / PNG / WEBP and other formats Android can decode safely
PDF
UTF-8 text-like evidence with strict size/read bounds
```

HEIC/other image formats are supported only if the actual Android decoder on the minimum/target platform handles them reliably through tested APIs.

Everything else remains valid retained evidence but shows:

```text
Preview not available
[Save Original]
```

Do not add third-party document rendering stacks merely to preview every possible office/archive format.

## 3. Preview architecture

UI asks an application-level `EvidencePreviewService` for a typed preview capability/result.

The service owns:

- Item -> Payload resolution;
- payload health check;
- verified reconstruction strategy;
- bounded decode preparation;
- temp-file lifecycle where required.

Compose does not query chunks or open the evidence DB directly.

## 4. Image preview

For images:

- verify canonical payload first or through the same streamed reconstruction path;
- decode with bounded/downsampled dimensions appropriate to viewport;
- do not decode a 100-megapixel image at native size merely because bytes are small enough;
- honor EXIF orientation only as presentation metadata if platform decoder exposes it safely;
- never rewrite canonical bytes after decoding.

Zoom/pan may use standard Compose gestures if implementation remains simple and accessible.

## 5. PDF preview

Use Android’s supported PDF rendering APIs available on the chosen minimum/target stack, typically via a seekable app-private verified temp file/file descriptor.

Requirements:

- temp file is created under app-private cache;
- complete payload verifies before normal preview success;
- pages render lazily;
- large PDFs do not rasterize every page at once;
- temp file is deleted when preview scope ends and on failure;
- preview screen exposes page count and current page semantics accessibly.

Do not store a second persistent PDF copy.

## 6. Text preview

Text preview is explicitly bounded.

Policy:

```text
verify full payload integrity
render at most a configured internal preview byte/character limit
show “Preview truncated” when content exceeds it
```

The truncation limit is an implementation constant, not financial/user data.

Decode invalid UTF-8 as unsupported text rather than replacing arbitrary bytes and pretending fidelity.

## 7. Corrupt evidence behavior

If payload verification returns CORRUPT:

- preview is blocked;
- metadata remains available;
- screen shows integrity issue and routes to integrity/help action from Phase 125;
- Save Original is disabled by default because canonical bytes are not proven to match retained identity.

Do not export known-corrupt content as if it were the original.

## 8. Save Original contract

Use Android Storage Access Framework CreateDocument/appropriate output destination API.

Suggested filename comes from `EvidenceItem.originalFilename` after safe display/export normalization.

The user selects destination. Household then streams verified canonical bytes to the returned output sink.

No shared-storage path assumptions.

## 9. Save Original verification

Source side is always Phase-120 verified reconstruction.

For app-controlled temporary staging, verify before publishing.

For provider-owned output streams where bytes are written directly:

- calculate/carry source verification as bytes are reconstructed;
- return success only if source reconstruction verifies completely and sink closes successfully;
- if failure occurs after partial output, report clearly that destination copy may be incomplete;
- best-effort delete/truncate only when provider API makes that safe and explicit.

Never claim an external destination is byte-perfect solely because its stream accepted writes.

## 10. Byte fidelity acceptance

For providers where saved destination can be reopened in instrumentation, prove:

```text
SHA256(saved copy) == EvidencePayload.sha256
saved byte size == EvidencePayload.byteSize
```

This is test proof of Save Original, not a requirement to re-read every user export in production when provider semantics make that undesirable.

## 11. Filename safety

When suggesting export name:

- strip path separators/control characters unsuitable to provider;
- preserve meaningful Unicode where provider supports it;
- keep extension from original filename when present;
- do not infer an extension by transforming bytes;
- if filename absent/fallback, use neutral evidence name plus safe type extension if known.

Canonical Item metadata remains unchanged.

## 12. MIME type for export

Use detected media type when trustworthy, otherwise declared type, otherwise `application/octet-stream`.

This affects picker/provider hint only.

It does not alter bytes.

## 13. Preview navigation

From Evidence metadata/list:

```text
Tap supported Item -> Preview
Tap unsupported Item -> Metadata with Save Original
```

From Transaction/Transfer/Account subject evidence list, same Preview route is reused.

No feature-specific preview implementations.

## 14. Loading and cancellation

Preview preparation may require verifying/reconstructing large payloads.

UI states:

```text
Preparing
Ready
Unsupported
IntegrityIssue
Failed
Cancelled
```

Back/cancel propagates cancellation and cleans temp files.

Do not block Compose main thread during hash/reconstruction/decode.

## 15. Temporary-file registry

If preview needs temp files, centralize creation/cleanup in one evidence temp-file manager.

On app startup or Evidence entry, best-effort clean stale temp files created by Household from prior abnormal termination.

Only delete files inside the app-owned evidence-temp directory matching the app’s own naming contract.

## 16. Screenshot/recents sensitivity

M10 owns full security policy. M8 must nevertheless avoid casually exposing evidence content in thumbnails if the app already has a sensitive-surface mechanism from current shell.

Do not invent a second security architecture here.

Record any unresolved screenshot-policy dependency for M10.

## 17. Accessibility

Preview surfaces provide:

- filename/title semantics;
- page count/current page for PDF;
- descriptive controls for zoom/page navigation;
- textual fallback/metadata for images that cannot be meaningfully described automatically;
- Save Original action label including filename where reasonable;
- 200% font support in surrounding chrome;
- reduced-motion compliance.

Do not fabricate AI-generated image descriptions.

## 18. Tests: preview support

Use deterministic fixture evidence:

- small JPEG;
- high-resolution image requiring downsample;
- multi-page PDF;
- UTF-8 text;
- invalid UTF-8 bytes;
- unsupported binary;
- CORRUPT payload.

Verify correct capability/outcome mapping.

## 19. Tests: temp cleanup

Inject:

- cancellation during reconstruction;
- decode failure;
- PDF renderer failure;
- process-simulated stale temp files.

No normal failure path leaves unbounded temp accumulation.

## 20. Tests: Save Original

Using instrumentation provider:

- save image/PDF/text/opaque binary;
- compare destination bytes/hash exactly;
- cancel destination picker;
- provider throws mid-write;
- destination filename collision/rename behavior;
- long Unicode filename;
- 100MB generated payload.

## 21. Performance proof

Previewing metadata/list must remain unaffected by payload size.

For a 100MB PDF/opaque payload:

- preparation work off main thread;
- bounded heap;
- cancellation responsive;
- no second persistent database copy.

Image decode peak memory is bounded by target dimensions rather than source pixel count where decoder APIs permit.

## 22. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/preview/
shared/.../feature/evidence/application/export/
androidApp/.../evidence/preview/
androidApp/.../evidence/export/
androidApp/.../evidence/temp/
platform byte sink adapters
androidTest + screenshotTest
```

## 23. Explicitly do not modify

Do not add:

- annotation/editing;
- OCR;
- share-to-app intent unless separately planned;
- office/archive renderer dependency;
- permanent thumbnail database;
- evidence mutation during preview;
- Windows preview.

## 24. Completion checklist

- [ ] supported preview matrix is explicit and tested
- [ ] unsupported formats remain valid evidence
- [ ] all preview bytes come from verified reconstruction
- [ ] PDF/temp files are app-private and cleaned
- [ ] image decode is bounded/downsampled
- [ ] text preview is bounded and honest about truncation
- [ ] Save Original streams through SAF output
- [ ] external test copy matches canonical hash/size
- [ ] corrupt payload cannot masquerade as original
- [ ] 100MB path remains bounded/responsive
- [ ] accessibility/screenshot tests pass
- [ ] repository is green and commit-ready

## 25. Handoff to Phase 125

The product can now ingest, browse, preview and export evidence. Phase 125 must harden the storage over time: deduplication invariants, abandoned staging cleanup, orphan classification, broken-link detection and full integrity scans.
