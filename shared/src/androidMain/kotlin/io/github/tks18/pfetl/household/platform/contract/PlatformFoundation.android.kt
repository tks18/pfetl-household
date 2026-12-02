package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

actual fun platformIdGenerator(): IdGenerator =
    IdGenerator {
        UUID.randomUUID().toString().lowercase()
    }

actual fun platformHouseholdClock(): HouseholdClock = AndroidSystemHouseholdClock(Clock.systemDefaultZone())

private class AndroidSystemHouseholdClock(
    private val systemClock: Clock,
) : HouseholdClock {
    override fun now(): EpochMillis = EpochMillis(systemClock.millis())

    override fun today(): HouseholdDate {
        val localDate = LocalDate.now(systemClock)
        return HouseholdDate(
            year = localDate.year,
            month = localDate.monthValue,
            dayOfMonth = localDate.dayOfMonth,
        )
    }

    override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted(systemClock.zone.id)
}
