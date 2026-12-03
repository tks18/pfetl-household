# Phase 148 - Auto-Lock and Reauthentication Policy

**Target release:** `v0.11.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 147 - BiometricPrompt and Keystore-Protected Secrets  
**Next:** Phase 149 - Privacy, Logging, Recents and Temporary-File Hardening  
**Risk:** High lifecycle/security-state boundary  
**Runtime behavior change:** security lock becomes global application state

## 1. Outcome
Introduce one global Android authentication-session and auto-lock coordinator that applies consistently across navigation, process death, app background/foreground transitions and sensitive operations.

At completion every protected screen consumes the same lock state. No screen implements its own PIN/biometric timeout.

## 2. Inherited authority
- Phase 146 provides PIN authentication.
- Phase 147 provides biometric authentication and Keystore proof.
- both return a typed successful authentication method.
- process lifetime is controlled by Android; the app cannot assume it will receive a graceful shutdown callback.

## 3. Session state machine
Use one explicit state machine:

```text
UNPROTECTED      # no PIN enrolled
LOCKED
AUTHENTICATING
UNLOCKED
REAUTH_REQUIRED
```

`UNPROTECTED` exists only while no app PIN is enrolled.

## 4. Authenticated session
A successful auth creates an in-memory session record only:

```kotlin
data class AuthenticatedSession(
    val sessionId: SessionId,
    val method: AuthMethod,      // PIN or BIOMETRIC
    val authenticatedAtElapsed: Duration,
    val lastForegroundAtElapsed: Duration,
)
```

Do not persist an `isUnlocked=true` flag to DataStore/database. A cold process cannot inherit unlock merely because storage says it was previously unlocked.

## 5. Monotonic time
All timeout decisions use elapsed realtime/monotonic clock.

Wall-clock edits, timezone changes and NTP corrections must not extend an authenticated session.

Inject a monotonic clock into the coordinator for deterministic tests.

## 6. Lock policy model
Use a bounded typed policy, for example:

```text
IMMEDIATE
AFTER_30_SECONDS
AFTER_1_MINUTE
AFTER_5_MINUTES
AFTER_15_MINUTES
```

The exact options may follow product UX, but arbitrary unbounded milliseconds from UI are forbidden.

Store the chosen policy as a device-local security preference, not household financial truth.

## 7. Cold start rule
When a PIN is enrolled:

```text
new process
→ LOCKED
```

regardless of previous process state.

When no PIN is enrolled:

```text
new process
→ UNPROTECTED
```

## 8. Background transition
When the app loses foreground:

```text
record backgroundEnteredAtElapsed
```

Do not immediately trust an Activity callback order as the sole state source. Use process-level lifecycle or an equivalent single coordinator.

## 9. Foreground transition
On returning to foreground:

```text
elapsed = nowElapsed - backgroundEnteredAtElapsed
if policy threshold exceeded
    → LOCKED
else
    → remain UNLOCKED
```

For `IMMEDIATE`, any real background transition locks.

## 10. Screen-off/device-lock events
Where platform callbacks are reliable, device screen lock should force or strongly bias application lock according to policy. Do not require listening to invasive/unnecessary device state if process foreground transition already covers the supported behavior.

Document the exact platform signals used.

## 11. Lock overlay/navigation architecture
Do not navigate to a separate login Activity that destroys the user's back stack unless architecture already requires it.

Preferred model:

```text
root app shell
├── security gate/overlay
└── preserved navigation content underneath
```

When unlocked, the user returns to the prior destination/draft if that draft is safe to retain in memory.

## 12. Dirty draft behavior
Locking must not save a draft as a financial transaction.

For in-memory editor drafts:

```text
lock
→ obscure UI
→ retain non-secret draft in memory while process lives
→ unlock
→ resume draft
```

If process dies while locked/backgrounded, existing Phase-051 process-restoration rules apply. No secret/auth session is restored.

## 13. Sensitive-operation reauthentication
Some actions deserve fresh auth even while the app session is unlocked.

Initial sensitive actions:

```text
disable/change PIN
enable/disable biometric
Complete Reset
Reset Contents
future restore from backup
future reveal/use cached backup secret
```

Define a typed `FreshAuthRequirement` with a short maximum age (for example 60 seconds) measured by monotonic time.

## 14. Reauth flow
A sensitive use case asks the coordinator:

```text
requireFreshAuth(reason)
```

Outcomes:

```text
AlreadyFresh
Authenticated(method)
Cancelled
Failed
```

The underlying operation must not start before successful fresh auth.

## 15. Session invalidation events
Immediately invalidate session when:

```text
PIN changed
PIN disabled/enabled transition changes protection state
biometric credential state is reset where policy requires
Complete Reset begins
security metadata becomes unreadable/unsupported
```

## 16. Enrollment interaction
After first successful PIN enrollment, decide explicitly whether enrollment itself yields an authenticated session. B1 may treat the just-confirmed enrollment as fresh authentication, but this must be one tested rule rather than accidental navigation behavior.

## 17. Biometric prompt timing
Auto-offer biometric only when:

```text
LOCKED
+ biometric enabled
+ app is foreground
+ no prompt already active
```

Never launch repeated prompts on recomposition.

## 18. Authentication request identity
Use a stable in-memory `AuthRequestId` so callback races cannot unlock twice or satisfy the wrong sensitive operation.

Late results from a canceled/superseded request are ignored.

## 19. Concurrency
There is exactly one active authentication request at a time.

If two sensitive operations request reauth concurrently, serialize/coalesce them rather than presenting two prompts.

## 20. Failure behavior
Security-state persistence failure should fail closed:

- if enrolled PIN state cannot be read reliably, do not assume unprotected;
- if lock policy cannot be decoded, use a conservative secure default and surface diagnostics;
- if monotonic clock adapter fails unexpectedly, lock rather than extend session indefinitely.

## 21. Android lifecycle wiring
Create one composition-root-owned coordinator. UI/ViewModels observe immutable `SecurityGateState`.

No feature screen directly listens to Activity `onPause` to decide security.

## 22. Device preference ownership
Lock timeout belongs to security/device configuration. Do not add it to `HouseholdSettings` or structured household export.

Snapshot/restore does not carry the local unlock timeout to another device.

## 23. Notifications/deep links
If future or existing notifications/deep links enter a protected destination while locked:

```text
capture destination intent
→ show lock gate
→ after auth navigate once
```

Do not display sensitive payload in the locked screen/notification solely to aid navigation.

## 24. Background workers
WorkManager financial/backup orchestration must not depend on UI being unlocked unless a specific operation requires an authenticated secret. Lock state is an interactive UI/session concept, not a blanket “stop all background work” flag.

## 25. Tests
1. cold process with PIN starts locked;
2. cold process without PIN is unprotected;
3. immediate policy locks on background;
4. timeout below threshold retains session;
5. timeout at/above threshold locks;
6. wall-clock changes do not affect elapsed timeout;
7. process death never restores unlocked state;
8. successful PIN and biometric both create same session abstraction;
9. late auth callback cannot unlock canceled request;
10. only one prompt/request active;
11. dirty draft obscured and restored safely in same process;
12. sensitive operation requires fresh auth;
13. stale auth cannot authorize reset/security mutation;
14. PIN change invalidates session;
15. deep-link destination waits behind lock;
16. background worker does not incorrectly depend on UI unlock.

## 26. Manual lifecycle matrix
Test physical device:

```text
Home -> return quickly
Home -> return after each timeout
Recents -> return
screen off/on
rotate during prompt
multi-window if supported
process kill in background
notification/deep link while locked
```

Verify exactly one lock/prompt behavior in every case.

## 27. Create / modify / do not modify
Create/modify:

- AuthenticatedSession/SecurityGateState;
- monotonic clock adapter;
- lock-policy device preference;
- process-level SecuritySessionCoordinator;
- fresh-auth API;
- root UI gate;
- deep-link deferral hook;
- tests.

Do not modify:

- transaction financial semantics;
- evidence storage;
- M11 snapshot logic;
- Windows behavior.

## 28. Completion checklist
- [ ] one global lock coordinator exists.
- [ ] no persisted unlocked boolean exists.
- [ ] monotonic timeout is tested.
- [ ] cold process fails closed to locked.
- [ ] sensitive actions require fresh auth.
- [ ] prompt/deep-link races are deterministic.
- [ ] physical lifecycle matrix passes.

## 29. Handoff to Phase 149
Phase 149 may rely on a correct lock lifecycle and can harden every surface that might expose information while the app is locked/backgrounded.
