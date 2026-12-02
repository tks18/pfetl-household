package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

expect fun platformIdGenerator(): IdGenerator

expect fun platformHouseholdClock(): HouseholdClock
