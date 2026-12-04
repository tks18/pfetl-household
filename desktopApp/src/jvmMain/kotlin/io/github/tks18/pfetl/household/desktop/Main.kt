package io.github.tks18.pfetl.household.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.tks18.pfetl.household.desktop.di.DesktopAppGraph
import io.github.tks18.pfetl.household.desktop.ui.component.HouseholdDesktopApp
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopDefaultDimensions
import org.jetbrains.skia.Image
import java.awt.Dimension

fun main() {
    val appGraph = DesktopAppGraph.create(versionName = DesktopBuildConfig.VERSION_NAME)
    val metadata = appGraph.bootstrapMetadata
    application {
        val windowIcon = remember { loadWindowIcon() }
        val windowState =
            rememberWindowState(
                size =
                    DpSize(
                        width = DesktopDefaultDimensions.defaultWindowWidth,
                        height = DesktopDefaultDimensions.defaultWindowHeight,
                    ),
            )
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "${metadata.productName} — Read-Only Companion",
            icon = windowIcon,
        ) {
            LaunchedEffect(window) {
                window.minimumSize =
                    Dimension(
                        DesktopDefaultDimensions.minWindowWidthPx,
                        DesktopDefaultDimensions.minWindowHeightPx,
                    )
            }
            HouseholdDesktopApp(metadata = metadata)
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
