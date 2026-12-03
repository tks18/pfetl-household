# Phase 002 - Kotlin Foundations Through Canonical Value Types

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 001  
**Next:** Phase 003 - Architecture, Ports and Composition Roots  
**Risk:** Low  
**Runtime behavior change:** None beyond optional bootstrap diagnostics  
**Schema/persistence change:** None

## 1. Outcome

Introduce the small set of canonical foundation types that every future Household feature will use: stable typed IDs, exact money/currency primitives, injected identity/time/dispatcher contracts, and a narrow result/failure vocabulary.

This phase teaches Kotlin through real production contracts while deliberately avoiding accounts, transactions, cards or database models.

## 2. Why this phase follows Phase 001

The shared module and common tests now exist. Before feature packages are created, the project needs one authoritative way to represent identity, exact money, time and execution dependencies. If features invent these independently, later consolidation will be expensive and financially risky.

Phase 003 will build application ports/composition around these primitives, so they must be stable first.

## 3. Inherited state

Phase 001 guarantees:

- `shared` is a UI-free KMP module with Android/JVM targets;
- Android and desktop consume `shared`;
- common tests run;
- no financial domain types exist.

Do not introduce feature packages merely to host examples.

## 4. Target foundation vocabulary

Create under `shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/foundation/`:

```text
id/
  HouseholdId.kt
  IdGenerator.kt
money/
  CurrencyCode.kt
  MoneyAmount.kt
  ExactRate.kt
time/
  HouseholdClock.kt
  FinancialDate.kt      # only if a wrapper adds real value; otherwise use LocalDate directly
result/
  HouseholdFailure.kt
  HouseholdResult.kt    # typealias/sealed result only if justified
concurrency/
  AppDispatchers.kt
```

Names may be adjusted to fit Kotlin conventions, but do not create multiple competing abstractions.

## 5. Identity design

### Typed IDs

Use UUID-backed inline/value classes for business identities. The foundation should make it cheap for later phases to define types such as `AccountId`, `TransactionId` and `TransferPairId` without passing raw strings everywhere.

Requirements:

- stable textual serialization;
- equality/hash based only on canonical UUID value;
- parsing validates malformed values;
- IDs are generated through injected `IdGenerator`, never directly from `UUID.randomUUID()` inside domain/application code;
- database row numbers must never become business identity.

Do not create all future ID classes in this phase. Create the reusable pattern plus one neutral test ID type in tests if necessary.

## 6. Currency and money design

### `CurrencyCode`

Represent ISO-style currency code as a validated uppercase value object. Do not hard-code the project's main currency in the type.

Validation:

- trim input;
- canonical uppercase representation;
- reject blank/non-letter/invalid-length values according to the chosen bounded contract;
- serialization is stable.

### `MoneyAmount`

Conceptual contract:

```text
minorUnits: Long
currency: CurrencyCode
```

Rules:

- no `Double` or `Float` in canonical money APIs;
- addition/subtraction require same currency;
- negate/absolute operations use checked arithmetic where overflow is possible;
- comparison across different currencies is rejected unless an explicit conversion fact is supplied by later code;
- zero retains currency;
- formatting does not belong in the domain value object.

### `ExactRate`

Introduce an exact scaled representation suitable for future exchange-rate facts, e.g.:

```text
unscaled: Long
scale: Int
```

The type must validate scale bounds and support deterministic decimal conversion/multiplication without binary floating-point. Do not yet design currency conversion policy; Phase 017 owns exchange-rate facts.

## 7. Time contracts

Create `HouseholdClock` as an application/domain-friendly clock contract rather than calling system time directly throughout the codebase.

It should expose only what future code genuinely needs, for example current instant and current local date through an explicit zone context. Avoid a giant time utility.

Tests use a fake/fixed clock.

Do not yet decide transaction time-zone persistence; Phase 045 owns those semantics.

## 8. Dispatcher contract

Create `AppDispatchers` or equivalent small contract exposing the execution contexts the application will need for CPU/default and I/O work.

Purpose:

- shared services do not hard-code Android dispatchers;
- tests can substitute deterministic dispatchers;
- later evidence hashing/file/database work can prove it does not execute on main.

Do not introduce coroutine scopes into domain objects.

## 9. Failure/result vocabulary

Keep this deliberately narrow.

Create a root failure abstraction capable of carrying stable machine meaning without embedding private financial text. Candidate categories may include validation, not-found/conflict, persistence, platform and unexpected failures, but do not pre-create dozens of error classes for future features.

Use Kotlin's normal exceptions/results where appropriate; do not invent a monadic framework. The goal is one predictable boundary between application services and presentation, not functional-programming ceremony.

## 10. Files and symbols in scope

### Create

- foundation files described above;
- focused common tests for each foundation contract.

### Modify

- shared build dependencies only if `kotlinx-datetime`, coroutines or serialization support is required by the chosen contracts;
- version catalog for those stable libraries.

### Explicitly do not modify

- Android/desktop product UI except an optional bootstrap-only diagnostic proving a shared type can be consumed;
- navigation;
- SQLDelight;
- account/transaction/category/card packages;
- settings/security/backup/evidence.

## 11. Implementation sequence

1. Add typed ID pattern and deterministic/fake `IdGenerator` test implementation.
2. Add `CurrencyCode` validation/serialization tests.
3. Add `MoneyAmount` exact arithmetic with same-currency guards and overflow tests.
4. Add `ExactRate` scaled representation and deterministic arithmetic tests limited to foundation behavior.
5. Add `HouseholdClock` and fixed test clock.
6. Add `AppDispatchers` contract/fake test implementation.
7. Add the smallest useful failure/result vocabulary.
8. Run common tests on JVM and Android compilation targets.
9. Confirm foundation packages import no Android, Compose, SQLDelight or feature code.

## 12. Required tests

At minimum prove:

```text
valid UUID-backed ID round-trips
malformed ID rejected
IdGenerator can be deterministic in tests

CurrencyCode("inr") -> canonical INR
blank/invalid currency rejected

MoneyAmount(100, INR) + MoneyAmount(25, INR) = 125 INR
INR + USD rejected
negative money preserved exactly
Long overflow is detected, not wrapped silently
zero keeps its currency

ExactRate round-trip is deterministic
invalid scale rejected
no binary floating-point enters canonical rate arithmetic

fixed clock returns deterministic values
fake dispatchers can be injected
```

Add an architecture/import test if the repository has a lightweight mechanism to prove `foundation` has no Android/Compose/SQLDelight dependency.

## 13. Compatibility and runtime behavior

No financial behavior exists yet. Android/desktop bootstrap surfaces may continue unchanged.

Do not expose these types to users as UI models. They are foundational contracts.

## 14. Kotlin concepts Shan should understand

This phase should make the following concrete using the actual code:

- `@JvmInline value class` and why it gives stronger IDs without allocation-heavy wrapper objects in many cases;
- `data class` for immutable values;
- sealed class/interface only where a closed failure vocabulary is useful;
- nullability instead of sentinel values;
- extension functions only when they improve discoverability without hiding important finance logic;
- interfaces as injectable contracts;
- checked arithmetic and why Kotlin/JVM integer overflow otherwise wraps.

## 15. Non-goals

Do not:

- define Account/Transaction/Category IDs yet unless required by a concrete phase;
- build a generic unit-of-measure framework;
- implement exchange conversion policy;
- implement financial date/time-zone semantics;
- add formatting/localization;
- add database adapters;
- add dependency injection framework.

## 16. Completion checklist

- [ ] One canonical typed-ID pattern exists with injected generation.
- [ ] CurrencyCode is validated and serialization-stable.
- [ ] MoneyAmount uses exact minor units and rejects cross-currency arithmetic.
- [ ] ExactRate is exact/scaled and uses no binary floating-point.
- [ ] Clock and dispatcher contracts are injectable/testable.
- [ ] Failure/result vocabulary is intentionally small.
- [ ] Foundation tests cover invalid/overflow paths, not only happy paths.
- [ ] Foundation imports no Android, Compose, SQLDelight or feature code.
- [ ] `verifyFast` passes.

## 17. Commit

```text
feat(foundation): add household value contracts
```

## 18. Handoff to Phase 003

Phase 003 may assume:

- stable typed identity, exact money/currency/rate, clock and dispatcher contracts exist in `shared`;
- those contracts are platform-neutral and tested;
- no feature/domain package, persistence adapter, ViewModel or composition graph exists yet;
- Android and desktop still contain only bootstrap presentation.
