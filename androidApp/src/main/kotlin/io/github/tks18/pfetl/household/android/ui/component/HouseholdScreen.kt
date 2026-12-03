package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionRole
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Canonical page frame rendered inside the adaptive navigation shell.
 *
 * Applies centralized spacing and content-width tokens, supports scrollable or fixed child
 * containers without owning a second app bar, and hosts page-level surface states consistently.
 */
@Composable
internal fun HouseholdScreen(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollable: Boolean = true,
    contentPadding: PaddingValues? = null,
    surfaceState: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val motionScheme = HouseholdTheme.motion
    val resolvedPadding =
        contentPadding ?: PaddingValues(horizontal = spacing.lg, vertical = spacing.lg)
    val hasHeader = !title.isNullOrBlank() || !subtitle.isNullOrBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                    .fillMaxSize()
                    .padding(resolvedPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            if (hasHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = typographyRoles.screenTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = typographyRoles.supportingText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }

            AnimatedContent(
                targetState = surfaceState != null,
                transitionSpec = { motionScheme.stateChangeTransform(HouseholdMotionRole.STANDARD) },
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                label = "HouseholdScreenSurfaceState",
            ) { showingState ->
                if (showingState && surfaceState != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        surfaceState()
                    }
                } else {
                    val bodyModifier =
                        if (scrollable) {
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxSize()
                        }
                    Column(
                        modifier = bodyModifier,
                        verticalArrangement = Arrangement.spacedBy(spacing.lg),
                        content = content,
                    )
                }
            }
        }
    }
}
