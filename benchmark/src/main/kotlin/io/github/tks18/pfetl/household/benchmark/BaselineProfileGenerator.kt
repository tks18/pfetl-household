package io.github.tks18.pfetl.household.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule: BaselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() {
        baselineProfileRule.collect(
            packageName = HOUSEHOLD_PACKAGE_NAME,
            includeInStartupProfile = true,
        ) {
            launchAndAwaitHouseholdRoot()
            runTopLevelNavigationSmokeJourney()
        }
    }
}
