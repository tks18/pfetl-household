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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.feature.accounts.AccountsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.analytics.AnalyticsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.settings.SettingsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionsPlaceholderScreen
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryRoute
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryRoute
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryRoute
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryViewModel
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionScheme
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId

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

    val isTopLevelRoute: Boolean
        get() {
            val activeStack = backStacks[currentDestination] ?: return true
            return activeStack.lastOrNull() == currentDestination.route
        }

    fun selectTopLevel(destination: TopLevelDestination) {
        currentDestination = destination
    }

    fun openIncomeEntry() = openTransactionEntry(HouseholdRoute.IncomeEntry)

    fun openExpenseEntry() = openTransactionEntry(HouseholdRoute.ExpenseEntry)

    fun openTransferEntry(transferPairId: TransferPairId? = null) =
        openTransactionEntry(HouseholdRoute.TransferEntry(transferPairId?.value))

    private fun openTransactionEntry(route: HouseholdRoute) {
        currentDestination = TopLevelDestination.TRANSACTIONS
        val stack = backStacks[TopLevelDestination.TRANSACTIONS] ?: return
        if (stack.lastOrNull() != route) {
            stack.add(route)
        }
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
                        rememberViewModelStoreNavEntryDecorator<NavKey>(),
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
    appGraph: AndroidAppGraph? = null,
) {
    val motionScheme = HouseholdTheme.motion
    val topLevelMetadata = remember { mapOf(TOP_LEVEL_ENTRY_METADATA_KEY to true) }
    var lastSavedIncomeId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSavedExpenseId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSavedTransferPairId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastDeletedTransferPairId by rememberSaveable { mutableStateOf<String?>(null) }

    val provider =
        entryProvider<NavKey> {
            entry<HouseholdRoute.Transactions>(metadata = topLevelMetadata) {
                TransactionsPlaceholderScreen(
                    onAddIncome = {
                        lastSavedIncomeId = null
                        lastSavedExpenseId = null
                        lastSavedTransferPairId = null
                        lastDeletedTransferPairId = null
                        navigationState.openIncomeEntry()
                    },
                    showSavedIncomeBanner = lastSavedIncomeId != null,
                    onAddExpense = {
                        lastSavedIncomeId = null
                        lastSavedExpenseId = null
                        lastSavedTransferPairId = null
                        lastDeletedTransferPairId = null
                        navigationState.openExpenseEntry()
                    },
                    showSavedExpenseBanner = lastSavedExpenseId != null,
                    onAddTransfer = {
                        lastSavedIncomeId = null
                        lastSavedExpenseId = null
                        lastSavedTransferPairId = null
                        lastDeletedTransferPairId = null
                        navigationState.openTransferEntry()
                    },
                    showSavedTransferBanner = lastSavedTransferPairId != null,
                    onEditSavedTransfer =
                        lastSavedTransferPairId?.let { savedId ->
                            {
                                val parsed = TransferPairId.parse(savedId)
                                if (parsed is AppResult.Success) {
                                    navigationState.openTransferEntry(parsed.value)
                                }
                            }
                        },
                    showDeletedTransferBanner = lastDeletedTransferPairId != null,
                )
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
            entry<HouseholdRoute.ExpenseEntry> {
                val factory =
                    remember(appGraph) {
                        appGraph?.createExpenseEntryViewModelFactory() ?: unavailableExpenseFactory()
                    }
                ExpenseEntryRoute(
                    factory = factory,
                    onNavigateBack = navigationState::goBack,
                    onSaved = { id ->
                        lastSavedExpenseId = id.value
                        navigationState.goBack()
                    },
                )
            }
            entry<HouseholdRoute.TransferEntry> { route ->
                val rawPairId = route.transferPairId
                val parsedPairResult = rawPairId?.let(TransferPairId::parse)
                val editingPairId = (parsedPairResult as? AppResult.Success)?.value
                val initialLoadError = (parsedPairResult as? AppResult.Failure)?.error?.message
                val factory =
                    remember(appGraph, rawPairId) {
                        appGraph?.createTransferEntryViewModelFactory(
                            editingPairId = editingPairId,
                            initialLoadError = initialLoadError,
                        ) ?: unavailableTransferFactory(
                            editingPairId = editingPairId,
                            initialLoadError = initialLoadError,
                        )
                    }
                TransferEntryRoute(
                    factory = factory,
                    onNavigateBack = navigationState::goBack,
                    onSaved = { pairId ->
                        lastDeletedTransferPairId = null
                        lastSavedTransferPairId = pairId.value
                        navigationState.goBack()
                    },
                    onDeleted = { pairId ->
                        lastSavedTransferPairId = null
                        lastDeletedTransferPairId = pairId.value
                        navigationState.goBack()
                    },
                )
            }
            entry<HouseholdRoute.IncomeEntry> {
                val viewModelFactory: ViewModelProvider.Factory =
                    remember(appGraph) {
                        appGraph?.createIncomeEntryViewModelFactory()
                            ?: unavailableIncomeFactory()
                    }
                IncomeEntryRoute(
                    viewModelFactory = viewModelFactory,
                    onNavigateBack = { navigationState.goBack() },
                    onIncomeSavedAndExit = { savedId ->
                        lastSavedIncomeId = savedId.value
                        navigationState.goBack()
                    },
                )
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

private fun unavailableIncomeFactory(): ViewModelProvider.Factory =
    IncomeEntryViewModel.Factory(
        openDependencies = { unavailableEntrySession },
        clock = shellPreviewClock,
    )

private fun unavailableExpenseFactory(): ViewModelProvider.Factory =
    ExpenseEntryViewModel.Factory(
        loadOptions = { unavailableEntrySession },
        createExpense = { unavailableEntrySession },
        clock = shellPreviewClock,
    )

private fun unavailableTransferFactory(
    editingPairId: TransferPairId? = null,
    initialLoadError: String? = null,
): ViewModelProvider.Factory =
    TransferEntryViewModel.Factory(
        loadOptions = { unavailableEntrySession },
        lookupDirectRate = { _, _, _ -> unavailableEntrySession },
        createTransfer = { unavailableEntrySession },
        clock = shellPreviewClock,
        editingPairId = editingPairId,
        loadTransfer = { unavailableEntrySession },
        updateTransfer = { unavailableEntrySession },
        deleteTransfer = { unavailableEntrySession },
        initialLoadError = initialLoadError,
    )

private val unavailableEntrySession =
    AppResult.Failure(
        AppError.PlatformFailure(
            capability = "householdDatabase",
            message = "Household database session is unavailable in shell-only preview mode.",
        ),
    )

private val shellPreviewClock: HouseholdClock =
    object : HouseholdClock {
        override fun now(): EpochMillis = EpochMillis(0L)

        override fun today(): HouseholdDate = HouseholdDate(2026, 5, 12)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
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
