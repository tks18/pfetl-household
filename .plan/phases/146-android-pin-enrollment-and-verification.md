# Phase 146 - Android PIN Enrollment and Verification

**Target release:** `v0.11.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 145 - Settings and Product Operations UX Completion Gate  
**Next:** Phase 147 - BiometricPrompt and Keystore-Protected Secrets  
**Risk:** High security boundary  
**Runtime behavior change:** security gate can protect Android app entry  
**Persistence change:** app-private security metadata, never plaintext PIN

## 1. Outcome
Create the Android application PIN enrollment and verification foundation. At completion the application can distinguish an unsecured fresh install from a PIN-protected household, enroll/change/disable a PIN safely, verify it without persisting plaintext or reversible PIN material, throttle repeated failures, survive process death, and expose one typed authentication result to later biometric/auto-lock phases.

The PIN is an **application access-control factor**. It is not the encryption key for `household.db`, `household_evidence.db`, snapshots, or future Google Drive backups.

## 2. Inherited authority
Do not reopen these decisions:

- Android is the primary authoring platform.
- `household.db` and `household_evidence.db` remain app-private SQLite stores.
- Phase 127 owns Android device preferences; security metadata must not be mixed into ordinary UX preference keys.
- Phase 143 Complete Reset returns the application to fresh-install-equivalent state and therefore must eventually clear Android security state too.
- portable backup encryption in M11 uses a backup passphrase distinct from the app PIN.
- B1 does not require live-database SQLCipher encryption.

## 3. Threat model owned by this phase
Protect against:

- casual access to an already-unlocked Android device;
- accidental disclosure after app relaunch;
- repeated online guessing through the app UI;
- plaintext PIN exposure through persistence, logs, saved state, crash reports or diagnostics.

This phase does **not** claim protection against:

- privileged/root filesystem extraction followed by unlimited offline verifier cracking;
- a compromised OS/kernel;
- hardware keylogging/screen recording outside Android security guarantees;
- forensic extraction of unencrypted live SQLite databases.

Document this boundary in security comments/tests so a future developer does not overstate what the PIN provides.

## 4. Canonical PIN policy
Use a typed policy rather than scattered UI constants.

Initial B1 policy:

```text
minimum digits = 4
maximum digits = 8
digits only
no whitespace
confirmation required for enrollment/change
```

Do not silently forbid repeated/sequential PINs unless a later product decision adds a documented rule. The app may warn about trivial PINs, but the verifier contract stays deterministic.

## 5. Security metadata model
Introduce one dedicated Android security store/repository, separate from ordinary DevicePreferences.

Conceptual immutable record:

```kotlin
data class PinCredentialRecord(
    val formatVersion: Int,
    val salt: ByteArray,
    val verifier: ByteArray,
    val kdf: PinKdfParameters,
    val enrolledAt: Instant,
    val changedAt: Instant,
)
```

Never expose mutable byte arrays to UI. Persistence adapters should copy/clear transient buffers where practical.

## 6. PIN verifier derivation
The persisted verifier must be one-way derived using:

```text
PIN UTF-8 bytes
+ per-enrollment cryptographically random salt
+ deliberately expensive KDF
→ verifier bytes
```

Use a vetted implementation available to the Android target. The implementation phase must benchmark the chosen parameters on the supported target device class and record them in `PinKdfParameters` so verification remains reproducible after upgrades.

If a memory-hard KDF library is adopted, isolate it behind `PinVerifierEngine`. If the project intentionally stays on platform cryptography, PBKDF2-HMAC-SHA256 is acceptable only with benchmarked high iteration count and explicit documentation of the low-entropy PIN limitation.

No raw SHA-256/SHA-1/MD5 of PIN is permitted.

## 7. KDF parameter versioning
Persist algorithm/parameter identity with the verifier.

Examples:

```text
algorithm token
salt length
iteration/work factor
output length
format version
```

Verification reads the stored parameters. Successful verification may trigger a controlled rehash/upgrade when policy parameters increase.

Unknown future algorithm/version fails closed and surfaces a typed unsupported-credential error; never default to a weaker verifier.

## 8. Constant-time comparison
Compare derived verifier bytes using a constant-time equality primitive where available. Do not use string conversion or ordinary early-exit array equality for the final secret comparison.

## 9. Repository contract
Introduce a focused port, for example:

```kotlin
interface PinCredentialRepository {
    suspend fun state(): PinEnrollmentState
    suspend fun enroll(pin: SecretPin): Result<Unit>
    suspend fun verify(pin: SecretPin): PinVerificationResult
    suspend fun replace(currentPin: SecretPin, newPin: SecretPin): Result<Unit>
    suspend fun remove(currentPin: SecretPin): Result<Unit>
}
```

Prefer explicit commands over a generic `update` because credential transitions have different preconditions.

## 10. SecretPin type
Create a short-lived type whose purpose is to keep raw PIN text out of generic strings and SavedState.

Requirements:

- construction validates digit/length policy;
- `toString()` returns a redacted constant;
- no serialization annotation;
- no equality/hash intended for persistence/logging;
- UI clears its input after completion/cancellation;
- never place raw PIN in navigation arguments, analytics or observability fields.

## 11. Enrollment state machine
Use explicit states:

```text
UNENROLLED
ENROLL_ENTER
ENROLL_CONFIRM
ENROLL_DERIVING
ENROLLED
ERROR
```

Enrollment sequence:

```text
enter candidate
→ validate policy
→ confirm candidate
→ constant-time equality of entries
→ generate fresh salt
→ derive verifier off main thread
→ atomically persist record
→ clear transient PIN buffers
→ ENROLLED
```

Mismatch returns to confirmation/entry without persisting anything.

## 12. Change-PIN contract
Changing a PIN requires successful verification of the current PIN first.

Then:

```text
verify current
→ enter new
→ confirm new
→ fresh salt
→ new verifier
→ atomic replace
```

Never reuse previous salt. Failure after deriving new verifier but before commit leaves old credential valid.

## 13. Disable-PIN contract
Disabling PIN protection requires current PIN verification and an explicit destructive/security confirmation.

Removal clears:

- PIN verifier record;
- later biometric-unlock enrollment via Phase 147 coordination;
- active authenticated session state.

It must not modify household financial data.

## 14. Verification result vocabulary
Use typed results:

```text
Verified
Incorrect
Throttled(retryAfter)
CredentialUnavailable
UnsupportedCredentialVersion
StorageFailure
Cancelled
```

Do not collapse all failures into `false`.

## 15. Failure throttling
Online guessing protection is required even though it does not replace KDF strength.

Maintain an app-private throttle record containing only:

```text
consecutive failure count
next allowed elapsed-realtime deadline
```

Use monotonic elapsed time, not wall-clock timestamps that users can change.

A reasonable bounded schedule should increase delay after repeated failures and reset after successful verification. Do not permanently lock the user out or wipe data on failed PIN attempts.

## 16. Process-death behavior
Raw PIN input is never restored after process death.

When process recreation occurs during enrollment/verification:

```text
raw secret discarded
screen returns to safe entry state
```

If a credential is already enrolled, a cold process starts locked once Phase 148 activates the global lock coordinator.

## 17. Compose UI contract
Create focused screens/components:

- Enable PIN;
- Enter PIN;
- Confirm PIN;
- Verify PIN;
- Change PIN;
- Disable PIN confirmation.

Use the existing Material 3 component system. PIN digits should be visually obscured by default. Provide explicit accessible labels without announcing entered digits through TalkBack.

## 18. Keyboard/input behavior
Use numeric PIN keyboard semantics but do not assume every IME honors them. Filter input through the domain policy.

Paste may be supported only if it produces a valid digits-only PIN; never copy the PIN automatically to clipboard.

## 19. Accessibility
Requirements:

- each digit field/control has semantic purpose without exposing digit value;
- error messages announce once and do not reveal how much of a PIN matched;
- throttle countdown is accessible;
- 200% font does not clip verification/enrollment actions;
- hardware/back behavior never leaks prior PIN text.

## 20. Observability and logging
Security events may emit bounded operational facts such as:

```text
pin_enrolled
pin_changed
pin_removed
pin_verification_failed
pin_verification_throttled
```

Never emit:

```text
PIN
salt
verifier
KDF output
raw credential error payload
```

Failure counts may be logged only if the project log-redaction policy accepts them; otherwise keep them local.

## 21. Suggested package ownership
Create or extend focused packages such as:

```text
androidApp/security/pin/
shared/application/security/      # only platform-neutral policy/result types if useful
```

Do not move Android cryptographic implementation into `shared` if it requires Android APIs.

## 22. Create / modify / do not modify
Create/modify:

- PIN policy/value/result types;
- security metadata persistence adapter;
- KDF/verifier engine;
- enrollment/verify/change/remove use cases;
- PIN screens/ViewModels;
- Settings/More entry point to security controls;
- tests.

Do not modify:

- household financial schema;
- evidence payload schema;
- Transaction/Account/Transfer contracts;
- M11 snapshot encryption yet;
- Google Drive integration.

## 23. Migration/default behavior
Existing installations upgrading into M10 begin `UNENROLLED` unless a real prior PFETL PIN format exists in code evidence. Never infer a credential from Money Manager backup fields or screenshots.

Security enrollment is explicit user action.

## 24. Automated tests
At minimum:

1. valid 4/8-digit enrollment;
2. invalid length/non-digit rejection;
3. confirmation mismatch leaves no record;
4. persisted record contains no plaintext PIN;
5. distinct enrollments of same PIN use different salts/verifiers;
6. correct PIN verifies;
7. wrong PIN fails;
8. verifier uses stored KDF parameters;
9. unsupported credential version fails closed;
10. current PIN required to change/remove;
11. change uses fresh salt and old PIN stops verifying;
12. failed replace leaves old PIN valid;
13. throttle increases after repeated failures;
14. successful verification resets throttle;
15. wall-clock change does not bypass elapsed-time throttle;
16. process recreation does not restore raw PIN;
17. logs/diagnostics contain no secret bytes/text.

## 25. Manual QA
On a physical Android device:

- enroll PIN;
- kill/relaunch during confirmation;
- verify correct/incorrect PIN;
- rotate/configuration-change where relevant;
- exercise throttle;
- change PIN;
- disable/re-enable;
- inspect logs/recents/screenshots for secret leakage;
- test TalkBack and large font.

## 26. Completion checklist
- [ ] PIN policy is typed and tested.
- [ ] plaintext/reversible PIN is never persisted.
- [ ] verifier KDF is benchmarked and versioned.
- [ ] comparison is constant-time.
- [ ] enrollment/change/remove are atomic.
- [ ] throttle uses elapsed time.
- [ ] raw PIN is absent from SavedState/logs/diagnostics.
- [ ] Settings/More security entry is wired.
- [ ] physical-device QA passes.

## 27. Handoff to Phase 147
Phase 147 may assume a trustworthy app-PIN fallback exists and can therefore add biometric convenience without making biometrics the only recovery path.
