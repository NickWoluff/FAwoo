package com.nickwoluff.fawoo.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import com.nickwoluff.fawoo.ui.components.SplitActionDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.local.CacheCategory
import com.nickwoluff.fawoo.data.local.CachePolicy
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.local.MAX_CACHE_DAYS
import com.nickwoluff.fawoo.data.local.MAX_CACHE_SIZE_MIB
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StorageScreen(
    storage: CacheStorage,
    preferences: AppPreferences,
    policies: Map<CacheCategory, CachePolicy>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val failed = stringResource(R.string.retry_later)
    val cleared = stringResource(R.string.cache_cleared)
    var sizes by remember { mutableStateOf(emptyMap<CacheCategory, Long>()) }
    var busy by remember { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf<CacheCategory?>(null) }
    var clear by rememberSaveable { mutableStateOf<CacheCategory?>(null) }
    fun runOperation(message: String? = null, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val result = try {
                action()
                sizes = storage.sizes()
                message
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed
            } finally {
                busy = false
            }
            if (result != null) snackbar.showSnackbar(result)
        }
    }
    LaunchedEffect(Unit) { runOperation { storage.trim() } }

    SettingsPage(R.string.storage_management, onBack, snackbar) {
        Text(stringResource(R.string.cache_cleanup), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        CacheCategory.entries.forEach { category ->
            val title = stringResource(category.title())
            SettingsSection(title) {
                val policy = policies[category]
                SettingsActionRow(
                    title = stringResource(R.string.cache_policy),
                    subtitle = policy?.let { cachePolicySummary(it) },
                    enabled = !busy && policy != null,
                    showChevron = true,
                    onClick = { edit = category },
                )
                SettingsActionRow(
                    title = stringResource(R.string.cache_clear_now),
                    trailing = { Text(sizes[category]?.let { Formatter.formatShortFileSize(context, it) } ?: "—") },
                    enabled = !busy,
                    onClick = { clear = category },
                )
            }
        }
    }
    edit?.let { category ->
        policies[category]?.let { policy ->
            CachePolicyDialog(category, policy, onDismiss = { edit = null }) { updated ->
                edit = null
                runOperation {
                    preferences.setCachePolicy(category, updated)
                    storage.trim(category)
                }
            }
        }
    }
    clear?.let { category ->
        SplitActionDialog(
            onDismissRequest = { clear = null },
            title = { Text(stringResource(R.string.cache_clear_kind, stringResource(category.title()))) },
            dismissButton = {
                TextButton(onClick = { clear = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(shapes = ButtonDefaults.shapes(), onClick = {
                    clear = null
                    runOperation(cleared) { storage.clear(category) }
                }) { Text(stringResource(R.string.action_clear)) }
            },
        )
    }
}

@Composable
private fun cachePolicySummary(policy: CachePolicy): String {
    val unlimited = stringResource(R.string.cache_unlimited)
    val size = if (policy.sizeMiB == 0L) unlimited else stringResource(R.string.cache_mib, policy.sizeMiB)
    val age = if (policy.days == 0L) unlimited else stringResource(R.string.cache_days, policy.days)
    return stringResource(R.string.cache_policy_summary, size, age)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CachePolicyDialog(
    category: CacheCategory,
    policy: CachePolicy,
    onDismiss: () -> Unit,
    onSave: (CachePolicy) -> Unit,
) {
    val size = rememberTextFieldState(policy.sizeMiB.toString())
    val age = rememberTextFieldState(policy.days.toString())
    val mib = size.text.toString().toLongOrNull()?.takeIf { it in 0..MAX_CACHE_SIZE_MIB }
    val days = age.text.toString().toLongOrNull()?.takeIf { it in 0..MAX_CACHE_DAYS }
    SplitActionDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(category.title())) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.cache_policy_help))
                TextField(
                    state = size,
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    labelPosition = TextFieldLabelPosition.Above(),
                    label = { Text(stringResource(R.string.cache_limit)) },
                    isError = mib == null,
                    shape = TextFieldDefaults.roundedShape,
                    colors = TextFieldDefaults.tonalColors(),
                )
                TextField(
                    state = age,
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    labelPosition = TextFieldLabelPosition.Above(),
                    label = { Text(stringResource(R.string.cache_retention)) },
                    isError = days == null,
                    shape = TextFieldDefaults.roundedShape,
                    colors = TextFieldDefaults.tonalColors(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            TextButton(enabled = mib != null && days != null, shapes = ButtonDefaults.shapes(), onClick = {
                if (mib != null && days != null) onSave(CachePolicy(mib, days))
            }) { Text(stringResource(R.string.cache_save)) }
        },
    )
}

private fun CacheCategory.title() = when (this) {
    CacheCategory.PAGES -> R.string.cache_pages
    CacheCategory.AVATARS -> R.string.cache_avatars
    CacheCategory.IMAGES -> R.string.cache_images
}
