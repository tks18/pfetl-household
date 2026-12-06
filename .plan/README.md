# PFETL Household — Authoritative Implementation Program

> **Status:** Final implementation authority after a fresh forensic pass over both supplied Money Manager `.mmbak` databases, a fresh visual pass over the complete 38-screen live application corpus, and current platform/tooling verification on 2 December 2026.
>
> **Authority rule:** For implementation of any phase, the only planning inputs required are **`.plan/README.md` + the active file in `.plan/phases/` + the current repository state**. Earlier phase files are historical once their code is in the repository. No B0 pack, screenshot pack, prior planning pack, or chat transcript is required.
>
> **Versioning rule:** Phase completion is tracked in the checkbox ledger in Section 33. Milestones cut versioned releases. Pre-1.0 milestones use `v0.x.0`; Phase 194 enters `v1.0.0-beta.1`, Phase 199 enters `v1.0.0-rc.1`, and **Phase 204 is the only gate that may cut stable `v1.0.0`**.

---

## Planning authority location

The implementation authority lives under the repository-private planning directory:

```text
pfetl-household/
└── .plan/
    ├── README.md
    └── phases/
        ├── 001-development-environment-and-three-module-repository-bootstrap.md
        ├── 002-kotlin-foundations-through-canonical-value-types.md
        ├── ...
        └── 204-production-cutover-rollback-and-money-manager-retirement.md
```

All phase links in this README are relative to `.plan/README.md`, so they resolve into `.plan/phases/`. The `.plan/` directory is implementation authority, not runtime application content. Production code must never depend on it at runtime.

For an implementation session, the agent receives:

```text
.plan/README.md
+ .plan/phases/<active-phase>.md
+ current repository state
```

No other planning file is required.

---

## 1. Product contract

**Product name:** PFETL Household
**Repository:** `pfetl-household`
**Primary platform:** Android
**Companion platform:** Windows 10+ 64-bit
**Primary user:** Shan

PFETL Household replaces Money Manager as the authoritative day-to-day household-finance application while preserving the financial behavior that matters in Shan's real historical data and workflows.

The product has four co-equal quality pillars. A phase is not complete if it compromises any applicable pillar:

1. **Financial correctness** — balances, classification, transfer/card/installment/budget semantics and migration reconciliation must be exact.
2. **Product experience** — visual hierarchy, interaction design, motion, accessibility, responsiveness, discoverability and delight are first-class architecture concerns, not final polish.
3. **Durability and provenance** — evidence, backup, restore, migration and source provenance must be deterministic, inspectable and recoverable.
4. **Engineering quality** — typed boundaries, small explicit modules, stable migrations, tests, security and performance must remain maintainable for one primary user.

The governing philosophy is:

```text
Money Manager behavior that is evidenced and useful
        -> preserve financial semantics
        -> redesign the implementation cleanly
        -> modernize the user experience aggressively
        -> add PFETL-native evidence/recovery/integration
```

PFETL Household is **not** a pixel-for-pixel Money Manager clone. The old application is evidence for capability, behavior and workflow coverage. PFETL Household should feel substantially newer, calmer, faster and more coherent.

---

## 2. Platform authority boundary

### Android

Android is the **sole authoritative writer**. It owns:

- transaction creation/edit/delete;
- accounts, categories, tags, budgets and settings mutation;
- transfer/card/installment automation;
- evidence ingestion and canonical retained bytes;
- backup creation, restore and Google Drive publication;
- Money Manager migration;
- security enrollment and device-private credentials.

### Windows

Windows is a **read-only companion**. It owns:

- snapshot acquisition/staging;
- read-only transactions, accounts, analytics and evidence exploration;
- export/reconstruction of copies of evidence;
- desktop-specific presentation preferences.

Windows must never expose mutation APIs merely because a button is hidden. Read-only is enforced at composition, repository and SQLite layers.

### Out of B1 scope

No iOS, macOS, Linux, web app, multi-user household, live multi-device database sync, conflict-resolution protocol, cloud database, server backend, Firebase domain truth, Household DuckDB, OCR/RAG/embeddings or AI classification.

---

## 3. Canonical repository topology

This topology is authoritative from Phase 001 onward. A phase may add files inside these seams, but it must not create parallel architecture without an approved README amendment.

```text
pfetl-household/
├── .plan/                            # implementation authority; intentionally separate from product source/docs
│   ├── README.md                     # this authoritative implementation program
│   └── phases/
│       ├── 001-development-environment-and-three-module-repository-bootstrap.md
│       ├── 002-kotlin-foundations-through-canonical-value-types.md
│       ├── ...
│       └── 204-production-cutover-rollback-and-money-manager-retirement.md
├── README.md                         # product repository README created/evolved by implementation
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│
├── shared/                           # KMP business/data library, NO Compose UI
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/
│       │   ├── kotlin/io/github/tks18/pfetl/household/
│       │   │   ├── foundation/
│       │   │   │   ├── id/
│       │   │   │   ├── money/
│       │   │   │   ├── time/
│       │   │   │   ├── result/
│       │   │   │   ├── validation/
│       │   │   │   └── logging/
│       │   │   ├── infrastructure/
│       │   │   │   ├── database/
│       │   │   │   ├── serialization/
│       │   │   │   └── crypto/
│       │   │   ├── platform/contract/
│       │   │   └── feature/
│       │   │       ├── currency/
│       │   │       ├── accounts/
│       │   │       ├── categories/
│       │   │       ├── transactions/
│       │   │       ├── cards/
│       │   │       ├── budgets/
│       │   │       ├── automation/
│       │   │       ├── analytics/
│       │   │       ├── evidence/
│       │   │       ├── settings/
│       │   │       ├── backup/
│       │   │       └── migration/
│       │   └── sqldelight/
│       │       ├── household/
│       │       └── evidence/
│       ├── commonTest/
│       ├── androidMain/
│       ├── androidUnitTest/
│       └── jvmMain/
│
├── androidApp/                       # authoritative Android product UI
│   ├── build.gradle.kts
│   └── src/
│       ├── main/kotlin/io/github/tks18/pfetl/household/android/
│       │   ├── HouseholdApplication.kt
│       │   ├── MainActivity.kt
│       │   ├── di/
│       │   ├── navigation/
│       │   ├── ui/
│       │   │   ├── theme/
│       │   │   ├── motion/
│       │   │   ├── haptics/
│       │   │   ├── accessibility/
│       │   │   ├── component/
│       │   │   └── chart/
│       │   ├── feature/
│       │   ├── security/
│       │   ├── automation/
│       │   ├── backup/
│       │   ├── drive/
│       │   └── evidence/
│       ├── test/
│       ├── androidTest/
│       └── screenshotTest/
│
├── desktopApp/                       # Windows read-only Compose Desktop app
│   ├── build.gradle.kts
│   └── src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/
│       ├── Main.kt
│       ├── di/
│       ├── ui/
│       ├── feature/
│       ├── snapshot/
│       └── security/
│
└── benchmark/                        # Android Macrobenchmark + Baseline Profile
    ├── build.gradle.kts
    └── src/main/kotlin/io/github/tks18/pfetl/household/benchmark/
```

### Why three product modules

`shared` is intentionally UI-free. Android is the primary product and may use the newest stable AndroidX Jetpack Compose and Material 3 without waiting for Compose Multiplatform UI artifact parity. Windows uses Compose Multiplatform independently. This also matches the AGP 9 KMP direction in which the Android application entry point is separated from the KMP library module.

Do **not** introduce dozens of Gradle modules. Package boundaries provide most architectural separation while keeping the repository understandable.

---

## 4. Feature package pattern

A shared feature normally uses:

```text
feature/<feature>/
├── domain/          # immutable domain objects, value types, pure policies
├── application/     # use cases/services and ports
│   └── port/        # repository/platform interfaces owned by the consumer
└── data/            # SQLDelight/serialization implementations and mappers
```

Android presentation normally uses:

```text
android/feature/<feature>/
├── <Feature>Route.kt
├── <Feature>Screen.kt
├── <Feature>ViewModel.kt
├── <Feature>UiState.kt
├── <Feature>Action.kt
├── <Feature>Effect.kt              # only when one-shot effects are actually needed
└── component/
```

Do not create folders merely to match a diagram. Create a seam when the phase creates real code in it.

---

## 5. Dependency direction

Allowed:

```text
UI -> application -> domain
                  -> application ports

data adapters -> application ports + domain
platform adapters -> platform contracts
composition root -> everything it wires
```

Forbidden:

- domain importing SQLDelight, Android, Compose, filesystem, Google Drive or cryptography providers;
- application importing Android UI classes;
- composables executing SQL, hashing evidence, reading files or implementing financial arithmetic;
- data adapters deciding business classification;
- shared code depending on `androidx.compose.*`;
- Windows constructing Android mutation use cases;
- one feature reaching into another feature's data adapter instead of a stable application/domain contract.

Manual constructor composition through `AndroidAppGraph` / `DesktopAppGraph` is the default. Do not add Hilt/Koin/Dagger merely to avoid writing constructors.

---

## 6. Kotlin coding constitution

The repository follows official Kotlin style plus these project constraints:

- 4-space indentation; 120-column soft limit;
- `val` by default; mutation must be intentionally scoped;
- immutable domain objects;
- explicit types on public APIs and finance-sensitive local values where inference hides meaning;
- `internal` visibility by default; expose public APIs only when another module needs them;
- no `!!` in production code;
- no `GlobalScope`;
- no production `runBlocking`;
- no `Any`, untyped `Map<String, Any?>`, magic numeric codes or stringly typed financial states across domain boundaries;
- no swallowed exceptions, catch-and-return-zero, catch-and-return-empty-list or silent success fallbacks;
- `CancellationException` must propagate;
- no correctness `TODO()` committed at a phase gate;
- no file-level lint suppression unless the phase documents a narrow reason;
- avoid inheritance-first design; prefer small interfaces, value objects and composition;
- no abstraction created only for hypothetical future platforms/users.

### IDs

Canonical IDs are UUID-backed value classes generated through injected `IdGenerator`:

```text
AccountId
CategoryId
TransactionId
TransferPairId
EvidenceItemId
EvidencePayloadId
BudgetId
AutomationRuleId
...
```

Never let database-generated row numbers become business identities.

### Time

Inject `HouseholdClock`. Financial `LocalDate` is first-class. Optional wall-clock time and zone are stored separately where the user entered them. A device timezone change must never move a historical transaction to another financial date.

### Money

Never use `Double`/`Float` for canonical money.

```text
MoneyAmount(
    minorUnits: Long,
    currency: CurrencyCode
)
```

Currency owns decimal scale. Exchange rates use an exact scaled representation, for example `unscaled: Long + scale: Int`, not binary floating point.

Overflow uses exact checked arithmetic and fails visibly.

---

## 7. Coroutines, Flow and dispatcher rules

- suspend/blocking boundaries are explicit;
- database/file/hash/crypto work never runs on Android main thread;
- inject `AppDispatchers` instead of scattering hard-coded dispatchers through domain/application code;
- long-running copy/hash/export/import operations report structured progress and support cancellation at safe boundaries;
- repositories may expose `Flow` for observed state, but do not turn every read into a stream;
- ViewModels own coroutine scopes for Android UI work;
- shared application services never depend on lifecycle scopes;
- tests use controlled dispatchers/time.

---

## 8. UI state contract

Android screens follow unidirectional state flow:

```text
User action
   -> ViewModel.dispatch(Action)
   -> application/domain work
   -> immutable UiState
   -> Compose renders UiState
   -> optional Effect for one-shot navigation/snackbar/system picker
```

A composable must not contain financial calculations, SQL queries, hash algorithms or persistence side effects.

UI state should expose display-ready semantics but not preformatted strings when localization/accessibility needs structured values.

---

## 9. UI/UX is a release gate, not decoration

PFETL Household must look and feel like a current Android application rather than a dark-themed database editor.

### Experience character

```text
calm
premium
precise
fast
information-rich without being dense
expressive at meaningful moments
quiet during repetitive financial entry
```

The product should preserve Money Manager's **workflow coverage**, not its visual age.

### Android design baseline

Use current stable AndroidX Jetpack Compose and stable Material 3. At the 2 December 2026 authority freeze, the verified baseline is Compose UI/Foundation/Animation 1.13.0 and Material 3 1.5.0. Material 3 Expressive is part of the intended design language.

Use expressive components where they improve comprehension or emotional hierarchy, including current stable app bars, toggle-button patterns, time pickers, progress indicators and other Material 3 components. Avoid novelty for its own sake.

### Motion language

Motion has semantic purpose:

- **standard/quiet motion** for high-frequency transaction entry, lists and settings;
- **expressive motion** for navigation milestones, account/category drill-down, successful creation, major state transitions and hero surfaces;
- predictive back must remain coherent;
- shared-bounds/shared-element transitions are allowed only where they remain stable, accessible and comprehensible;
- no screen-local arbitrary animation durations. Centralize durations/easing/springs in `HouseholdMotionScheme`;
- reduced-motion preference must collapse non-essential movement.

### Haptics

Use semantic haptic intents, not decorative buzzing:

- selection/tick;
- confirmation;
- rejection/error;
- deliberate long press/destructive threshold.

No haptic on every list tap or scroll.

### Adaptive design

Design from window size/posture, not `if (tablet)`. Android must support compact and wider layouts. Use adaptive navigation and list-detail patterns where appropriate. Windows gets its own desktop layout rather than stretched phone screens.

### Edge-to-edge and system behavior

- edge-to-edge from the first app shell;
- predictive back support from the first navigation implementation;
- correct IME/inset handling;
- no content hidden behind system bars;
- system back must not be intercepted at root without a documented reason.

### Accessibility

Every user-facing phase must verify, as applicable:

- touch targets at least 48dp;
- TalkBack labels/roles/state descriptions;
- meaningful traversal order;
- error announcements;
- no color-only state communication;
- 200% font without clipped critical content;
- contrast in light/dark/dynamic themes;
- keyboard/focus behavior on large-screen/desktop surfaces;
- reduced motion behavior.

### Visual QA

Compose previews and screenshot/golden tests are part of the UI engineering system. Golden updates are explicit reviewed changes, never automated noise. Key screens require light/dark and representative compact/wide states.

### Performance feel

The app must feel immediate. Avoid unnecessary recomposition, giant UI models and blocking formatting. Critical journeys gain Macrobenchmarks and Baseline Profiles later, but performance discipline starts with the first screen.

---

## 10. Navigation and screen model derived from the live application corpus

The 38 supplied live screens establish required workflow coverage.

### Transaction workspace

```text
Transactions
├── Daily
├── Calendar
├── Monthly
├── Total
└── Note
```

Daily supports grouped day rows, income/expense summaries, search/filter, bookmarks and rapid add.

### Transaction editor

```text
Income | Expense | Transfer
Date / optional time
Amount
Category
Account(s)
Note
Tag(s)
Description / payee
Evidence
Repeat
Installment where eligible
Save
Continue
```

Category/account selectors must be fast hierarchical selectors, not generic dropdowns.

### Statistics

```text
Income / Expense
Weekly / Monthly / Annually / Period
category distribution
ranked categories
category detail
trend
underlying transactions
```

### Accounts

```text
Accounts overview
├── assets
├── liabilities
├── grouped accounts
├── cards: balance payable + outstanding
└── custom groups

Account detail
├── Daily
├── Monthly
└── Annually
```

Account detail exposes deposits, withdrawals, net/total, balance and drill-through.

### Configuration and operations

The live UI proves parity needs for account groups/accounts/deleted items, transfer-as-expense, card recognition mode, income/expense category trees, subcategory setting, budgets, tags, repeat rules, main/sub currency, start screen, month/week boundaries, carry-over, date swipe behavior, semantic income/expense colors, time input, description/autocomplete/input ordering/note-button settings, passcode/biometrics, Drive backup, local backup/restore, export/import, reset and theme.

---

## 11. Fresh Money Manager forensic authority

The two supplied production backups were re-opened from raw SQLite during this rewrite.

### Source snapshots

```text
MMGF(08-02-25-230820).mmbak
MMGF(08-03-25-103856).mmbak
```

Both are SQLite schema `PRAGMA user_version = 19`.

### Longitudinal facts

Earlier -> later:

```text
INOUTCOME       1183 -> 1355   (+172)
ASSETS             72 ->   75   (+3)
ASSETGROUP         20 ->   20
ZCATEGORY         209 ->  212   (+3)
CURRENCY            2 ->    2
BUDGET              2 ->    2
BUDGET_AMOUNT       2 ->    2
PHOTO               2 ->    2
TAG                 2 ->    2
```

All 1,183 original transaction UIDs remained present and their complete rows were unchanged. Existing accounts/groups/currencies/budgets/photos/tags were unchanged. Thirty-one existing category rows changed, largely lifecycle/order/sync metadata. Migration must preserve source UID provenance and be idempotent.

### Confirmed transaction-type behavior

Later snapshot:

```text
DO_TYPE 0 = 180 rows -> all resolved observed category refs are category TYPE 0 -> income
DO_TYPE 1 = 804 rows -> all resolved observed category refs are category TYPE 1 -> expense
DO_TYPE 3 = 161 rows -> transfer leg
DO_TYPE 4 = 161 rows -> counterpart transfer leg
DO_TYPE 7 = 49 rows  -> opening balance (explicitly confirmed by Shan)
```

Opening balance affects account balance but is excluded from income/expense/transfer analytics.

### Correct transfer-group semantics

This rewrite supersedes earlier loose wording.

There are exactly **161 non-empty `txUidTrans` groups** in the later backup. Every group has exactly two rows: one `DO_TYPE=3` and one `DO_TYPE=4`. `txUidTrans` is a **shared transfer-group identifier** and is not equal to either transaction row UID.

Canonical PFETL representation therefore preserves two physical transaction rows and introduces an explicit `TransferPair` aggregate keyed by `TransferPairId`.

### Transfer fee semantics

One observed non-empty `txUidFee` group contains exactly three rows: one type 3 transfer leg, one type 4 transfer leg and one type 1 expense. `txUidFee` is a grouping identifier, not a transaction UID.

PFETL represents fee as a separate EXPENSE transaction linked to the transfer pair. Migration preserves the original group identifiers as provenance.

### Categories and history

Observed category counts in the later backup:

```text
TYPE 0 = 52
TYPE 1 = 160
```

There are 49 transaction category references unresolved against the current category table and 11 unresolved category-parent references. Historical interpretation must therefore survive category archival/deletion. Do not hard-delete referenced categories and do not invent replacements for missing source category IDs.

### Accounts and source group taxonomy

The source contains behavioral group types corresponding to bank accounts, credit cards, debit cards, savings, loans, prepaid/top-up, others, legacy/deleted investments, overdrafts, insurance and cash, plus custom/default groups. PFETL does **not** copy these numeric source enums blindly. Source codes are migration provenance; the canonical model uses explicit typed behavior.

Observed account fields include card closing/payment days, transfer-as-expense, automatic card payment, currency, linked card/bank asset and account group.

### Currency

The live source has one main and one sub currency, both with two decimal points. B1 therefore requires main/sub currency settings and exact rate handling.

### Empty source tables

In both supplied backups, recurrence, favorites/bookmarks, memo, message macro, SMS raw, code data/link and transaction-tag tables are empty. Their internal enum encodings are **not** reverse-engineered authority. Implement useful equivalent-or-better behavior from observed UX/documented product behavior instead of fabricating unsupported source internals.

### Privacy

Never place real account names, private amounts, payees, descriptions, transaction rows or hashes derived from private values into source code, fixtures, screenshots, logs or documentation. Reconciliation reports may expose counts/deltas required to prove correctness, but should minimize private value disclosure.

---

## 12. Canonical transaction and sign model

Use one canonical transaction record with typed kind:

```text
INCOME
EXPENSE
TRANSFER_OUT
TRANSFER_IN
OPENING_BALANCE
```

Core fields include:

```text
transactionId
kind
financialDate
optional local time
accountId
enteredAmountMinor
accountDeltaMinor
currency
optional categoryId
optional transferPairId
optional feeForTransferPairId
memo/payee/description
createdAt / updatedAt
archival/provenance fields
```

The entered amount and ledger delta are intentionally distinct.

Examples:

```text
Income +100          entered +100   delta +100
Expense +100         entered +100   delta -100
Expense rebate -25   entered  -25   delta +25
Transfer out +100    entered +100   delta -100
Transfer in +100     entered +100   delta +100
Opening balance -50  entered  -50   delta -50
```

Negative expense is still EXPENSE, not income. This supports rebates/corrections without corrupting category analytics.

### Cross-currency Income and Expense provenance

Canonical `TransactionRecord` accounting always remains in the owning account's native currency (`TransactionRecord.currencyId`, `enteredMinorUnits`, `accountDeltaMinor`). When an `INCOME` or `EXPENSE` (including negative corrections/rebates) is entered in a foreign currency different from the account's currency, PFETL retains immutable historical provenance in an owned one-to-one `TransactionExchangeFact` (`transaction_exchange_fact`):

- signed `foreignAmount` (currency + minor units);
- signed `accountAmount` (same sign as `foreignAmount`, matching `enteredMinorUnits`);
- exact settled `exactRate` (`RateDirection.DIRECT`, `1 foreign = rate account`);
- derivation mode (`EXPLICIT_AMOUNTS` or `FOREIGN_AMOUNT_AND_RATE`) and explicit rounding metadata.

Historical display, detail inspection, editing, export, and analytics never depend on mutable global exchange-rate tables to reconstruct original foreign amounts.

---

## 13. Transfer invariant

A logical transfer consists of:

```text
TransferPair
├── transferOutTransactionId -> TRANSFER_OUT
├── transferInTransactionId  -> TRANSFER_IN
└── optional feeTransactionId -> EXPENSE
```

Creation/edit/delete of the pair occurs atomically inside `household.db`.

For same-currency transfer, absolute out/in values match. For cross-currency transfer, both entered currency amounts and an explicit exact exchange fact are retained; do not manufacture equality across currencies.

`transfer-as-expense` is an analytics policy for eligible destination accounts. It never changes the underlying paired-transfer ledger representation. Eligibility is declared through a typed account purpose and defaults to unconfigured. Reports retain ordinary expenses and expense-like outbound transfers as distinct totals in their native currencies.

---

## 14. Accounts contract

Account state separates concepts Money Manager exposes through different UI behavior:

- active/archived historical state;
- visible in active account lists;
- included in Accounts-tab totals;
- asset vs liability classification;
- group membership;
- currency;
- optional behavior profile such as credit card or debit card;
- transfer-as-expense eligibility/configuration.

Do not collapse `hidden`, `archived` and `includeInAccountsTotal` into one boolean.

### Debit card

Debit card has a linked payment/bank account. A debit-card purchase affects the linked bank account ledger exactly once while retaining debit-card usage history for the dedicated card view. Never double-count expense or cash movement.

### Credit card

Credit card has closing date, payment date, linked settlement account, outstanding/pending-cycle view, payable amount and optional automatic settlement.

Card expense recognition is a reporting policy:

- `AT_TRANSACTION_TIME`
- `LUMP_SUM_AT_SETTLEMENT`

Changing reporting recognition must not rewrite original purchase ledger history.

### Installments

Installments use accrual-style recognition across installment dates and then participate in the credit-card billing cycle. Remainders from non-even division use a deterministic documented allocation rule and reconciliation to the exact original total.

---

## 15. Budgets, periods and recurrence

Household periods support configurable month-start and week-start semantics. Carry-over is a budget/reporting policy, not transaction rewriting.

Budget definitions and period overrides are separate records. A default amount remains stable while explicit period overrides take precedence.

Automation is modeled as:

```text
AutomationRule
Schedule
Occurrence
```

Occurrences have deterministic identities so WorkManager retries cannot duplicate transactions. Missed occurrence policy, pause/resume, skip and confirmation-required modes are explicit.

---

## 16. Database ownership and migration discipline

### `household.db`

Owns financial/domain state.

### `household_evidence.db`

Owns canonical retained evidence bytes and evidence provenance only.

They are physically separate but one backup/recovery unit.

### SQLDelight

- all SQL lives in `.sq` / `.sqm` files;
- generated SQLDelight rows never escape data adapters;
- foreign keys are enabled and tested;
- schema changes add monotonic migration files; no history rewriting after a migration ships;
- `verifyMigrations` remains enabled;
- every migration is tested from previous schema and against fresh database creation;
- destructive migrations are forbidden unless an explicitly approved reset-only path exists;
- database adapters translate SQLite exceptions once into actionable application failures.

---

## 17. Canonical final schema blueprint

This is the destination. Phases introduce only their owned subset incrementally.

### Household database

```text
currency
currency_rate
account_group
account
category
tag
transaction_record
transaction_exchange_fact
transaction_tag
transfer_pair
transfer_fee_link
account_transfer_expense_policy
transaction_template
credit_card_profile
debit_card_profile
card_settlement
installment_plan
installment_occurrence
budget
budget_amount_override
automation_rule
automation_occurrence
daily_note
household_setting
migration_source
migration_entity_map
```

Key principles:

- stable text UUID business keys;
- integer minor units for money;
- ISO/local date storage with explicit conversion adapters;
- explicit CHECK constraints for enum-like database values where useful;
- `ON DELETE RESTRICT` for historically referenced financial entities;
- archival/lifecycle fields instead of destructive cascades;
- indexes driven by real query surfaces: date/account/category/type, transfer pair, tag links, automation due dates and migration source identifiers.

### Evidence database

```text
evidence_payload
  payload_id / sha256 / byte_size / mime hints / created_at

evidence_payload_chunk
  payload_id / chunk_index / bytes

evidence_item
  evidence_item_id / payload_id / original filename / media type / provenance / created_at

evidence_link
  link_id / evidence_item_id / entity_type / entity_id / role / created_at
```

Large evidence is streamed and stored in ordered chunks. Never require a complete 100MB file in one Android `ByteArray` merely to hash/store/reconstruct it.

---

## 18. Evidence invariant

Canonical evidence flow:

```text
Android document picker
 -> stream bytes
 -> incremental SHA-256
 -> content-addressed payload
 -> ordered BLOB chunks
 -> evidence item metadata/provenance
 -> generic entity link
 -> verify stored size/hash
```

Hard proof:

```text
attach source
-> record SHA-256
-> delete source file
-> coordinated snapshot
-> restore on clean location
-> reconstruct evidence
-> reconstructed SHA-256 == original SHA-256
```

No attachment may depend solely on an external path.

Cross-database writes cannot be falsely called atomic. Evidence linking uses a recoverable two-step protocol with deterministic orphan detection/repair. Financial truth must never point to silently missing canonical evidence.

---

## 19. Settings architecture

Separate:

- **household/domain settings**, which affect financial interpretation and must travel with snapshots;
- **device/presentation preferences**, which are platform-local and may use Android DataStore / desktop preferences.

Examples of household settings: main currency, sub currency, month start, week start, carry-over policy, card recognition policy where globally applicable.

Examples of device preferences: theme, reduced motion, start screen, some input ergonomics, desktop window state.

Do not bury every field in one JSON blob. Typed settings with stable keys/adapters are required.

---

## 20. Security model

B1 threat model: personal app on normally secured Android/Windows devices plus encrypted portable/off-device backups.

### Android

- app-private database storage;
- PIN verifier, never plaintext PIN;
- BiometricPrompt;
- Android Keystore for protected local secrets;
- configurable lock/re-auth policy;
- secure credential/token storage;
- deliberate screenshot/recents policy for sensitive surfaces;
- temporary evidence/export files cleaned and access-scoped;
- production logs redact private financial text and secrets;
- release-build root-detection startup gate (fail-closed in Android release builds; bypassed in debug/benchmark builds), implemented in M10.

### Windows

- structurally read-only data access;
- user-private staging;
- DPAPI/OS-protected cached portable-backup secret;
- Windows Hello/UserConsentVerifier only if the platform spike proves reliable JVM integration;
- controlled temporary evidence reconstruction.

Full SQLCipher live-database encryption is not required in B1 unless the threat model is explicitly expanded.

---

## 21. Snapshot and restore contract

The two databases are one recovery unit.

```text
acquire Household write gate
-> finish/stop authoritative writes
-> checkpoint + close both SQLite drivers
-> copy household.db + household_evidence.db to staging
-> reopen live drivers quickly
-> open/integrity-check staged copies
-> hash both databases
-> validate evidence inventory
-> write manifest
-> package
-> stream authenticated encryption
-> publish completed .pfhhsnapshot
```

Never copy live SQLite/WAL files naively.

Manifest includes snapshot ID/time, format version, app version, household/evidence schema versions, hash and size of both DBs, evidence count/bytes/integrity summary, KDF/encryption metadata and compatibility requirements.

Portable encryption uses a versioned authenticated container, AES-256-GCM and a backup passphrase distinct from the app PIN. Key derivation parameters are benchmarked on the actual Android target using a vetted stable KDF and stored with the container header. Unique salt/nonce per snapshot. Header metadata required for decryption is authenticated.

Android may cache the backup secret only Keystore-wrapped so scheduled backup can run unattended. Windows may cache it only via DPAPI/user-protected storage.

Restore decrypts/stages/verifies both DBs before replacing either live DB and has a coordinated rollback path if replacement fails partway through.

---

## 22. Google Drive contract

Google Drive is distribution + off-device backup, never a live database mount.

- upload only finalized encrypted snapshots;
- use resumable upload for large snapshots;
- one clearly scoped app folder/naming contract;
- automatic daily publication via WorkManager plus manual Backup Now;
- bounded retention and explicit last-success/failure status;
- auth expiration/network failure never compromises local finance state.

---

## 23. Windows read-only contract

Desktop composition must not construct mutation use cases or write repositories.

SQLite is opened read-only and `PRAGMA query_only=ON` is asserted. Architectural tests prevent desktop code from depending on mutation services. Evidence Save Original produces a copy only.

The Windows UI is not a stretched Android screen. It gets desktop-scale navigation, list-detail layouts, keyboard/mouse affordances, focus states and larger analytical canvases while preserving the same financial semantics.

---

## 24. Migration contract

Money Manager migration is read-only with respect to the source `.mmbak`.

Every migrated entity records source snapshot fingerprint + source table + source UID/group identifier + canonical target ID. Rerunning the same import must not duplicate canonical state.

Mapping rules are based only on confirmed forensic evidence or documented behavior. Unknown/empty-table internals remain unmapped rather than guessed.

Migration is staged/dry-run first, reconciled, then committed as a bounded operation with rollback. Source files are never modified.

---

## 25. Testing pyramid and required gates

### Shared/domain tests

Pure financial rules, money/time semantics, transfer/card/debit/installment/budget/recurrence policy and migration mappers.

### SQLDelight tests

Queries, constraints, migrations, foreign keys, indexes where behavior matters and fresh-vs-upgraded schema equivalence.

### Android unit/UI/instrumentation

ViewModels, reducers, navigation, selectors, forms, accessibility semantics, system pickers and platform adapters.

### Screenshot tests

Critical visual states in light/dark, compact/wide and large font where practical. Golden updates are explicit reviewed artifacts.

### Performance tests

Macrobenchmark critical journeys, Baseline Profile, startup, scrolling and representative large datasets/evidence sizes.

### Recovery/migration tests

Byte-for-byte evidence reproduction, corrupt snapshot rejection, MMBAK dry-run/idempotence and zero-unexplained-delta reconciliation.

### Manual QA with PFETL Demo

Run the Android debug build and open **PFETL Demo** from the launcher. **Open demo ledger** runs the normal screens against synthetic data in the app-private `no_backup/pfetl-demo` directory. The normal launcher uses the regular ledger. Demo writes persist across launches. **Reset demo data** restores the fixtures after confirmation and discards entries in the demo ledger.

The initial fixtures through Phase 035 include INR and USD with a sample historical rate, account groups, assets and a liability, category roots and children, tags, opening balances, income, expenses, a rebate, cross-currency support, and a paired transfer. Income and Expense (including cross-currency entry) are available from Transactions. Transfer Entry, the Daily ledger, Accounts, and other roadmap screens become available in their owning phases.

Until the Settings entry flows are complete, every phase adding a manually testable experience must include a PFETL Demo acceptance walkthrough. Reuse existing fixtures when they exercise the new behavior. Add the smallest representative dataset through the owning repository or application use case when the current data cannot exercise it. Provide a confirmed reset path to newly added fixtures and preserve tester-created data on ordinary relaunches and upgrades. Include a fresh regular-ledger check for empty states that seeded data would hide.

Keep the launcher, seed and cleanup code in debug sources. Keep demo data out of normal startup, migrations, evidence, backups, exports and sync. Phases 128 and 130 validate independent household setup. Phase 130 owns retirement of the temporary demo launcher and cleanup of its isolated data once the clean-start checks pass.

### Permanent Gradle gates

Phase 001 creates stable aliases/scripts so agents do not invent commands:

```text
./gradlew verifyFast          # compile + static analysis + unit/common DB tests
./gradlew verifyFull          # full unit/instrumentation where available + migrations
./gradlew verifyVisual        # screenshot/reference verification
./gradlew verifyPerformance   # benchmark/baseline profile suite when harness exists
```

On Windows use `gradlew.bat`.

If a task is not yet possible in an early phase, the alias exists and reports/skips only the explicitly unavailable portion. By the owning phase it must become enforcing.

---

## 26. Agent operating protocol

Every implementation agent MUST:

1. Read this README completely.
2. Read only the active phase file in addition.
3. Inspect the current repository before editing.
4. Verify that the phase starting-state contract matches reality.
5. Run the inherited fast verification gate before changing code.
6. Use the canonical ownership seams and filenames unless the repository contains an approved amendment.
7. Implement only the active phase's bounded vertical slice.
8. Add/modify migration and tests in the same phase as the behavior that requires them.
9. Run targeted tests, then `verifyFast`, then any phase-specific full/visual/performance gate.
10. Perform the manual QA required by the active phase.
11. Leave the repository buildable and commit-ready.
12. Produce the required handoff evidence.

### Agent must STOP instead of improvising when

- repository state contradicts this README and no amendment exists;
- a planned stable dependency/API is unavailable or incompatible;
- a financial behavior required for parity is genuinely ambiguous;
- a migration would require destructive or lossy guessing;
- a security/crypto implementation would need home-grown primitives;
- Android UI quality would require using an unstable production dependency not approved by the phase;
- platform behavior cannot be verified on the required real/emulated environment;
- a phase is clearly larger than the 2–3 hour design envelope after repository inspection.

When stopping, report evidence and propose the smallest amendment/split. Do not silently change architecture.

---

## 27. Architecture amendment protocol

This README is authoritative, not infallible. Reality may change over a multi-month build.

An amendment requires:

```text
1. reproducible repository/platform evidence
2. exact conflicting authority statement
3. smallest proposed change
4. impact on existing persisted data/contracts
5. affected future phases
6. explicit approval by Shan
7. update this README first
8. append dated amendment entry
```

Do not amend architecture simply because an agent prefers another library/pattern.

### Amendments

#### 2026-12-04 — Release-build root-detection startup gate (M10)

1. **Evidence / rationale**: During the Phase 015 database gate, OS-sandboxed standard SQLite (`household.db`, `household_evidence.db`) was confirmed over SQLCipher to keep M0–M14 database/backup ergonomics clean, and Shan requested blocking rooted Android devices in release builds.
2. **Amended authority**: §20 Security model (Android) previously omitted runtime root-detection enforcement.
3. **Change**: Require a fail-closed root-detection startup gate in `androidApp` release builds (`!BuildConfig.DEBUG` / non-benchmark builds), bypassed in debug and benchmark builds.
4. **Data/contract impact**: None. Database formats, schemas, and two-database separation remain unchanged.
5. **Affected future phases**: Phase 149 (implementation & policy unit tests) and Phase 150 (M10 release security gate).
6. **Approval**: Approved by Shan on 2026-12-04.

#### 2026-12-06 — Cross-currency Income and Expense support (M2)

1. **Evidence / rationale**: During M2 (immediately following Phase 035 cross-currency transfers), Shan confirmed that ordinary `INCOME` and `EXPENSE` transactions (including negative corrections/rebates) must also support recording in a foreign currency different from the owning account's currency with bulletproof exact arithmetic and Material 3 Expressive UX.
2. **Amended authority**: §12 Canonical transaction and sign model, §17 Canonical final schema blueprint, and Phases `028–032` previously restricted `INCOME`/`EXPENSE` creation strictly to account currency.
3. **Change**:
   - Keep `TransactionRecord` canonical ledger accounting strictly in the owning account's native currency (`enteredMinorUnits` & `accountDeltaMinor`).
   - Add `TransactionExchangeFact` (`transaction_exchange_fact` table in `household.db` Schema v15) as a tightly owned 1:1 provenance record written/updated atomically alongside `TransactionRecord` via `TransactionRepository`.
   - Generalize `CreateIncomeCommand` / `CreateExpenseCommand` to `CategorizedAmountSpec` (`AccountCurrency`, `ForeignCurrencyAmounts`, `ForeignCurrencyByRate`) using `ExactRate` integer/decimal math with `HALF_UP` rounding and zero `Double`/`Float`.
   - Extend Android `IncomeEntryScreen` and `ExpenseEntryScreen` with a conditional currency selector and animated `TransactionForeignExchangeCard` (Settled Amount / Exchange Rate segmented modes + polite live-region provenance preview).
4. **Data/contract impact**: Adds `household.db` migration `14 -> 15` (`transaction_exchange_fact` + SQLite triggers enforcing `INCOME`/`EXPENSE`, distinct currencies, same-sign amounts, and `DIRECT` rate). Existing account-currency rows require no backfill.
5. **Affected future phases**: `049`, `050`, `051`, `052`, `079`, `085`, `086`, `099`, `137`, `139`, `140`, `178`, `188`.
6. **Approval**: Approved by Shan on 2026-12-06.

---

## 28. Daily phase sizing rule

Each phase is designed for approximately **2–3 focused hours** with AI assistance, including archaeology, implementation, tests, manual verification and fixes. The estimate is a planning boundary, not a promise.

If implementation proves materially larger, split before coding broad unfinished work. A phase should end with a coherent feature slice, not a repository that only becomes valid several phases later.

---

## 29. Commit discipline

A phase may contain more than one semantic commit when useful. Do not make one giant commit solely because the work shares a phase number, and do not make one commit per file. Commit names should be conventional, concise and reflect behavior.

---

## 30. Toolchain freeze and upgrade policy

Verified on 2 December 2026:

- Android Studio stable: Rabbit 2 / 2026.2.2 Patch 3;
- Kotlin stable: 2.4.21;
- Android Gradle Plugin stable line: 9.5.x, with 9.5.0 compatibility baseline requiring Gradle 9.6 and JDK 17;
- Jetpack Compose UI/Foundation/Animation stable: 1.13.0;
- AndroidX Material 3 stable: 1.5.0;
- AndroidX Navigation3 stable: 1.2.2;
- AndroidX DataStore stable: 1.3.0;
- Compose Multiplatform current stable: 1.12.2;
- SQLDelight stable: 2.3.2.

Phase 001 verifies exact mutually compatible patch versions from official release notes and pins them in `libs.versions.toml`. After bootstrap, repository pins win. Dependency upgrades are deliberate phases/maintenance changes, not opportunistic agent edits.

Production dependencies default to stable releases. Experimental APIs may be used only when the phase explicitly authorizes a narrow use and has fallback/migration reasoning. Test-only experimental screenshot/backup tooling is acceptable when pinned and isolated from runtime.

Reference sources:

- https://developer.android.com/studio/releases
- https://developer.android.com/jetpack/androidx/releases/compose-material3
- https://developer.android.com/jetpack/androidx/releases/compose
- https://kotlinlang.org/docs/releases.html
- https://kotlinlang.org/docs/multiplatform/multiplatform-project-agp-9-migration.html
- https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html
- https://sqldelight.github.io/sqldelight/

---

## 31. What “enterprise-grade” means here

It does **not** mean microservices, generic plugin frameworks, event buses everywhere or layers created for hypothetical scale.

It means:

```text
correct
explicit
typed
observable where useful
secure
recoverable
migration-safe
performance-conscious
accessible
visually coherent
well-tested
boring at persistence boundaries
pleasant in daily use
```

This is a personal finance product. The user experience is allowed to be beautiful. The architecture is required to remain boring enough to trust.

---

---

## 32. Versioning, release train and completion ledger

PFETL Household uses **Semantic Versioning** (`MAJOR.MINOR.PATCH`) with milestone-based releases. The 204 implementation phases are deliberately **not** 204 releases. A phase is the daily unit of implementation; a milestone is the normal release unit.

### Versioning philosophy

- `0.x.y` releases are development checkpoints. They should be buildable, tested and usable for the capabilities completed so far, but they are not the final Money Manager replacement contract.
- Normal milestone progression increments the pre-1.0 minor version: `v0.1.0`, `v0.2.0`, and so on.
- Patch releases such as `v0.6.1` are reserved for fixes to an already-cut milestone release. Do **not** use patch numbers merely to represent phase completion.
- After migration and parity certification, the program enters the `1.0.0` prerelease train rather than creating artificial `v0.16.0` / `v0.17.0` releases.
- `v1.0.0-beta.1` means PFETL Household has passed the Money Manager replacement/parity gate but still awaits final production-quality certification and ecosystem cutover.
- `v1.0.0-rc.1` means the Android product has passed production performance, accessibility and premium visual/motion/haptic certification and is a release candidate.
- **`v1.0.0` is the first stable, good release.** It is cut only after every phase through 204 is complete, PFETL Core/Analytics Studio integration is validated, rollback is proven, and production cutover/retirement of Money Manager is complete.

The stable-version promise is therefore intentionally strong:

```text
v1.0.0
= financially reconciled
+ behaviorally capable of replacing Money Manager
+ premium Android UX certified
+ security/recovery/performance/accessibility gates passed
+ Windows read-only companion validated
+ PFETL Core + Analytics Studio integration validated
+ production cutover and rollback path proven
```

### Central version source

Phase 001 must establish one central repository version source in root Gradle configuration and wire both product artifacts to it. Do not hard-code independent Android and Windows product versions.

Canonical requirements:

- one `VERSION_NAME` / equivalent semantic version source for Android and Windows packaging;
- Android `versionCode` is a separate monotonically increasing integer and increments for every distributed Android build, including prereleases/patches;
- Git annotated release tags use the exact semantic version prefixed with `v`, for example `v0.4.0` or `v1.0.0-rc.1`;
- between releases the repository may identify itself as the **next target + development suffix** (for example `0.4.0-dev`); exact mechanics are established in Phase 001 and then become repository authority;
- release versioning never rewrites database schema history or migration identity; application version and database schema version are separate concepts;
- Android and Windows artifacts produced from one release tag carry the same semantic product version.

### When a phase checkbox may be checked

Change a phase from `[ ]` to `[x]` **only when all of the following are true**:

1. the phase starting-state contract was verified against the actual repository;
2. the complete bounded phase scope was implemented;
3. all tests required by the phase were added and pass;
4. inherited verification gates plus phase-specific gates pass;
5. required manual QA was performed;
6. all applicable UI/UX, accessibility, financial, security, migration or performance acceptance criteria pass;
7. every STOP condition is resolved, not bypassed;
8. the phase handoff evidence is complete;
9. the repository is buildable and commit-ready, with no intentional half-phase state.

A phase is **not complete merely because code was written**.

### When a release checkbox may be checked

A release may be marked `[x]` only when:

1. every phase checkbox assigned to that release is `[x]`;
2. the final phase/gate of that milestone passes in full;
3. `verifyFast` and `verifyFull` pass, plus `verifyVisual` / `verifyPerformance` wherever the release has activated those gates;
4. schema migration verification is green for every database changed by the milestone;
5. product version is changed from the development target to the exact release version;
6. Android `versionCode` is incremented if an Android distributable is produced;
7. release artifacts/package(s) required at that point in the program are successfully built;
8. an annotated Git tag matching the release version is created from the exact verified commit;
9. the release row below is updated with release date and commit/tag evidence;
10. after release, development moves to the next target version rather than silently continuing on the released version.

### Release train

| Released | Version | Milestone | Phase range | Release gate / meaning | Date | Commit / tag evidence |
|---|---|---|---:|---|---|---|
| [x] | `v0.1.0` | **M0 — Toolchain, Architecture and Premium UX Foundations** | 001–015 | 015 — SQLDelight Two-Database Platform Gate | 2026-12-04 | Tag `v0.1.0` cut upon Phase 015 completion commit |
| [ ] | `v0.2.0` | **M1 — Financial Foundations** | 016–027 | 027 — Canonical Transaction Sign and Validation Model |  |  |
| [ ] | `v0.3.0` | **M2 — Transaction Entry and Transfer Parity** | 028–052 | 052 — Transaction Entry Experience Completion Gate |  |  |
| [ ] | `v0.4.0` | **M3 — Credit Cards, Debit Cards and Installments** | 053–068 | 068 — Cards, Debit Cards and Installments Completion Gate |  |  |
| [ ] | `v0.5.0` | **M4 — Periods, Budgets and Automation** | 069–084 | 084 — Periods, Budgets and Automation Completion Gate |  |  |
| [ ] | `v0.6.0` | **M5 — Daily Ledger, Calendar and Search** | 085–098 | 098 — Ledger, Calendar and Search Completion Gate |  |  |
| [ ] | `v0.7.0` | **M6 — Household Analytics and Drill-Down** | 099–108 | 108 — Analytics Experience and Accessibility Gate |  |  |
| [ ] | `v0.8.0` | **M7 — Account Workspaces** | 109–117 | 117 — Account Workspace Completion Gate |  |  |
| [ ] | `v0.9.0` | **M8 — Retained Financial Evidence** | 118–126 | 126 — Evidence Experience, Accessibility and Performance Gate |  |  |
| [ ] | `v0.10.0` | **M9 — Settings, Import/Export and Product Operations** | 127–145 | 145 — Settings and Product Operations UX Completion Gate |  |  |
| [ ] | `v0.11.0` | **M10 — Android Security and Privacy** | 146–150 | 150 — Android Security Threat and UX Gate |  |  |
| [ ] | `v0.12.0` | **M11 — Coordinated Snapshot, Backup and Recovery** | 151–160 | 160 — Large Evidence Snapshot and Recovery Performance Gate |  |  |
| [ ] | `v0.13.0` | **M12 — Google Drive Backup Publication** | 161–164 | 164 — Drive Backup Status, Retention and Failure UX |  |  |
| [ ] | `v0.14.0` | **M13 — Windows Read-Only Companion** | 165–172 | 172 — Windows Security, Packaging, Performance and Accessibility Gate |  |  |
| [ ] | `v0.15.0` | **M14 — Money Manager MMBAK Migration** | 173–185 | 185 — MMBAK Migration Dry-Run, Review and Rollback UX |  |  |
| [ ] | `v1.0.0-beta.1` | **M15 — Reconciliation and Money Manager Parity Certification** | 186–194 | Money Manager replacement candidate; reconciliation + parity certified |  |  |
| [ ] | `v1.0.0-rc.1` | **M16 — Android Production Quality Certification** | 195–199 | Production candidate; Android performance/accessibility/visual quality certified |  |  |
| [ ] | `v1.0.0` | **M17 — PFETL Ecosystem Integration and Production Cutover** | 200–204 | First stable release; ecosystem integration + production cutover complete |  |  |

### Release history

This table is the durable in-plan release record. Add one row when a release is actually cut. Do not pre-fill unreleased dates or commits.

| Version | Date | Git tag | Commit | Platform artifacts | Notes |
|---|---|---|---|---|---|
| `v0.1.0` | 2026-12-04 | `v0.1.0` | Cut upon Phase 015 commit | Android + Windows M0 baseline | Milestone M0 (`001–015`) complete; standard OS-sandboxed SQLite two-DB gate verified |

---

## 33. Authoritative phase roadmap and checkbox tracker

This is the canonical daily progress ledger. Check phases here as they pass their full acceptance gate. The linked phase document remains the implementation contract; this table records completion and target release.

### M0 — Toolchain, Architecture and Premium UX Foundations → `v0.1.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [x] | **001** | [Development Environment and Three-Module Repository Bootstrap](phases/001-development-environment-and-three-module-repository-bootstrap.md) | `v0.1.0` |
| [x] | **002** | [Kotlin Foundations Through Canonical Value Types](phases/002-kotlin-foundations-through-canonical-value-types.md) | `v0.1.0` |
| [x] | **003** | [Architecture, Ports and Composition Roots](phases/003-architecture-ports-and-composition-roots.md) | `v0.1.0` |
| [x] | **004** | [Android Material 3 Expressive App Shell](phases/004-android-material-3-expressive-app-shell.md) | `v0.1.0` |
| [x] | **005** | [Typography, Spacing and Financial Number Presentation System](phases/005-typography-spacing-and-financial-number-presentation-system.md) | `v0.1.0` |
| [x] | **006** | [Motion Scheme and Transition Language](phases/006-motion-scheme-and-transition-language.md) | `v0.1.0` |
| [x] | **007** | [Semantic Haptics and Interaction Feedback](phases/007-semantic-haptics-and-interaction-feedback.md) | `v0.1.0` |
| [x] | **008** | [Adaptive Navigation, Edge-to-Edge and Predictive Back](phases/008-adaptive-navigation-edge-to-edge-and-predictive-back.md) | `v0.1.0` |
| [x] | **009** | [Reusable Material Components and Surface States](phases/009-reusable-material-components-and-surface-states.md) | `v0.1.0` |
| [x] | **010** | [Form, Selector, Bottom-Sheet and IME Standards](phases/010-form-selector-bottom-sheet-and-ime-standards.md) | `v0.1.0` |
| [x] | **011** | [Accessibility Baseline and Reduced-Motion Contract](phases/011-accessibility-baseline-and-reduced-motion-contract.md) | `v0.1.0` |
| [x] | **012** | [Compose Preview and Screenshot Regression Infrastructure](phases/012-compose-preview-and-screenshot-regression-infrastructure.md) | `v0.1.0` |
| [x] | **013** | [Android Benchmark and Baseline-Profile Harness](phases/013-android-benchmark-and-baseline-profile-harness.md) | `v0.1.0` |
| [x] | **014** | [Windows Desktop Design and Interaction Baseline](phases/014-windows-desktop-design-and-interaction-baseline.md) | `v0.1.0` |
| [x] | **015** | [SQLDelight Two-Database Platform Gate](phases/015-sqldelight-two-database-platform-gate.md) | `v0.1.0` |

### M1 — Financial Foundations → `v0.2.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [x] | **016** | [Currency Model and Exact Money Representation](phases/016-currency-model-and-exact-money-representation.md) | `v0.2.0` |
| [x] | **017** | [Exact Exchange-Rate Facts](phases/017-exact-exchange-rate-facts.md) | `v0.2.0` |
| [x] | **018** | [Account Group Domain and Persistence](phases/018-account-group-domain-and-persistence.md) | `v0.2.0` |
| [x] | **019** | [Account Domain and Persistence](phases/019-account-domain-and-persistence.md) | `v0.2.0` |
| [x] | **020** | [Asset/Liability Classification and Account Behavior](phases/020-asset-liability-classification-and-account-behavior.md) | `v0.2.0` |
| [x] | **021** | [Account Visibility, Include-in-Totals and Historical Lifecycle](phases/021-account-visibility-include-in-totals-and-historical-lifecycle.md) | `v0.2.0` |
| [x] | **022** | [Opening Balance Persistence and Semantics](phases/022-opening-balance-persistence-and-semantics.md) | `v0.2.0` |
| [x] | **023** | [Account Balance Engine](phases/023-account-balance-engine.md) | `v0.2.0` |
| [x] | **024** | [Income Category Tree](phases/024-income-category-tree.md) | `v0.2.0` |
| [x] | **025** | [Expense Category Tree](phases/025-expense-category-tree.md) | `v0.2.0` |
| [x] | **026** | [Tags and Transaction Tagging Foundation](phases/026-tags-and-transaction-tagging-foundation.md) | `v0.2.0` |
| [x] | **027** | [Canonical Transaction Sign and Validation Model](phases/027-canonical-transaction-sign-and-validation-model.md) | `v0.2.0` |

### M2 — Transaction Entry and Transfer Parity → `v0.3.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [x] | **028** | [Income Transaction Persistence](phases/028-income-transaction-persistence.md) | `v0.3.0` |
| [x] | **029** | [Income Entry Experience](phases/029-income-entry-experience.md) | `v0.3.0` |
| [x] | **030** | [Expense Transaction Persistence](phases/030-expense-transaction-persistence.md) | `v0.3.0` |
| [x] | **031** | [Expense Rebate and Correction Semantics](phases/031-expense-rebate-and-correction-semantics.md) | `v0.3.0` |
| [x] | **032** | [Expense Entry Experience](phases/032-expense-entry-experience.md) | `v0.3.0` |
| [x] | **033** | [Paired Transfer Persistence](phases/033-paired-transfer-persistence.md) | `v0.3.0` |
| [x] | **034** | [Transfer Creation Service and Validation](phases/034-transfer-creation-service-and-validation.md) | `v0.3.0` |
| [x] | **035** | [Cross-Currency Transfer Facts](phases/035-cross-currency-transfer-facts.md) | `v0.3.0` |
| [x] | **036** | [Transfer Entry Experience](phases/036-transfer-entry-experience.md) | `v0.3.0` |
| [x] | **037** | [Transfer Editing and Atomic Replacement](phases/037-transfer-editing-and-atomic-replacement.md) | `v0.3.0` |
| [x] | **038** | [Transfer Deletion and Historical Integrity](phases/038-transfer-deletion-and-historical-integrity.md) | `v0.3.0` |
| [x] | **039** | [Transfer Fee Semantics and Transfer-as-Expense Policy](phases/039-transfer-fee-semantics-and-transfer-as-expense-policy.md) | `v0.3.0` |
| [ ] | **040** | [Hierarchical Category Picker](phases/040-hierarchical-category-picker.md) | `v0.3.0` |
| [ ] | **041** | [Grouped Account Picker](phases/041-grouped-account-picker.md) | `v0.3.0` |
| [ ] | **042** | [Tag Picker and Tag Chips](phases/042-tag-picker-and-tag-chips.md) | `v0.3.0` |
| [ ] | **043** | [Description and Payee Model](phases/043-description-and-payee-model.md) | `v0.3.0` |
| [ ] | **044** | [Autocomplete and Recent-Value Suggestions](phases/044-autocomplete-and-recent-value-suggestions.md) | `v0.3.0` |
| [ ] | **045** | [Financial Date, Optional Time and Time-Zone Semantics](phases/045-financial-date-optional-time-and-time-zone-semantics.md) | `v0.3.0` |
| [ ] | **046** | [Input Order, Continuous Entry and IME Flow](phases/046-input-order-continuous-entry-and-ime-flow.md) | `v0.3.0` |
| [ ] | **047** | [Transaction Template Domain](phases/047-transaction-template-domain.md) | `v0.3.0` |
| [ ] | **048** | [Bookmarks and Template UX](phases/048-bookmarks-and-template-ux.md) | `v0.3.0` |
| [ ] | **049** | [Transaction Detail Read Model](phases/049-transaction-detail-read-model.md) | `v0.3.0` |
| [ ] | **050** | [Transaction Detail Screen](phases/050-transaction-detail-screen.md) | `v0.3.0` |
| [ ] | **051** | [Unified Transaction Editing UX](phases/051-unified-transaction-editing-ux.md) | `v0.3.0` |
| [ ] | **052** | [Transaction Entry Experience Completion Gate](phases/052-transaction-entry-experience-completion-gate.md) | `v0.3.0` |

### M3 — Credit Cards, Debit Cards and Installments → `v0.4.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **053** | [Credit Card Profile Model](phases/053-credit-card-profile-model.md) | `v0.4.0` |
| [ ] | **054** | [Credit Card Billing-Cycle Engine](phases/054-credit-card-billing-cycle-engine.md) | `v0.4.0` |
| [ ] | **055** | [Card Expense Recognition Policies](phases/055-card-expense-recognition-policies.md) | `v0.4.0` |
| [ ] | **056** | [Card Outstanding and Payable Engine](phases/056-card-outstanding-and-payable-engine.md) | `v0.4.0` |
| [ ] | **057** | [Credit Card Purchase Presentation](phases/057-credit-card-purchase-presentation.md) | `v0.4.0` |
| [ ] | **058** | [Card Settlement Persistence](phases/058-card-settlement-persistence.md) | `v0.4.0` |
| [ ] | **059** | [Manual Card Settlement Experience](phases/059-manual-card-settlement-experience.md) | `v0.4.0` |
| [ ] | **060** | [Automatic Card Settlement Rule](phases/060-automatic-card-settlement-rule.md) | `v0.4.0` |
| [ ] | **061** | [Card Settlement Editing and Edge Cases](phases/061-card-settlement-editing-and-edge-cases.md) | `v0.4.0` |
| [ ] | **062** | [Debit Card Profile Model](phases/062-debit-card-profile-model.md) | `v0.4.0` |
| [ ] | **063** | [Debit Card Purchase Semantics](phases/063-debit-card-purchase-semantics.md) | `v0.4.0` |
| [ ] | **064** | [Debit Card Entry and Usage Experience](phases/064-debit-card-entry-and-usage-experience.md) | `v0.4.0` |
| [ ] | **065** | [Installment Plan Financial Model](phases/065-installment-plan-financial-model.md) | `v0.4.0` |
| [ ] | **066** | [Installment Schedule Materialization and Editing](phases/066-installment-schedule-materialization-and-editing.md) | `v0.4.0` |
| [ ] | **067** | [Installment Entry and Plan Experience](phases/067-installment-entry-and-plan-experience.md) | `v0.4.0` |
| [ ] | **068** | [Cards, Debit Cards and Installments Completion Gate](phases/068-cards-debit-cards-and-installments-completion-gate.md) | `v0.4.0` |

### M4 — Periods, Budgets and Automation → `v0.5.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **069** | [Household Period Engine](phases/069-household-period-engine.md) | `v0.5.0` |
| [ ] | **070** | [Month-Start Semantics](phases/070-month-start-semantics.md) | `v0.5.0` |
| [ ] | **071** | [Week-Start Semantics](phases/071-week-start-semantics.md) | `v0.5.0` |
| [ ] | **072** | [Budget Carry-Over Policy](phases/072-budget-carry-over-policy.md) | `v0.5.0` |
| [ ] | **073** | [Budget Definitions](phases/073-budget-definitions.md) | `v0.5.0` |
| [ ] | **074** | [Budget Period Overrides](phases/074-budget-period-overrides.md) | `v0.5.0` |
| [ ] | **075** | [Budget Progress Query and Experience](phases/075-budget-progress-query-and-experience.md) | `v0.5.0` |
| [ ] | **076** | [Budget Settings Experience](phases/076-budget-settings-experience.md) | `v0.5.0` |
| [ ] | **077** | [Automation Rule Domain](phases/077-automation-rule-domain.md) | `v0.5.0` |
| [ ] | **078** | [Automation Occurrence Identity and Retry Safety](phases/078-automation-occurrence-identity-and-retry-safety.md) | `v0.5.0` |
| [ ] | **079** | [Recurring Income and Expense Materialization](phases/079-recurring-income-and-expense-materialization.md) | `v0.5.0` |
| [ ] | **080** | [Recurring Transfer Materialization](phases/080-recurring-transfer-materialization.md) | `v0.5.0` |
| [ ] | **081** | [Repeat Schedule Editor and Future Preview](phases/081-repeat-schedule-editor-and-future-preview.md) | `v0.5.0` |
| [ ] | **082** | [Android WorkManager Automation Execution](phases/082-android-workmanager-automation-execution.md) | `v0.5.0` |
| [ ] | **083** | [Automation History and Attention UX](phases/083-automation-history-and-attention-ux.md) | `v0.5.0` |
| [ ] | **084** | [Periods, Budgets and Automation Completion Gate](phases/084-periods-budgets-and-automation-completion-gate.md) | `v0.5.0` |

### M5 — Daily Ledger, Calendar and Search → `v0.6.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **085** | [Daily Ledger Read Model](phases/085-daily-ledger-read-model.md) | `v0.6.0` |
| [ ] | **086** | [Daily Ledger Experience](phases/086-daily-ledger-experience.md) | `v0.6.0` |
| [ ] | **087** | [Daily Date Navigation and Swipe Behavior](phases/087-daily-date-navigation-and-swipe-behavior.md) | `v0.6.0` |
| [ ] | **088** | [Calendar Aggregate Query](phases/088-calendar-aggregate-query.md) | `v0.6.0` |
| [ ] | **089** | [Calendar Experience](phases/089-calendar-experience.md) | `v0.6.0` |
| [ ] | **090** | [Daily Notes Domain and Persistence](phases/090-daily-notes-domain-and-persistence.md) | `v0.6.0` |
| [ ] | **091** | [Daily Notes Experience](phases/091-daily-notes-experience.md) | `v0.6.0` |
| [ ] | **092** | [Monthly Ledger Query](phases/092-monthly-ledger-query.md) | `v0.6.0` |
| [ ] | **093** | [Monthly Ledger Experience](phases/093-monthly-ledger-experience.md) | `v0.6.0` |
| [ ] | **094** | [Total Summary Query Foundation](phases/094-total-summary-query-foundation.md) | `v0.6.0` |
| [ ] | **095** | [Total Summary Experience](phases/095-total-summary-experience.md) | `v0.6.0` |
| [ ] | **096** | [Search Query Engine](phases/096-search-query-engine.md) | `v0.6.0` |
| [ ] | **097** | [Search and Compound Filter Experience](phases/097-search-and-compound-filter-experience.md) | `v0.6.0` |
| [ ] | **098** | [Ledger, Calendar and Search Completion Gate](phases/098-ledger-calendar-and-search-completion-gate.md) | `v0.6.0` |

### M6 — Household Analytics and Drill-Down → `v0.7.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **099** | [Stats Period and Metric Read Model](phases/099-stats-period-and-metric-read-model.md) | `v0.7.0` |
| [ ] | **100** | [Charting Foundation and PFETL Chart Wrappers](phases/100-charting-foundation-and-pfetl-chart-wrappers.md) | `v0.7.0` |
| [ ] | **101** | [Income Analytics Experience](phases/101-income-analytics-experience.md) | `v0.7.0` |
| [ ] | **102** | [Expense Analytics Experience](phases/102-expense-analytics-experience.md) | `v0.7.0` |
| [ ] | **103** | [Category Drill-Down Query and Trend](phases/103-category-drill-down-query-and-trend.md) | `v0.7.0` |
| [ ] | **104** | [Category Detail and Trend Experience](phases/104-category-detail-and-trend-experience.md) | `v0.7.0` |
| [ ] | **105** | [Budget Analytics Summary](phases/105-budget-analytics-summary.md) | `v0.7.0` |
| [ ] | **106** | [Account Summary Analytics](phases/106-account-summary-analytics.md) | `v0.7.0` |
| [ ] | **107** | [Upcoming Obligations Preview](phases/107-upcoming-obligations-preview.md) | `v0.7.0` |
| [ ] | **108** | [Analytics Experience and Accessibility Gate](phases/108-analytics-experience-and-accessibility-gate.md) | `v0.7.0` |

### M7 — Account Workspaces → `v0.8.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **109** | [Accounts Overview Read Model](phases/109-accounts-overview-read-model.md) | `v0.8.0` |
| [ ] | **110** | [Accounts Overview Experience](phases/110-accounts-overview-experience.md) | `v0.8.0` |
| [ ] | **111** | [Account Detail Shell and Scoped Query Contract](phases/111-account-detail-shell-and-scoped-query-contract.md) | `v0.8.0` |
| [ ] | **112** | [Account Daily Workspace](phases/112-account-daily-workspace.md) | `v0.8.0` |
| [ ] | **113** | [Account Monthly Workspace](phases/113-account-monthly-workspace.md) | `v0.8.0` |
| [ ] | **114** | [Account Annual Workspace](phases/114-account-annual-workspace.md) | `v0.8.0` |
| [ ] | **115** | [Credit and Debit Specialized Account Workspaces](phases/115-credit-and-debit-specialized-account-workspaces.md) | `v0.8.0` |
| [ ] | **116** | [Account Analytics and Drill-Down](phases/116-account-analytics-and-drill-down.md) | `v0.8.0` |
| [ ] | **117** | [Account Workspace Completion Gate](phases/117-account-workspace-completion-gate.md) | `v0.8.0` |

### M8 — Retained Financial Evidence → `v0.9.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **118** | [Evidence Database Schema and Provenance Model](phases/118-evidence-database-schema-and-provenance-model.md) | `v0.9.0` |
| [ ] | **119** | [Streaming SHA-256 and Chunked BLOB Retention](phases/119-streaming-sha-256-and-chunked-blob-retention.md) | `v0.9.0` |
| [ ] | **120** | [Evidence Reconstruction and Verification Service](phases/120-evidence-reconstruction-and-verification-service.md) | `v0.9.0` |
| [ ] | **121** | [Recoverable Cross-Database Evidence Link Protocol](phases/121-recoverable-cross-database-evidence-link-protocol.md) | `v0.9.0` |
| [ ] | **122** | [Android Evidence Picker and Import Experience](phases/122-android-evidence-picker-and-import-experience.md) | `v0.9.0` |
| [ ] | **123** | [Evidence Browse and Metadata Experience](phases/123-evidence-browse-and-metadata-experience.md) | `v0.9.0` |
| [ ] | **124** | [Evidence Preview and Save-Original](phases/124-evidence-preview-and-save-original.md) | `v0.9.0` |
| [ ] | **125** | [Evidence Deduplication, Orphan Scan and Integrity Hardening](phases/125-evidence-deduplication-orphan-scan-and-integrity-hardening.md) | `v0.9.0` |
| [ ] | **126** | [Evidence Experience, Accessibility and Performance Gate](phases/126-evidence-experience-accessibility-and-performance-gate.md) | `v0.9.0` |

### M9 — Settings, Import/Export and Product Operations → `v0.10.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **127** | [Typed Household and Device Settings Architecture](phases/127-typed-household-and-device-settings-architecture.md) | `v0.10.0` |
| [ ] | **128** | [Account and Group Settings Experience](phases/128-account-and-group-settings-experience.md) | `v0.10.0` |
| [ ] | **129** | [Account Inclusion, Visibility and Transfer-Expense Settings UX](phases/129-account-inclusion-visibility-and-transfer-expense-settings-ux.md) | `v0.10.0` |
| [ ] | **130** | [Category and Tag Settings Experience](phases/130-category-and-tag-settings-experience.md) | `v0.10.0` |
| [ ] | **131** | [Transaction Input Preferences](phases/131-transaction-input-preferences.md) | `v0.10.0` |
| [ ] | **132** | [Start Screen, Date Swipe and Navigation Preferences](phases/132-start-screen-date-swipe-and-navigation-preferences.md) | `v0.10.0` |
| [ ] | **133** | [Period and Carry-Over Settings Experience](phases/133-period-and-carry-over-settings-experience.md) | `v0.10.0` |
| [ ] | **134** | [Main and Sub-Currency Settings Experience](phases/134-main-and-sub-currency-settings-experience.md) | `v0.10.0` |
| [ ] | **135** | [Semantic Income/Expense Color Preferences](phases/135-semantic-income-expense-color-preferences.md) | `v0.10.0` |
| [ ] | **136** | [Theme System, Light, Dark and Dynamic Color](phases/136-theme-system-light-dark-and-dynamic-color.md) | `v0.10.0` |
| [ ] | **137** | [Canonical Data Export Model](phases/137-canonical-data-export-model.md) | `v0.10.0` |
| [ ] | **138** | [Android Share and File Export Experience](phases/138-android-share-and-file-export-experience.md) | `v0.10.0` |
| [ ] | **139** | [Excel Export](phases/139-excel-export.md) | `v0.10.0` |
| [ ] | **140** | [Structured Excel Import Parser and Validation](phases/140-structured-excel-import-parser-and-validation.md) | `v0.10.0` |
| [ ] | **141** | [Structured Excel Import Dry-Run and Commit UX](phases/141-structured-excel-import-dry-run-and-commit-ux.md) | `v0.10.0` |
| [ ] | **142** | [Reset Contents Only](phases/142-reset-contents-only.md) | `v0.10.0` |
| [ ] | **143** | [Complete Reset](phases/143-complete-reset.md) | `v0.10.0` |
| [ ] | **144** | [More, Help and Diagnostics Hub](phases/144-more-help-and-diagnostics-hub.md) | `v0.10.0` |
| [ ] | **145** | [Settings and Product Operations UX Completion Gate](phases/145-settings-and-product-operations-ux-completion-gate.md) | `v0.10.0` |

### M10 — Android Security and Privacy → `v0.11.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **146** | [Android PIN Enrollment and Verification](phases/146-android-pin-enrollment-and-verification.md) | `v0.11.0` |
| [ ] | **147** | [BiometricPrompt and Keystore-Protected Secrets](phases/147-biometricprompt-and-keystore-protected-secrets.md) | `v0.11.0` |
| [ ] | **148** | [Auto-Lock and Reauthentication Policy](phases/148-auto-lock-and-reauthentication-policy.md) | `v0.11.0` |
| [ ] | **149** | [Privacy, Logging, Recents and Temporary-File Hardening](phases/149-privacy-logging-recents-and-temporary-file-hardening.md) | `v0.11.0` |
| [ ] | **150** | [Android Security Threat and UX Gate](phases/150-android-security-threat-and-ux-gate.md) | `v0.11.0` |

### M11 — Coordinated Snapshot, Backup and Recovery → `v0.12.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **151** | [Household Write Gate and Database Quiescence](phases/151-household-write-gate-and-database-quiescence.md) | `v0.12.0` |
| [ ] | **152** | [Safe Two-Database Snapshot Creation](phases/152-safe-two-database-snapshot-creation.md) | `v0.12.0` |
| [ ] | **153** | [Snapshot Manifest and Database Integrity Contract](phases/153-snapshot-manifest-and-database-integrity-contract.md) | `v0.12.0` |
| [ ] | **154** | [Evidence Inventory in Snapshot Manifest](phases/154-evidence-inventory-in-snapshot-manifest.md) | `v0.12.0` |
| [ ] | **155** | [Portable Snapshot Encryption Format](phases/155-portable-snapshot-encryption-format.md) | `v0.12.0` |
| [ ] | **156** | [Snapshot Restore Staging and Validation](phases/156-snapshot-restore-staging-and-validation.md) | `v0.12.0` |
| [ ] | **157** | [Coordinated Live Replacement and Rollback](phases/157-coordinated-live-replacement-and-rollback.md) | `v0.12.0` |
| [ ] | **158** | [Recovery Hardening and Corruption Drills](phases/158-recovery-hardening-and-corruption-drills.md) | `v0.12.0` |
| [ ] | **159** | [Local Backup, Restore and Retention Experience](phases/159-local-backup-restore-and-retention-experience.md) | `v0.12.0` |
| [ ] | **160** | [Large Evidence Snapshot and Recovery Performance Gate](phases/160-large-evidence-snapshot-and-recovery-performance-gate.md) | `v0.12.0` |

### M12 — Google Drive Backup Publication → `v0.13.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **161** | [Google Drive Authentication and App Folder](phases/161-google-drive-authentication-and-app-folder.md) | `v0.13.0` |
| [ ] | **162** | [Resumable Encrypted Snapshot Upload](phases/162-resumable-encrypted-snapshot-upload.md) | `v0.13.0` |
| [ ] | **163** | [Automatic Daily Drive Publication](phases/163-automatic-daily-drive-publication.md) | `v0.13.0` |
| [ ] | **164** | [Drive Backup Status, Retention and Failure UX](phases/164-drive-backup-status-retention-and-failure-ux.md) | `v0.13.0` |

### M13 — Windows Read-Only Companion → `v0.14.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **165** | [Windows Structural Read-Only Enforcement](phases/165-windows-structural-read-only-enforcement.md) | `v0.14.0` |
| [ ] | **166** | [Windows Snapshot Acquisition, Decryption and Staging](phases/166-windows-snapshot-acquisition-decryption-and-staging.md) | `v0.14.0` |
| [ ] | **167** | [Premium Windows Navigation and Layout Shell](phases/167-premium-windows-navigation-and-layout-shell.md) | `v0.14.0` |
| [ ] | **168** | [Windows Transactions, Search and Calendar](phases/168-windows-transactions-search-and-calendar.md) | `v0.14.0` |
| [ ] | **169** | [Windows Accounts Workspace](phases/169-windows-accounts-workspace.md) | `v0.14.0` |
| [ ] | **170** | [Windows Analytics Workspace](phases/170-windows-analytics-workspace.md) | `v0.14.0` |
| [ ] | **171** | [Windows Evidence Browser](phases/171-windows-evidence-browser.md) | `v0.14.0` |
| [ ] | **172** | [Windows Security, Packaging, Performance and Accessibility Gate](phases/172-windows-security-packaging-performance-and-accessibility-gate.md) | `v0.14.0` |

### M14 — Money Manager MMBAK Migration → `v0.15.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **173** | [MMBAK Reader, Fingerprint and Safety Boundary](phases/173-mmbak-reader-fingerprint-and-safety-boundary.md) | `v0.15.0` |
| [ ] | **174** | [Migration Provenance and Idempotent Entity Map](phases/174-migration-provenance-and-idempotent-entity-map.md) | `v0.15.0` |
| [ ] | **175** | [MMBAK Accounts, Groups and Currency Migration](phases/175-mmbak-accounts-groups-and-currency-migration.md) | `v0.15.0` |
| [ ] | **176** | [MMBAK Account Behavior, Credit and Debit Link Migration](phases/176-mmbak-account-behavior-credit-and-debit-link-migration.md) | `v0.15.0` |
| [ ] | **177** | [MMBAK Categories and Historical Reference Preservation](phases/177-mmbak-categories-and-historical-reference-preservation.md) | `v0.15.0` |
| [ ] | **178** | [MMBAK Income, Expense, Rebate and Opening-Balance Migration](phases/178-mmbak-income-expense-rebate-and-opening-balance-migration.md) | `v0.15.0` |
| [ ] | **179** | [MMBAK Paired Transfer Migration](phases/179-mmbak-paired-transfer-migration.md) | `v0.15.0` |
| [ ] | **180** | [MMBAK Transfer Fee Group Migration](phases/180-mmbak-transfer-fee-group-migration.md) | `v0.15.0` |
| [ ] | **181** | [MMBAK Credit, Debit and Installment-State Migration](phases/181-mmbak-credit-debit-and-installment-state-migration.md) | `v0.15.0` |
| [ ] | **182** | [MMBAK Budgets, Tags and Remaining Used State Migration](phases/182-mmbak-budgets-tags-and-remaining-used-state-migration.md) | `v0.15.0` |
| [ ] | **183** | [MMBAK Photos into Canonical Evidence](phases/183-mmbak-photos-into-canonical-evidence.md) | `v0.15.0` |
| [ ] | **184** | [Longitudinal MMBAK Idempotence and Change Detection](phases/184-longitudinal-mmbak-idempotence-and-change-detection.md) | `v0.15.0` |
| [ ] | **185** | [MMBAK Migration Dry-Run, Review and Rollback UX](phases/185-mmbak-migration-dry-run-review-and-rollback-ux.md) | `v0.15.0` |

### M15 — Reconciliation and Money Manager Parity Certification → `v1.0.0-beta.1`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **186** | [Structural Reconciliation](phases/186-structural-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **187** | [Account Balance Reconciliation](phases/187-account-balance-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **188** | [Income and Expense Reconciliation](phases/188-income-and-expense-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **189** | [Transfer, Fee and Opening-Balance Reconciliation](phases/189-transfer-fee-and-opening-balance-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **190** | [Cards, Debit Cards, Installments, Budgets and Currency Reconciliation](phases/190-cards-debit-cards-installments-budgets-and-currency-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **191** | [Evidence and Snapshot Recovery Reconciliation](phases/191-evidence-and-snapshot-recovery-reconciliation.md) | `v1.0.0-beta.1` |
| [ ] | **192** | [Behavioral Workflow Parity Audit](phases/192-behavioral-workflow-parity-audit.md) | `v1.0.0-beta.1` |
| [ ] | **193** | [Live-Screenshot UX Flow and Modernization Audit](phases/193-live-screenshot-ux-flow-and-modernization-audit.md) | `v1.0.0-beta.1` |
| [ ] | **194** | [Production Money Manager Replacement Gate](phases/194-production-money-manager-replacement-gate.md) | `v1.0.0-beta.1` |

### M16 — Android Production Quality Certification → `v1.0.0-rc.1`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **195** | [Critical-Journey Macrobenchmark Suite](phases/195-critical-journey-macrobenchmark-suite.md) | `v1.0.0-rc.1` |
| [ ] | **196** | [Baseline Profile and Startup Optimization](phases/196-baseline-profile-and-startup-optimization.md) | `v1.0.0-rc.1` |
| [ ] | **197** | [Large-Data, Memory and Recomposition Hardening](phases/197-large-data-memory-and-recomposition-hardening.md) | `v1.0.0-rc.1` |
| [ ] | **198** | [Full Accessibility, Large-Text and Input Certification](phases/198-full-accessibility-large-text-and-input-certification.md) | `v1.0.0-rc.1` |
| [ ] | **199** | [Premium Visual, Motion and Haptic Certification](phases/199-premium-visual-motion-and-haptic-certification.md) | `v1.0.0-rc.1` |

### M17 — PFETL Ecosystem Integration and Production Cutover → `v1.0.0`

| Done | Phase | Implementation phase | Target release |
|---|---:|---|---|
| [ ] | **200** | [Versioned Household First-Party Read Contract](phases/200-versioned-household-first-party-read-contract.md) | `v1.0.0` |
| [ ] | **201** | [PFETL Core Household Adapter via Fresh Core Archaeology](phases/201-pfetl-core-household-adapter-via-fresh-core-archaeology.md) | `v1.0.0` |
| [ ] | **202** | [PFETL Core Regression Reconciliation](phases/202-pfetl-core-regression-reconciliation.md) | `v1.0.0` |
| [ ] | **203** | [Analytics Studio End-to-End Validation via Fresh Studio Archaeology](phases/203-analytics-studio-end-to-end-validation-via-fresh-studio-archaeology.md) | `v1.0.0` |
| [ ] | **204** | [Production Cutover, Rollback and Money Manager Retirement](phases/204-production-cutover-rollback-and-money-manager-retirement.md) | `v1.0.0` |

---
## 34. Final authority statement

This `.plan/README.md` and the numbered phase files under `.plan/phases/` supersede every earlier PFETL Household B0 pack, architecture-freeze pack, 24-phase plan, 50-phase plan, 120-phase plan and prior “final” plan.

The live Money Manager screenshots and private `.mmbak` backups were archaeology inputs used to produce this authority. They are **not** routine implementation dependencies. They are needed again only for private migration/reconciliation execution and any explicitly approved forensic re-check.

For normal implementation:

```text
.plan/README.md
+ .plan/phases/<active-phase>.md
+ current repository
= sufficient authority
```

If future reality contradicts this authority, use the Architecture Amendment Protocol. Never silently fork the architecture.
