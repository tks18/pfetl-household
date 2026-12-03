# Phase 144 - More, Help and Diagnostics Hub

**Target release:** `v0.10.0`  
**Expected effort:** 4-6 focused hours  
**Previous:** Phase 143 - Complete Reset  
**Next:** Phase 145 - Settings and Product Operations UX Completion Gate

## 1. Outcome
Create a compact More/Help/Diagnostics hub that routes to M9 administration and operational capabilities, exposes useful health information, and never becomes a second implementation of export/import/reset logic.

## 2. Information architecture
Suggested groups:

```text
Settings
  Accounts & Groups
  Categories & Tags
  Transaction Input
  Navigation
  Period & Carry-over
  Currency Roles
  Appearance

Data & Operations
  Export
  Import
  Reset Contents Only
  Complete Reset

Help & Diagnostics
  App/version information
  Database health
  Evidence integrity summary
  Export/import schema versions
  Support/help text
```

Use actual product navigation vocabulary.

## 3. Hub role
The hub owns discovery/navigation only. Each row delegates to the existing phase-owned screen/use case.

No reset SQL, export writer or SettingsRepository mutation belongs in the hub ViewModel.

## 4. Diagnostics read model
Create a bounded read-only diagnostics model such as:

```text
app version/build
household DB schema/user version
evidence DB schema version
HouseholdSettings schema version
export schema version
last known evidence integrity summary or lightweight count
basic record counts
background worker status summary where cheap
```

Never include secret/private content.

## 5. Fresh health checks
Expensive integrity scans are not run automatically every time More opens. Provide a deliberate `Run diagnostics` action for checks that may take time.

## 6. Diagnostic severity
Use typed states:

```text
OK
INFO
WARNING
ERROR
```

with actionable descriptions. Color supplements labels, not replaces them.

## 7. Evidence diagnostics
Reuse Phase-125 scanner in metadata-only mode by default. Full byte rehash is a separate deliberate action if exposed at all.

## 8. Database integrity
Use safe SQLite integrity/foreign-key checks appropriate for current adapters. Do not freeze UI while scanning large DBs.

## 9. Settings diagnostics
Validate current HouseholdSettings references and device preference decode state. A corrupted setting should produce actionable repair/reset guidance rather than crashing the More screen.

## 10. Import/export diagnostics
Display supported schema versions and optionally last operation result metadata if the app already persists non-sensitive operation history. Do not create a new logging database solely for M9.

## 11. Help content
Keep help local, concise and task-oriented. Explain high-risk distinctions such as:

- export vs backup;
- Reset Contents vs Complete Reset;
- main currency role vs Account currency;
- plaintext export warning.

## 12. About information
Expose app version/build/license/open-source acknowledgements if existing product conventions support it. No hidden debug-only identifiers in release UI unless useful for support.

## 13. Copy diagnostics
If offering `Copy diagnostics`, produce sanitized text containing only non-sensitive metadata. Exclude:

- transaction descriptions/payees/notes;
- Account names if considered private;
- file paths/URIs;
- evidence filenames/hashes if unnecessary;
- tokens/credentials;
- PIN/security state.

## 14. Async state
Diagnostics ViewModel exposes per-check progress/result and supports cancellation where safe. Opening More remains instant.

## 15. Failure behavior
A failed diagnostic check is itself a result. It must not crash the page or label unknown state as healthy.

## 16. Files/symbols
Likely:

```text
androidApp/.../more/MoreScreen.kt
androidApp/.../more/MoreViewModel.kt
shared/.../diagnostics/domain/ProductDiagnostics.kt
shared/.../diagnostics/application/RunProductDiagnostics.kt
shared/.../diagnostics/application/BuildSanitizedDiagnosticText.kt
```

## 17. Accessibility
Navigation rows have clear labels/descriptions; destructive operations are visually separated but still accessible. Diagnostic severity includes text. 200% font and TalkBack traversal must remain usable.

## 18. Performance
Opening More should not query transaction history or hash evidence. Only lightweight cached/count metadata loads initially.

## 19. Tests
Cover navigation destinations, lightweight open performance, diagnostic severity mapping, failed check handling, evidence metadata-only scan, sanitized copied output and absence of private fields.

## 20. Manual QA
Open More on small and large fixture, run diagnostics, rotate/recreate, copy diagnostics and inspect text, navigate through every M9 settings/operation row, and ensure back navigation is consistent.

## 21. Non-goals
No remote support upload, telemetry backend, cloud account page, plugin marketplace, log viewer or developer console.

## 22. Completion checklist
- [ ] all M9 capabilities discoverable from one coherent hub;
- [ ] hub contains no duplicate business logic;
- [ ] diagnostics are typed/read-only/sanitized;
- [ ] expensive checks are explicit async actions;
- [ ] help explains destructive/export boundaries;
- [ ] accessibility/performance tests pass.

## 23. Handoff to Phase 145
All M9 functionality is now implemented. Phase 145 performs end-to-end certification across settings ownership, export/import round-trip, destructive reset recovery, diagnostics, accessibility and financial non-regression.
