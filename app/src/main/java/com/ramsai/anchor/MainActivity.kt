package com.ramsai.anchor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramsai.anchor.engine.Analysis
import com.ramsai.anchor.engine.Finding
import com.ramsai.anchor.engine.analyse
import com.ramsai.anchor.ui.AnchorTheme
import com.ramsai.anchor.ui.Busy
import com.ramsai.anchor.ui.ClauseScreen
import com.ramsai.anchor.ui.HomeScreen
import com.ramsai.anchor.ui.PaywallScreen
import com.ramsai.anchor.ui.ReportScreen
import com.revenuecat.purchases.Package
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Home : Screen
    data object Report : Screen
    data class ClauseView(val finding: Finding) : Screen
    data object Paywall : Screen
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Billing.start(applicationContext)
        DocumentImport.init(applicationContext)

        val shared: Uri? = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }

        setContent {
            AnchorTheme {
                AnchorApp(shared)
            }
        }
    }

    @Composable
    private fun AnchorApp(shared: Uri?) {
        val context = this
        val scope = rememberCoroutineScope()
        val quota = remember { Quota(context.applicationContext) }

        val remaining by quota.remaining.collectAsStateWithLifecycle(initialValue = FREE_DOCUMENTS_PER_MONTH)
        val isPro by Billing.isPro.collectAsState()
        val billingState by Billing.state.collectAsState()

        var screen by remember { mutableStateOf<Screen>(Screen.Home) }
        var analysis by remember { mutableStateOf<Analysis?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var billingMessage by remember { mutableStateOf<String?>(null) }

        // Regex over the whole document, so keep it off the main thread.
        fun analyseText(text: String) {
            busy = true
            error = null
            scope.launch {
                val result = withContext(Dispatchers.Default) { analyse(text) }
                quota.record()
                analysis = result
                busy = false
                screen = Screen.Report
            }
        }

        fun open(uri: Uri) {
            busy = true
            error = null
            scope.launch {
                val read = withContext(Dispatchers.IO) { DocumentImport.read(context, uri) }
                busy = false
                read.fold(
                    onSuccess = { analyseText(it) },
                    onFailure = { error = it.message ?: "That file could not be read" }
                )
            }
        }

        val picker = androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri -> if (uri != null) open(uri) }

        // Check the limit before the work, not after.
        fun guarded(action: () -> Unit) {
            if (isPro || remaining > 0) action() else screen = Screen.Paywall
        }

        // Opens a contract shared in from a mail client.
        LaunchedEffect(shared) {
            if (shared != null) guarded { open(shared) }
        }

        when (val s = screen) {
            is Screen.Home -> {
                if (busy) Busy() else HomeScreen(
                    remaining = remaining,
                    isPro = isPro,
                    busy = busy,
                    error = error,
                    onSample = { guarded { analyseText(DocumentImport.sample(context)) } },
                    onImport = {
                        guarded { picker.launch(arrayOf("application/pdf", "text/plain")) }
                    },
                    onUpgrade = { screen = Screen.Paywall }
                )
            }

            is Screen.Report -> analysis?.let { a ->
                ReportScreen(
                    analysis = a,
                    onFinding = { screen = Screen.ClauseView(it) },
                    onBack = { screen = Screen.Home }
                )
            } ?: LaunchedEffect(Unit) { screen = Screen.Home }

            is Screen.ClauseView -> {
                val a = analysis
                val clause = a?.clauses?.firstOrNull { it.id == s.finding.clauseId }
                if (a != null && clause != null) {
                    ClauseScreen(clause, s.finding) { screen = Screen.Report }
                } else {
                    screen = Screen.Report
                }
            }

            is Screen.Paywall -> PaywallScreen(
                state = billingState,
                message = billingMessage,
                onBuy = { pkg: Package ->
                    billingMessage = null
                    Billing.purchase(context, pkg) { ok, err ->
                        billingMessage = err
                        if (ok) screen = Screen.Home
                    }
                },
                onRestore = {
                    Billing.restore { ok, err ->
                        billingMessage = err ?: if (ok) null else "Nothing to restore on this account"
                        if (ok) screen = Screen.Home
                    }
                },
                onBack = { screen = Screen.Home }
            )
        }
    }
}
