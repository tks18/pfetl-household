package io.github.tks18.pfetl.household.android.ui.accessibility

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * Enforces PFETL's minimum interactive touch target size without visually enlarging child icons.
 */
internal fun Modifier.householdMinimumTouchTarget(minSize: Dp): Modifier =
    sizeIn(minWidth = minSize, minHeight = minSize)

/**
 * Marks screen, section, and sheet titles as accessibility headings for predictable traversal.
 */
internal fun Modifier.householdHeading(): Modifier =
    semantics {
        heading()
    }

/**
 * Joins non-blank spoken fragments into one coherent accessibility description.
 */
internal fun buildAccessibilitySummary(parts: List<String?>): String =
    parts
        .asSequence()
        .mapNotNull { it?.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(separator = ", ")

internal fun buildAccessibilitySummary(vararg parts: String?): String = buildAccessibilitySummary(parts.toList())
