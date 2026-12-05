package io.github.tks18.pfetl.household.android.feature.transactions.income

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId

@Composable
internal fun IncomeEntryRoute(
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateBack: () -> Unit,
    onIncomeSavedAndExit: (TransactionId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val owner =
        checkNotNull(LocalViewModelStoreOwner.current) {
            "IncomeEntryRoute requires an active ViewModelStoreOwner."
        }
    val viewModel =
        remember(owner, viewModelFactory) {
            ViewModelProvider(owner.viewModelStore, viewModelFactory)[IncomeEntryViewModel::class.java]
        }

    IncomeEntryRoute(
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onIncomeSavedAndExit = onIncomeSavedAndExit,
        modifier = modifier,
    )
}

@Composable
internal fun IncomeEntryRoute(
    viewModel: IncomeEntryViewModel,
    onNavigateBack: () -> Unit,
    onIncomeSavedAndExit: (TransactionId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = HouseholdTheme.haptics

    val latestOnNavigateBack by rememberUpdatedState(onNavigateBack)
    val latestOnIncomeSavedAndExit by rememberUpdatedState(onIncomeSavedAndExit)
    val savedContinueMessage by rememberUpdatedState(
        stringResource(R.string.income_entry_saved_continue_snackbar),
    )

    val backNavigationState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backNavigationState,
        isBackEnabled = uiState.hasUnsavedChanges || uiState.isSaving || uiState.showDiscardConfirmation,
        onBackCancelled = {},
        onBackCompleted = {
            viewModel.onAction(IncomeEntryAction.NavigateBackRequested)
        },
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is IncomeEntryEffect.NavigateBackAfterSave -> {
                    haptics.perform(HapticIntent.CONFIRMATION)
                    latestOnIncomeSavedAndExit(effect.transactionId)
                }

                is IncomeEntryEffect.SavedAndReadyForNext -> {
                    haptics.perform(HapticIntent.CONFIRMATION)
                    snackbarHostState.showSnackbar(
                        message = savedContinueMessage,
                        duration = SnackbarDuration.Short,
                    )
                }

                IncomeEntryEffect.DiscardAndNavigateBack -> {
                    latestOnNavigateBack()
                }

                IncomeEntryEffect.TriggerRejectionFeedback -> {
                    haptics.perform(HapticIntent.REJECTION)
                }
            }
        }
    }

    IncomeEntryScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}
