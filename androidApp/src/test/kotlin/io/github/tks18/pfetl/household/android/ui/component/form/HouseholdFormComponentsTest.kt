package io.github.tks18.pfetl.household.android.ui.component.form

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.debug.HouseholdFormHarness
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.haptics.HouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class HouseholdFormComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectorFieldClickOpensSheetAndDoesNotExposeTextInputSemantics() {
        var openCount = 0
        var isReadOnly by mutableStateOf(false)
        var validation by mutableStateOf<HouseholdFieldValidation>(HouseholdFieldValidation.Valid("Tap to pick"))

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdSelectorField(
                    label = "Classification",
                    selectedText = null,
                    placeholder = "Select an option",
                    validation = validation,
                    readOnly = isReadOnly,
                    onOpen = { openCount += 1 },
                    modifier = Modifier.testTag("selector_field"),
                )
            }
        }

        val interactiveButton =
            composeRule
                .onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assertIsDisplayed()
                .assertHasClickAction()
        val semantics = interactiveButton.fetchSemanticsNode()
        assertFalse(SemanticsProperties.EditableText in semantics.config)
        assertFalse(SemanticsActions.SetText in semantics.config)

        val minHeightPx = with(composeRule.density) { 48.dp.toPx() }
        assertTrue(semantics.boundsInRoot.height >= minHeightPx)

        interactiveButton.performClick()
        assertEquals(1, openCount)

        isReadOnly = true
        validation = HouseholdFieldValidation.Error("Should stay suppressed while read-only")
        composeRule.waitForIdle()

        val readonlyNodes =
            composeRule
                .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .fetchSemanticsNodes()
        assertTrue(readonlyNodes.isEmpty())
        composeRule.onNodeWithText("Should stay suppressed while read-only").assertDoesNotExist()
        composeRule.onNodeWithText("Classification", useUnmergedTree = true).assertHasNoClickAction()
    }

    @Test
    fun textFieldInvalidExposesErrorSemanticsWhileReadOnlySuppressesError() {
        var readOnly by mutableStateOf(false)
        val errorMessage = "Label cannot be empty"

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                val state = rememberTextFieldState()
                HouseholdTextField(
                    state = state,
                    label = "Item label",
                    readOnly = readOnly,
                    validation = HouseholdFieldValidation.Error(errorMessage),
                    modifier = Modifier.testTag("text_field"),
                )
            }
        }

        composeRule.onNodeWithText(errorMessage).assertIsDisplayed()
        val fieldNode = composeRule.onNodeWithTag("text_field").assertIsDisplayed().fetchSemanticsNode()
        assertEquals(errorMessage, fieldNode.config[SemanticsProperties.Error])

        readOnly = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(errorMessage).assertDoesNotExist()
        val readOnlyNode = composeRule.onNodeWithTag("text_field").fetchSemanticsNode()
        assertFalse(SemanticsProperties.Error in readOnlyNode.config)
    }

    @Test
    fun moneyFieldSupportsSignedDecimalMiddleEditsAndLocaleSeparatorWithoutDoubleParsing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val state = TextFieldState()

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdMoneyField(
                    state = state,
                    label = "Amount",
                    config =
                        HouseholdMoneyFieldConfig(
                            decimalSeparator = '.',
                            maxFractionDigits = 2,
                            allowSign = true,
                        ),
                    modifier = Modifier.testTag("money_field"),
                )
            }
        }

        val field = composeRule.onNodeWithTag("money_field")
        field.performClick()
        field.performTextInput("-125.50")
        composeRule.waitForIdle()
        assertEquals("-125.50", state.text.toString())

        // Insert digit in the middle without cursor jumping unexpectedly
        field.performTextInputSelection(TextRange(2))
        field.performTextInput("9")
        composeRule.waitForIdle()
        assertEquals("-1925.50", state.text.toString())
        assertEquals(TextRange(3), state.selection)

        // Attempt a second decimal separator -> reverted cleanly
        field.performTextInputSelection(TextRange(state.text.length))
        field.performTextInput(".")
        composeRule.waitForIdle()
        assertEquals("-1925.50", state.text.toString())

        // Attempt a 3rd fraction digit -> reverted cleanly
        field.performTextInput("7")
        composeRule.waitForIdle()
        assertEquals("-1925.50", state.text.toString())

        // Toggle sign via button
        composeRule
            .onNodeWithContentDescription(context.getString(R.string.form_cd_toggle_sign))
            .performClick()
        composeRule.waitForIdle()
        assertEquals("1925.50", state.text.toString())

        assertEquals(',', resolveMoneyDecimalSeparator(Locale.FRANCE))
        assertEquals('.', resolveMoneyDecimalSeparator(Locale.US))
        assertTrue(
            isValidMoneyInputGrammar(
                text = "-1234,56",
                decimalSeparator = ',',
                maxFractionDigits = 2,
                allowSign = true,
            ),
        )
        assertFalse(
            isValidMoneyInputGrammar(
                text = "-123.45",
                decimalSeparator = '.',
                maxFractionDigits = 2,
                allowSign = false,
            ),
        )
    }

    @Test
    fun imeNextAdvancesExplicitlyToConfiguredTargetsAndImeDoneClearsFocusInHarness() {
        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdFormHarness(
                    moneyConfig = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                )
            }
        }

        val nameField = composeRule.onNodeWithTag("harness_name_field")
        val amountField = composeRule.onNodeWithTag("harness_amount_field")
        val notesField = composeRule.onNodeWithTag("harness_notes_field")

        nameField.performClick()
        nameField.assertIsFocused()
        nameField.performTextInput("Household items")
        nameField.performImeAction()
        composeRule.waitForIdle()

        amountField.assertIsFocused()
        amountField.performTextInput("-15.25")
        amountField.performImeAction()
        composeRule.waitForIdle()

        notesField.performScrollTo()
        notesField.assertIsFocused()
        notesField.performTextInput("Synthetic note")
        notesField.performImeAction()
        composeRule.waitForIdle()

        notesField.assertIsNotFocused()
    }

    @Test
    fun selectionSheetDismissAndSelectionPreserveTypedFormState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recordedHaptics = mutableListOf<HapticIntent>()

        composeRule.setContent {
            HouseholdTheme(
                dynamicColor = false,
                haptics = HouseholdHaptics { intent -> recordedHaptics.add(intent) },
            ) {
                HouseholdFormHarness(
                    moneyConfig = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                )
            }
        }

        composeRule.onNodeWithTag("harness_name_field").performClick()
        composeRule.onNodeWithTag("harness_name_field").performTextInput("Groceries")
        composeRule.onNodeWithTag("harness_amount_field").performClick()
        composeRule.onNodeWithTag("harness_amount_field").performTextInput("-42.50")

        // Open sheet, then dismiss without choosing -> typed fields remain intact
        composeRule.onNodeWithTag("harness_selector_field").performScrollTo()
        composeRule
            .onNodeWithText(
                context.getString(R.string.form_harness_selector_placeholder),
                useUnmergedTree = true,
            ).performClick()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithText(context.getString(R.string.form_harness_sheet_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription(context.getString(R.string.form_cd_close_sheet))
            .performClick()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithText(context.getString(R.string.form_harness_sheet_title))
            .assertDoesNotExist()
        composeRule
            .onNodeWithTag("harness_name_field")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.EditableText,
                    AnnotatedString("Groceries"),
                ),
            )
        composeRule
            .onNodeWithTag("harness_amount_field")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.EditableText,
                    AnnotatedString("-42.50"),
                ),
            )

        // Re-open sheet and choose Option B
        composeRule
            .onNodeWithText(context.getString(R.string.form_harness_selector_placeholder), useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("harness_option_Option B").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Option B", useUnmergedTree = true).assertIsDisplayed()

        // Submit and verify confirmation status + haptic
        composeRule.onNodeWithTag("harness_primary_action").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag("harness_submit_status")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.form_harness_status_valid))
            .assertIsDisplayed()
        assertEquals(listOf(HapticIntent.SELECTION, HapticIntent.CONFIRMATION), recordedHaptics)
    }

    @Test
    fun harnessStateRestoresAcrossRecreationAndRemainsReadableAt200PercentFont() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Box(modifier = Modifier.width(360.dp)) {
                        HouseholdFormHarness(
                            moneyConfig = HouseholdMoneyFieldConfig(decimalSeparator = '.', allowSign = true),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("harness_name_field").performClick()
        composeRule.onNodeWithTag("harness_name_field").performTextInput("Restored item")
        composeRule.onNodeWithTag("harness_primary_action").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Amount & selector errors appear at 200% font without clipping
        val amountError = context.getString(R.string.form_harness_amount_error)
        composeRule.onNodeWithTag("harness_amount_field").performScrollTo()
        composeRule.onNodeWithText(amountError).assertIsDisplayed()
        val maxWidthPx = with(composeRule.density) { 360.dp.toPx() }
        val errorBounds =
            composeRule
                .onAllNodesWithText(amountError)
                .fetchSemanticsNodes()
                .first()
                .boundsInRoot
        assertTrue(errorBounds.right <= maxWidthPx + 1f)

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag("harness_name_field")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.EditableText,
                    AnnotatedString("Restored item"),
                ),
            )
    }

    @Test
    fun formComponentsContainNoDomainImportsOrFloatingPointParsing() {
        val repoRoot = findRepositoryRoot()
        val sourceRoot = File(repoRoot, "androidApp/src")
        val appPackage = "kotlin/io/github/tks18/pfetl/household/android"
        val components = File(sourceRoot, "main/$appPackage/ui/component/form")
        val harness = File(sourceRoot, "debug/$appPackage/debug/HouseholdFormHarness.kt")
        val componentFiles = components.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(componentFiles.isNotEmpty())
        assertTrue(harness.isFile)
        val files = componentFiles + harness

        val forbiddenPatterns =
            listOf(
                "shared.feature",
                "MoneyAmount",
                "toDouble",
                "toFloat",
                "parseDouble",
                "parseFloat",
                "BigDecimal",
            )
        val violations = mutableListOf<String>()
        for (file in files) {
            val content = file.readText()
            for (pattern in forbiddenPatterns) {
                if (content.contains(pattern)) {
                    violations.add("${file.name} must not reference '$pattern'.")
                }
            }
        }
        assertEquals(emptyList<String>(), violations)
    }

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
