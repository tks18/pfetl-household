package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.id.AccountId
import io.github.tks18.pfetl.household.foundation.id.nextAccountId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AndroidPlatformFoundationTest {
    @Test
    fun androidPlatformIdGeneratorProducesDistinctCanonicalUuids() {
        val generator = platformIdGenerator()

        val first = generator.nextAccountId()
        val second = generator.nextAccountId()

        assertNotEquals(first, second)
        assertIs<AppResult.Success<AccountId>>(AccountId.parse(first.value))
        assertIs<AppResult.Success<AccountId>>(AccountId.parse(second.value))
    }

    @Test
    fun androidPlatformClockProvidesValidDateInstantAndZone() {
        val clock = platformHouseholdClock()

        assertTrue(clock.now().value > 0L)
        assertTrue(clock.today().toIsoString().length == 10)
        assertTrue(clock.currentZoneId().value.isNotBlank())
    }
}
