package io.github.tks18.pfetl.household.android.ui.haptics

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Presentation-level policy determining whether Android touch haptic feedback is currently
 * available and enabled on the device.
 */
fun interface HapticAvailabilityPolicy {
    fun isHapticsAvailable(): Boolean
}

/**
 * Semantic haptic dispatcher exposed to Android presentation code without leaking platform haptic
 * constants.
 */
@Stable
fun interface HouseholdHaptics {
    fun perform(intent: HapticIntent)
}

internal object NoOpHouseholdHaptics : HouseholdHaptics {
    override fun perform(intent: HapticIntent) = Unit
}

internal class AndroidSystemHapticAvailabilityPolicy(
    private val context: Context,
) : HapticAvailabilityPolicy {
    override fun isHapticsAvailable(): Boolean = isSystemTouchHapticsEnabled(context) && hasHardwareVibrator(context)
}

internal class PlatformHouseholdHaptics(
    private val platformFeedback: HapticFeedback,
    private val availabilityPolicy: HapticAvailabilityPolicy,
    private val clockMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val minIntervalMillis: Long = DEFAULT_MIN_HAPTIC_INTERVAL_MS,
) : HouseholdHaptics {
    private var lastPerformedAtMillis: Long = UNSET_TIMESTAMP_MS

    override fun perform(intent: HapticIntent) {
        if (!availabilityPolicy.isHapticsAvailable()) {
            return
        }
        val nowMillis = clockMillis()
        if (lastPerformedAtMillis != UNSET_TIMESTAMP_MS) {
            val elapsedMillis = nowMillis - lastPerformedAtMillis
            if (elapsedMillis in 0 until minIntervalMillis) {
                return
            }
        }

        val performed =
            try {
                platformFeedback.performHapticFeedback(intent.toPlatformHapticType())
                true
            } catch (_: SecurityException) {
                false
            } catch (_: RuntimeException) {
                false
            }
        if (performed) {
            lastPerformedAtMillis = nowMillis
        }
    }

    private fun HapticIntent.toPlatformHapticType(): HapticFeedbackType =
        when (this) {
            HapticIntent.SELECTION -> HapticFeedbackType.SegmentTick
            HapticIntent.CONFIRMATION -> HapticFeedbackType.Confirm
            HapticIntent.REJECTION -> HapticFeedbackType.Reject
            HapticIntent.LONG_PRESS_THRESHOLD -> HapticFeedbackType.LongPress
        }
}

internal fun isSystemTouchHapticsEnabled(context: Context): Boolean =
    try {
        @Suppress("DEPRECATION")
        val enabledValue =
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                DEFAULT_HAPTIC_FEEDBACK_ENABLED,
            )
        enabledValue != 0
    } catch (_: SecurityException) {
        true
    } catch (_: RuntimeException) {
        true
    }

internal fun hasHardwareVibrator(context: Context): Boolean =
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator?.hasVibrator() == true
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Vibrator::class.java)
            vibrator?.hasVibrator() == true
        }
    } catch (_: SecurityException) {
        false
    } catch (_: RuntimeException) {
        false
    }

@Composable
internal fun rememberSystemHapticsAvailable(context: Context = LocalContext.current): Boolean {
    var available by remember(context) {
        mutableStateOf(AndroidSystemHapticAvailabilityPolicy(context).isHapticsAvailable())
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver

        @Suppress("DEPRECATION")
        val hapticSettingUri = Settings.System.getUriFor(Settings.System.HAPTIC_FEEDBACK_ENABLED)
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    available = AndroidSystemHapticAvailabilityPolicy(context).isHapticsAvailable()
                }
            }
        if (hapticSettingUri != null) {
            resolver.registerContentObserver(hapticSettingUri, false, observer)
        }
        onDispose {
            resolver.unregisterContentObserver(observer)
        }
    }

    return available
}

@Composable
internal fun rememberHouseholdHaptics(
    context: Context = LocalContext.current,
    platformFeedback: HapticFeedback = LocalHapticFeedback.current,
): HouseholdHaptics {
    val systemAvailable = rememberSystemHapticsAvailable(context)
    return remember(platformFeedback, systemAvailable) {
        if (!systemAvailable) {
            NoOpHouseholdHaptics
        } else {
            PlatformHouseholdHaptics(
                platformFeedback = platformFeedback,
                availabilityPolicy = { systemAvailable },
            )
        }
    }
}

internal val LocalHouseholdHaptics =
    staticCompositionLocalOf<HouseholdHaptics> { NoOpHouseholdHaptics }

private const val DEFAULT_HAPTIC_FEEDBACK_ENABLED: Int = 1
private const val DEFAULT_MIN_HAPTIC_INTERVAL_MS: Long = 40L
private const val UNSET_TIMESTAMP_MS: Long = Long.MIN_VALUE
