package com.nickwoluff.fawoo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.AccentFilterChip
import com.nickwoluff.fawoo.ui.components.SplitActionDialog

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TermsDialog(saving: Boolean, failed: Boolean, onExit: () -> Unit, onAccept: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    val maxHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.78f).coerceAtMost(560.dp)
    SplitActionDialog(
        onDismissRequest = {},
        modifier = Modifier.heightIn(max = maxHeight),
        title = { Text(stringResource(R.string.terms_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    TermsDocument()
                }
                AccentFilterChip(
                    selected = agreed,
                    onClick = { agreed = !agreed },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    label = { Text(stringResource(R.string.terms_agree)) },
                )
                if (failed) Text(stringResource(R.string.retry_later), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onExit, enabled = !saving, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.terms_exit))
            }
        },
        confirmButton = {
            Button(onClick = onAccept, enabled = agreed && !saving, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_continue))
            }
        },
    )
}

@Composable
internal fun TermsScreen(onBack: () -> Unit) {
    SettingsPage(R.string.terms_title, onBack) { TermsDocument() }
}

private val inlineMarkdown = Regex("""\*\*(.+?)\*\*|`([^`]+)`""")

@Composable
private fun TermsDocument() {
    val assets = LocalContext.current.assets
    val lines = remember(assets) { assets.open("TERMS.md").bufferedReader().use { it.readLines() } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            when {
                line.isBlank() || line == "---" || line.startsWith("# ") -> Unit
                line.startsWith("## ") -> Text(
                    line.removePrefix("## "),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                else -> {
                    val text = line.trim().let { if (it.startsWith("- ")) "• " + it.drop(2) else it }
                    Text(
                        remember(text) {
                            buildAnnotatedString {
                                var end = 0
                                inlineMarkdown.findAll(text).forEach { match ->
                                    append(text.substring(end, match.range.first))
                                    if (match.groupValues[1].isNotEmpty()) {
                                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(match.groupValues[1]) }
                                    } else {
                                        append(match.groupValues[2])
                                    }
                                    end = match.range.last + 1
                                }
                                append(text.substring(end))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
