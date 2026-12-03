package io.github.tks18.pfetl.household.android.ui.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Presentation-level policy determining whether non-essential UI motion should be collapsed.
 */
fun interface ReducedMotionPolicy {
    fun isReducedMotionEnabled(): Boolean
}

internal val LocalHouseholdReducedMotionPolicy =
    staticCompositionLocalOf<ReducedMotionPolicy?> { null }

internal class AndroidSystemReducedMotionPolicy(
    private val context: Context,
) : ReducedMotionPolicy {
    override fun isReducedMotionEnabled(): Boolean = isAnimatorScaleReduced(readAnimatorDurationScale(context))
}

internal fun isAnimatorScaleReduced(animatorDurationScale: Float): Boolean = animatorDurationScale <= 0f

internal fun readAnimatorDurationScale(context: Context): Float =
    try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            DEFAULT_ANIMATOR_DURATION_SCALE,
        )
    } catch (_: SecurityException) {
        DEFAULT_ANIMATOR_DURATION_SCALE
    }

@Composable
internal fun rememberHouseholdReducedMotion(
    context: Context = LocalContext.current,
    policyOverride: ReducedMotionPolicy? = null,
    reducedMotionOverride: Boolean? = null,
): Boolean {
    if (reducedMotionOverride != null) {
        return reducedMotionOverride
    }
    val injectedPolicy = policyOverride ?: LocalHouseholdReducedMotionPolicy.current
    if (injectedPolicy != null) {
        return injectedPolicy.isReducedMotionEnabled()
    }
    return rememberSystemReducedMotion(context)
}

@Composable
internal fun rememberSystemReducedMotion(context: Context = LocalContext.current): Boolean {
    var reducedMotion by remember(context) {
        mutableStateOf(AndroidSystemReducedMotionPolicy(context).isReducedMotionEnabled())
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val scaleUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reducedMotion = AndroidSystemReducedMotionPolicy(context).isReducedMotionEnabled()
                }
            }
        if (scaleUri != null) {
            resolver.registerContentObserver(scaleUri, false, observer)
        }
        onDispose {
            resolver.unregisterContentObserver(observer)
        }
    }

    return reducedMotion
}

private const val DEFAULT_ANIMATOR_DURATION_SCALE: Float = 1.0f
