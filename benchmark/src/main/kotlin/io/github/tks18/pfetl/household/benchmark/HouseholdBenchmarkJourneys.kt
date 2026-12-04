package io.github.tks18.pfetl.household.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

internal const val HOUSEHOLD_PACKAGE_NAME = "io.github.tks18.pfetl.household"
private const val TOP_BAR_TITLE_TAG = "shell_top_bar_title"
private const val UI_WAIT_TIMEOUT_MS = 5_000L

internal fun MacrobenchmarkScope.launchAndAwaitHouseholdRoot() {
    pressHome()
    startActivityAndWait()
    val rootReady =
        device.wait(
            Until.hasObject(By.res(TOP_BAR_TITLE_TAG).text("Transactions")),
            UI_WAIT_TIMEOUT_MS,
        )
    check(rootReady) {
        "Household root landmark '$TOP_BAR_TITLE_TAG' ('Transactions') was not ready within ${UI_WAIT_TIMEOUT_MS}ms."
    }
}

internal fun MacrobenchmarkScope.runTopLevelNavigationSmokeJourney() {
    selectDestinationAndAwait(
        destinationTag = "nav_destination_ACCOUNTS",
        expectedTitle = "Accounts",
    )
    selectDestinationAndAwait(
        destinationTag = "nav_destination_ANALYTICS",
        expectedTitle = "Analytics",
    )
    selectDestinationAndAwait(
        destinationTag = "nav_destination_SETTINGS",
        expectedTitle = "Settings",
    )
    selectDestinationAndAwait(
        destinationTag = "nav_destination_TRANSACTIONS",
        expectedTitle = "Transactions",
    )
}

private fun MacrobenchmarkScope.selectDestinationAndAwait(
    destinationTag: String,
    expectedTitle: String,
) {
    val destinationNode =
        checkNotNull(device.wait(Until.findObject(By.res(destinationTag)), UI_WAIT_TIMEOUT_MS)) {
            "Navigation destination '$destinationTag' was not found within ${UI_WAIT_TIMEOUT_MS}ms."
        }
    destinationNode.click()
    val titleMatched =
        device.wait(
            Until.hasObject(By.res(TOP_BAR_TITLE_TAG).text(expectedTitle)),
            UI_WAIT_TIMEOUT_MS,
        )
    check(titleMatched) {
        "Top bar title '$expectedTitle' did not appear after selecting '$destinationTag'."
    }
}
