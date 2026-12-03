package io.github.tks18.pfetl.household.android.ui.haptics

import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File

@RunWith(RobolectricTestRunner::class)
class HouseholdHapticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everySemanticIntentMapsToDistinctExpectedPlatformFeedbackType() {
        val recordedTypes = mutableListOf<HapticFeedbackType>()
        var fakeClockMillis = 0L
        val haptics =
            PlatformHouseholdHaptics(
                platformFeedback =
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                            recordedTypes.add(hapticFeedbackType)
                        }
                    },
                availabilityPolicy = { true },
                clockMillis = { fakeClockMillis },
            )

        HapticIntent.entries.forEach { intent ->
            haptics.perform(intent)
            fakeClockMillis += 100L
        }

        assertEquals(
            listOf(
                HapticFeedbackType.SegmentTick,
                HapticFeedbackType.Confirm,
                HapticFeedbackType.Reject,
                HapticFeedbackType.LongPress,
            ),
            recordedTypes,
        )
    }

    @Test
    fun unavailablePolicyAndPlatformExceptionsDegradeSilentlyWithoutThrowing() {
        val recordedTypes = mutableListOf<HapticFeedbackType>()
        val disabledHaptics =
            PlatformHouseholdHaptics(
                platformFeedback =
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                            recordedTypes.add(hapticFeedbackType)
                        }
                    },
                availabilityPolicy = { false },
            )
        HapticIntent.entries.forEach { intent -> disabledHaptics.perform(intent) }
        assertTrue(recordedTypes.isEmpty())

        val throwingHaptics =
            PlatformHouseholdHaptics(
                platformFeedback =
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType): Nothing =
                            throw SecurityException("Haptics denied by test fixture")
                    },
                availabilityPolicy = { true },
            )
        HapticIntent.entries.forEach { intent -> throwingHaptics.perform(intent) }

        val runtimeThrowingHaptics =
            PlatformHouseholdHaptics(
                platformFeedback =
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType): Nothing =
                            throw IllegalStateException("Platform feedback unavailable")
                    },
                availabilityPolicy = { true },
            )
        runtimeThrowingHaptics.perform(HapticIntent.CONFIRMATION)
    }

    @Test
    fun rapidRepeatedTapsAreThrottledWithinCooldownWindow() {
        val recordedTypes = mutableListOf<HapticFeedbackType>()
        var fakeClockMillis = 1_000L
        val haptics =
            PlatformHouseholdHaptics(
                platformFeedback =
                    object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                            recordedTypes.add(hapticFeedbackType)
                        }
                    },
                availabilityPolicy = { true },
                clockMillis = { fakeClockMillis },
                minIntervalMillis = 40L,
            )

        haptics.perform(HapticIntent.SELECTION)
        fakeClockMillis = 1_010L
        haptics.perform(HapticIntent.SELECTION)
        fakeClockMillis = 1_039L
        haptics.perform(HapticIntent.SELECTION)
        fakeClockMillis = 1_040L
        haptics.perform(HapticIntent.CONFIRMATION)

        assertEquals(
            listOf(
                HapticFeedbackType.SegmentTick,
                HapticFeedbackType.Confirm,
            ),
            recordedTypes,
        )
    }

    @Test
    @Suppress("DEPRECATION")
    fun androidSystemPolicyRespectsTouchSettingAndVibratorAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
        Shadows.shadowOf(vibrator).setHasVibrator(true)

        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        assertTrue(AndroidSystemHapticAvailabilityPolicy(context).isHapticsAvailable())

        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)
        assertFalse(AndroidSystemHapticAvailabilityPolicy(context).isHapticsAvailable())

        Settings.System.putInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        Shadows.shadowOf(vibrator).setHasVibrator(false)
        assertFalse(AndroidSystemHapticAvailabilityPolicy(context).isHapticsAvailable())
    }

    @Test
    fun reducedMotionDoesNotSuppressSemanticHapticsInThemeOrSpecimen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recordedIntents = mutableListOf<HapticIntent>()

        composeRule.setContent {
            HouseholdTheme(
                dynamicColor = false,
                reducedMotion = true,
                haptics = HouseholdHaptics { intent -> recordedIntents.add(intent) },
            ) {
                HapticFeedbackSpecimenCard(isHapticsReady = true)
            }
        }

        val activeBadge = context.getString(R.string.haptics_preview_active_badge)
        composeRule.onNodeWithTag("haptics_availability_badge").assertTextEquals(activeBadge)
        composeRule.onNodeWithText(context.getString(R.string.haptics_preview_status_idle)).assertIsDisplayed()

        composeRule.onNodeWithTag("haptic_option_DETAILED").performClick()
        val selectedDetailed =
            context.getString(
                R.string.haptics_preview_status_selected,
                context.getString(R.string.haptics_preview_option_detailed),
            )
        composeRule.onNodeWithText(selectedDetailed).assertIsDisplayed()

        composeRule.onNodeWithTag("haptic_action_confirm").performClick()
        composeRule.onNodeWithText(context.getString(R.string.haptics_preview_status_confirmed)).assertIsDisplayed()

        composeRule.onNodeWithTag("haptic_action_reject").performClick()
        composeRule.onNodeWithText(context.getString(R.string.haptics_preview_status_rejected)).assertIsDisplayed()

        composeRule.onNodeWithTag("haptic_action_long_press").performTouchInput { longClick() }
        composeRule.onNodeWithText(context.getString(R.string.haptics_preview_status_threshold)).assertIsDisplayed()

        assertEquals(
            listOf(
                HapticIntent.SELECTION,
                HapticIntent.CONFIRMATION,
                HapticIntent.REJECTION,
                HapticIntent.LONG_PRESS_THRESHOLD,
            ),
            recordedIntents,
        )
    }

    @Test
    fun featureAndShellCodeDoNotReferencePlatformHapticConstantsOutsideHapticsPackage() {
        val repoRoot = findRepositoryRoot()
        val androidMainDir = File(repoRoot, "androidApp/src/main/kotlin")
        val files =
            androidMainDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { !it.path.replace('\\', '/').contains("/ui/haptics/") }
                .toList()
        assertTrue(files.isNotEmpty())

        val forbiddenPatterns =
            listOf(
                "HapticFeedbackType",
                "LocalHapticFeedback",
                "HapticFeedbackConstants",
                "HapticFeedbackConstantsCompat",
                "performHapticFeedback",
            )
        val violations = mutableListOf<String>()
        for (file in files) {
            val text = file.readText()
            for (pattern in forbiddenPatterns) {
                if (text.contains(pattern)) {
                    violations.add("${file.name} must not reference '$pattern' outside ui/haptics/.")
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
