package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HouseholdWindowLayoutTest {
    @Test
    fun compactPortraitSelectsBottomBarWithoutExpandedCap() {
        val layout = resolveHouseholdWindowLayout(width = 360.dp, height = 800.dp)

        assertEquals(HouseholdWindowWidthClass.COMPACT, layout.widthClass)
        assertFalse(layout.isCompactHeight)
        assertEquals(HouseholdNavigationChrome.BOTTOM_BAR, layout.navigationChrome)
        assertFalse(layout.usesNavigationRail)
        assertFalse(layout.usesExpandedWorkspaceCap)
    }

    @Test
    fun compactLandscapeSelectsNavigationRailAndFlagsCompactHeight() {
        val layout = resolveHouseholdWindowLayout(width = 800.dp, height = 360.dp)

        assertEquals(HouseholdWindowWidthClass.MEDIUM, layout.widthClass)
        assertTrue(layout.isCompactHeight)
        assertEquals(HouseholdNavigationChrome.NAVIGATION_RAIL, layout.navigationChrome)
        assertTrue(layout.usesNavigationRail)
        assertFalse(layout.usesExpandedWorkspaceCap)
    }

    @Test
    fun mediumAndExpandedWidthThresholdsResolveExpectedChromeAndCaps() {
        val justBelowMedium = resolveHouseholdWindowLayout(width = 599.dp, height = 720.dp)
        assertEquals(HouseholdWindowWidthClass.COMPACT, justBelowMedium.widthClass)
        assertEquals(HouseholdNavigationChrome.BOTTOM_BAR, justBelowMedium.navigationChrome)

        val atMedium = resolveHouseholdWindowLayout(width = 600.dp, height = 720.dp)
        assertEquals(HouseholdWindowWidthClass.MEDIUM, atMedium.widthClass)
        assertEquals(HouseholdNavigationChrome.NAVIGATION_RAIL, atMedium.navigationChrome)
        assertFalse(atMedium.usesExpandedWorkspaceCap)

        val atExpanded = resolveHouseholdWindowLayout(width = 840.dp, height = 720.dp)
        assertEquals(HouseholdWindowWidthClass.EXPANDED, atExpanded.widthClass)
        assertEquals(HouseholdNavigationChrome.NAVIGATION_RAIL, atExpanded.navigationChrome)
        assertTrue(atExpanded.usesNavigationRail)
        assertTrue(atExpanded.usesExpandedWorkspaceCap)
    }

    @Test
    fun sharedModuleRemainsFreeOfAndroidWindowAndNavigationImports() {
        val repoRoot = findRepositoryRoot()
        val sharedSrcDir = File(repoRoot, "shared/src")
        val kotlinFiles =
            sharedSrcDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .toList()
        assertTrue(kotlinFiles.isNotEmpty())

        val forbiddenPatterns =
            listOf(
                "android.view.Window",
                "androidx.activity",
                "androidx.navigation",
                "androidx.navigation3",
                "NavigationBar",
                "NavigationRail",
            )
        val violations = mutableListOf<String>()
        for (file in kotlinFiles) {
            val content = file.readText()
            for (pattern in forbiddenPatterns) {
                if (content.contains(pattern)) {
                    violations.add("${file.name} must not depend on Android window/navigation API '$pattern'.")
                }
            }
        }
        assertEquals(emptyList<String>(), violations)
    }

    private fun findRepositoryRoot(): File {
        var current: File? = File(".").canonicalFile
        while (current != null) {
            val hasSettings = File(current, "settings.gradle.kts").exists()
            val hasShared = File(current, "shared/build.gradle.kts").exists()
            if (hasSettings && hasShared) {
                return current
            }
            current = current.parentFile
        }
        error("Could not locate repository root from working directory.")
    }
}
