package io.github.tks18.pfetl.household.android.ui.accessibility

import android.content.Context
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.debug.HouseholdFormHarness
import io.github.tks18.pfetl.household.android.navigation.TopLevelDestination
import io.github.tks18.pfetl.household.android.navigation.rememberHouseholdNavigationState
import io.github.tks18.pfetl.household.android.ui.component.FinancialAmountSpecimenCard
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.component.HouseholdErrorState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.component.HouseholdLoadingState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdMetricEmphasis
import io.github.tks18.pfetl.household.android.ui.component.HouseholdMetricTone
import io.github.tks18.pfetl.household.android.ui.component.HouseholdSectionHeader
import io.github.tks18.pfetl.household.android.ui.component.HouseholdSummaryMetric
import io.github.tks18.pfetl.household.android.ui.component.createSyntheticFinancialSpecimen
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheetContent
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdTextField
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionRole
import io.github.tks18.pfetl.household.android.ui.motion.LocalHouseholdReducedMotionPolicy
import io.github.tks18.pfetl.household.android.ui.motion.ReducedMotionPolicy
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class HouseholdAccessibilityContractTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "w960dp-h800dp")
    fun compactAndWideNavigationExposeOnlyActiveVariantAndHeadingSemantics() {
        val metadata = testMetadata()
        var shellWidth by mutableStateOf(360.dp)
        var shellHeight by mutableStateOf(800.dp)

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                Box(modifier = Modifier.width(shellWidth).height(shellHeight)) {
                    HouseholdAppScaffold(metadata = metadata)
                }
            }
        }

        composeRule.onNodeWithTag("shell_navigation_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("shell_navigation_rail").assertDoesNotExist()
        val topHeadingNode = composeRule.onNodeWithTag("shell_top_bar_title").fetchSemanticsNode()
        assertTrue(SemanticsProperties.Heading in topHeadingNode.config)

        val minTargetPx = with(composeRule.density) { 48.dp.toPx() }
        TopLevelDestination.entries.forEach { destination ->
            val nodes = composeRule.onAllNodesWithTag("nav_destination_${destination.name}").fetchSemanticsNodes()
            assertEquals(1, nodes.size)
            assertTrue(nodes.single().boundsInRoot.height >= minTargetPx)
        }

        shellWidth = 840.dp
        shellHeight = 720.dp
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("shell_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("shell_navigation_bar").assertDoesNotExist()
        TopLevelDestination.entries.forEach { destination ->
            val nodes = composeRule.onAllNodesWithTag("nav_destination_${destination.name}").fetchSemanticsNodes()
            assertEquals(1, nodes.size)
            assertTrue(nodes.single().boundsInRoot.height >= minTargetPx)
        }
    }

    @Test
    fun clickableAndNonClickableListRowsExposeCoherentSingleActionAndSettingsClickLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                Column {
                    HouseholdListRow(
                        headline = "Copy runtime",
                        supportingText = "Build info",
                        onClickLabel = "Copy runtime info",
                        onClick = {},
                        modifier = Modifier.testTag("row_clickable"),
                    )
                    HouseholdListRow(
                        headline = "Static summary",
                        supportingText = "Read-only info",
                        modifier = Modifier.testTag("row_static"),
                    )
                    HouseholdAppScaffold(
                        metadata = testMetadata(),
                        navigationState =
                            rememberHouseholdNavigationState(
                                startDestination = TopLevelDestination.SETTINGS,
                            ),
                    )
                }
            }
        }

        val clickableNode =
            composeRule
                .onNodeWithTag("row_clickable")
                .assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .fetchSemanticsNode()
        assertEquals("Copy runtime info", clickableNode.config[SemanticsActions.OnClick].label)

        val staticNode =
            composeRule
                .onNodeWithTag("row_static")
                .assertHasNoClickAction()
                .fetchSemanticsNode()
        assertFalse(SemanticsProperties.Role in staticNode.config)

        val settingsRowNode =
            composeRule
                .onNodeWithTag("shell_footer_action")
                .performScrollTo()
                .assertHasClickAction()
                .fetchSemanticsNode()
        assertEquals(
            context.getString(R.string.settings_runtime_copy_cd),
            settingsRowNode.config[SemanticsActions.OnClick].label,
        )
    }

    @Test
    fun formFieldsExposeErrorRoleAndStateWithoutDuplicateErrorSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val textError = "Enter a valid label"
        val selectorError = "Pick one classification"
        var selectorReadOnly by mutableStateOf(false)

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                Column {
                    HouseholdTextField(
                        state = rememberTextFieldState(),
                        label = "Label",
                        validation = HouseholdFieldValidation.Error(textError),
                        modifier = Modifier.testTag("acc_text_field"),
                    )
                    HouseholdMoneyField(
                        state = rememberTextFieldState("42.00"),
                        label = "Amount",
                        config = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                        modifier = Modifier.testTag("acc_money_field"),
                    )
                    HouseholdSelectorField(
                        label = "Classification",
                        selectedText = "Utilities",
                        placeholder = "Select an option",
                        validation = HouseholdFieldValidation.Error(selectorError),
                        readOnly = selectorReadOnly,
                        onOpen = {},
                        modifier = Modifier.testTag("acc_selector_field"),
                    )
                }
            }
        }

        val textFieldNode = composeRule.onNodeWithTag("acc_text_field").fetchSemanticsNode()
        assertEquals(textError, textFieldNode.config[SemanticsProperties.Error])
        val supportingErrorNode =
            composeRule
                .onNodeWithText(textError, useUnmergedTree = true)
                .fetchSemanticsNode()
        assertFalse(SemanticsProperties.Error in supportingErrorNode.config)

        val toggleButton =
            composeRule.onNodeWithContentDescription(context.getString(R.string.form_cd_toggle_sign))
        toggleButton.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(R.string.form_cd_sign_positive),
            ),
        )
        toggleButton.performClick()
        composeRule.waitForIdle()
        toggleButton.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(R.string.form_cd_sign_negative),
            ),
        )

        val selectorButton =
            composeRule
                .onNode(
                    hasAnyAncestor(hasTestTag("acc_selector_field")) and
                        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
                ).assertHasClickAction()
                .fetchSemanticsNode()
        assertEquals(selectorError, selectorButton.config[SemanticsProperties.Error])
        val selectorDesc = selectorButton.config[SemanticsProperties.ContentDescription].single()
        assertTrue(selectorDesc.contains("Classification"))
        assertTrue(selectorDesc.contains("Utilities"))
        assertFalse(selectorDesc.contains(selectorError))

        selectorReadOnly = true
        composeRule.waitForIdle()
        composeRule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    context.getString(R.string.form_cd_selector_read_only),
                ),
            ).assertIsDisplayed()
            .assertHasNoClickAction()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun interactiveIconAndActionControlsSatisfy48DpTargetAndSheetPaneSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HouseholdMoneyField(
                        state = rememberTextFieldState(),
                        label = "Amount",
                        config = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                    )
                    HouseholdSectionHeader(
                        title = "Actions",
                        actionLabel = "See all",
                        onActionClick = {},
                    )
                    HouseholdErrorState(
                        title = "Failed to load",
                        message = "Retry when ready.",
                        retryLabel = "Retry",
                        onRetry = {},
                    )
                    HouseholdLoadingState(message = null)
                    HouseholdSelectionSheetContent(
                        title = "Pick item",
                        onDismiss = {},
                        confirmLabel = "Confirm",
                        onConfirm = {},
                    ) {
                        Text(text = "Item 1")
                    }
                }
            }
        }

        val minTargetPx = with(composeRule.density) { 48.dp.toPx() }
        val signButtonBounds =
            composeRule
                .onNodeWithContentDescription(context.getString(R.string.form_cd_toggle_sign))
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(signButtonBounds.width >= minTargetPx)
        assertTrue(signButtonBounds.height >= minTargetPx)

        val closeSheetBounds =
            composeRule
                .onNodeWithContentDescription(context.getString(R.string.form_cd_close_sheet))
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(closeSheetBounds.width >= minTargetPx)
        assertTrue(closeSheetBounds.height >= minTargetPx)

        assertTrue(
            composeRule
                .onNodeWithText("See all")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
                .height >= minTargetPx,
        )
        assertTrue(
            composeRule
                .onNodeWithText("Retry")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
                .height >= minTargetPx,
        )
        assertTrue(
            composeRule
                .onNodeWithText("Confirm")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot
                .height >= minTargetPx,
        )

        val sheetTitleHeading =
            composeRule
                .onNodeWithText("Pick item")
                .performScrollTo()
                .fetchSemanticsNode()
        assertTrue(SemanticsProperties.Heading in sheetTitleHeading.config)
        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Pick item"))
            .assertIsDisplayed()

        composeRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .performScrollTo()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf(context.getString(R.string.loading_default_message)),
                ),
            )
    }

    @Test
    fun reducedMotionPolicyInjectionCollapsesTransitionsWhilePreservingLoadingProgress() {
        var isReduced by mutableStateOf(true)
        var observedReduced = false
        var emphasizedFloatIsSpring = false
        var emphasizedOffsetIsSnap = false
        var hierarchicalMatchesReducedFade = false

        composeRule.setContent {
            CompositionLocalProvider(
                LocalHouseholdReducedMotionPolicy provides ReducedMotionPolicy { isReduced },
            ) {
                HouseholdTheme(dynamicColor = false) {
                    val scheme = HouseholdTheme.motion
                    observedReduced = scheme.isReducedMotion
                    emphasizedFloatIsSpring = scheme.floatSpec(HouseholdMotionRole.EMPHASIZED) is SpringSpec
                    emphasizedOffsetIsSnap = scheme.intOffsetSpec(HouseholdMotionRole.EMPHASIZED) is SnapSpec
                    val hierarchical = scheme.hierarchicalContentTransform(isPop = false)
                    val topLevel = scheme.topLevelContentTransform()
                    hierarchicalMatchesReducedFade =
                        hierarchical.targetContentEnter != EnterTransition.None &&
                        hierarchical.targetContentEnter == topLevel.targetContentEnter
                    HouseholdLoadingState(message = "Working…")
                }
            }
        }

        assertTrue(observedReduced)
        assertFalse(emphasizedFloatIsSpring)
        assertTrue(emphasizedOffsetIsSnap)
        assertTrue(hierarchicalMatchesReducedFade)
        composeRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertIsDisplayed()

        isReduced = false
        composeRule.waitForIdle()
        assertFalse(observedReduced)
        assertTrue(emphasizedFloatIsSpring)
        assertFalse(emphasizedOffsetIsSnap)
        assertFalse(hierarchicalMatchesReducedFade)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun fontScale200PercentRendersLargeFinancialAmountsWithoutDigitClipping() {
        val largeSpecimen = createSyntheticFinancialSpecimen(useLargeGroupedAmounts = true, locale = Locale.US)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Column(modifier = Modifier.width(360.dp)) {
                        HouseholdSummaryMetric(
                            label = "Net balance",
                            value = largeSpecimen.heroAmount,
                            tone = HouseholdMetricTone.NEUTRAL,
                            emphasis = HouseholdMetricEmphasis.HERO,
                            badgeText = "Sample status",
                            modifier = Modifier.testTag("acc_hero_metric"),
                        )
                        Box(modifier = Modifier.height(600.dp)) {
                            FinancialAmountSpecimenCard(specimen = largeSpecimen)
                        }
                    }
                }
            }
        }

        val maxWidthPx = with(composeRule.density) { 360.dp.toPx() }
        val heroNode = composeRule.onNodeWithTag("specimen_hero_amount", useUnmergedTree = true)
        heroNode.assertIsDisplayed()
        assertNoVisualOverflow(heroNode.fetchSemanticsNode(), maxWidthPx)

        val metricAmountNode =
            composeRule
                .onAllNodes(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.Text,
                        listOf(AnnotatedString(largeSpecimen.heroAmount.displayText)),
                    ),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
                .first()
        assertNoVisualOverflow(metricAmountNode, maxWidthPx)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun fontScale200PercentRendersNavigationBarLabelsAndHarnessWithoutClipping() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var showHarness by mutableStateOf(false)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                        if (showHarness) {
                            HouseholdFormHarness(
                                moneyConfig = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                            )
                        } else {
                            HouseholdAppScaffold(metadata = testMetadata())
                        }
                    }
                }
            }
        }

        val maxWidthPx = with(composeRule.density) { 360.dp.toPx() }
        TopLevelDestination.entries.forEach { destination ->
            val labelText = context.getString(destination.labelRes)
            val labelNode =
                composeRule
                    .onNode(
                        hasAnyAncestor(hasTestTag("nav_destination_${destination.name}")) and
                            hasText(labelText),
                        useUnmergedTree = true,
                    ).assertIsDisplayed()
                    .fetchSemanticsNode()
            assertNoVisualOverflow(labelNode, maxWidthPx)
        }

        showHarness = true
        composeRule.waitForIdle()

        val harnessAction =
            composeRule
                .onNodeWithTag("harness_primary_action")
                .performScrollTo()
                .assertIsDisplayed()
                .fetchSemanticsNode()
        assertTrue(harnessAction.boundsInRoot.right <= maxWidthPx + 1f)
    }

    @Test
    fun accessibilityAndMotionPackagesRemainFreeOfDomainAndSettingsPersistence() {
        val repoRoot = findRepositoryRoot()
        val dirs =
            listOf(
                File(repoRoot, "androidApp/src/main/kotlin/io/github/tks18/pfetl/household/android/ui/accessibility"),
                File(repoRoot, "androidApp/src/main/kotlin/io/github/tks18/pfetl/household/android/ui/motion"),
            )
        val files = dirs.flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
        assertTrue(files.isNotEmpty())

        val forbidden = listOf("shared.feature", "MoneyAmount", "sqldelight", "DataStore", "desktop")
        val violations = mutableListOf<String>()
        for (file in files) {
            val text = file.readText()
            for (pattern in forbidden) {
                if (text.contains(pattern)) {
                    violations.add("${file.name} must not reference '$pattern'.")
                }
            }
        }
        assertEquals(emptyList<String>(), violations)
    }

    private fun assertNoVisualOverflow(
        node: SemanticsNode,
        maxWidthPx: Float,
    ) {
        assertTrue(
            "Expected node bounds right (${node.boundsInRoot.right}) <= $maxWidthPx",
            node.boundsInRoot.right <= maxWidthPx + 1f,
        )
        val results = mutableListOf<TextLayoutResult>()
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        if (action != null && action(results) && results.isNotEmpty()) {
            val layout = results.first()
            assertEquals(
                "Expected unconstrained maxLines for '${layout.layoutInput.text}'",
                Int.MAX_VALUE,
                layout.layoutInput.maxLines,
            )
            assertEquals(
                "Expected non-ellipsizing overflow for '${layout.layoutInput.text}'",
                TextOverflow.Clip,
                layout.layoutInput.overflow,
            )
            assertFalse(
                "Expected no vertical text clipping for '${layout.layoutInput.text}'",
                layout.didOverflowHeight,
            )
            assertTrue(node.boundsInRoot.width > 0f)
        }
    }

    private fun testMetadata(): BootstrapMetadata =
        BootstrapMetadata.create(
            versionName = "0.1.0-dev",
            platform =
                PlatformInfo(
                    kind = PlatformKind.ANDROID,
                    runtimeLabel = "Android API 37",
                    isAuthoritativeWriter = true,
                ),
        )

    private fun findRepositoryRoot(): File {
        var current: File? = File(".").canonicalFile
        while (current != null) {
            val hasSettings = File(current, "settings.gradle.kts").exists()
            val hasAndroidApp = File(current, "androidApp/build.gradle.kts").exists()
            if (hasSettings && hasAndroidApp) {
                return current
            }
            current = current.parentFile
        }
        error("Could not locate repository root from working directory.")
    }
}
