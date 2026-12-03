package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.nextId
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JvmPlatformFoundationTest {
    @Test
    fun jvmPlatformIdGeneratorProducesDistinctCanonicalUuids() {
        val generator = platformIdGenerator()

        val first = generator.nextId(::JvmSampleId)
        val second = generator.nextId(::JvmSampleId)

        assertNotEquals(first, second)
        assertIs<AppResult.Success<JvmSampleId>>(
            parseHouseholdId(field = "sampleId", raw = first.value, wrap = ::JvmSampleId),
        )
        assertIs<AppResult.Success<JvmSampleId>>(
            parseHouseholdId(field = "sampleId", raw = second.value, wrap = ::JvmSampleId),
        )
    }

    @Test
    fun jvmPlatformClockProvidesValidDateInstantAndZone() {
        val clock = platformHouseholdClock()

        assertTrue(clock.now().value > 0L)
        assertTrue(clock.today().toIsoString().length == 10)
        assertTrue(clock.currentZoneId().value.isNotBlank())
    }

    @JvmInline
    private value class JvmSampleId(
        override val value: String,
    ) : HouseholdId
}
