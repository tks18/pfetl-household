package io.github.tks18.pfetl.household.android.ui.component

import android.content.res.Configuration
import androidx.activity.compose.ReportDrawn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.navigation.HouseholdNavDisplay
import io.github.tks18.pfetl.household.android.navigation.HouseholdNavigationState
import io.github.tks18.pfetl.household.android.navigation.TopLevelDestination
import io.github.tks18.pfetl.household.android.navigation.rememberHouseholdNavigationState
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HouseholdAppScaffold(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
    navigationState: HouseholdNavigationState = rememberHouseholdNavigationState(),
    windowLayoutOverride: HouseholdWindowLayout? = null,
    appGraph: AndroidAppGraph? = null,
) {
    val activeDestination = navigationState.currentDestination
    val isTopLevelRoute = navigationState.isTopLevelRoute
    val topLevelDestinations = TopLevelDestination.entries.filter { it.participatesInTopLevelNav }
    val typographyRoles = HouseholdTheme.typographyRoles
    val dimensions = HouseholdTheme.dimensions

    ReportDrawn()

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true },
    ) {
        val windowLayout =
            windowLayoutOverride
                ?: resolveHouseholdWindowLayout(
                    width = maxWidth,
                    height = maxHeight,
                    dimensions = dimensions,
                )
        val usesNavigationRail = isTopLevelRoute && windowLayout.usesNavigationRail
        val scaffoldContentInsets =
            if (!isTopLevelRoute) {
                WindowInsets(0, 0, 0, 0)
            } else if (usesNavigationRail) {
                WindowInsets.safeDrawing
                    .exclude(WindowInsets.ime)
                    .only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
            } else {
                WindowInsets.safeDrawing.exclude(WindowInsets.ime)
            }
        val topBarInsets =
            if (usesNavigationRail) {
                TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.End)
            } else {
                TopAppBarDefaults.windowInsets
            }

        Row(modifier = Modifier.fillMaxSize()) {
            if (usesNavigationRail) {
                HouseholdNavigationRail(
                    destinations = topLevelDestinations,
                    activeDestination = activeDestination,
                    onSelectDestination = navigationState::selectTopLevel,
                )
            }

            Scaffold(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                contentWindowInsets = scaffoldContentInsets,
                topBar = {
                    if (isTopLevelRoute) {
                        TopAppBar(
                            windowInsets = topBarInsets,
                            title = {
                                Column {
                                    Text(
                                        text = stringResource(activeDestination.titleRes),
                                        style = typographyRoles.screenTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier =
                                            Modifier
                                                .testTag("shell_top_bar_title")
                                                .householdHeading(),
                                    )
                                    Text(
                                        text = metadata.productName,
                                        style = typographyRoles.caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            colors =
                                TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevelRoute && !usesNavigationRail) {
                        HouseholdNavigationBar(
                            destinations = topLevelDestinations,
                            activeDestination = activeDestination,
                            onSelectDestination = navigationState::selectTopLevel,
                        )
                    }
                },
            ) { innerPadding ->
                val hostModifier =
                    if (isTopLevelRoute) {
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                            .imePadding()
                            .testTag("shell_content_host")
                    } else {
                        Modifier
                            .fillMaxSize()
                            .testTag("shell_content_host")
                    }
                Box(
                    modifier = hostModifier,
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier =
                        if (isTopLevelRoute && windowLayout.usesExpandedWorkspaceCap) {
                            Modifier
                                .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                                .fillMaxSize()
                        } else {
                            Modifier.fillMaxSize()
                        }
                    HouseholdNavDisplay(
                        navigationState = navigationState,
                        metadata = metadata,
                        appGraph = appGraph,
                        modifier = contentModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun HouseholdNavigationBar(
    destinations: List<TopLevelDestination>,
    activeDestination: TopLevelDestination,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    val typographyRoles = HouseholdTheme.typographyRoles
    NavigationBar(
        modifier = Modifier.testTag("shell_navigation_bar"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        destinations.forEach { destination ->
            val selected = destination == activeDestination
            val label = stringResource(destination.labelRes)
            val description = stringResource(destination.contentDescriptionRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectDestination(destination) },
                modifier =
                    Modifier
                        .testTag("nav_destination_${destination.name}")
                        .semantics { contentDescription = description },
                icon = {
                    Icon(
                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = typographyRoles.caption,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
private fun HouseholdNavigationRail(
    destinations: List<TopLevelDestination>,
    activeDestination: TopLevelDestination,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    NavigationRail(
        modifier = Modifier.testTag("shell_navigation_rail"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = NavigationRailDefaults.windowInsets,
    ) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            destinations.forEach { destination ->
                val selected = destination == activeDestination
                val label = stringResource(destination.labelRes)
                val description = stringResource(destination.contentDescriptionRes)
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectDestination(destination) },
                    modifier =
                        Modifier
                            .testTag("nav_destination_${destination.name}")
                            .semantics { contentDescription = description },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = typographyRoles.caption,
                        )
                    },
                    alwaysShowLabel = true,
                )
            }
        }
    }
}

private fun previewMetadata(): BootstrapMetadata =
    BootstrapMetadata.create(
        versionName = "0.1.0-dev",
        platform =
            PlatformInfo(
                kind = PlatformKind.ANDROID,
                runtimeLabel = "Android API 37",
                isAuthoritativeWriter = true,
            ),
    )

@Preview(name = "Compact Light", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(
    name = "Compact Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "Compact 200% Font", showBackground = true, widthDp = 360, heightDp = 800, fontScale = 2.0f)
@Composable
private fun HouseholdAppScaffoldPreview() {
    HouseholdTheme(dynamicColor = false) {
        HouseholdAppScaffold(metadata = previewMetadata())
    }
}

@Preview(name = "Landscape Rail", showBackground = true, widthDp = 800, heightDp = 360)
@Preview(name = "Wide Rail Light", showBackground = true, widthDp = 960, heightDp = 720)
@Preview(
    name = "Wide Rail Dark",
    showBackground = true,
    widthDp = 960,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdAppScaffoldAdaptivePreview() {
    HouseholdTheme(dynamicColor = false) {
        HouseholdAppScaffold(metadata = previewMetadata())
    }
}

@Preview(
    name = "Settings Shell Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdAppScaffoldSettingsPreview() {
    val navigationState = rememberHouseholdNavigationState(startDestination = TopLevelDestination.SETTINGS)
    HouseholdTheme(dynamicColor = false) {
        HouseholdAppScaffold(
            metadata = previewMetadata(),
            navigationState = navigationState,
        )
    }
}
