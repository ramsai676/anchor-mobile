package com.ramsai.anchor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ramsai.anchor.BillingState
import com.ramsai.anchor.FREE_DOCUMENTS_PER_MONTH
import com.revenuecat.purchases.Package

// Prices come from the offering, never hardcoded.
@Composable
fun PaywallScreen(
    state: BillingState,
    message: String?,
    onBuy: (Package) -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) { Text("← Back") }
        Spacer(Modifier.height(8.dp))

        Text("Anchor Pro", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "Free covers $FREE_DOCUMENTS_PER_MONTH documents a month, which is enough for the occasional lease or " +
                "offer letter. Pro is for the months where contracts arrive faster than that.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))
        Benefit("Unlimited documents", "No monthly ceiling, no counting.")
        Benefit("Everything stays on the device", "Same as free. Pro does not buy a cloud, because there isn't one.")
        Benefit("Cancel from the Play Store", "Anchor never holds the subscription itself.")

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(24.dp))

        when (state) {
            is BillingState.Ready -> {
                for (pkg in state.packages) {
                    val price = pkg.product.price.formatted
                    val title = pkg.product.title.ifBlank { pkg.identifier }
                    Button(
                        onClick = { onBuy(pkg) },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("$title  ·  $price")
                    }
                    Spacer(Modifier.height(10.dp))
                }
                TextButton(onClick = onRestore) { Text("Restore a previous purchase") }
            }

            is BillingState.Loading -> Text("Loading prices…", style = MaterialTheme.typography.bodySmall)

            is BillingState.Failed -> Text(
                "Prices could not be loaded: ${state.message}",
                style = MaterialTheme.typography.bodySmall,
                color = RiskRed
            )

            // Better to say so than show a button that cannot work.
            is BillingState.Unconfigured -> Text(
                "This build has no RevenueCat key, so purchasing is switched off. " +
                    "Add revenuecat.apiKey to local.properties to enable it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (message != null) {
            Spacer(Modifier.height(16.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = RiskRed)
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun Benefit(title: String, detail: String) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
