package io.github.tks18.pfetl.household.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)

        val appGraph = (application as HouseholdApplication).appGraph
        setContent {
            HouseholdTheme {
                HouseholdAppScaffold(
                    metadata = appGraph.bootstrapMetadata,
                    appGraph = appGraph,
                )
            }
        }
    }
}
