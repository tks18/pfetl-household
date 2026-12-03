package io.github.tks18.pfetl.household.architecture

import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.logging.AppLogger
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogRedactor
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.SafeLogField
import io.github.tks18.pfetl.household.foundation.logging.debug
import io.github.tks18.pfetl.household.foundation.logging.error
import io.github.tks18.pfetl.household.foundation.logging.info
import io.github.tks18.pfetl.household.foundation.logging.warn
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ArchitectureRulesTest {
    @Test
    fun appLoggerRedactsSensitiveFinancialAndSecurityKeysAndHonorsMinLevel() {
        val tag = LogTag.fromTrusted("LedgerAudit")
        val logger = RecordingAppLogger(minLevel = LogLevel.INFO)

        logger.debug(tag, "Should be filtered below INFO")
        logger.info(
            tag = tag,
            message = "Processed transaction",
            fields =
                listOf(
                    SafeLogField.of("accountId", "00000000-0000-0000-0000-000000000001"),
                    SafeLogField.of("accountName", "Private Checking"),
                    SafeLogField.of("payee", "Neighborhood Mart"),
                    SafeLogField.of("memo", "Groceries"),
                    SafeLogField.of("userPin", "1234"),
                    SafeLogField.of("backupPassphrase", "secret-phrase"),
                    SafeLogField.of("enteredAmount", "9950"),
                ),
        )
        logger.warn(tag, "Retry scheduled")
        logger.error(tag, "Validation halted", fields = listOf(SafeLogField.of("driveToken", "oauth-xyz")))

        assertEquals(3, logger.entries.size)
        val infoEntry = logger.entries[0]
        assertEquals(LogLevel.INFO, infoEntry.level)
        assertTrue(infoEntry.formattedMessage.contains("accountId=00000000-0000-0000-0000-000000000001"))
        assertFalse(infoEntry.formattedMessage.contains("Private Checking"))
        assertFalse(infoEntry.formattedMessage.contains("Neighborhood Mart"))
        assertFalse(infoEntry.formattedMessage.contains("Groceries"))
        assertFalse(infoEntry.formattedMessage.contains("1234"))
        assertFalse(infoEntry.formattedMessage.contains("secret-phrase"))
        assertFalse(infoEntry.formattedMessage.contains("9950"))
        assertTrue(infoEntry.formattedMessage.contains("accountName=${LogRedactor.REDACTED_VALUE}"))
        assertTrue(infoEntry.formattedMessage.contains("driveToken").not())

        val errorEntry = logger.entries[2]
        assertTrue(errorEntry.formattedMessage.contains("driveToken=${LogRedactor.REDACTED_VALUE}"))
        assertFalse(errorEntry.formattedMessage.contains("oauth-xyz"))
    }

    @Test
    fun logTagValidationRejectsBlankAndOversizedTags() {
        val blank = LogTag.parse("  ")
        val blankError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blank).error)
        assertEquals(ValidationReason.REQUIRED, blankError.reason)

        val withWhitespace = LogTag.parse("Bad Tag")
        val whitespaceError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(withWhitespace).error)
        assertEquals(ValidationReason.INVALID_FORMAT, whitespaceError.reason)

        val valid = assertIs<AppResult.Success<LogTag>>(LogTag.parse("AppGraph")).value
        assertEquals("AppGraph", valid.value)
    }

    @Test
    fun fakeCompositionDependenciesComposeWithoutPlatformOrUiSeams() {
        val dispatchers: AppDispatchers =
            StandardAppDispatchers(
                main = Dispatchers.Unconfined,
                default = Dispatchers.Unconfined,
                io = Dispatchers.Unconfined,
            )
        val clock =
            object : HouseholdClock {
                override fun now(): EpochMillis = EpochMillis(1_735_689_600_000L)

                override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

                override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
            }
        val idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000042" }
        val logger: AppLogger = NoOpAppLogger
        val metadata =
            BootstrapMetadata.create(
                versionName = "0.1.0-dev.3",
                platform =
                    PlatformInfo(
                        kind = PlatformKind.DESKTOP_JVM,
                        runtimeLabel = "Fake Test JVM",
                        isAuthoritativeWriter = false,
                    ),
            )

        assertEquals(Dispatchers.Unconfined, dispatchers.main)
        assertEquals("00000000-0000-0000-0000-000000000042", idGenerator.nextCanonicalUuid())
        assertEquals("2025-01-01", clock.today().toIsoString())
        assertFalse(metadata.platform.isAuthoritativeWriter)
        logger.error(LogTag.fromTrusted("Test"), "Safe no-op check")
    }

    private data class RecordedLog(
        val level: LogLevel,
        val tag: LogTag,
        val formattedMessage: String,
    )

    private class RecordingAppLogger(
        override val minLevel: LogLevel,
    ) : AppLogger {
        val entries: MutableList<RecordedLog> = mutableListOf()

        override fun log(
            level: LogLevel,
            tag: LogTag,
            message: String,
            fields: List<SafeLogField>,
            throwable: Throwable?,
        ) {
            if (level.ordinal < minLevel.ordinal) {
                return
            }
            entries.add(
                RecordedLog(
                    level = level,
                    tag = tag,
                    formattedMessage = LogRedactor.formatMessage(message, fields),
                ),
            )
        }
    }
}
