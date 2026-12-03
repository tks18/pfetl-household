package io.github.tks18.pfetl.household.android.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
class HouseholdMotionSchemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun instantRoleAlwaysResolvesToImmediateSnapInNormalAndReducedModes() {
        listOf(
            HouseholdMotionScheme(isReducedMotion = false),
            HouseholdMotionScheme(isReducedMotion = true),
        ).forEach { scheme ->
            assertTrue(scheme.floatSpec(HouseholdMotionRole.INSTANT) is SnapSpec)
            assertTrue(scheme.intOffsetSpec(HouseholdMotionRole.INSTANT) is SnapSpec)
            assertTrue(scheme.fadeSpec(HouseholdMotionRole.INSTANT) is SnapSpec)

            val stateTransform = scheme.stateChangeTransform(HouseholdMotionRole.INSTANT)
            assertEquals(EnterTransition.None, stateTransform.targetContentEnter)
            assertEquals(ExitTransition.None, stateTransform.initialContentExit)
        }
    }

    @Test
    fun reducedMotionNeverReturnsSpringSpecAndCollapsesSpatialMovement() {
        val normal = HouseholdMotionScheme(isReducedMotion = false)
        val emphasizedFloat = normal.floatSpec(HouseholdMotionRole.EMPHASIZED)
        assertTrue(emphasizedFloat is SpringSpec)
        assertEquals(Spring.DampingRatioNoBouncy, (emphasizedFloat as SpringSpec).dampingRatio)

        val reduced = HouseholdMotionScheme(isReducedMotion = true)
        HouseholdMotionRole.entries.forEach { role ->
            assertFalse(
                "Reduced floatSpec for $role must never return SpringSpec",
                reduced.floatSpec(role) is SpringSpec,
            )
            assertTrue(
                "Reduced intOffsetSpec for $role must collapse to SnapSpec",
                reduced.intOffsetSpec(role) is SnapSpec,
            )
            assertFalse(
                "Reduced fadeSpec for $role must never return SpringSpec",
                reduced.fadeSpec(role) is SpringSpec,
            )
        }
        assertTrue(reduced.fadeSpec(HouseholdMotionRole.EMPHASIZED) is TweenSpec)
        assertTrue(reduced.topLevelContentTransform().targetContentEnter != EnterTransition.None)
        assertTrue(reduced.hierarchicalContentTransform(isPop = true).targetContentEnter != EnterTransition.None)
    }

    @Test
    fun androidSystemReducedMotionPolicyReadsAnimatorDurationScale() {
        assertTrue(isAnimatorScaleReduced(0f))
        assertTrue(isAnimatorScaleReduced(-1f))
        assertFalse(isAnimatorScaleReduced(0.5f))
        assertFalse(isAnimatorScaleReduced(1.0f))

        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue(AndroidSystemReducedMotionPolicy(context).isReducedMotionEnabled())

        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        assertFalse(AndroidSystemReducedMotionPolicy(context).isReducedMotionEnabled())
    }

    @Test
    fun householdThemeRespectsInjectedReducedMotionPolicyPrecedence() {
        var policyEnabled by mutableStateOf(true)
        var explicitOverride by mutableStateOf<Boolean?>(null)
        var observedReduced = false

        composeRule.setContent {
            HouseholdTheme(
                dynamicColor = false,
                reducedMotion = explicitOverride,
                reducedMotionPolicy = ReducedMotionPolicy { policyEnabled },
            ) {
                observedReduced = HouseholdTheme.motion.isReducedMotion
            }
        }

        assertTrue(observedReduced)

        policyEnabled = false
        composeRule.waitForIdle()
        assertFalse(observedReduced)

        explicitOverride = true
        composeRule.waitForIdle()
        assertTrue(observedReduced)
    }

    @Test
    fun householdThemeProvidesMotionSchemeAndSpecimenPreservesStateInReducedMode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var specimenState by mutableStateOf(MotionSpecimenState.IDLE)
        var reducedFlag by mutableStateOf(false)
        var observedReduced = false

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false, reducedMotion = reducedFlag) {
                observedReduced = HouseholdTheme.motion.isReducedMotion
                MotionLanguageSpecimenCard(state = specimenState)
            }
        }

        assertFalse(observedReduced)
        composeRule
            .onNodeWithTag("motion_mode_badge")
            .assertTextEquals(context.getString(R.string.motion_preview_standard_badge))
        composeRule
            .onNodeWithText(context.getString(R.string.motion_preview_state_idle))
            .assertIsDisplayed()

        reducedFlag = true
        specimenState = MotionSpecimenState.SAVED
        composeRule.waitForIdle()

        assertTrue(observedReduced)
        composeRule
            .onNodeWithTag("motion_mode_badge")
            .assertTextEquals(context.getString(R.string.motion_preview_reduced_badge))
        composeRule
            .onNodeWithText(context.getString(R.string.motion_preview_state_saved))
            .assertIsDisplayed()
    }

    @Test
    fun screenAndNavigationCodeContainNoHardcodedAnimationSpecsOutsideMotionPackage() {
        val repoRoot = findRepositoryRoot()
        val androidMainDir = File(repoRoot, "androidApp/src/main/kotlin")
        val files =
            androidMainDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { !it.path.replace('\\', '/').contains("/ui/motion/") }
                .toList()
        assertTrue(files.isNotEmpty())

        val forbiddenPatterns = listOf("tween(", "spring(", "keyframes(", "snap(")
        val violations = mutableListOf<String>()
        for (file in files) {
            val text = file.readText()
            for (pattern in forbiddenPatterns) {
                if (text.contains(pattern)) {
                    violations.add("${file.name} must not hardcode '$pattern' outside ui/motion/.")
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
