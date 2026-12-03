package io.github.tks18.pfetl.household.android.ui.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.IntOffset

/**
 * Semantic motion categories for PFETL Household. Screens reference roles rather than raw
 * millisecond durations so high-frequency financial entry stays immediate while key transitions
 * remain coherent.
 */
enum class HouseholdMotionRole {
    INSTANT,
    STANDARD,
    EMPHASIZED,
    SUCCESS,
    ATTENTION,
}

/**
 * Centralized Android motion specification and reduced-motion adapter.
 */
@Immutable
data class HouseholdMotionScheme(
    val isReducedMotion: Boolean,
) {
    fun floatSpec(role: HouseholdMotionRole): FiniteAnimationSpec<Float> =
        when (role) {
            HouseholdMotionRole.INSTANT -> snap()
            HouseholdMotionRole.STANDARD -> {
                if (isReducedMotion) {
                    snap()
                } else {
                    tween(durationMillis = STANDARD_DURATION_MS, easing = StandardEasing)
                }
            }

            HouseholdMotionRole.EMPHASIZED -> {
                if (isReducedMotion) {
                    tween(durationMillis = REDUCED_FADE_DURATION_MS, easing = LinearEasing)
                } else {
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                }
            }

            HouseholdMotionRole.SUCCESS -> {
                if (isReducedMotion) {
                    snap()
                } else {
                    tween(durationMillis = SUCCESS_DURATION_MS, easing = EmphasizedEasing)
                }
            }

            HouseholdMotionRole.ATTENTION -> {
                if (isReducedMotion) {
                    snap()
                } else {
                    tween(durationMillis = ATTENTION_DURATION_MS, easing = StandardEasing)
                }
            }
        }

    fun intOffsetSpec(role: HouseholdMotionRole): FiniteAnimationSpec<IntOffset> {
        if (isReducedMotion) {
            return snap()
        }
        return when (role) {
            HouseholdMotionRole.INSTANT -> snap()
            HouseholdMotionRole.STANDARD -> {
                tween(
                    durationMillis = STANDARD_DURATION_MS,
                    easing = StandardEasing,
                )
            }

            HouseholdMotionRole.EMPHASIZED -> {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = IntOffset.VisibilityThreshold,
                )
            }

            HouseholdMotionRole.SUCCESS -> {
                tween(
                    durationMillis = SUCCESS_DURATION_MS,
                    easing = EmphasizedEasing,
                )
            }

            HouseholdMotionRole.ATTENTION -> {
                tween(
                    durationMillis = ATTENTION_DURATION_MS,
                    easing = StandardEasing,
                )
            }
        }
    }

    fun fadeSpec(role: HouseholdMotionRole): FiniteAnimationSpec<Float> =
        when (role) {
            HouseholdMotionRole.INSTANT -> snap()
            HouseholdMotionRole.STANDARD -> {
                if (isReducedMotion) {
                    tween(durationMillis = REDUCED_FADE_DURATION_MS, easing = LinearEasing)
                } else {
                    tween(durationMillis = STANDARD_DURATION_MS, easing = StandardEasing)
                }
            }

            HouseholdMotionRole.EMPHASIZED -> {
                if (isReducedMotion) {
                    tween(durationMillis = REDUCED_FADE_DURATION_MS, easing = LinearEasing)
                } else {
                    tween(durationMillis = EMPHASIZED_DURATION_MS, easing = EmphasizedEasing)
                }
            }

            HouseholdMotionRole.SUCCESS -> {
                if (isReducedMotion) {
                    tween(durationMillis = REDUCED_FADE_DURATION_MS, easing = LinearEasing)
                } else {
                    tween(durationMillis = SUCCESS_DURATION_MS, easing = EmphasizedEasing)
                }
            }

            HouseholdMotionRole.ATTENTION -> {
                if (isReducedMotion) {
                    tween(durationMillis = REDUCED_FADE_DURATION_MS, easing = LinearEasing)
                } else {
                    tween(durationMillis = ATTENTION_DURATION_MS, easing = StandardEasing)
                }
            }
        }

    /**
     * Restrained top-level destination crossfade so rapid bottom-bar switching stays responsive and
     * never queues slow spatial slides.
     */
    fun topLevelContentTransform(): ContentTransform {
        if (isReducedMotion) {
            val spec = fadeSpec(HouseholdMotionRole.EMPHASIZED)
            return fadeIn(animationSpec = spec) togetherWith fadeOut(animationSpec = spec)
        }
        return fadeIn(
            animationSpec = tween(durationMillis = STANDARD_DURATION_MS, easing = EmphasizedEasing),
        ) togetherWith
            fadeOut(
                animationSpec = tween(durationMillis = EXIT_DURATION_MS, easing = StandardEasing),
            )
    }

    /**
     * Calm hierarchical drill-down / pop transition that collapses to opacity-only fade when reduced
     * motion is active.
     */
    fun hierarchicalContentTransform(isPop: Boolean = false): ContentTransform {
        if (isReducedMotion) {
            val spec = fadeSpec(HouseholdMotionRole.EMPHASIZED)
            return fadeIn(animationSpec = spec) togetherWith fadeOut(animationSpec = spec)
        }
        val enterDirection = if (isPop) -1 else 1
        val exitDirection = if (isPop) 1 else -1
        val offsetSpec = intOffsetSpec(HouseholdMotionRole.EMPHASIZED)
        val fadeInSpec = fadeSpec(HouseholdMotionRole.EMPHASIZED)
        val fadeOutSpec = tween<Float>(durationMillis = EXIT_DURATION_MS, easing = StandardEasing)

        return (
            slideInHorizontally(
                animationSpec = offsetSpec,
                initialOffsetX = { fullWidth -> (fullWidth / HIERARCHICAL_SLIDE_DIVISOR) * enterDirection },
            ) + fadeIn(animationSpec = fadeInSpec)
        ) togetherWith (
            slideOutHorizontally(
                animationSpec = offsetSpec,
                targetOffsetX = { fullWidth -> (fullWidth / HIERARCHICAL_SLIDE_DIVISOR) * exitDirection },
            ) + fadeOut(animationSpec = fadeOutSpec)
        )
    }

    /**
     * In-place semantic state transition for cards, status banners, and confirmation badges.
     */
    fun stateChangeTransform(role: HouseholdMotionRole = HouseholdMotionRole.STANDARD): ContentTransform {
        if (role == HouseholdMotionRole.INSTANT) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        val spec = fadeSpec(role)
        return fadeIn(animationSpec = spec) togetherWith fadeOut(animationSpec = spec)
    }
}

internal val HouseholdDefaultMotionScheme: HouseholdMotionScheme =
    HouseholdMotionScheme(isReducedMotion = false)

internal val LocalHouseholdMotionScheme =
    staticCompositionLocalOf { HouseholdDefaultMotionScheme }

private const val STANDARD_DURATION_MS: Int = 180
private const val EMPHASIZED_DURATION_MS: Int = 240
private const val EXIT_DURATION_MS: Int = 130
private const val SUCCESS_DURATION_MS: Int = 210
private const val ATTENTION_DURATION_MS: Int = 190
private const val REDUCED_FADE_DURATION_MS: Int = 80
private const val HIERARCHICAL_SLIDE_DIVISOR: Int = 10

private val StandardEasing = FastOutSlowInEasing
private val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
