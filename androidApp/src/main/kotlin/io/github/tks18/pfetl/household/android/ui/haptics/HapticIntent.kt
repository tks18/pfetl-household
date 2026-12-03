package io.github.tks18.pfetl.household.android.ui.haptics

/**
 * Semantic haptic feedback intents for Android UI interactions. Feature code requests interaction
 * meaning here rather than referencing platform haptic feedback constants directly.
 */
enum class HapticIntent {
    SELECTION,
    CONFIRMATION,
    REJECTION,
    LONG_PRESS_THRESHOLD,
}
