package io.github.tks18.pfetl.household.architecture

import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RestoreAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountIncludeInTotalsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountSelectorVisibilityUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateIncomeCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.MoveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.RenameCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.ReorderCategoriesUseCase
import io.github.tks18.pfetl.household.feature.categories.application.SetCategoryVisibilityUseCase
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryRepository
import io.github.tks18.pfetl.household.feature.tags.application.ArchiveTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.CreateTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.RenameTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.ReorderTagsUseCase
import io.github.tks18.pfetl.household.feature.tags.application.SetTagVisibilityUseCase
import io.github.tks18.pfetl.household.feature.tags.application.port.TagReadRepository
import io.github.tks18.pfetl.household.feature.tags.application.port.TagRepository
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceBoundaryArchitectureTest {
    @Test
    fun sharedCommonMainHasNoAndroidComposeOrJavaUiDependencies() {
        val repoRoot = findRepositoryRoot()
        val sharedBuildText = File(repoRoot, "shared/build.gradle.kts").readText()
        val buildViolations = SourceBoundaryValidator.validateSharedBuildGradle(sharedBuildText)
        assertEquals(emptyList(), buildViolations)

        val commonMainDir = File(repoRoot, "shared/src/commonMain/kotlin")
        val kotlinFiles = commonMainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(kotlinFiles.isNotEmpty(), "Expected Kotlin files inside shared/src/commonMain/kotlin.")

        val violations =
            kotlinFiles.flatMap { file ->
                val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')
                SourceBoundaryValidator.validateSharedCommonMainFile(
                    relativePath = normalizedPath,
                    content = file.readText(),
                )
            }

        assertEquals(emptyList(), violations, "Unexpected source boundary violations: $violations")
    }

    @Test
    fun currency_domain_has_no_android_dependency() {
        val currencyDomainFiles = findCurrencyDomainAndMoneyFiles()
        val violations =
            currencyDomainFiles.flatMap { (normalizedPath, content) ->
                SourceBoundaryValidator
                    .validateSharedCommonMainFile(normalizedPath, content)
                    .filter { it.contains("android.") || it.contains("androidx.") || it.contains("compose") }
            }
        assertEquals(emptyList(), violations)
    }

    @Test
    fun currency_domain_has_no_sqldelight_generated_type_dependency() {
        val currencyDomainFiles = findCurrencyDomainAndMoneyFiles()
        val violations =
            currencyDomainFiles.flatMap { (normalizedPath, content) ->
                SourceBoundaryValidator.validateSharedCommonMainFile(normalizedPath, content)
            }
        assertEquals(emptyList(), violations)
    }

    @Test
    fun canonical_money_uses_no_double_or_float() {
        val currencyDomainFiles = findCurrencyDomainAndMoneyFiles()
        val violations =
            currencyDomainFiles.flatMap { (normalizedPath, content) ->
                SourceBoundaryValidator
                    .validateSharedCommonMainFile(normalizedPath, content)
                    .filter { it.contains("floating-point") }
            }
        assertEquals(emptyList(), violations)
    }

    @Test
    fun desktopAppDoesNotDependOnAndroidWriterOrMutationPackages() {
        val repoRoot = findRepositoryRoot()
        val desktopBuildText = File(repoRoot, "desktopApp/build.gradle.kts").readText()
        val buildViolations = SourceBoundaryValidator.validateDesktopBuildGradle(desktopBuildText)
        assertEquals(emptyList(), buildViolations)

        val desktopMainDir = File(repoRoot, "desktopApp/src/jvmMain/kotlin")
        val kotlinFiles = desktopMainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(kotlinFiles.isNotEmpty(), "Expected Kotlin files inside desktopApp/src/jvmMain/kotlin.")

        val violations =
            kotlinFiles.flatMap { file ->
                val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')
                SourceBoundaryValidator.validateDesktopMainFile(
                    relativePath = normalizedPath,
                    content = file.readText(),
                )
            }

        assertEquals(emptyList(), violations, "Unexpected desktop boundary violations: $violations")
    }

    @Test
    fun architectureGuardRejectsSimulatedBoundaryViolations() {
        val packageRoot = "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household"
        val composeViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/BadUiLeak.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household

                    import androidx.compose.runtime.Composable
                    """.trimIndent(),
            )
        assertTrue(composeViolation.any { it.contains("import androidx.compose.") })

        val androidViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/BadAndroidLeak.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household

                    import android.content.Context
                    """.trimIndent(),
            )
        assertTrue(androidViolation.any { it.contains("import android.") })

        val foundationLeakViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/foundation/BadLeak.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.foundation

                    import io.github.tks18.pfetl.household.feature.accounts.Account
                    """.trimIndent(),
            )
        assertTrue(foundationLeakViolation.any { it.contains("feature.") })

        val moneyFloatViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/foundation/money/BadFloat.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.foundation.money

                    fun bad(amount: Long): Double = amount * 1.25
                    """.trimIndent(),
            )
        assertTrue(moneyFloatViolation.any { it.contains("floating-point") })

        val currencyDomainFloatViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/feature/currency/domain/BadCurrencyFloat.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.feature.currency.domain

                    val rate: Float = 1.5f
                    """.trimIndent(),
            )
        assertTrue(currencyDomainFloatViolation.any { it.contains("floating-point") })

        val currencyDomainSqlViolation =
            SourceBoundaryValidator.validateSharedCommonMainFile(
                relativePath = "$packageRoot/feature/currency/domain/BadCurrencySql.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.feature.currency.domain

                    import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
                    """.trimIndent(),
            )
        assertTrue(currencyDomainSqlViolation.any { it.contains("infrastructure.database.") })

        val desktopWriterViolation =
            SourceBoundaryValidator.validateDesktopMainFile(
                relativePath = "desktopApp/src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/BadDesktop.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.desktop

                    import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
                    """.trimIndent(),
            )
        assertTrue(desktopWriterViolation.any { it.contains("AndroidAppGraph") })

        val desktopCurrencyWriterViolation =
            SourceBoundaryValidator.validateDesktopMainFile(
                relativePath = "desktopApp/src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/BadCurrency.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.desktop

                    import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
                    """.trimIndent(),
            )
        assertTrue(desktopCurrencyWriterViolation.any { it.contains("CurrencyRepository") })

        val desktopExchangeRateWriterViolation =
            SourceBoundaryValidator.validateDesktopMainFile(
                relativePath = "desktopApp/src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/BadFx.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.desktop

                    import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateRepository
                    """.trimIndent(),
            )
        assertTrue(desktopExchangeRateWriterViolation.any { it.contains("ExchangeRateRepository") })

        val desktopAccountGroupWriterViolation =
            SourceBoundaryValidator.validateDesktopMainFile(
                relativePath =
                    "desktopApp/src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/BadAccountGroup.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.desktop

                    import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupRepository
                    """.trimIndent(),
            )
        assertTrue(desktopAccountGroupWriterViolation.any { it.contains("AccountGroupRepository") })

        val accountGroupTaxonomyLeak =
            SourceBoundaryValidator.validateAccountGroupDomainFile(
                relativePath = "$packageRoot/feature/accounts/domain/BadAccountGroupTaxonomy.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.feature.accounts.domain

                    enum class GroupClassification { ASSET, LIABILITY }
                    data class BadGroup(val groupType: Int, val behavior: String)
                    """.trimIndent(),
            )
        assertTrue(accountGroupTaxonomyLeak.isNotEmpty())

        val desktopAccountWriterViolation =
            SourceBoundaryValidator.validateDesktopMainFile(
                relativePath = "desktopApp/src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/BadAccount.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.desktop

                    import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
                    """.trimIndent(),
            )
        assertTrue(desktopAccountWriterViolation.any { it.contains("AccountRepository") })

        val accountFutureLeak =
            SourceBoundaryValidator.validateAccountDomainFile(
                relativePath = "$packageRoot/feature/accounts/domain/BadAccount.kt",
                content =
                    """
                    package io.github.tks18.pfetl.household.feature.accounts.domain

                    data class BadAccount(val openingBalance: Long, val creditCardClosingDay: Int)
                    """.trimIndent(),
            )
        assertTrue(accountFutureLeak.isNotEmpty())
    }

    @Test
    fun account_group_domain_is_organization_only_without_financial_or_numeric_type_semantics() {
        val repoRoot = findRepositoryRoot()
        val accountsDomainDir =
            File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/accounts/domain")
        val groupDomainFiles =
            accountsDomainDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" && it.name.startsWith("AccountGroup") }
                .toList()
        assertTrue(groupDomainFiles.isNotEmpty(), "Expected AccountGroup domain files.")

        val groupViolations =
            groupDomainFiles.flatMap { file ->
                val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')
                SourceBoundaryValidator.validateAccountGroupDomainFile(
                    relativePath = normalizedPath,
                    content = file.readText(),
                )
            }
        assertEquals(emptyList(), groupViolations, "Unexpected account group domain violations: $groupViolations")

        val accountDomainFiles =
            accountsDomainDir
                .walkTopDown()
                .filter {
                    it.isFile &&
                        it.extension == "kt" &&
                        !it.name.startsWith("AccountGroup")
                }.toList()
        assertTrue(accountDomainFiles.isNotEmpty(), "Expected Account domain files.")

        val accountViolations =
            accountDomainFiles.flatMap { file ->
                val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')
                SourceBoundaryValidator.validateAccountDomainFile(
                    relativePath = normalizedPath,
                    content = file.readText(),
                )
            }
        assertEquals(emptyList(), accountViolations, "Unexpected account domain violations: $accountViolations")
    }

    @Test
    fun currency_has_no_routine_update_path() {
        val repositoryMethods =
            (AccountRepository::class.java.methods + AccountReadRepository::class.java.methods)
                .map { it.name.lowercase() }
        val forbiddenMethodTokens = listOf("currency", "updateaccount", "save")
        val offendingMethods =
            repositoryMethods.filter { methodName ->
                forbiddenMethodTokens.any { token -> methodName.contains(token) } || methodName == "update"
            }
        assertEquals(emptyList(), offendingMethods, "Unexpected currency/generic update APIs: $offendingMethods")

        val repoRoot = findRepositoryRoot()
        val accountSqFile =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Account.sq",
            )
        assertTrue(accountSqFile.exists(), "Expected Account.sq schema file.")
        val sqStatements = accountSqFile.readText().split(';')
        val updateStatements =
            sqStatements.filter { statement ->
                statement.trimStart().startsWith("UPDATE", ignoreCase = true) ||
                    statement.contains("\nUPDATE ", ignoreCase = true)
            }
        assertTrue(updateStatements.isNotEmpty(), "Expected explicit UPDATE queries in Account.sq.")
        for (statement in updateStatements) {
            assertFalse(
                statement.contains("currency_id", ignoreCase = true),
                "Account.sq UPDATE statement must never mutate currency_id: $statement",
            )
        }
    }

    @Test
    fun routine_classification_update_api_absent() {
        val accountMethods =
            (
                AccountRepository::class.java.methods +
                    AccountReadRepository::class.java.methods +
                    CreateAccountUseCase::class.java.declaredMethods +
                    RenameAccountUseCase::class.java.declaredMethods +
                    MoveAccountToGroupUseCase::class.java.declaredMethods +
                    ReorderAccountsUseCase::class.java.declaredMethods +
                    SetAccountSelectorVisibilityUseCase::class.java.declaredMethods +
                    SetAccountIncludeInTotalsUseCase::class.java.declaredMethods +
                    ArchiveAccountUseCase::class.java.declaredMethods +
                    RestoreAccountUseCase::class.java.declaredMethods
            ).map { it.name.lowercase() }
        val offending = accountMethods.filter { it.contains("classification") || it.contains("profile") }
        assertEquals(emptyList(), offending, "Unexpected routine classification update APIs: $offending")

        val accountSqFile = accountSqFile()
        val updateStatements = extractUpdateStatements(accountSqFile.readText())
        for (statement in updateStatements) {
            assertFalse(
                statement.contains("classification", ignoreCase = true),
                "Account.sq routine UPDATE must never mutate classification: $statement",
            )
        }
    }

    @Test
    fun routine_behavior_update_api_absent() {
        val accountMethods =
            (
                AccountRepository::class.java.methods +
                    AccountReadRepository::class.java.methods +
                    CreateAccountUseCase::class.java.declaredMethods +
                    RenameAccountUseCase::class.java.declaredMethods +
                    MoveAccountToGroupUseCase::class.java.declaredMethods +
                    ReorderAccountsUseCase::class.java.declaredMethods +
                    SetAccountSelectorVisibilityUseCase::class.java.declaredMethods +
                    SetAccountIncludeInTotalsUseCase::class.java.declaredMethods +
                    ArchiveAccountUseCase::class.java.declaredMethods +
                    RestoreAccountUseCase::class.java.declaredMethods
            ).map { it.name.lowercase() }
        val offending = accountMethods.filter { it.contains("behavior") || it.contains("profile") }
        assertEquals(emptyList(), offending, "Unexpected routine behavior update APIs: $offending")

        val accountSqFile = accountSqFile()
        val updateStatements = extractUpdateStatements(accountSqFile.readText())
        for (statement in updateStatements) {
            assertFalse(
                statement.contains("behavior", ignoreCase = true),
                "Account.sq routine UPDATE must never mutate behavior: $statement",
            )
        }
    }

    @Test
    fun policy_update_statements_touch_only_their_single_target_policy() {
        val accountSqText = accountSqFile().readText()
        val namedStatements =
            accountSqText
                .split(';')
                .map { it.trim() }
                .filter { it.isNotBlank() && it.contains("UPDATE account", ignoreCase = true) }

        fun bodyOf(queryName: String): String =
            namedStatements.firstOrNull { it.startsWith("$queryName:") }
                ?: error("Expected SQLDelight UPDATE statement '$queryName' in Account.sq")

        val visibilitySql = bodyOf("setAccountSelectorVisibility")
        assertTrue(visibilitySql.contains("visible_in_selectors"))
        assertFalse(visibilitySql.contains("include_in_totals"))
        assertFalse(visibilitySql.contains("lifecycle"))

        val totalsSql = bodyOf("setAccountIncludeInTotals")
        assertTrue(totalsSql.contains("include_in_totals"))
        assertFalse(totalsSql.contains("visible_in_selectors"))
        assertFalse(totalsSql.contains("lifecycle"))

        val archiveSql = bodyOf("archiveAccount")
        assertTrue(archiveSql.contains("lifecycle = 'ARCHIVED'"))
        assertFalse(archiveSql.contains("visible_in_selectors"))
        assertFalse(archiveSql.contains("include_in_totals"))

        val restoreSql = bodyOf("restoreAccount")
        assertTrue(restoreSql.contains("lifecycle = 'ACTIVE'"))
        assertFalse(restoreSql.contains("visible_in_selectors"))
        assertFalse(restoreSql.contains("include_in_totals"))
    }

    @Test
    fun account_table_has_no_mutable_balance_column_and_transaction_domain_is_pure() {
        val accountSqlText = accountSqFile().readText()
        assertFalse(
            Regex("\\b(balance_minor|raw_balance|current_balance|opening_balance)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(accountSqlText),
            "Account.sq must never contain a mutable balance column.",
        )

        val repoRoot = findRepositoryRoot()
        val txDomainDir =
            File(
                repoRoot,
                "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/transactions/domain",
            )
        val txDomainFiles = txDomainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(txDomainFiles.isNotEmpty(), "Expected Transaction domain files.")
        for (file in txDomainFiles) {
            val codeWithoutComments =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
            assertFalse(
                codeWithoutComments.contains("AccountGroup"),
                "${file.name} must never consult AccountGroup.",
            )
            assertFalse(
                Regex("\\b(Double|Float)\\b").containsMatchIn(codeWithoutComments),
                "${file.name} must never use Double or Float.",
            )
            assertFalse(
                codeWithoutComments.contains("sqldelight"),
                "${file.name} must never depend on SQLDelight.",
            )
        }
    }

    @Test
    fun account_balance_engine_has_no_kind_branching_abs_group_fx_or_float() {
        val repoRoot = findRepositoryRoot()
        val balanceFiles =
            listOf(
                File(
                    repoRoot,
                    "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/" +
                        "feature/accounts/domain/AccountBalance.kt",
                ),
                File(
                    repoRoot,
                    "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/" +
                        "feature/accounts/domain/AccountLedgerSemantics.kt",
                ),
                File(
                    repoRoot,
                    "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/" +
                        "feature/accounts/application/AccountBalanceService.kt",
                ),
            )
        for (file in balanceFiles) {
            assertTrue(file.exists(), "Expected balance file ${file.name}")
            val codeWithoutCommentsOrStrings =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
                    .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), "\"\"")
            assertFalse(
                codeWithoutCommentsOrStrings.contains("TransactionKind"),
                "${file.name} must never branch on TransactionKind.",
            )
            assertFalse(
                codeWithoutCommentsOrStrings.contains("AccountGroup"),
                "${file.name} must never consult AccountGroup.",
            )
            assertFalse(
                Regex("\\b(abs|absoluteValue)\\s*\\(").containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must never use abs() to derive liability positions.",
            )
            assertFalse(
                Regex("\\b(CurrencyConverter|ExchangeRate|MoneyConversion)\\b")
                    .containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must never perform cross-currency FX aggregation.",
            )
            assertFalse(
                Regex("\\b(Double|Float)\\b").containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must never use Double or Float.",
            )
        }

        val txSqWithoutComments =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Transaction.sq",
            ).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                .replace(Regex("--.*"), " ")
        assertFalse(
            Regex("\\bTOTAL\\s*\\(", RegexOption.IGNORE_CASE).containsMatchIn(txSqWithoutComments),
            "Transaction.sq must use SUM() instead of TOTAL() so integer overflow cannot coerce to Double.",
        )
    }

    @Test
    fun account_classification_and_profile_do_not_consult_account_group() {
        val repoRoot = findRepositoryRoot()
        val accountsDomainDir =
            File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/accounts/domain")
        val profileFiles =
            listOf(
                File(accountsDomainDir, "AccountClassification.kt"),
                File(accountsDomainDir, "AccountBehavior.kt"),
                File(accountsDomainDir, "AccountFinancialProfile.kt"),
                File(accountsDomainDir, "AccountLedgerSemantics.kt"),
            )
        for (file in profileFiles) {
            assertTrue(file.exists(), "Expected domain file ${file.name}")
            val codeWithoutComments =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
            assertFalse(
                codeWithoutComments.contains("AccountGroup"),
                "${file.name} must never consult AccountGroup for classification/behavior/ledger math.",
            )
            assertFalse(
                Regex("\\b(Double|Float)\\b").containsMatchIn(codeWithoutComments),
                "${file.name} must never use Double or Float.",
            )
        }
    }

    @Test
    fun category_aggregate_has_no_kind_split_source_taxonomy_or_hard_delete() {
        val repoRoot = findRepositoryRoot()
        val categoriesRoot =
            File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/categories")
        assertTrue(categoriesRoot.exists(), "Expected feature/categories directory.")

        val categoryKtFiles =
            categoriesRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(categoryKtFiles.isNotEmpty(), "Expected category Kotlin files.")
        for (file in categoryKtFiles) {
            val codeWithoutCommentsOrStrings =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
                    .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), "\"\"")
            assertFalse(
                Regex("\\b(IncomeCategory|ExpenseCategory|ZCATEGORY|pUid)\\b")
                    .containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must use unified Category aggregate without source taxonomy tokens.",
            )
            if (file.parentFile?.name == "domain") {
                assertFalse(
                    Regex("\\b(icon|color|MoneyAmount|CurrencyCode|sqldelight)\\b", RegexOption.IGNORE_CASE)
                        .containsMatchIn(codeWithoutCommentsOrStrings),
                    "Category domain file ${file.name} must not embed UI/money/SQLDelight concepts.",
                )
            }
        }

        val categorySq =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Category.sq",
            ).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                .replace(Regex("--.*"), " ")
        assertFalse(
            Regex("\\bDELETE\\s+FROM\\s+category\\b", RegexOption.IGNORE_CASE).containsMatchIn(categorySq),
            "Category.sq must never expose hard DELETE statements.",
        )

        val repoMethods =
            (CategoryRepository::class.java.methods + CategoryReadRepository::class.java.methods)
                .map { it.name.lowercase() }
        val deleteMethods =
            repoMethods.filter { name ->
                name.contains("delete") || name.contains("remove") || name.contains("purge")
            }
        assertEquals(emptyList(), deleteMethods, "Category repositories must expose no delete methods.")

        val categoryApiMethods =
            (
                CategoryRepository::class.java.methods +
                    CategoryReadRepository::class.java.methods +
                    CreateCategoryUseCase::class.java.declaredMethods +
                    CreateIncomeCategoryUseCase::class.java.declaredMethods +
                    RenameCategoryUseCase::class.java.declaredMethods +
                    MoveCategoryUseCase::class.java.declaredMethods +
                    ReorderCategoriesUseCase::class.java.declaredMethods +
                    SetCategoryVisibilityUseCase::class.java.declaredMethods +
                    ArchiveCategoryUseCase::class.java.declaredMethods
            ).map { it.name.lowercase() }
        val kindMutationMethods =
            categoryApiMethods.filter { name ->
                name.contains("kind") || name == "update" || name.contains("updatecategory") || name == "save"
            }
        assertEquals(
            emptyList(),
            kindMutationMethods,
            "Category ports and use cases must expose no kind-mutation or generic update APIs.",
        )

        val updateStatements = extractUpdateStatements(categorySq)
        assertTrue(updateStatements.isNotEmpty(), "Expected explicit UPDATE statements in Category.sq.")
        for (statement in updateStatements) {
            assertFalse(
                Regex("\\bkind\\b", RegexOption.IGNORE_CASE).containsMatchIn(statement),
                "Category.sq UPDATE statement must never mutate kind: $statement",
            )
        }
    }

    @Test
    fun tag_aggregate_is_orthogonal_without_category_money_hierarchy_or_hard_delete() {
        val repoRoot = findRepositoryRoot()
        val tagsRoot =
            File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/tags")
        assertTrue(tagsRoot.exists(), "Expected feature/tags directory.")

        val tagKtFiles = tagsRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(tagKtFiles.isNotEmpty(), "Expected tag Kotlin files.")
        for (file in tagKtFiles) {
            val codeWithoutCommentsOrStrings =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
                    .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), "\"\"")
            assertFalse(
                Regex("\\b(CategoryKind|parentId|ZTAG|TX_TAG|setTagsForTransaction)\\b")
                    .containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must keep Tag orthogonal to Category, source ZTAG/TX_TAG, and premature relation APIs.",
            )
            if (file.parentFile?.name == "domain") {
                assertFalse(
                    Regex("\\b(MoneyAmount|CurrencyCode|AccountId|sqldelight|color|icon)\\b", RegexOption.IGNORE_CASE)
                        .containsMatchIn(codeWithoutCommentsOrStrings),
                    "Tag domain file ${file.name} must not embed account/money/UI/SQLDelight concepts.",
                )
            }
        }

        val tagSq =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Tag.sq",
            ).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                .replace(Regex("--.*"), " ")
        assertFalse(
            Regex("\\bDELETE\\s+FROM\\s+tag\\b", RegexOption.IGNORE_CASE).containsMatchIn(tagSq),
            "Tag.sq must never expose hard DELETE statements.",
        )

        val repoMethods =
            (TagRepository::class.java.methods + TagReadRepository::class.java.methods)
                .map { it.name.lowercase() }
        val forbiddenMethods =
            repoMethods.filter { name ->
                name.contains("delete") ||
                    name.contains("remove") ||
                    name.contains("purge") ||
                    name.contains("transaction") ||
                    name == "update" ||
                    name.contains("updatetag") ||
                    name == "save"
            }
        assertEquals(
            emptyList(),
            forbiddenMethods,
            "Tag repositories must expose no delete, transaction-tagging, or generic update methods.",
        )

        val tagUseCaseMethods =
            (
                CreateTagUseCase::class.java.declaredMethods +
                    RenameTagUseCase::class.java.declaredMethods +
                    ReorderTagsUseCase::class.java.declaredMethods +
                    SetTagVisibilityUseCase::class.java.declaredMethods +
                    ArchiveTagUseCase::class.java.declaredMethods
            ).map { it.name.lowercase() }
        val forbiddenUseCaseMethods =
            tagUseCaseMethods.filter { name ->
                name.contains("delete") || name.contains("category") || name.contains("transaction")
            }
        assertEquals(
            emptyList(),
            forbiddenUseCaseMethods,
            "Tag use cases must expose no delete, category, or premature transaction-tagging methods.",
        )
    }

    @Test
    fun transaction_canonical_sign_validation_and_lifecycle_invariants() {
        assertEquals(
            listOf("INCOME", "EXPENSE", "TRANSFER_OUT", "TRANSFER_IN", "OPENING_BALANCE"),
            TransactionKind.entries.map { it.name },
        )
        assertEquals(listOf("POSTED", "VOIDED"), TransactionStatus.entries.map { it.name })

        val repoRoot = findRepositoryRoot()
        val txSq =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Transaction.sq",
            ).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                .replace(Regex("--.*"), " ")
        assertFalse(
            Regex("\\bDELETE\\s+FROM\\s+transaction_record\\b", RegexOption.IGNORE_CASE).containsMatchIn(txSq),
            "Transaction.sq must never expose hard DELETE statements.",
        )

        val balanceQueries =
            txSq
                .split(';')
                .map { it.trim() }
                .filter { it.startsWith("selectRawBalance", ignoreCase = true) }
        assertEquals(6, balanceQueries.size, "Expected 6 raw balance queries in Transaction.sq.")
        for (query in balanceQueries) {
            assertTrue(
                Regex("\\bstatus\\s*=\\s*'POSTED'", RegexOption.IGNORE_CASE).containsMatchIn(query),
                "Balance query must filter status = 'POSTED': $query",
            )
        }

        val tagSq =
            File(
                repoRoot,
                "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                    "database/household/Tag.sq",
            ).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                .replace(Regex("--.*"), " ")
        assertTrue(
            tagSq.contains("CREATE TABLE transaction_tag") &&
                tagSq.contains("REFERENCES transaction_record(transaction_id) ON DELETE CASCADE") &&
                tagSq.contains("REFERENCES tag(tag_id) ON DELETE RESTRICT"),
            "Tag.sq must define transaction_tag with enforced CASCADE/RESTRICT FKs.",
        )

        val txDomainDir =
            File(
                repoRoot,
                "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/transactions/domain",
            )
        for (file in txDomainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }) {
            val codeWithoutCommentsOrStrings =
                file
                    .readText()
                    .replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
                    .replace(Regex("//.*"), " ")
                    .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), "\"\"")
            assertFalse(
                Regex("\\b(REFUND|REBATE|CARD_PURCHASE|CARD_PAYMENT|INSTALLMENT|AUTOMATED)\\b")
                    .containsMatchIn(codeWithoutCommentsOrStrings),
                "${file.name} must not introduce non-canonical kinds or future transfer/card concepts.",
            )
            assertFalse(
                codeWithoutCommentsOrStrings.contains("Repository"),
                "Transaction domain file ${file.name} must remain pure and never reference repositories.",
            )
        }

        val txApiMethods =
            (
                TransactionRepository::class.java.methods +
                    TransactionReadRepository::class.java.methods +
                    TransferRepository::class.java.methods +
                    SetOpeningBalanceUseCase::class.java.declaredMethods +
                    EditOpeningBalanceUseCase::class.java.declaredMethods +
                    CreateIncomeUseCase::class.java.declaredMethods +
                    CreateExpenseUseCase::class.java.declaredMethods
            ).map { it.name.lowercase() }
        val forbiddenMethods =
            txApiMethods.filter { name ->
                name.contains("delete") || name.contains("remove") || name.contains("purge")
            }
        assertEquals(
            emptyList(),
            forbiddenMethods,
            "Transaction ports and use cases must expose no hard-delete methods.",
        )

        val repoMethodNames = TransactionRepository::class.java.declaredMethods.map { it.name }
        assertTrue(
            repoMethodNames.any { it == "insert" } &&
                repoMethodNames.any { it == "update" } &&
                repoMethodNames.any { it == "void" || it.startsWith("void-") },
            "Canonical TransactionRepository must expose insert, update, and void.",
        )

        assertTrue(
            txSq.contains("insertTransaction:") &&
                txSq.contains("updateTransaction:") &&
                txSq.contains("voidTransaction:"),
            "Transaction.sq must define canonical insertTransaction, updateTransaction, and voidTransaction queries.",
        )

        val commonMainDir = File(repoRoot, "shared/src/commonMain/kotlin")
        val commonMainText =
            commonMainDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .joinToString("\n") { it.readText() }
        assertFalse(
            Regex("\\b(IncomeRepository|ExpenseRepository|CardTransactionRepository)\\b")
                .containsMatchIn(commonMainText),
            "Must use one canonical TransactionRepository instead of kind-specific repositories.",
        )

        val sqldelightDir = File(repoRoot, "shared/src/commonMain/sqldelight")
        val allSqText =
            sqldelightDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "sq" }
                .joinToString("\n") { it.readText() }
        assertFalse(
            Regex("\\bCREATE\\s+TABLE\\s+(income|expense|expense_transaction)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(allSqText),
            "Income and expense must use the canonical transaction table.",
        )

        val transactionApplicationDir =
            File(
                repoRoot,
                "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/transactions/application",
            )
        for (useCasesFile in listOf("IncomeUseCases.kt", "ExpenseUseCases.kt")) {
            val source = File(transactionApplicationDir, useCasesFile).readText()
            assertTrue(
                source.contains("PostCategorizedTransaction(") && source.contains("postTransaction("),
                "$useCasesFile must delegate posting to the shared application flow.",
            )
        }
        val postingSource = File(transactionApplicationDir, "PostCategorizedTransaction.kt").readText()
        assertTrue(
            postingSource.contains("TransactionPolicy") && postingSource.contains(".validateAndDerive("),
            "The shared posting flow must delegate sign and delta derivation to TransactionPolicy.",
        )
    }

    private fun accountSqFile(): File =
        File(
            findRepositoryRoot(),
            "shared/src/commonMain/sqldelight/household/io/github/tks18/pfetl/household/infrastructure/" +
                "database/household/Account.sq",
        )

    private fun extractUpdateStatements(sqlText: String): List<String> =
        sqlText
            .split(';')
            .filter { statement ->
                statement.trimStart().startsWith("UPDATE", ignoreCase = true) ||
                    statement.contains("\nUPDATE ", ignoreCase = true)
            }

    private fun findCurrencyDomainAndMoneyFiles(): List<Pair<String, String>> {
        val repoRoot = findRepositoryRoot()
        val targets =
            listOf(
                File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/foundation/money"),
                File(repoRoot, "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/currency/domain"),
                File(
                    repoRoot,
                    "shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/feature/currency/application",
                ),
            )
        val files =
            targets
                .filter { it.exists() }
                .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
        assertTrue(files.isNotEmpty(), "Expected canonical money and currency domain files.")
        return files.map { file ->
            file.relativeTo(repoRoot).path.replace('\\', '/') to file.readText()
        }
    }

    private fun findRepositoryRoot(): File {
        var current: File? = File(".").canonicalFile
        while (current != null) {
            val hasSettings = File(current, "settings.gradle.kts").exists()
            val hasShared = File(current, "shared/build.gradle.kts").exists()
            val hasDesktop = File(current, "desktopApp/build.gradle.kts").exists()
            if (hasSettings && hasShared && hasDesktop) {
                return current
            }
            current = current.parentFile
        }
        error("Could not locate PFETL Household repository root from working directory.")
    }
}

internal object SourceBoundaryValidator {
    private val FORBIDDEN_COMMON_IMPORTS =
        listOf(
            "import androidx.compose.",
            "import android.",
            "import androidx.",
            "import java.",
            "import javax.",
        )

    private val FORBIDDEN_COMMON_PATTERNS =
        listOf(
            "GlobalScope",
            "runBlocking",
            "!!",
            "ServiceLocator",
        )

    private val FORBIDDEN_FOUNDATION_IMPORTS =
        listOf(
            "import io.github.tks18.pfetl.household.feature.",
            "import io.github.tks18.pfetl.household.infrastructure.",
            "import io.github.tks18.pfetl.household.android.",
            "import io.github.tks18.pfetl.household.desktop.",
            "import app.cash.sqldelight.",
        )

    private val FORBIDDEN_DOMAIN_IMPORTS =
        listOf(
            "import app.cash.sqldelight.",
            "import io.github.tks18.pfetl.household.platform.",
            "import io.github.tks18.pfetl.household.infrastructure.database.",
            ".data.",
        )

    private val FORBIDDEN_DESKTOP_REFS =
        listOf(
            "io.github.tks18.pfetl.household.android",
            "AndroidAppGraph",
            "HouseholdApplication",
            ".automation.",
            ".backup.",
            ".drive.",
            "WriteRepository",
            "MutationUseCase",
            "CurrencyRepository",
            "SqlDelightCurrencyRepository",
            "CurrencyWriteSession",
            "openCurrencyWriteSession",
            "ExchangeRateRepository",
            "SqlDelightExchangeRateRepository",
            "ExchangeRateWriteSession",
            "openExchangeRateWriteSession",
            "AccountGroupRepository",
            "SqlDelightAccountGroupRepository",
            "AccountGroupWriteSession",
            "openAccountGroupWriteSession",
            "CreateAccountGroupUseCase",
            "RenameAccountGroupUseCase",
            "ReorderAccountGroupsUseCase",
            "ArchiveAccountGroupUseCase",
            "AccountRepository",
            "SqlDelightAccountRepository",
            "AccountWriteSession",
            "openAccountWriteSession",
            "CreateAccountUseCase",
            "RenameAccountUseCase",
            "MoveAccountToGroupUseCase",
            "ReorderAccountsUseCase",
            "SetAccountSelectorVisibilityUseCase",
            "SetAccountIncludeInTotalsUseCase",
            "ArchiveAccountUseCase",
            "RestoreAccountUseCase",
            "TransactionRepository",
            "SqlDelightTransactionRepository",
            "TransferRepository",
            "SqlDelightTransferRepository",
            "TransactionWriteSession",
            "openTransactionWriteSession",
            "SetOpeningBalanceUseCase",
            "EditOpeningBalanceUseCase",
            "CreateIncomeUseCase",
            "CreateIncomeCommand",
            "CreateExpenseUseCase",
            "CreateExpenseCommand",
            "CategorizedAmountSpec",
            "TransferService",
            "CreateTransferCommand",
            "UpdateTransferCommand",
            "DeleteTransferCommand",
            "TransferAmountSpec",
            "CreatedTransfer",
            "UpdatedTransfer",
            "DeletedTransfer",
            "CreatedTransaction",
            "CategoryRepository",
            "SqlDelightCategoryRepository",
            "CategoryWriteSession",
            "openCategoryWriteSession",
            "CreateCategoryUseCase",
            "CreateIncomeCategoryUseCase",
            "RenameCategoryUseCase",
            "MoveCategoryUseCase",
            "ReorderCategoriesUseCase",
            "SetCategoryVisibilityUseCase",
            "ArchiveCategoryUseCase",
            "TagRepository",
            "SqlDelightTagRepository",
            "TagWriteSession",
            "openTagWriteSession",
            "CreateTagUseCase",
            "RenameTagUseCase",
            "ReorderTagsUseCase",
            "SetTagVisibilityUseCase",
            "ArchiveTagUseCase",
            "HouseholdReadWriteDriverFactory",
            "HouseholdWriteProbeStore",
            "EvidenceWriteProbeStore",
            "AndroidDatabaseDriverFactory",
            "sqldelight.driver.android",
        )

    private val FORBIDDEN_UI_SQLDELIGHT_REFS =
        listOf(
            "import app.cash.sqldelight.",
            "infrastructure.database.household.generated",
            "infrastructure.database.evidence.generated",
        )

    private val BLOCK_COMMENT_REGEX = Regex("/\\*[\\s\\S]*?\\*/")
    private val LINE_COMMENT_REGEX = Regex("//.*")
    private val STRING_LITERAL_REGEX = Regex("\"([^\"\\\\]|\\\\.)*\"")
    private val BINARY_FLOAT_TOKEN_REGEX = Regex("\\b(Double|Float)\\b|toDouble\\s*\\(|toFloat\\s*\\(")
    private val FLOAT_LITERAL_REGEX = Regex("\\b\\d+\\.\\d+[fFdD]?\\b")

    fun validateSharedBuildGradle(sharedBuildText: String): List<String> =
        if (sharedBuildText.contains("compose") || sharedBuildText.contains("androidApplication")) {
            listOf("shared/build.gradle.kts must remain free of Compose and Android application dependencies.")
        } else {
            emptyList()
        }

    fun validateSharedCommonMainFile(
        relativePath: String,
        content: String,
    ): List<String> {
        val violations = mutableListOf<String>()
        for (forbiddenImport in FORBIDDEN_COMMON_IMPORTS) {
            if (content.contains(forbiddenImport)) {
                violations.add("$relativePath must not contain platform/UI import '$forbiddenImport'.")
            }
        }
        for (forbiddenPattern in FORBIDDEN_COMMON_PATTERNS) {
            if (content.contains(forbiddenPattern)) {
                violations.add("$relativePath must not contain forbidden pattern '$forbiddenPattern'.")
            }
        }
        if (relativePath.contains("/foundation/")) {
            for (forbiddenFoundationImport in FORBIDDEN_FOUNDATION_IMPORTS) {
                if (content.contains(forbiddenFoundationImport)) {
                    violations.add(
                        "Foundation file $relativePath must not depend on '$forbiddenFoundationImport'.",
                    )
                }
            }
        }
        if (
            relativePath.contains("/foundation/money/") ||
            relativePath.contains("/feature/currency/domain/") ||
            relativePath.contains("/feature/currency/application/")
        ) {
            val codeWithoutCommentsOrStrings =
                content
                    .replace(BLOCK_COMMENT_REGEX, " ")
                    .replace(LINE_COMMENT_REGEX, " ")
                    .replace(STRING_LITERAL_REGEX, "\"\"")
            if (
                BINARY_FLOAT_TOKEN_REGEX.containsMatchIn(codeWithoutCommentsOrStrings) ||
                FLOAT_LITERAL_REGEX.containsMatchIn(codeWithoutCommentsOrStrings)
            ) {
                violations.add(
                    "Canonical money file $relativePath must not use binary floating-point types or literals.",
                )
            }
        }
        if (relativePath.contains("/domain/")) {
            for (forbiddenDomainImport in FORBIDDEN_DOMAIN_IMPORTS) {
                if (content.contains(forbiddenDomainImport)) {
                    violations.add("Domain file $relativePath must not depend on '$forbiddenDomainImport'.")
                }
            }
        }
        return violations
    }

    fun validateDesktopBuildGradle(desktopBuildText: String): List<String> =
        if (
            desktopBuildText.contains("project(\":androidApp\")") ||
            desktopBuildText.contains("androidApplication") ||
            desktopBuildText.contains("sqldelight-android-driver") ||
            desktopBuildText.contains("android-driver")
        ) {
            listOf("desktopApp/build.gradle.kts must never depend on androidApp or Android SQLDelight drivers.")
        } else {
            emptyList()
        }

    fun validateDesktopMainFile(
        relativePath: String,
        content: String,
    ): List<String> {
        val violations = mutableListOf<String>()
        for (forbiddenRef in FORBIDDEN_DESKTOP_REFS) {
            if (content.contains(forbiddenRef)) {
                violations.add("Read-only desktop file $relativePath must not reference '$forbiddenRef'.")
            }
        }
        if (
            relativePath.contains("/ui/") ||
            relativePath.contains("/feature/") ||
            relativePath.contains("/navigation/")
        ) {
            for (forbiddenUiRef in FORBIDDEN_UI_SQLDELIGHT_REFS) {
                if (content.contains(forbiddenUiRef)) {
                    violations.add(
                        "Desktop presentation file $relativePath must not import '$forbiddenUiRef'.",
                    )
                }
            }
        }
        return violations
    }

    private val FORBIDDEN_ACCOUNT_GROUP_DOMAIN_REGEX =
        Regex(
            "\\b(ASSETGROUP|GroupType|groupType|AccountClassification|classification|" +
                "AccountBehavior|behavior|currencyId|CurrencyCode|MoneyAmount|" +
                "balance|creditCard|cardSettings)\\b",
        )
    private val NUMERIC_TYPE_FIELD_REGEX = Regex("\\bval\\s+type\\s*:\\s*(Int|Long|Short|Byte)\\b")

    private val FORBIDDEN_ACCOUNT_DOMAIN_REGEX =
        Regex(
            "\\b(ASSETS|GroupType|groupType|" +
                "openingBalance|creditCard|debitCard|cardSettings|" +
                "CARD_DAY_FIN|CARD_DAY_PAY|IS_TRANS_EXPENSE|IS_CARD_AUTO_PAY|cardAssetUid)\\b",
        )

    private val FORBIDDEN_ACCOUNT_ENTITY_MONEY_REGEX = Regex("\\b(CurrencyCode|MoneyAmount)\\b")

    fun validateAccountGroupDomainFile(
        relativePath: String,
        content: String,
    ): List<String> {
        val codeWithoutCommentsOrStrings =
            content
                .replace(BLOCK_COMMENT_REGEX, " ")
                .replace(LINE_COMMENT_REGEX, " ")
                .replace(STRING_LITERAL_REGEX, "\"\"")
        val violations = mutableListOf<String>()
        val forbiddenMatch = FORBIDDEN_ACCOUNT_GROUP_DOMAIN_REGEX.find(codeWithoutCommentsOrStrings)
        if (forbiddenMatch != null) {
            violations.add(
                "AccountGroup domain file $relativePath must remain organization-only; found '${forbiddenMatch.value}'.",
            )
        }
        val numericTypeMatch = NUMERIC_TYPE_FIELD_REGEX.find(codeWithoutCommentsOrStrings)
        if (numericTypeMatch != null) {
            violations.add(
                "AccountGroup domain file $relativePath must not model numeric source TYPE; found '${numericTypeMatch.value}'.",
            )
        }
        return violations
    }

    fun validateAccountDomainFile(
        relativePath: String,
        content: String,
    ): List<String> {
        val codeWithoutCommentsOrStrings =
            content
                .replace(BLOCK_COMMENT_REGEX, " ")
                .replace(LINE_COMMENT_REGEX, " ")
                .replace(STRING_LITERAL_REGEX, "\"\"")
        val violations = mutableListOf<String>()
        val forbiddenMatch = FORBIDDEN_ACCOUNT_DOMAIN_REGEX.find(codeWithoutCommentsOrStrings)
        if (forbiddenMatch != null) {
            violations.add(
                "Account base domain file $relativePath must not include future/card fields; found '${forbiddenMatch.value}'.",
            )
        }
        if (!relativePath.endsWith("/AccountBalance.kt")) {
            val moneyMatch = FORBIDDEN_ACCOUNT_ENTITY_MONEY_REGEX.find(codeWithoutCommentsOrStrings)
            if (moneyMatch != null) {
                violations.add(
                    "Account entity file $relativePath must not embed money fields; found '${moneyMatch.value}'.",
                )
            }
        }
        val numericTypeMatch = NUMERIC_TYPE_FIELD_REGEX.find(codeWithoutCommentsOrStrings)
        if (numericTypeMatch != null) {
            violations.add(
                "Account domain file $relativePath must not model numeric source TYPE; found '${numericTypeMatch.value}'.",
            )
        }
        return violations
    }
}
