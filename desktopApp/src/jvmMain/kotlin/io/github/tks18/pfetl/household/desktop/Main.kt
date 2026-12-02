package io.github.tks18.pfetl.household.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.tks18.pfetl.household.desktop.di.DesktopAppGraph
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import org.jetbrains.skia.Image

fun main() {
    val appGraph = DesktopAppGraph.create(versionName = DesktopBuildConfig.VERSION_NAME)
    val metadata = appGraph.bootstrapMetadata
    application {
        val windowIcon = remember { loadWindowIcon() }
        Window(
            onCloseRequest = ::exitApplication,
            title = "${metadata.productName} — Read-Only Companion",
            icon = windowIcon,
        ) {
            DesktopBootstrapSurface(metadata = metadata)
        }
    }
}

private fun loadWindowIcon(): Painter? =
    Thread
        .currentThread()
        .contextClassLoader
        ?.getResourceAsStream("pfetl_logo.png")
        ?.use { stream ->
            BitmapPainter(Image.makeFromEncoded(stream.readBytes()).toComposeImageBitmap())
        }

@Composable
internal fun DesktopBootstrapSurface(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    val colorScheme = if (isSystemInDarkTheme()) DesktopDarkColors else DesktopLightColors
    MaterialTheme(colorScheme = colorScheme) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ElevatedCard(
                    modifier = Modifier.widthIn(max = 520.dp),
                    colors =
                        CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = metadata.productName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Windows Read-Only Companion",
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
}

private val DesktopLightColors =
    lightColorScheme(
        primary = Color(0xFF1A5E63),
        onPrimary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD5E7E8),
        onSecondaryContainer = Color(0xFF0E3538),
        surface = Color(0xFFF8FAFA),
        surfaceContainerLow = Color(0xFFF1F5F5),
    )

private val DesktopDarkColors =
    darkColorScheme(
        primary = Color(0xFF83D2D8),
        onPrimary = Color(0xFF00363A),
        secondaryContainer = Color(0xFF214B4F),
        onSecondaryContainer = Color(0xFFD5E7E8),
        surface = Color(0xFF0F1415),
        surfaceContainerLow = Color(0xFF171D1E),
    )
