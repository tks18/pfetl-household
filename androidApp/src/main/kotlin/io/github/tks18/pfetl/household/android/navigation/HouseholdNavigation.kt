package io.github.tks18.pfetl.household.android.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.tks18.pfetl.household.android.feature.accounts.AccountsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.analytics.AnalyticsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.settings.SettingsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionsPlaceholderScreen
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionScheme
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun rememberHouseholdNavigationState(
    startDestination: TopLevelDestination = TopLevelDestination.Default,
): HouseholdNavigationState {
    val currentDestinationState =
        rememberSaveable {
            mutableStateOf(startDestination)
        }
    val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>> =
        TopLevelDestination.entries.associateWith { destination ->
            rememberNavBackStack(destination.route)
        }

    return remember(startDestination, backStacks) {
        HouseholdNavigationState(
            startDestination = startDestination,
            currentDestinationState = currentDestinationState,
            backStacks = backStacks,
        )
    }
}

@Stable
internal class HouseholdNavigationState(
    val startDestination: TopLevelDestination,
    currentDestinationState: MutableState<TopLevelDestination>,
    val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>>,
) {
    var currentDestination: TopLevelDestination by currentDestinationState
        private set

    fun selectTopLevel(destination: TopLevelDestination) {
        currentDestination = destination
    }

    fun goBack() {
        val activeStack = backStacks[currentDestination] ?: return
        if (activeStack.size > 1) {
            activeStack.removeAt(activeStack.lastIndex)
        } else if (currentDestination != startDestination) {
            currentDestination = startDestination
        }
    }

    @Composable
    fun toDecoratedEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        val decoratedByDestination =
            backStacks.mapValues { (_, stack) ->
                val decorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                    )
                rememberDecoratedNavEntries(
                    backStack = stack,
                    entryDecorators = decorators,
                    entryProvider = entryProvider,
                )
            }

        val activeDestinations =
            if (currentDestination == startDestination) {
                listOf(startDestination)
            } else {
                listOf(startDestination, currentDestination)
            }

        return activeDestinations.flatMap { destination ->
            decoratedByDestination[destination] ?: emptyList()
        }
    }
}

@Composable
internal fun HouseholdNavDisplay(
    navigationState: HouseholdNavigationState,
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    val motionScheme = HouseholdTheme.motion
    val topLevelMetadata = remember { mapOf(TOP_LEVEL_ENTRY_METADATA_KEY to true) }
    val provider =
        entryProvider<NavKey> {
            entry<HouseholdRoute.Transactions>(metadata = topLevelMetadata) {
                TransactionsPlaceholderScreen()
            }
            entry<HouseholdRoute.Accounts>(metadata = topLevelMetadata) {
                AccountsPlaceholderScreen()
            }
            entry<HouseholdRoute.Analytics>(metadata = topLevelMetadata) {
                AnalyticsPlaceholderScreen()
            }
            entry<HouseholdRoute.Settings>(metadata = topLevelMetadata) {
                SettingsPlaceholderScreen(metadata = metadata)
            }
        }

    NavDisplay(
        entries = navigationState.toDecoratedEntries(provider),
        onBack = { navigationState.goBack() },
        transitionSpec = {
            resolveNavContentTransform(
                initialEntries = initialState.entries,
                targetEntries = targetState.entries,
                isPop = false,
                motionScheme = motionScheme,
            )
        },
        popTransitionSpec = {
            resolveNavContentTransform(
                initialEntries = initialState.entries,
                targetEntries = targetState.entries,
                isPop = true,
                motionScheme = motionScheme,
            )
        },
        predictivePopTransitionSpec = { _ ->
            resolveNavContentTransform(
                initialEntries = initialState.entries,
                targetEntries = targetState.entries,
                isPop = true,
                motionScheme = motionScheme,
            )
        },
        modifier = modifier,
    )
}

private fun resolveNavContentTransform(
    initialEntries: List<NavEntry<NavKey>>,
    targetEntries: List<NavEntry<NavKey>>,
    isPop: Boolean,
    motionScheme: HouseholdMotionScheme,
): ContentTransform {
    val initialIsTopLevel = initialEntries.lastOrNull()?.metadata?.get(TOP_LEVEL_ENTRY_METADATA_KEY) == true
    val targetIsTopLevel = targetEntries.lastOrNull()?.metadata?.get(TOP_LEVEL_ENTRY_METADATA_KEY) == true
    return if (initialIsTopLevel && targetIsTopLevel) {
        motionScheme.topLevelContentTransform()
    } else {
        motionScheme.hierarchicalContentTransform(isPop = isPop)
    }
}

private const val TOP_LEVEL_ENTRY_METADATA_KEY: String = "pfetl.household.topLevelEntry"
