package io.github.tks18.pfetl.household.android.screenshot

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.tks18.pfetl.household.android.navigation.TopLevelDestination
import io.github.tks18.pfetl.household.android.navigation.rememberHouseholdNavigationState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold

@PreviewTest
@Preview(name = "Compact Shell Light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun CompactShellGoldenPreviewTest() {
    HouseholdGoldenSurface {
        HouseholdAppScaffold(metadata = HouseholdPreviewFixtures.bootstrapMetadata())
    }
}

@PreviewTest
@Preview(name = "Wide Shell Rail Light", showBackground = true, widthDp = 960, heightDp = 720)
@Composable
fun WideShellRailGoldenPreviewTest() {
    val navigationState = rememberHouseholdNavigationState(startDestination = TopLevelDestination.SETTINGS)
    HouseholdGoldenSurface {
        HouseholdAppScaffold(
            metadata = HouseholdPreviewFixtures.bootstrapMetadata(),
            navigationState = navigationState,
        )
    }
}

@PreviewTest
@Preview(name = "Component Gallery Light", showBackground = true, widthDp = 380, heightDp = 1440)
@Composable
fun ComponentGalleryGoldenPreviewTest() {
    HouseholdGoldenSurface {
        FoundationComponentGalleryFixture()
    }
}

@PreviewTest
@Preview(name = "Form Harness Normal Light", showBackground = true, widthDp = 380, heightDp = 960)
@Composable
fun FormNormalGoldenPreviewTest() {
    HouseholdGoldenSurface {
        SyntheticFormFixture(showValidationErrors = false)
    }
}

@PreviewTest
@Preview(name = "Form Harness Validation Light", showBackground = true, widthDp = 380, heightDp = 1040)
@Composable
fun FormValidationErrorGoldenPreviewTest() {
    HouseholdGoldenSurface {
        SyntheticFormFixture(showValidationErrors = true)
    }
}

@PreviewTest
@Preview(name = "Large Font 200 Percent", showBackground = true, widthDp = 360, heightDp = 1120, fontScale = 2.0f)
@Composable
fun LargeFont200PercentGoldenPreviewTest() {
    HouseholdGoldenSurface {
        LargeFontResilienceFixture()
    }
}

@PreviewTest
@Preview(
    name = "Dark Theme Shell",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun DarkThemeGoldenPreviewTest() {
    val navigationState = rememberHouseholdNavigationState(startDestination = TopLevelDestination.SETTINGS)
    HouseholdGoldenSurface {
        HouseholdAppScaffold(
            metadata = HouseholdPreviewFixtures.bootstrapMetadata(),
            navigationState = navigationState,
        )
    }
}
