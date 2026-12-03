# Phase 147 - BiometricPrompt and Keystore-Protected Secrets

**Target release:** `v0.11.0`  
**Expected effort:** 6-9 focused hours  
**Previous:** Phase 146 - Android PIN Enrollment and Verification  
**Next:** Phase 148 - Auto-Lock and Reauthentication Policy  
**Risk:** High platform-security boundary  
**Runtime behavior change:** enrolled users may unlock through strong biometric authentication  
**Persistence change:** Android Keystore key + encrypted local secret metadata

## 1. Outcome
Add biometric unlock as a cryptographically bound convenience path over the Phase-146 PIN foundation, and establish the Android Keystore abstraction that later phases can reuse for protected local secrets.

A successful biometric prompt alone is not the application proof. Biometric success must authorize use of a Keystore key to recover/validate an opaque protected local secret.

## 2. Inherited authority
- PIN remains the guaranteed app-level fallback/recovery factor.
- no plaintext PIN or reversible PIN material exists.
- B1 live databases remain unencrypted at rest beyond Android app-private storage.
- M11 backup passphrase is distinct from app PIN and is not implemented in this phase.

## 3. Platform contract
Use AndroidX `BiometricPrompt` as the system authentication surface. The prompt may survive configuration change but is dismissed when the application leaves foreground; application state must therefore tolerate cancellation/recreation cleanly.

Use Android Keystore for non-exportable local key material. The implementation must call platform capability APIs rather than inferring biometric support from device model strings.

## 4. Supported authenticator policy
For B1 biometric app unlock, require a **strong biometric** when using a crypto-bound `BiometricPrompt.CryptoObject`.

Policy:

```text
strong biometric available + enrolled
→ biometric option available

weak-only / unavailable / temporarily unavailable
→ PIN remains available
```

Do not silently substitute Android device credential for the app PIN unless the roadmap is explicitly amended. The app's PIN is the product fallback.

## 5. Biometric enrollment precondition
Biometric unlock may be enabled only when:

```text
Phase-146 PIN is enrolled
AND
BiometricManager.canAuthenticate(requiredAuthenticators) reports success
```

If no app PIN exists, biometric toggle is unavailable. This guarantees a non-biometric recovery path if the Keystore key is invalidated.

## 6. Keystore alias/versioning
Use a versioned alias owned by the application, for example:

```text
pfetl_household_local_unlock_v1
```

Alias names are not secrets but must be centralized, never duplicated string literals.

Future cryptographic policy changes create a new versioned alias and migrate deliberately.

## 7. Key properties
Create an AES key suitable for authenticated encryption/decryption with:

```text
AndroidKeyStore provider
AES/GCM/NoPadding
user authentication required
strong biometric authorization
per-use authentication where supported/appropriate
randomized encryption required
```

The exact `KeyGenParameterSpec` must be covered by an instrumented test on supported Android versions.

## 8. Biometric enrollment invalidation policy
Prefer invalidation when biometric enrollment materially changes. If the platform invalidates the key after new biometric enrollment/removal:

```text
biometric unlock becomes unavailable
PIN still works
user can re-enable biometric unlock
```

Do not silently recreate the key and keep biometric enabled without PIN-authenticated re-enrollment.

## 9. Protected local unlock secret
Generate a cryptographically random opaque secret, independent of PIN and financial data.

Conceptual flow:

```text
random local unlock secret
→ encrypt with Keystore key
→ persist ciphertext + IV + format version in app-private security store
```

Biometric unlock:

```text
BiometricPrompt + CryptoObject
→ authenticated Keystore decrypt
→ recovered secret
→ constant-time compare/HMAC proof against expected protected record
→ authenticated application session
```

Do not store the secret plaintext after enrollment.

## 10. Why this is not database encryption
The local unlock secret gates application session creation. It does not decrypt SQLite databases and must never be described as doing so.

This keeps the B1 threat model honest.

## 11. ProtectedSecretStore abstraction
Create a focused abstraction that can later protect small local secrets such as the M11 cached backup secret.

Example:

```kotlin
interface ProtectedSecretStore {
    suspend fun create(alias: ProtectedSecretAlias, bytes: SecretBytes): Result<Unit>
    suspend fun recover(alias: ProtectedSecretAlias, auth: UserAuthContext): Result<SecretBytes>
    suspend fun delete(alias: ProtectedSecretAlias): Result<Unit>
}
```

Do not implement future backup-secret caching yet. Establish the primitive and test it with the biometric-unlock secret only.

## 12. Biometric state model
Use explicit state:

```text
DISABLED
AVAILABLE_NOT_ENROLLED
ENABLED
TEMPORARILY_UNAVAILABLE
KEY_INVALIDATED
UNAVAILABLE
```

UI must distinguish capability from enrollment.

## 13. Enrollment sequence
Enabling biometric unlock requires a fresh PIN verification.

Then:

```text
verify PIN
→ capability check
→ create Keystore key
→ generate random unlock secret
→ authenticate via BiometricPrompt/CryptoObject
→ encrypt/protect secret
→ persist biometric-enabled metadata atomically
```

If any step fails, leave biometric disabled and clean partial alias/ciphertext.

## 14. Unlock sequence
When app is locked and biometric is enabled:

```text
user chooses/auto-offers biometric
→ create prompt
→ authenticate CryptoObject
→ recover protected secret
→ validate secret proof
→ return Authenticated(BIOMETRIC)
```

Cancellation/error returns to locked UI with PIN still available.

## 15. Configuration-change handling
Create/rebind the prompt callback early enough that in-flight authentication can deliver its result after configuration change, per AndroidX behavior.

The ViewModel may track a non-secret `authRequestId`, but never persist CryptoObject/plain secret in SavedState.

## 16. Foreground loss
If the app leaves foreground while biometric prompt is shown, treat prompt dismissal/cancellation as a normal locked outcome. Do not convert it to a successful session based on stale callback state.

## 17. Key invalidation/recovery
Typed failures include:

```text
KeyPermanentlyInvalidated
KeyMissing
UserNotAuthenticated
BiometricUnavailable
BiometricLockout
PromptCancelled
CryptoFailure
StorageFailure
```

On permanent key invalidation:

```text
mark biometric disabled/needs re-enrollment
remove unusable ciphertext where safe
keep PIN credential intact
```

## 18. Biometric lockout
Temporary or permanent biometric lockout never locks out the household itself. PIN remains visible/available under the product policy.

Do not loop/reopen biometric prompts automatically in a way that traps the user.

## 19. Disable biometric
Disabling biometric unlock requires an authenticated session and preferably fresh PIN confirmation from the security settings screen.

Remove:

```text
biometric enabled metadata
protected unlock ciphertext
Keystore alias
```

PIN remains enrolled.

## 20. Complete Reset coordination
Phase 143 Complete Reset must clear:

```text
PIN credential
biometric metadata
Keystore alias
protected local unlock secret
```

Add/update reset hooks and tests now so M10 security state cannot survive a complete reset accidentally.

## 21. Logging/privacy
Never log:

```text
CryptoObject
key material
secret bytes
ciphertext/IV unless strictly necessary and redacted
BiometricPrompt callback extras
```

Operational logs may contain bounded reason codes such as `BIOMETRIC_CANCELLED` or `KEY_INVALIDATED`.

## 22. UI
Security settings show:

```text
App PIN          On
Biometric unlock On/Off
Biometric status Ready / Re-enrollment required / Unsupported
```

Unlock screen provides PIN fallback without implying one factor is weaker/secondary in a patronizing way.

## 23. Accessibility
- prompt invocation has clear accessible label;
- PIN fallback is keyboard/TalkBack reachable;
- errors distinguish cancellation vs unavailable vs re-enrollment required;
- no biometric details such as fingerprint/face identity are stored or announced.

## 24. Create / modify / do not modify
Create/modify:

- biometric capability port/adapter;
- Keystore key manager;
- ProtectedSecretStore;
- biometric enrollment/use cases;
- security state repository extension;
- unlock-screen integration;
- Complete Reset hook;
- instrumented crypto tests.

Do not modify:

- financial database schema;
- M11 snapshot encryption format;
- Drive auth/token handling yet;
- Windows security.

## 25. Automated tests
1. biometric unavailable leaves PIN usable;
2. enable requires PIN verification;
3. key created with required authentication properties;
4. protected secret is not stored plaintext;
5. biometric CryptoObject success recovers valid secret;
6. prompt success without valid crypto proof does not authenticate;
7. prompt cancellation leaves app locked;
8. foreground loss leaves app locked;
9. configuration recreation does not duplicate successful unlock;
10. key invalidation disables biometric but preserves PIN;
11. lockout falls back to PIN;
12. disable removes alias/ciphertext;
13. complete reset removes all biometric/Keystore security state;
14. no key/secret material reaches logs/diagnostics.

## 26. Physical-device matrix
Test on at least:

- device with enrolled strong biometric;
- device/emulator without biometric capability;
- biometric temporarily locked out where reproducible;
- enrollment change causing key invalidation where platform supports it.

## 27. Completion checklist
- [ ] biometric is gated by enrolled app PIN.
- [ ] CryptoObject/Keystore proof is required for biometric unlock.
- [ ] strong-biometric capability is checked through platform API.
- [ ] key invalidation has safe PIN recovery.
- [ ] ProtectedSecretStore exists behind typed API.
- [ ] Complete Reset clears Keystore security state.
- [ ] physical-device tests pass.

## 28. Handoff to Phase 148
Phase 148 may treat PIN and biometric as two valid authentication methods producing one typed authenticated session, and can focus entirely on session lifetime/lock policy.
