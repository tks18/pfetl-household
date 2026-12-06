package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import kotlinx.coroutines.launch

@Composable
internal fun TransferEntryRoute(
    factory: ViewModelProvider.Factory,
    onNavigateBack: () -> Unit,
    onSaved: (TransferPairId) -> Unit,
    onDeleted: (TransferPairId) -> Unit = {},
) {
    val viewModel: TransferEntryViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val haptics = HouseholdTheme.haptics
    val latestBack by rememberUpdatedState(onNavigateBack)
    val latestSaved by rememberUpdatedState(onSaved)
    val latestDeleted by rememberUpdatedState(onDeleted)
    val latestContinueMessage by rememberUpdatedState(stringResource(R.string.transfer_entry_continue_feedback))

    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled =
            state.hasUnsavedChanges ||
                state.isSaving ||
                state.isDeleting ||
                state.showDiscardConfirmation ||
                state.showDeleteConfirmation,
        onBackCompleted = { viewModel.onAction(TransferEntryAction.BackRequested) },
    )

    LaunchedEffect(viewModel, haptics) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TransferEntryEffect.SavedAndExit -> {
                    haptics.perform(HapticIntent.CONFIRMATION)
                    latestSaved(effect.pairId)
                }

                TransferEntryEffect.SavedAndContinue -> {
                    haptics.perform(HapticIntent.CONFIRMATION)
                    snackbar.currentSnackbarData?.dismiss()
                    snackbarScope.launch {
                        snackbar.showSnackbar(latestContinueMessage, duration = SnackbarDuration.Short)
                    }
                }

                is TransferEntryEffect.DeletedAndExit -> {
                    haptics.perform(HapticIntent.CONFIRMATION)
                    latestDeleted(effect.pairId)
                }

                TransferEntryEffect.Exit -> latestBack()
                TransferEntryEffect.Rejected -> haptics.perform(HapticIntent.REJECTION)
            }
        }
    }

    TransferEntryScreen(
        uiState = state,
        onAction = viewModel::onAction,
        snackbarHostState = snackbar,
    )
}
