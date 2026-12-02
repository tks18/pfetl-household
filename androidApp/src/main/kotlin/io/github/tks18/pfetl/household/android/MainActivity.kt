package io.github.tks18.pfetl.household.android

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val appGraph = (application as HouseholdApplication).appGraph
        setContent {
            HouseholdLaunchTheme {
                BootstrapLaunchScreen(metadata = appGraph.bootstrapMetadata)
            }
        }
    }
}

@Composable
private fun HouseholdLaunchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (darkTheme) {
            FallbackDarkColors
        } else {
            FallbackLightColors
        }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}

@Composable
internal fun BootstrapLaunchScreen(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ElevatedCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .semantics(mergeDescendants = true) {},
                colors =
                    CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = metadata.productName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Personal household finance ledger",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Version ${metadata.versionName} • ${metadata.platform.runtimeLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private val FallbackLightColors =
    lightColorScheme(
        primary = Color(0xFF1A5E63),
        onPrimary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD5E7E8),
        onSecondaryContainer = Color(0xFF0E3538),
        surface = Color(0xFFF8FAFA),
        surfaceContainerLow = Color(0xFFF1F5F5),
    )

private val FallbackDarkColors =
    darkColorScheme(
        primary = Color(0xFF83D2D8),
        onPrimary = Color(0xFF00363A),
        secondaryContainer = Color(0xFF214B4F),
        onSecondaryContainer = Color(0xFFD5E7E8),
        surface = Color(0xFF0F1415),
        surfaceContainerLow = Color(0xFF171D1E),
    )

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BootstrapLaunchScreenPreview() {
    val previewMetadata =
        BootstrapMetadata(
            productName = BootstrapMetadata.PRODUCT_NAME,
            versionName = "0.1.0-dev",
            platform =
                PlatformInfo(
                    kind = PlatformKind.ANDROID,
                    runtimeLabel = "Android API 37",
                    isAuthoritativeWriter = true,
                ),
        )
    HouseholdLaunchTheme {
        BootstrapLaunchScreen(metadata = previewMetadata)
    }
}
