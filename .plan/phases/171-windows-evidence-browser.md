# Phase 171 - Windows Evidence Browser

**Target release:** `v0.14.0`  
**Expected effort:** 11-15 focused hours  
**Previous:** Phase 170 - Windows Analytics Workspace  
**Next:** Phase 172 - Windows Security, Packaging, Performance and Accessibility Gate  
**Risk:** Plaintext reconstruction + privacy  
**Release result:** Windows can browse, verify, preview and Save Original from retained Evidence without mutating Evidence state or leaving uncontrolled plaintext files behind.

## 1. Outcome
Implement the Windows counterpart to M8 Evidence browsing.

Allowed actions:

```text
Browse metadata
Filter
Inspect provenance
Preview supported formats
Verify/reconstruct payload
Save Original copy
```

Forbidden:

```text
Import
Attach
Relink
Delete
Repair
Mark corrupt manually
```

## 2. Reuse M8 authority
Preserve:

- `EvidencePayload` byte identity;
- `EvidenceItem` import/provenance identity;
- `EvidenceLink` subject association;
- Payload health/status semantics;
- reconstruction size/hash verification;
- metadata-only list queries;
- unknown-format retention behavior.

## 3. Metadata browser
Global browser supports filters such as:

```text
subject type
Image/PDF/Text/Other
READY/CORRUPT/Needs attention
import date
linked/unlinked
```

List queries never load BLOB chunks.

## 4. Keyset ordering
Reuse deterministic Evidence metadata ordering:

```text
importedAt DESC
EvidenceItemId DESC
```

Do not use deep OFFSET paging for large vaults.

## 5. Contextual evidence
Transaction/Transfer/Account detail panes may expose Evidence count and open a subject-scoped Evidence browser.

For transfers, subject identity remains `TransferPairId`.

## 6. Evidence detail
Display bounded metadata:

- original filename;
- MIME/type classification;
- byte size;
- import timestamp;
- payload hash shortened/copyable if privacy policy allows;
- source provenance sanitized;
- linked subject type/identity presentation;
- Payload health.

Do not expose private source URI/path by default.

## 7. Reconstruction contract
Before preview or Save Original:

```text
ordered chunks
→ reconstructed bytes/stream
→ exact byte size check
→ SHA-256 verification
```

If verification fails, fail the operation. Windows cannot mutate the Evidence DB to mark corruption because it is read-only; instead surface a diagnosed session-local integrity error.

## 8. Temporary reconstruction directory
Use a user-private app temp area under LocalAppData.

Every temp file has:

- owning Evidence operation/session;
- creation time;
- expected cleanup path;
- no predictable filename derived solely from private original name where avoidable.

## 9. Image preview
Decode a downsampled/viewport-sized representation.

Do not decode huge images at full resolution if unnecessary.

Preserve aspect ratio and support zoom only within bounded memory.

## 10. PDF preview
Where the desktop PDF renderer requires a seekable file:

```text
verified reconstruction
→ private temp PDF
→ renderer
→ cleanup
```

No persistent second copy.

If no acceptable embedded renderer is stable in the current toolchain, B1 may use a controlled system-open action only if privacy/temp cleanup is acceptable and the plan is amended. Default preference is in-app preview where feasible.

## 11. Text preview
Only bounded UTF-8 text preview.

Protect against:

- enormous text files;
- binary masquerading as text;
- invalid encoding;
- control-character abuse.

Show truncation explicitly.

## 12. Unknown formats
Unknown/unsupported formats remain valid Evidence.

UI:

```text
Preview not available
[Save Original]
```

Never classify unknown bytes as corrupt solely because preview is unsupported.

## 13. Save Original
This is the one intentional file-write operation in the Windows companion.

Flow:

```text
select EvidenceItem
→ choose destination path
→ reconstruct verified payload
→ stream to destination.part/temp where feasible
→ hash written copy
→ exact match
→ finalize destination
```

Do not mutate Household/Evidence DBs.

## 14. Existing destination
Never silently overwrite a user file.

Use explicit chooser/overwrite confirmation according to Windows platform convention.

If overwrite is approved, still write safely to a temporary sibling where filesystem semantics permit before replacing.

## 15. Save-copy verification
Success requires:

```text
written byte size == EvidencePayload.byteSize
SHA256(saved file) == EvidencePayload.sha256
```

If verification fails, delete incomplete destination/temp where safe and report failure.

## 16. Original filename handling
Use original filename as a suggested save name only after sanitizing characters invalid on Windows.

Preserve extension where known.

Do not allow traversal/path separators from provenance to escape the chosen destination.

## 17. CORRUPT payload behavior
A snapshot may intentionally contain known DEGRADED Evidence.

For `CORRUPT` payload:

- metadata remains browseable;
- preview/save is blocked unless reconstruction can be proven exact, which normally it cannot;
- explain that the source snapshot already recorded degraded Evidence.

Windows cannot repair it.

## 18. Session-local unexpected mismatch
If a `READY` payload fails reconstruction/hash:

- stop preview/save;
- report a serious integrity error;
- keep DB unchanged;
- offer sanitized diagnostics;
- recommend opening a different/known-good snapshot.

## 19. Plaintext cleanup
Clean reconstruction temp files on:

```text
preview close
session close
snapshot switch
normal app exit
startup orphan cleanup after crash
```

Phase 172 certifies crash cleanup.

## 20. Memory
Evidence size must not dictate heap size.

Use streaming/chunked reconstruction and bounded preview decoding.

No:

```text
1 GB EvidencePayload -> 1 GB ByteArray
```

## 21. Keyboard/mouse
Evidence list/detail/preview must support:

- keyboard row navigation;
- Enter to open detail/preview;
- Ctrl+S only when mapped clearly to Save Original and not confused with Save changes;
- Esc to close preview;
- zoom controls accessible by keyboard where supported.

## 22. Privacy
Do not place:

- Evidence filename;
- Account name;
- transaction description

in window title/taskbar metadata.

Temporary paths and source provenance are sanitized in logs.

## 23. Expected blast radius

```text
desktopApp/.../feature/evidence/
desktopApp/.../snapshot/temp/
desktopApp/.../platform/savefile/
desktopApp/.../component/preview/
```

No Evidence mutation repository enters desktop DI.

## 24. Automated tests
At minimum:

1. metadata browse does not read BLOB chunks;
2. keyset paging stable;
3. subject-scoped link identity correct;
4. exact reconstruction succeeds for healthy payload;
5. tampered chunk/hash fails;
6. image preview bounded;
7. text preview bounded/truncates;
8. unsupported type remains saveable;
9. Save Original byte/hash equality;
10. invalid Windows filename sanitized;
11. overwrite not silent;
12. CORRUPT payload metadata browseable but preview blocked;
13. no DB writes attempted;
14. temp files removed after close;
15. crash-orphan cleanup removes private temp;
16. large payload memory remains bounded.

## 25. Manual QA
Use synthetic Evidence corpus containing:

- image;
- multi-page PDF;
- text;
- unknown binary;
- duplicate shared Payload;
- unlinked Item;
- known CORRUPT Payload;
- 100MB+ binary.

Preview/save each valid type and hash-compare saved originals.

## 26. Non-goals
No Evidence import, OCR, embeddings, semantic search, editing, repair or attachment mutation.

## 27. Completion checklist
- [ ] Metadata browser is BLOB-free until preview/save.
- [ ] Reconstruction verifies exact bytes.
- [ ] Supported preview paths are bounded.
- [ ] Unknown formats remain valid/saveable.
- [ ] Save Original hash equality is proven.
- [ ] Plaintext temp cleanup works after normal/crash paths.
- [ ] Evidence DB remains byte-identical.
- [ ] Accessibility/keyboard behavior passes.
- [ ] Repository is green and committable.

## 28. Handoff to Phase 172
Phase 172 may now certify the entire Windows companion across structural read-only enforcement, snapshot security, packaging, performance, privacy and accessibility before `v0.14.0`.
