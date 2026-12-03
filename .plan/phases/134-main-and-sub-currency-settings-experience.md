# Phase 134 - Main and Sub-Currency Settings Experience

**Target release:** `v0.10.0`  
**Expected effort:** 4-6 focused hours  
**Previous:** Phase 133 - Period and Carry-Over Settings Experience  
**Next:** Phase 135 - Semantic Income/Expense Color Preferences

## 1. Outcome
Add portable household currency-role settings that identify one main currency and an ordered set of sub-currencies for presentation/reporting without changing the denomination of any Account, Transaction, Budget or stored MoneyAmount.

## 2. Inherited financial authority
Reuse:

- Currency and exact-money contract from Phase 016;
- exact ExchangeRateFact from Phase 017;
- Account currency immutability from Phase 019;
- multi-currency query honesty from M5-M7;
- HouseholdSettings persistence from Phase 127.

## 3. Role model
Currency identity and currency role are separate concepts.

```text
Currency
→ financial denomination identity

MainCurrency
→ preferred household presentation/reporting base

SubCurrency
→ explicitly surfaced secondary household currency
```

Changing role never mutates Currency itself.

## 4. Invariants
Enforce:

- exactly one main currency after household bootstrap;
- main currency must reference an existing supported Currency;
- sub-currency list contains unique IDs;
- main currency cannot also appear in sub-currency list;
- sub-currency ordering is stable and explicit;
- archived/unsupported Currency handling follows existing Currency lifecycle rules.

## 5. Settings state
The screen should display:

```text
Main currency: INR
Sub-currencies:
1. USD
2. EUR
Available currencies: ...
```

Use CurrencyId internally, ISO/symbol/name for display.

## 6. Main-currency change semantics
A main-currency change affects only surfaces that explicitly request base-currency presentation after this phase.

It must not rewrite:

- `Account.currencyId`;
- Transaction currency;
- entered/account delta minor units;
- historical ExchangeRateFact;
- Budget currency;
- Evidence metadata.

## 7. Exact conversion rule
Any converted household total must require exact exchange-rate evidence under the Phase-017 contract.

If rate evidence is unavailable:

```text
Converted total = unavailable
```

Do not substitute zero, cached UI strings or floating approximation.

## 8. Effective-date question
Main currency itself is not historical methodology versioning in B1. It is the current preferred presentation base. Existing transactions remain denominated in original currencies.

No attempt is made to recreate what the user considered "main" on a historical date.

## 9. Sub-currency behavior
Sub-currencies determine which secondary currency cards/rows are promoted in supported UI surfaces. They do not exclude other currencies from storage or history.

An Account in a non-main/non-sub currency remains valid and queryable.

## 10. Ordering mutation
Reordering sub-currencies persists a dense sort order atomically with HouseholdSettings. UI should offer drag and accessible move up/down controls.

## 11. Removal behavior
Removing a sub-currency from the role list does not:

- remove the Currency;
- change Accounts;
- hide historical transactions globally;
- delete ExchangeRateFacts.

It only removes its promoted secondary role.

## 12. Candidate preview
Before changing main currency, show a concise consequence summary:

- existing Account denominations remain unchanged;
- converted totals may require exchange rates;
- no historical data is rewritten.

Do not run an expensive all-history conversion preview.

## 13. Repository update
Use one typed mutation such as:

```kotlin
UpdateCurrencyRoles(mainCurrencyId, orderedSubCurrencyIds)
```

Validate the complete candidate before writing either the singleton row or ordered child table.

## 14. Cross-store independence
These are household semantic settings in `household.db`. Device theme/locale formatting preferences remain separate.

## 15. Downstream integration contract
After commit, consumers that intentionally support main-currency views must resolve the role through HouseholdSettings instead of hard-coding a CurrencyId.

Do not retrofit every multi-currency surface in this phase unless the roadmap already assigns that consumer here.

## 16. Files and symbols
Likely:

```text
androidApp/.../settings/currency/CurrencyRoleSettingsScreen.kt
androidApp/.../settings/currency/CurrencyRoleSettingsViewModel.kt
shared/.../settings/application/UpdateCurrencyRoles.kt
shared/.../settings/application/ValidateCurrencyRoles.kt
SQLDelight ordered sub-currency relation from Phase 127
```

## 17. Tests
Prove:

1. exactly one main currency;
2. duplicate sub-currency rejected;
3. main duplicated in sub list rejected;
4. role order round-trips;
5. main change leaves Account/Transaction currencies unchanged;
6. missing FX returns unavailable rather than zero;
7. removing sub role does not delete Currency/history;
8. failed persistence leaves previous complete role set;
9. snapshot/export contains roles;
10. accessibility reorder path works.

## 18. Manual acceptance
Create at least two currencies and Accounts in each. Change main/sub roles, restart, inspect Accounts/Statistics surfaces that support role presentation, and confirm source amounts/Account currencies remain identical.

## 19. Non-goals
No automatic rate download, no historical base-currency restatement, no Account currency conversion, no MoneyAmount rewrite, no currency deletion.

## 20. Completion checklist
- [ ] role invariants are domain/application validated;
- [ ] role mutation is atomic;
- [ ] financial denomination history is untouched;
- [ ] exact FX requirement is preserved;
- [ ] unavailable conversion remains explicit;
- [ ] process/snapshot/manual tests pass.

## 21. Handoff to Phase 135
Currency-role semantics are complete. Phase 135 returns to Android-only presentation preferences and must not mix semantic colors with financial sign or transaction-kind logic.
