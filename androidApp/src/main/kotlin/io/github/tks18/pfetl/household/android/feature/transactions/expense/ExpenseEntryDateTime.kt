package io.github.tks18.pfetl.household.android.feature.transactions.expense

import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import java.time.LocalDate

internal fun HouseholdDate.asLocalDate(): LocalDate = LocalDate.of(year, month, dayOfMonth)

internal fun LocalDate.asHouseholdDate(): HouseholdDate = HouseholdDate(year, monthValue, dayOfMonth)
