# Phase 127 - Typed Household and Device Settings Architecture

**Target release:** `v0.10.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 126 - Evidence Experience, Accessibility and Performance Gate  
**Next:** Phase 128 - Account and Group Settings Experience  
**Risk:** High architecture boundary  
**Runtime behavior change:** typed settings become first-class observable state  
**Persistence change:** `household.db` semantic settings + Android DataStore device preferences

## 1. Outcome
Create the settings architecture that every remaining M9 phase must use. The implementation must make ownership, persistence, portability, versioning, defaults, and mutation behavior explicit enough that no later setting can be added by dropping an arbitrary key into a map.

At completion an implementation agent can answer, for any M9 control:

1. who owns the setting;
2. whether it is financial/domain semantics or device presentation;
3. where it persists;
4. whether it travels with snapshots/export;
5. which typed repository mutates it;
6. which existing engine consumes it;
7. what the fresh-install default is;
8. what happens when persistence fails.

## 2. Inherited authority
Do not reopen these decisions:

- Phase 021 owns Account lifecycle, selector visibility and `includeInTotals`.
- Phase 039 owns transfer-as-expense reporting semantics.
- Phase 046 owns transaction input ordering/continuous-entry behavior contracts.
- Phase 069-072 own period, month-start, week-start and carry-over semantics.
- Phase 073-076 own Budget definition/progress/settings behavior.
- Phase 099 owns analytics contribution semantics.
- Phase 118-126 own `household_evidence.db`; settings do not move evidence ownership.
- `household.db` remains canonical household/domain truth.
- Android is the authoring platform; Windows later consumes portable household state but does not own Android-only ergonomics.

## 3. Three ownership classes
Use exactly these conceptual classes:

```text
Household semantic setting
→ affects interpretation/reporting/portable household behavior
→ persisted in household.db
→ included in snapshot/restore and structured export where applicable

Device preference
→ affects one device's presentation/ergonomics only
→ persisted in Android DataStore
→ excluded from household snapshot and financial export

Product operation
→ import/export/reset/backup/diagnostics action
→ application use case
→ never represented as a setting value
```

A value may not be stored in two classes simultaneously.

## 4. Settings aggregate contract
Introduce one bounded immutable snapshot for portable semantic settings, for example:

```kotlin
data class HouseholdSettings(
    val schemaVersion: Int,
    val periodPolicy: HouseholdPeriodPolicy,
    val carryOverPolicy: CarryOverPolicy,
    val mainCurrencyId: CurrencyId,
    val subCurrencyIds: List<CurrencyId>,
    val transferExpensePolicy: TransferExpensePolicy,
    val updatedAt: Instant,
)
```

Do not blindly copy this exact constructor if an inherited type already owns one field. The implementation rule is more important: `HouseholdSettings` references existing typed domain values instead of recreating string enums.

## 5. What must NOT move into HouseholdSettings
The following stay with their existing aggregate/repository:

- Account name/group/classification/behavior/lifecycle/visibility/include-in-totals;
- CreditCardProfile close/due/autopay/recognition policy;
- DebitCardProfile funding-account link;
- Category hierarchy/lifecycle;
- Tag lifecycle;
- Budget definitions/overrides;
- Automation rules;
- Evidence retention configuration;
- transaction templates and user financial history.

Settings UI may navigate to those owners. It must not duplicate their fields into a singleton settings row.

## 6. Household settings persistence shape
Create an explicit singleton/versioned table rather than an untyped key/value bag. Suggested SQLDelight intent:

```sql
household_settings(
    singleton_id INTEGER PRIMARY KEY CHECK (singleton_id = 1),
    schema_version INTEGER NOT NULL,
    month_start_day INTEGER NOT NULL,
    week_start_day INTEGER NOT NULL,
    carry_over_mode TEXT NOT NULL,
    main_currency_id TEXT NOT NULL,
    transfer_expense_mode TEXT NOT NULL,
    updated_at TEXT NOT NULL
)
```

Sub-currencies should use an ordered child relation such as `household_sub_currency(currency_id, sort_order)` rather than comma-separated text.

Exact columns may be added in their owning phase, but Phase 127 establishes the migration/repository pattern.

## 7. Settings schema versioning
`schema_version` is a settings-contract version, not the SQLite user version. It exists so future snapshots/imports can reason about semantic settings evolution independently from physical database migrations.

Rules:

- increment only when the portable settings contract changes materially;
- migrations compile old persisted state to the newest typed snapshot;
- never branch business logic on old schema versions after repository load;
- unknown future versions fail as unsupported rather than silently defaulting.

## 8. Fresh-install bootstrap
Fresh database creation must produce a valid complete `HouseholdSettings` row before any consumer requests settings.

Defaults are code-owned constants with tests. Do not use nullable DB fields as implicit defaults.

Initial defaults should be explicitly named, for example:

```text
monthStartDay       = 1
weekStartDay        = locale/product default chosen by roadmap
carryOverPolicy     = current M4 default
mainCurrency        = bootstrap currency chosen during initial household setup
subCurrencies       = empty
transferExpense     = current canonical default
```

If main currency requires a Currency row, bootstrap ordering must create currency first and settings second in the same database initialization path.

## 9. Typed repository port
Introduce a repository port along these lines:

```kotlin
interface HouseholdSettingsRepository {
    fun observe(): Flow<HouseholdSettings>
    suspend fun get(): HouseholdSettings
    suspend fun update(transform: (HouseholdSettings) -> HouseholdSettings): HouseholdSettings
}
```

The actual API may use explicit mutation methods instead of a generic transform if that better protects invariants. What is forbidden is exposing raw SQL, string keys, or mutable state to UI.

## 10. Mutation transaction contract
A semantic settings write is atomic in `household.db`.

```text
validate candidate
→ begin DB transaction
→ persist parent + ordered child rows
→ commit
→ publish new observable snapshot
```

If any statement fails, previous settings remain effective and observers do not receive a half-new snapshot.

## 11. Android device preference model
Define a separate immutable Android preference snapshot, e.g.:

```kotlin
data class DevicePreferences(
    val themeMode: ThemeMode,
    val dynamicColorEnabled: Boolean,
    val startDestination: StartDestination,
    val dateSwipeEnabled: Boolean,
    val transactionInput: TransactionInputPreferences,
    val semanticColors: SemanticColorPreferences,
)
```

Only Android-owned types belong here. No CurrencyId, AccountId, Budget policy or financial methodology should be serialized to DataStore merely because the control appears in Settings UI.

## 12. DataStore adapter
Use typed serializers/adapters and closed enums. Avoid a free-form Preferences DataStore with dozens of magic string keys unless the repository already standardizes one safely.

Requirements:

- deterministic defaults when DataStore file is absent;
- malformed/unknown enum values surface a controlled recovery path;
- writes use one repository boundary;
- UI observes a Flow from that repository;
- no Composable directly accesses DataStore.

## 13. Device preference versioning
If Proto DataStore is used, reserve field numbers and evolve additively. If Preferences DataStore is retained, maintain one typed codec layer with explicit legacy-key migration.

Do not couple device preference version to HouseholdSettings schema version.

## 14. Application-layer façade
Create a Settings application façade or focused use cases so UI never coordinates SQL + DataStore directly.

At minimum expose:

- observe household settings;
- observe device preferences;
- update one semantic policy through typed command;
- update one device preference through typed command;
- load settings-page state with separate failure channels.

A screen that displays both stores may combine their read models in a ViewModel, but each write goes to its owning repository only.

## 15. Error vocabulary
Use typed failures such as:

```text
SettingsValidationError
SettingsPersistenceError
UnsupportedSettingsVersion
DevicePreferencePersistenceError
DevicePreferenceDecodeError
```

Do not convert all failures to `false` or a Snackbar string in the data layer.

## 16. Snapshot/export ownership
Portable household settings must be included when household state is snapshotted. Android device preferences must not.

Structured export added later in M9 may expose portable settings in a dedicated sheet/record. It must not export device theme or swipe preferences as household financial data.

## 17. Dependency direction
The permitted dependency graph is:

```text
Android Settings UI
        ↓
application use cases / repository ports
        ↓
shared domain contracts

SQLDelight adapter ───────────┘
Android DataStore adapter ───┘
```

`shared` must not import Android DataStore classes.

## 18. Composition-root wiring
Wire concrete repositories only in the existing composition roots. Do not create a static service locator or singleton `SettingsManager`.

Tests must be able to inject in-memory/fake repositories.

## 19. Process recreation
Both repositories must reproduce the latest committed state after process death. UI-only transient edits may use saved-state mechanisms, but committed settings are always reloaded from persistence.

## 20. Concurrency rule
Two simultaneous writes to the same semantic settings snapshot must not silently lose updates. Prefer repository serialization and/or database transaction/version checks.

For device preferences, DataStore's serialized update mechanism should be respected rather than read-modify-write in ViewModel memory.

## 21. Observability scope
Settings changes may produce local structured diagnostics with setting category and success/failure, but never log secret/security values or full exported data.

Do not introduce a second app-wide logging framework.

## 22. Files and symbols to create
Expected ownership, adapted to actual repository layout:

```text
shared/.../settings/domain/HouseholdSettings.kt
shared/.../settings/domain/SettingsErrors.kt
shared/.../settings/application/HouseholdSettingsRepository.kt
shared/.../settings/application/ObserveHouseholdSettings.kt
shared/.../settings/application/UpdateHouseholdSettings.kt
shared/.../settings/data/SqlDelightHouseholdSettingsRepository.kt
shared/.../sqldelight/.../household_settings.sq

androidApp/.../settings/data/DevicePreferencesRepository.kt
androidApp/.../settings/data/DataStoreDevicePreferencesRepository.kt
androidApp/.../settings/domain/DevicePreferences.kt
androidApp/.../composition/...
```

Use existing package conventions rather than inventing a new top-level architecture.

## 23. Existing files expected to change
Likely:

- SQLDelight schema/migration registration;
- shared composition root;
- Android composition root;
- snapshot manifest/coverage test if snapshot machinery enumerates tables;
- test fixtures/bootstrap builders.

## 24. Explicitly do not modify
Do not change:

- transaction sign equations;
- balance engine;
- card settlement math;
- Budget progress formula;
- M6 analytics inclusion logic;
- evidence storage schema;
- Windows implementation.

## 25. Automated tests
Add tests proving:

1. fresh database produces a complete valid HouseholdSettings snapshot;
2. semantic round-trip survives repository recreation;
3. sub-currency ordering round-trips exactly;
4. invalid candidate is rejected before persistence;
5. DB failure leaves previous semantic state intact;
6. semantic Flow emits only after successful commit;
7. device preference fresh defaults are deterministic;
8. device preference round-trip survives process/repository recreation;
9. malformed device enum follows explicit recovery behavior;
10. device setting mutation changes no financial table;
11. household setting snapshot is included in portable snapshot;
12. device preferences are excluded from household snapshot;
13. concurrent updates do not silently drop one writer.

## 26. Manual proof
On a debug build:

- change one semantic setting and one device preference;
- force-stop/relaunch;
- verify both persist;
- export/snapshot household state and inspect that only semantic settings travel;
- clear only app preference storage in a test environment and prove financial settings remain;
- simulate SQL write failure and verify UI still shows previous committed semantic value.

## 27. Non-goals
No:

- remote config;
- feature-flag service;
- cloud preference sync;
- arbitrary JSON settings editor;
- encrypted secret store;
- backup scheduler;
- security/PIN settings, which belong to M10;
- generic plugin system.

## 28. Completion checklist
- [ ] semantic vs device vs operation ownership is explicit;
- [ ] household settings are typed and SQL-backed;
- [ ] device preferences are typed and DataStore-backed;
- [ ] defaults are deterministic and tested;
- [ ] repository observation/writes are wired through application boundaries;
- [ ] portable snapshot includes only household semantics;
- [ ] no financial algorithm was duplicated or generalized;
- [ ] all tests and process-recreation proof pass.

## 29. Commit shape
Prefer one commit for the shared semantic-settings foundation and one for Android device-preference infrastructure if that matches repository conventions. Do not mix unrelated future UI work into this phase.

## 30. Handoff to Phase 128
Phase 128 may now build Account/Group settings screens by calling the existing Account and AccountGroup application services while using this phase only for global Settings-page composition. It must not move Account-owned fields into HouseholdSettings.
