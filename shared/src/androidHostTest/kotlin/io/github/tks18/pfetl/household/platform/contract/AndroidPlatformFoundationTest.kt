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

class AndroidPlatformFoundationTest {
    @Test
    fun androidPlatformIdGeneratorProducesDistinctCanonicalUuids() {
        val generator = platformIdGenerator()

        val first = generator.nextId(::AndroidSampleId)
        val second = generator.nextId(::AndroidSampleId)

        assertNotEquals(first, second)
        assertIs<AppResult.Success<AndroidSampleId>>(
            parseHouseholdId(field = "sampleId", raw = first.value, wrap = ::AndroidSampleId),
        )
        assertIs<AppResult.Success<AndroidSampleId>>(
            parseHouseholdId(field = "sampleId", raw = second.value, wrap = ::AndroidSampleId),
        )
    }

    @Test
    fun androidPlatformClockProvidesValidDateInstantAndZone() {
        val clock = platformHouseholdClock()

        assertTrue(clock.now().value > 0L)
        assertTrue(clock.today().toIsoString().length == 10)
        assertTrue(clock.currentZoneId().value.isNotBlank())
    }

    @JvmInline
    private value class AndroidSampleId(
        override val value: String,
    ) : HouseholdId
}
