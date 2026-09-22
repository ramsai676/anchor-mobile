package com.ramsai.anchor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ramsai.anchor.FREE_DOCUMENTS_PER_MONTH
import com.ramsai.anchor.engine.Analysis
import com.ramsai.anchor.engine.Clause
import com.ramsai.anchor.engine.Finding
import com.ramsai.anchor.engine.Severity

private fun colourOf(severity: Severity): Color = when (severity) {
    Severity.RISK -> RiskRed
    Severity.WATCH -> WatchAmber
    Severity.INFO -> InfoSlate
}

private fun wordOf(severity: Severity): String = when (severity) {
    Severity.RISK -> "RISK"
    Severity.WATCH -> "WATCH"
    Severity.INFO -> "NOTE"
}

@Composable
fun HomeScreen(
    remaining: Int,
    isPro: Boolean,
    busy: Boolean,
    error: String?,
    onSample: () -> Unit,
    onImport: () -> Unit,
    onUpgrade: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(48.dp))
        Text("Anchor", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Contract review that cites every finding to the clause it came from. " +
                "Nothing is uploaded and nothing is generated, so there is no step where it could make something up.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onImport,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(if (busy) "Reading…" else "Open a contract")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSample,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Try the sample agreement")
        }

        if (error != null) {
            Spacer(Modifier.height(16.dp))
            Text(error, style = MaterialTheme.typography.bodySmall, color = RiskRed)
        }

        Spacer(Modifier.height(32.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        if (isPro) {
            Text("Anchor Pro", style = MaterialTheme.typography.titleMedium)
            Text(
                "Unlimited documents.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                "$remaining of $FREE_DOCUMENTS_PER_MONTH free documents left this month",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Pro removes the limit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onUpgrade, contentPadding = PaddingValues(0.dp)) {
                Text("See Anchor Pro")
            }
        }
    }
}

@Composable
fun ReportScreen(
    analysis: Analysis,
    onFinding: (Finding) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(32.dp))
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) { Text("← Another document") }
            Spacer(Modifier.height(4.dp))
            Text("What this contract says", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "${analysis.findings.size} findings across ${analysis.coverage.clauses} clauses " +
                    "and ${analysis.coverage.words} words. Every one points at a clause you can open.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tally("RISK", analysis.counts[Severity.RISK] ?: 0, RiskRed)
                Tally("WATCH", analysis.counts[Severity.WATCH] ?: 0, WatchAmber)
                Tally("NOTE", analysis.counts[Severity.INFO] ?: 0, InfoSlate)
            }
            Spacer(Modifier.height(8.dp))
        }

        items(analysis.findings) { finding ->
            FindingCard(finding) { onFinding(finding) }
        }
    }
}

@Composable
private fun Tally(label: String, count: Int, colour: Color) {
    Column(
        modifier = Modifier
            .border(1.dp, colour.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text("$count", style = MaterialTheme.typography.titleMedium, color = colour)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colour)
    }
}

@Composable
private fun FindingCard(finding: Finding, onClick: () -> Unit) {
    val colour = colourOf(finding.severity)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .background(colour, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(wordOf(finding.severity), style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text(finding.label, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(10.dp))

            // Quote first, explanation second.
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Text(finding.quote, style = QuoteStyle)
            }

            Spacer(Modifier.height(10.dp))
            Text(finding.explanation, style = MaterialTheme.typography.bodySmall)

            Spacer(Modifier.height(10.dp))
            Text(
                "Cited to ${finding.clauseNumber?.let { "clause $it" } ?: finding.clauseLabel}  ›",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// Opening the clause is what makes the citation checkable.
@Composable
fun ClauseScreen(clause: Clause, finding: Finding, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) { Text("← Back to findings") }
        Spacer(Modifier.height(8.dp))
        Text(
            clause.number?.let { "Clause $it" } ?: clause.title,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "The clause as written, with the words that triggered the finding marked.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                .padding(16.dp)
        ) {
            Text(highlighted(clause.text, finding.matchText), style = QuoteStyle)
        }

        Spacer(Modifier.height(16.dp))
        Text(finding.label, style = MaterialTheme.typography.titleMedium, color = colourOf(finding.severity))
        Spacer(Modifier.height(6.dp))
        Text(finding.explanation, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(40.dp))
    }
}

// Mark the matched span so it is obvious which words triggered the finding.
private fun highlighted(text: String, match: String): AnnotatedString = buildAnnotatedString {
    val flat = text.replace(Regex("""\s+"""), " ")
    val at = flat.indexOf(match, ignoreCase = true)
    if (at < 0) {
        append(flat)
        return@buildAnnotatedString
    }
    append(flat.substring(0, at))
    withStyle(
        SpanStyle(
            background = WatchAmber.copy(alpha = 0.22f),
            fontWeight = FontWeight.Bold
        )
    ) {
        append(flat.substring(at, at + match.length))
    }
    append(flat.substring(at + match.length))
}

@Composable
fun Busy() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.Center) {
        CircularProgressIndicator()
    }
}
