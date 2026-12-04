package io.github.tks18.pfetl.household.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule: MacrobenchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartupNoCompilation() {
        benchmarkRule.measureRepeated(
            packageName = HOUSEHOLD_PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.None(),
            startupMode = StartupMode.COLD,
            iterations = 3,
        ) {
            launchAndAwaitHouseholdRoot()
        }
    }

    @Test
    fun coldStartupBaselineProfile() {
        benchmarkRule.measureRepeated(
            packageName = HOUSEHOLD_PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = 3,
        ) {
            launchAndAwaitHouseholdRoot()
        }
    }

    @Test
    fun warmStartupBaselineProfile() {
        benchmarkRule.measureRepeated(
            packageName = HOUSEHOLD_PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require),
            startupMode = StartupMode.WARM,
            iterations = 3,
        ) {
            launchAndAwaitHouseholdRoot()
        }
    }

    @Test
    fun topLevelNavigationSmoke() {
        benchmarkRule.measureRepeated(
            packageName = HOUSEHOLD_PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require),
            startupMode = StartupMode.WARM,
            iterations = 3,
            setupBlock = {
                launchAndAwaitHouseholdRoot()
            },
        ) {
            runTopLevelNavigationSmokeJourney()
        }
    }
}
