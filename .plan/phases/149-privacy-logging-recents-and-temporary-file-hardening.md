# Phase 149 - Privacy, Logging, Recents and Temporary-File Hardening

**Target release:** `v0.11.0`
**Expected effort:** 7-10 focused hours
**Previous:** Phase 148 - Auto-Lock and Reauthentication Policy
**Next:** Phase 150 - Android Security Threat and UX Gate
**Risk:** High cross-cutting privacy hardening
**Runtime behavior change:** sensitive UI and temporary files follow explicit privacy policy

## 1. Outcome
Harden every Android data-exposure surface that can leak private financial information outside intended PFETL UI: screenshots, Recents thumbnails, logs, diagnostics, clipboard, notifications, temporary evidence/export files, crash/error text and shared URIs.

This phase is cross-cutting but must remain explicit and testable rather than becoming a vague “security cleanup”.

## 2. Privacy classification
Introduce a simple bounded classification:

```text
PUBLIC_UI_METADATA
PRIVATE_FINANCIAL
SECRET_CREDENTIAL
```

Examples:

```text
app/version/build name       PUBLIC_UI_METADATA
account/category/amount/note PRIVATE_FINANCIAL
PIN/token/key/passphrase     SECRET_CREDENTIAL
```

Logging/share/diagnostics policies consume this classification where practical.

## 3. Recents policy
Recents preview must not expose household financial content.

On API 33+, call `Activity.setRecentsScreenshotEnabled(false)` for the primary activity. On older supported APIs use the secure/window strategy required by the compatibility layer.

This policy is **always on** for the financial application and is not a user toggle.

Recents may show an app-branded neutral background instead.

## 4. Screenshot policy
Use `FLAG_SECURE` deliberately on sensitive surfaces or at app-shell level according to the implemented navigation architecture.

Default B1 policy should protect:

- lock/authentication screens;
- transaction/account/statistics screens;
- evidence preview;
- backup/security-secret surfaces;
- reset/import confirmation when private data is visible.

If product allows a screenshot toggle later, the secure default and recents protection remain explicit. Do not silently disable security just because users sometimes need screenshots.

## 5. Lock transition privacy
When Phase-148 state becomes `LOCKED`, sensitive content must be obscured before/as the app becomes interactable.

Never render the previous transaction/account screen for a frame before the lock overlay after foreground resume.

Add UI tests/screenshot tests for this transition.

## 6. Logging policy
Production logs must never contain raw:

```text
transaction description/payee/memo-like text
Daily Notes
account names if not operationally necessary
amounts unless explicitly redacted/aggregated
Evidence filenames/URIs when private
PIN/verifier/salt
biometric/Keystore secret material
OAuth/Drive tokens
backup passphrases
```

Use stable IDs/reason codes only when operational diagnosis requires identity.

## 7. Redaction API
Create one redaction helper/policy rather than ad hoc `***` calls.

Examples:

```text
redactPrivateText(value) -> <private>
redactSecret(value)      -> <secret>
redactUri(uri)           -> scheme + opaque hash/id if needed
```

Do not hash low-entropy secrets such as PIN and then log the hash.

## 8. Structured exception handling
Exception stack traces may be logged, but exception messages from providers/parsers can contain filenames/URIs/user content.

Before production emission:

```text
classify source
→ sanitize message/context
→ preserve exception type/stack
```

Tests must include malicious/private filenames embedded in thrown messages.

## 9. Diagnostics integration
Phase-144 copied diagnostics must remain sanitized after M10.

Add security state as non-secret metadata only:

```text
PIN enrolled: yes/no
biometric enabled: yes/no
biometric capability class/status
lock policy token
last security error reason code
```

Never include verifier bytes, salts, aliases if not necessary, token values or private financial rows.

## 10. Clipboard policy
Do not automatically copy private financial values or credentials.

Where a user explicitly invokes Copy:

- never allow PIN/backup secret copy unless product explicitly requires it;
- use sensitive clipboard APIs/flags on supported Android versions where applicable;
- avoid long-lived clipboard for temporary secrets;
- clearly label user-triggered private copy actions.

## 11. Notifications
Notifications must default to privacy-safe text.

Examples:

```text
"Payment due soon"
```

rather than exposing full account names, exact balances or transaction descriptions on the lock screen unless the user explicitly enables a later notification-detail setting.

M10 does not need a complex notification privacy preference. Keep default conservative.

## 12. Temporary-file inventory
Build an explicit inventory of every app-private temp file producer created so far, including:

- Phase 124 PDF reconstruction;
- Phase 138 share/export staging;
- XLSX generation/parsing staging;
- any image preview/decode cache;
- future M11 snapshot staging hooks if already stubbed.

For each document:

```text
owner
path/root
creation
permissions/share scope
normal cleanup
cancellation cleanup
crash/restart cleanup
retention maximum
```

## 13. Temp directory contract
All sensitive temporary files live under app-private cache/files directories with controlled names. Never use public Downloads as staging.

Externally selected SAF destinations are final user-controlled outputs and are not app temp storage.

## 14. Share URI contract
Use `FileProvider`/content URI or SAF. Never expose `file://` paths.

Grant the minimum temporary read/write permission to the target operation and revoke/expire according to platform behavior.

Do not use `Intent.FLAG_GRANT_PREFIX_URI_PERMISSION` unless a real use case requires broader scope.

## 15. Crash/restart cleanup
At app startup or maintenance reconciliation, delete stale app-owned temp files older than a bounded age when they are not referenced by an active operation.

Do not delete canonical evidence payloads or user-selected exported files.

## 16. Evidence preview cleanup
For PDF preview temporary reconstruction:

```text
verified payload
→ temp file
→ renderer
→ close renderer/descriptors
→ delete temp
```

Cancellation, navigation away and process restart must converge to cleanup.

## 17. Export/XLSX cleanup
If share/export fails after staging:

```text
staged temp
→ deleted
```

If the user has already written a final SAF document successfully, the app must not delete that external output during cache cleanup.

## 18. Web/remote provider URIs
Never persist broad URI permissions unless required for a real durable feature. M8 evidence import copies bytes into canonical storage, so source URI permission can normally be released after import.

## 19. Screenshots in tests
Instrumented tests should attempt to validate secure-window flags/policies. Where platform screenshot capture cannot be asserted reliably in CI, expose the policy state through a test seam and perform physical-device manual verification.

## 20. Recents tests
On API 33+ verify `setRecentsScreenshotEnabled(false)` is called. On supported older versions verify the fallback prevents private thumbnails according to the chosen compatibility implementation.

## 21. Production build differences
Debug builds may have additional developer logging, but they still must not log PINs, keys, tokens, passphrases or evidence bytes. "Debug" is not permission to leak secrets.

If verbose private finance logs are ever needed for local debugging, they require an explicit temporary developer-only mechanism excluded from release builds.

## 22. Network scope
M10 adds no network security subsystem. If existing libraries perform network access, this phase only ensures logs/temp files do not leak credentials. Drive/network hardening belongs to M12 after snapshot work.

## 23. Analytics/telemetry
Do not introduce third-party analytics/crash SDKs that transmit private data as part of M10. Any future telemetry requires an explicit privacy architecture review.

## 23a. Release-build root detection startup gate (2026-12-04 amendment)
Because live SQLite databases use OS-sandboxed standard SQLite in B1, enforce a fail-closed startup root-detection policy on Android **release** builds:

- evaluate deterministic on-device root indicators (`su` binary locations, `test-keys` build tags, `ro.debuggable`/`ro.secure` props, common Magisk/root manager package or mount indicators) off the Compose main thread behind an explicit `RootDetectionPolicy` / `DeviceIntegrityInspector` port;
- in release builds (`!BuildConfig.DEBUG` and non-benchmark release variants), when root is detected: **fail closed** before opening or rendering any financial/database UI, showing a non-dismissible neutral security-block screen (`PUBLIC_UI_METADATA` only, no financial values, no PIN/secret fields) with a redacted reason code;
- in debug and benchmark builds, bypass the blocking UI deterministically (while still permitting diagnostic inspection/unit-testing of the detector logic) so developer instrumentation and benchmark workflows remain unaffected.

## 24. Create / modify / do not modify
Create/modify:

- privacy classification/redaction helpers;
- Activity/window Recents/screenshot policy;
- release-build root-detection inspector, startup gate, and neutral block surface;
- log emitters/context adapters;
- diagnostics sanitizer;
- temp-file registry/cleanup coordinator;
- share/export/evidence temp owners;
- notification privacy defaults;
- tests.

Do not modify:

- financial calculation contracts;
- evidence BLOB canonical storage;
- snapshot encryption implementation;
- cloud sync.

## 25. Automated tests
At minimum:

1. Recents capture disabled on supported API;
2. secure flag applied to required sensitive surfaces;
3. lock transition never exposes sensitive content state;
4. PIN/verifier/Keystore/secret fields redacted;
5. transaction text/note/private URI redacted from production logs;
6. exception message sanitizer removes private path/text;
7. copied diagnostics contains no known fixture private strings;
8. notification fixture hides account/amount/private text by default;
9. share uses content/SAF URI, not file URI;
10. PDF temp deleted on success/cancel/failure;
11. XLSX/export temp deleted on success/cancel/failure;
12. stale temp startup cleanup works;
13. canonical evidence/user final exports are never deleted by temp cleanup;
14. debug mode still never logs secrets;
15. release-build root-detection gate fails closed when root indicators match and opens no private/database UI, while debug/benchmark builds bypass deterministically.

## 26. Manual privacy audit
Use a synthetic but visibly distinctive fixture string, e.g. `PRIVATE-PAYEE-ALPHA-9731`, then:

- navigate all major screens;
- background into Recents;
- attempt screenshots where policy allows/blocks;
- trigger parse/provider errors;
- export/share/cancel;
- preview PDF/image;
- copy diagnostics;
- inspect Logcat/app logs/cache directories.

The distinctive string must appear only where intentionally visible to the authenticated user.

## 27. Completion checklist
- [ ] Recents never shows financial content.
- [ ] screenshot protection is explicit and tested.
- [ ] production logs are privacy-classified/redacted.
- [ ] diagnostics remain sanitized.
- [ ] notifications default private.
- [ ] temporary file producers are inventoried.
- [ ] stale temp cleanup is bounded and safe.
- [ ] no canonical evidence/final user export is deleted accidentally.
- [ ] release-build root-detection startup gate blocks rooted devices fail-closed and is bypassed in debug/benchmark builds.
- [ ] physical privacy audit passes.

## 28. Handoff to Phase 150
Phase 150 receives a complete PIN, biometric, lock-session and privacy-hardening stack and must attack it as one integrated threat surface before releasing `v0.11.0`.
