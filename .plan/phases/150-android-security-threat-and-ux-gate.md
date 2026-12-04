# Phase 150 - Android Security Threat and UX Gate

**Target release:** `v0.11.0`
**Expected effort:** 10-14 focused hours
**Previous:** Phase 149 - Privacy, Logging, Recents and Temporary-File Hardening
**Next:** Phase 151 - Household Write Gate and Database Quiescence
**Risk:** Milestone security certification gate
**Release result:** `v0.11.0` only after every mandatory security and UX assertion passes

## 1. Outcome
Certify M10 as a coherent Android security/privacy milestone. The gate must prove not merely that PIN/biometric screens work, but that the full system fails closed across process death, lifecycle races, credential invalidation, hostile retry patterns, Recents/screenshot exposure, logging/diagnostics, temporary files and destructive-operation reauthentication.

No mandatory security assertion may be waived for release.

## 2. Threat-model statement
The release documentation/test evidence must explicitly state B1 protects primarily against casual/unauthorized access on a normally secured Android device and privacy leakage through app surfaces.

It does **not** claim that the unencrypted live SQLite databases resist privileged/root forensic extraction. Portable/off-device backup encryption begins in M11.

## 3. Certification device matrix
Use at minimum:

- current supported physical Android device with strong biometric;
- emulator/device with no biometric enrollment;
- API 33+ device for explicit Recents screenshot control;
- oldest supported Android API/device class for compatibility fallback.

Record OS/API and biometric capability in test evidence without recording biometric identifiers.

## 4. Security fixture
Use privacy-safe synthetic data containing:

- multiple accounts and currencies;
- transactions with distinctive private payee/description strings;
- Daily Notes;
- evidence with private filename and PDF/image/text payload;
- exported XLSX/temp files;
- automation/card/budget surfaces;
- distinctive synthetic credential placeholders that must never appear in logs.

Never use the user's real financial data for security certification.

## 5. PIN enrollment gate
Prove:

```text
no plaintext PIN persisted
fresh salt per enrollment
versioned KDF parameters
derived verifier only
constant-time final compare
```

Inspect the app-private security record in test/debug tooling to verify the raw PIN string is absent.

## 6. PIN KDF benchmark gate
Record verifier derivation latency on target devices.

It must be expensive enough to slow guessing but not freeze interactive unlock. KDF runs off main thread. Document chosen parameters and rationale in source/test evidence.

If a library/platform update changes KDF behavior, this gate must rerun before parameter migration.

## 7. PIN transition gate
Test:

```text
enroll
verify
wrong PIN
throttle
change
old PIN rejected
new PIN accepted
disable
re-enable
```

Every transition must clear transient input and preserve household financial/evidence data.

## 8. PIN throttle adversarial gate
Automate repeated wrong attempts and verify:

- increasing bounded delay;
- elapsed-time clock usage;
- wall-clock rollback/advance does not bypass delay;
- successful auth resets throttle;
- process restart does not trivially bypass persisted throttle state if policy persists it;
- no permanent destructive lockout/data wipe.

## 9. Biometric cryptographic gate
Prove a biometric unlock requires both:

```text
successful system authentication
AND
successful Keystore-backed crypto proof
```

A mocked “prompt success” with invalid/missing protected secret must not unlock.

## 10. Biometric fallback gate
For unavailable, canceled, temporarily locked-out and invalidated biometric states:

```text
app remains locked
PIN remains usable
```

No state traps the user behind biometric-only recovery.

## 11. Biometric enrollment-change gate
Where reproducible, add/remove biometric enrollment and verify Keystore invalidation behavior matches policy:

```text
biometric disabled/re-enrollment required
PIN unchanged
no silent new key
```

## 12. Cold-start gate
With PIN protection enabled:

```text
force-stop/kill process
launch
→ LOCKED before private content becomes visible
```

There must be no persisted unlock flag capable of bypassing this.

## 13. Background timeout matrix
For every configured timeout:

```text
background < threshold
background == threshold
background > threshold
```

verify exact lock behavior using monotonic fake clock unit tests and physical lifecycle tests.

## 14. Lifecycle race gate
Exercise:

```text
Home while prompt open
Recents while prompt open
rotation/configuration change
screen off/on
rapid background/foreground
process kill during auth
auth callback after request cancellation
```

At most one valid session may result. Late callbacks cannot resurrect a canceled request.

## 15. Sensitive-operation fresh-auth gate
Verify fresh auth is required immediately before:

- change/disable PIN;
- biometric enrollment/disable;
- Reset Contents;
- Complete Reset.

Canceling fresh auth must leave the operation untouched.

## 16. Reset/security-state gate
Complete Reset must remove:

```text
PIN verifier
throttle metadata
biometric-enabled metadata
Keystore local-unlock alias
protected unlock ciphertext
security device preferences
active session
```

After reset, app state must match fresh-install security defaults.

Reset Contents must follow the explicitly documented product rule for security state, normally preserving device security configuration because it is not household content. Assert that exact rule.

## 17. Recents privacy gate
With distinctive private screens open:

```text
open Recents/Overview
```

No account/amount/transaction/evidence content may appear in the task thumbnail.

Test API 33+ explicit recents disabling and older compatibility behavior.

## 18. Screenshot policy gate
Verify secure-screen behavior on every classified sensitive surface.

Where screenshots are intentionally permitted by product policy, Recents protection and lock transition privacy must still hold.

Document the final surface matrix.

## 19. First-frame-after-resume gate
Capture/inspect UI transition when returning from background after timeout. Private content must not flash before the lock gate.

This is mandatory because a logically correct lock state that leaks one frame is still a privacy failure.

## 20. Logging leak scan
Generate logs through:

- successful/failed auth;
- parse/import errors;
- evidence preview errors;
- export/share cancellation;
- reset failures;
- biometric invalidation.

Search all produced logs for fixture markers representing:

```text
PIN
private payee
Daily Note
evidence filename/path
token/passphrase placeholder
```

Expected matches: zero except intentionally public non-secret test labels.

## 21. Diagnostics leak scan
Copy Phase-144 diagnostics and perform the same marker search.

Allowed security metadata is limited to status/reason codes. No verifier, salt, secret, token, private financial text or evidence URI.

## 22. Notification privacy gate
Exercise all currently available notifications with the test fixture while device lock-screen privacy is strict. Notification content must not expose private financial text/amount unless the product explicitly documents an opt-in that M10 has certified.

## 23. Temporary-file crash matrix
For each temp producer:

```text
create
crash before normal cleanup
restart
reconcile cleanup
```

Cover at least:

- PDF preview reconstruction;
- share/export staging;
- XLSX staging;
- image/temp cache if present.

Canonical evidence and final user SAF outputs must survive.

## 24. Share URI gate
Inspect share/export intents:

- no `file://` URI;
- least required grant flags;
- no overly broad directory grants;
- canceled share leaves no stale sensitive temp beyond bounded cleanup window.

## 25. Main-thread/performance gate
Benchmark:

- PIN KDF derive/verify;
- security metadata read;
- Keystore key creation;
- biometric prompt initiation callback path;
- lock/unlock UI transition;
- log redaction overhead;
- temp cleanup scan.

KDF/crypto/file scans must not block Compose main thread.

## 26. Accessibility gate
Test PIN/lock/security settings with:

```text
TalkBack
200% font
switch access/keyboard where supported
reduced motion
light/dark themes
```

PIN digits are never announced. Errors/fallback actions are clear and reachable.

## 27. Usability gate
Security must not make ordinary use hostile.

Verify:

- quick return within timeout resumes correctly;
- biometric fallback to PIN is obvious;
- canceled prompt does not loop;
- locked deep link returns to intended destination once;
- dirty draft resumes safely after unlock;
- auth errors do not destroy financial editing state.

## 28. Security state corruption gate
Inject malformed/unsupported security metadata.

Expected:

```text
fail closed
→ private UI not opened
→ diagnostics reason code
→ supported recovery path
```

Never interpret unreadable credential state as “security disabled”.

## 29. No financial-regression gate
Capture financial/evidence fingerprints before M10 tests and prove security operations do not mutate:

```text
Transaction IDs/amounts/kinds/dates
TransferPair identities
Account balances
Budget progress
Analytics totals
Evidence payload hashes/links
```

Only Reset Contents/Complete Reset may perform their already-certified destructive semantics after fresh auth.

## 30. Static/source audit
Search production code for prohibited patterns:

```text
PIN in String preferences
log(...pin...)
plain verifier equality
persisted isUnlocked
file:// share URI
raw secret in SavedState
Composables reading Keystore/DataStore directly
feature screens implementing their own timeout
```

Any hit requires review and removal or explicit safe justification.

## 30a. Release-build root-detection gate (2026-12-04 amendment)
Verify the Phase 149 release-build root-detection startup block:

- when release enforcement is active and any root indicator tests true, startup **fails closed** onto the neutral security-block surface before financial data, PIN/lock UI, or database queries render;
- when release enforcement is active on a non-rooted device, startup proceeds normally to the lock/shell flow;
- debug and benchmark builds bypass the block deterministically;
- block screen and diagnostics expose only `PUBLIC_UI_METADATA` and a non-secret reason code.

## 31. Release evidence
Produce a concise M10 certification record containing:

- test matrix/results;
- KDF benchmark parameters;
- supported authenticator policy;
- screenshot/Recents policy matrix;
- temp-file inventory;
- known threat-model exclusions;
- Android API/device coverage.

Do not include secret values or private financial fixture content.

## 32. Completion checklist
- [ ] PIN enrollment/verifier gate passes.
- [ ] throttle gate passes.
- [ ] biometric+Keystore crypto gate passes.
- [ ] biometric fallback/invalidation gate passes.
- [ ] cold-start/timeout/lifecycle race gates pass.
- [ ] sensitive-action fresh auth passes.
- [ ] Recents/screenshot/first-frame privacy passes.
- [ ] log/diagnostics/notification leak scans pass.
- [ ] temp/share URI crash matrix passes.
- [ ] accessibility/usability matrix passes.
- [ ] financial/evidence fingerprints unchanged except explicit resets.
- [ ] release-build root-detection gate passes (release fail-closed, debug/benchmark bypass).
- [ ] static prohibited-pattern audit is clean.
- [ ] release evidence is checked in/retained according to repository convention.

## 33. Release result
Only after all mandatory assertions pass:

```text
release v0.11.0
```

## 34. Handoff to Phase 151
Phase 151 may assume the interactive Android app has a certified authentication/session/privacy layer. M11 can therefore focus on coordinated two-database quiescence and encrypted portable snapshot recovery without reopening app-unlock security.
