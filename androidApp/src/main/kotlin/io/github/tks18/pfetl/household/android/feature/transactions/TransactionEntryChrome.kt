package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionEntryScaffold(
    title: String,
    backDescription: String,
    tag: String,
    isSaving: Boolean,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("${tag}_screen"),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = HouseholdTheme.typographyRoles.screenTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.householdHeading().testTag("${tag}_title"),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !isSaving,
                        modifier =
                            Modifier
                                .householdMinimumTouchTarget(HouseholdTheme.dimensions.minTouchTarget)
                                .testTag("${tag}_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backDescription)
                    }
                },
            )
        },
        content = content,
    )
}

@Composable
internal fun TransactionEntryActions(
    saveLabel: String,
    continueLabel: String,
    tag: String,
    enabled: Boolean,
    isSaving: Boolean,
    accent: Color,
    onAccent: Color,
    onSave: () -> Unit,
    onContinue: () -> Unit,
    showContinue: Boolean = true,
) {
    val spacing = HouseholdTheme.spacing
    val minTouchTarget = HouseholdTheme.dimensions.minTouchTarget
    val fontScale = LocalDensity.current.fontScale
    val save: @Composable (Modifier) -> Unit = { modifier ->
        Button(
            onClick = onSave,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
            modifier = modifier.householdMinimumTouchTarget(minTouchTarget).testTag("${tag}_save_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = onAccent, strokeWidth = 2.dp)
                }
                Text(saveLabel)
            }
        }
    }
    val saveAndContinue: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(
            onClick = onContinue,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            modifier = modifier.householdMinimumTouchTarget(minTouchTarget).testTag("${tag}_save_and_continue_button"),
        ) {
            Text(continueLabel)
        }
    }
    if (!showContinue) {
        save(Modifier.fillMaxWidth())
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 320.dp * fontScale) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    save(Modifier.weight(1f))
                    saveAndContinue(Modifier)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    save(Modifier.fillMaxWidth())
                    saveAndContinue(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
internal fun TransactionEntryCorrectionNotice(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val finance = HouseholdTheme.financeColors
    Surface(
        color = finance.warningContainer,
        contentColor = finance.onWarningContainer,
        shape = MaterialTheme.shapes.medium,
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(title, style = HouseholdTheme.typographyRoles.rowTitle)
                Text(description, style = HouseholdTheme.typographyRoles.caption)
            }
        }
    }
}

@Composable
internal fun TransactionPickerOption(
    title: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .householdMinimumTouchTarget(HouseholdTheme.dimensions.minTouchTarget)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = HouseholdTheme.typographyRoles.rowTitle)
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = HouseholdTheme.typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
