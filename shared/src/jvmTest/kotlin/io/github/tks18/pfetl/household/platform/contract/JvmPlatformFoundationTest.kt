package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.id.TransactionId
import io.github.tks18.pfetl.household.foundation.id.nextTransactionId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JvmPlatformFoundationTest {
    @Test
    fun jvmPlatformIdGeneratorProducesDistinctCanonicalUuids() {
        val generator = platformIdGenerator()

        val first = generator.nextTransactionId()
        val second = generator.nextTransactionId()

        assertNotEquals(first, second)
        assertIs<AppResult.Success<TransactionId>>(TransactionId.parse(first.value))
        assertIs<AppResult.Success<TransactionId>>(TransactionId.parse(second.value))
    }

    @Test
    fun jvmPlatformClockProvidesValidDateInstantAndZone() {
        val clock = platformHouseholdClock()

        assertTrue(clock.now().value > 0L)
        assertTrue(clock.today().toIsoString().length == 10)
        assertTrue(clock.currentZoneId().value.isNotBlank())
    }
}
