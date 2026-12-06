package io.github.tks18.pfetl.household.android.debug

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Debug launcher and reset controls. The ledger is hosted in a separate, internal activity. */
class DemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val ledger = DemoLedger(this)
        setContent {
            HouseholdTheme {
                val scope = rememberCoroutineScope()
                var working by remember { mutableStateOf(false) }
                var confirmReset by rememberSaveable { mutableStateOf(false) }
                var status by rememberSaveable { mutableStateOf<Int?>(null) }

                fun prepare(reset: Boolean) {
                    if (working) return
                    working = true
                    status = null
                    scope.launch {
                        try {
                            ledger.prepare(reset)
                            if (reset) {
                                status = R.string.demo_reset_complete
                            } else {
                                startActivity(Intent(this@DemoActivity, DemoLedgerActivity::class.java))
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Log.e("PFETLDemo", "Demo ledger preparation failed", error)
                            status = R.string.demo_prepare_failed
                        } finally {
                            working = false
                        }
                    }
                }

                DemoLauncherContent(
                    working = working,
                    status = status,
                    onOpen = { prepare(reset = false) },
                    onReset = { confirmReset = true },
                )
                if (confirmReset) {
                    AlertDialog(
                        onDismissRequest = { confirmReset = false },
                        title = { Text(stringResource(R.string.demo_reset_title)) },
                        text = { Text(stringResource(R.string.demo_reset_body)) },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmReset = false
                                prepare(reset = true)
                            }) {
                                Text(stringResource(R.string.demo_reset))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmReset = false }) {
                                Text(stringResource(R.string.demo_cancel))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoLauncherContent(
    working: Boolean,
    status: Int?,
    onOpen: () -> Unit,
    onReset: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.demo_app_name), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.demo_intro), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onOpen, enabled = !working) {
                    Text(stringResource(R.string.demo_open))
                }
                OutlinedButton(onClick = onReset, enabled = !working) {
                    Text(stringResource(R.string.demo_reset))
                }
                if (working) LinearProgressIndicator()
                if (status != null) Text(stringResource(status))
            }
        }
    }
}

class DemoLedgerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        val graph = DemoLedger(this).createGraph()
        setContent {
            HouseholdTheme {
                DemoLedgerContent {
                    HouseholdAppScaffold(
                        metadata = graph.bootstrapMetadata,
                        appGraph = graph,
                    )
                }
            }
        }
    }
}

@Composable
internal fun DemoLedgerContent(content: @Composable () -> Unit) {
    val spacing = HouseholdTheme.spacing
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding(),
    ) {
        Text(
            text = stringResource(R.string.demo_ledger_label),
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = spacing.lg, vertical = spacing.xs),
            color = colors.onSurfaceVariant,
            style = HouseholdTheme.typographyRoles.caption,
        )
        Box(Modifier.weight(1f)) {
            content()
        }
    }
}
