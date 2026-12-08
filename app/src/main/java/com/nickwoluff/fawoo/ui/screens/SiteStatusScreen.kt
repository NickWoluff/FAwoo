package com.nickwoluff.fawoo.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.network.SiteAccessIssue
import com.nickwoluff.fawoo.data.network.SiteMonitor
import com.nickwoluff.fawoo.ui.SiteStatusState
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteStatusScreen(state: SiteStatusState, cause: SiteAccessIssue?, onRefresh: () -> Unit, onBack: () -> Unit) {
    SettingsPage(
        R.string.site_status_title,
        onBack,
        actions = {
            FilledActionIconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
            }
        },
    ) {
        cause?.let { issue ->
            StatusCard(stringResource(R.string.site_status_access_issue)) {
                Text(stringResource(issue.messageRes()))
            }
        }
        if (state.loading) LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        state.error?.let { issue ->
            StatusCard(stringResource(R.string.site_status_error)) {
                if (issue == SiteAccessIssue.RATE_LIMITED) Text(stringResource(R.string.site_status_throttled))
                if (issue == SiteAccessIssue.OFFLINE) Text(stringResource(R.string.offline_message))
                if (state.status != null) Text(stringResource(R.string.site_status_previous))
            }
        }
        val status = state.status ?: return@SettingsPage
        StatusCard(stringResource(R.string.site_status_overview), emphasized = true) {
            HealthIndicator(status.overallStatus)
            Text(
                stringResource(R.string.site_status_updated, statusTime(status.generatedAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (status.monitors.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            status.monitors.sortedBy { it.group?.order }.groupBy { it.group?.name }.forEach { (group, monitors) ->
                Text(group ?: stringResource(R.string.site_status_services), style = MaterialTheme.typography.titleSmall)
                monitors.forEach { MonitorCard(it) }
            }
        }
        if (status.alerts.isEmpty() && status.incidents.isEmpty() && status.maintenance.isEmpty()) {
            StatusCard(stringResource(R.string.site_status_no_events)) {}
        }
        status.alerts.forEach { alert ->
            StatusCard(stringResource(R.string.site_status_alert, alert.title)) {
                Text(stringResource(alert.level.statusRes()))
                Text(alert.message)
                if (alert.monitors.isNotEmpty()) Text(alert.monitors.joinToString { it.name })
                Text(statusTime(alert.updatedAt))
            }
        }
        status.incidents.forEach { incident ->
            StatusCard(stringResource(R.string.site_status_incident, incident.title)) {
                Text(stringResource(incident.status.statusRes()))
                if (incident.description.isNotBlank()) Text(incident.description)
                incident.monitor?.let { Text(it.name) }
                Text(statusTime(incident.startedAt))
                incident.updates.forEach { update ->
                    Text("${statusTime(update.createdAt)} · ${stringResource(update.status.statusRes())}")
                    Text(update.message)
                }
            }
        }
        status.maintenance.forEach { maintenance ->
            StatusCard(stringResource(R.string.site_status_maintenance_event, maintenance.title)) {
                if (maintenance.description.isNotBlank()) Text(maintenance.description)
                if (maintenance.monitors.isNotEmpty()) Text(maintenance.monitors.joinToString { it.name })
                Text(stringResource(R.string.site_status_window, statusTime(maintenance.startTime), statusTime(maintenance.endTime)))
            }
        }
    }
}

@Composable
private fun MonitorCard(monitor: SiteMonitor) = StatusCard(monitor.name) {
    HealthIndicator(monitor.status)
    if (monitor.description.isNotBlank()) Text(monitor.description)
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.site_status_availability), style = MaterialTheme.typography.labelLarge)
        AvailabilityBar(stringResource(R.string.site_status_24h), monitor.uptimeDay)
        AvailabilityBar(stringResource(R.string.site_status_72h), monitor.uptimeThreeDays)
        AvailabilityBar(stringResource(R.string.site_status_7d), monitor.uptimeWeek)
    }
    monitor.lastChecked?.let {
        Text(
            stringResource(R.string.site_status_last_check, statusTime(it)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HealthIndicator(status: String) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val dotColor = when (status) {
        "up" -> if (dark) Color(0xFF7BD89B) else Color(0xFF147D42)
        "down" -> colors.error
        "maintenance" -> if (dark) Color(0xFFFFCB74) else Color(0xFF895800)
        else -> colors.onSurfaceVariant
    }
    Surface(color = colors.surfaceContainerHighest, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(dotColor, CircleShape))
            Text(stringResource(status.statusRes()), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AvailabilityBar(period: String, percent: Double?) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) {
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 2 }
    }
    val fraction = percent?.takeIf { it.isFinite() && it in 0.0..100.0 }?.div(100)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(period, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(
                fraction?.let { formatter.format(it) } ?: stringResource(R.string.site_status_metric_missing),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (fraction != null) {
            val animatedProgress by animateFloatAsState(
                targetValue = fraction.toFloat(),
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = period,
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = period },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

@Composable
private fun StatusCard(title: String, emphasized: Boolean = false, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (emphasized) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = if (emphasized) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun statusTime(raw: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return runCatching {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale)
            .withZone(ZoneId.systemDefault()).format(Instant.parse(raw))
    }.getOrDefault(raw)
}

private fun SiteAccessIssue.messageRes(): Int = when (this) {
    SiteAccessIssue.OFFLINE -> R.string.offline_message
    SiteAccessIssue.RATE_LIMITED -> R.string.rate_limited_message
    SiteAccessIssue.NETWORK -> R.string.network_error_message
}

private fun String.statusRes(): Int = when (this) {
    "up" -> R.string.site_status_up
    "down" -> R.string.site_status_down
    "maintenance" -> R.string.site_status_maintenance
    "investigating" -> R.string.site_status_investigating
    "identified" -> R.string.site_status_identified
    "monitoring" -> R.string.site_status_monitoring
    "resolved" -> R.string.site_status_resolved
    "info" -> R.string.site_status_info
    "warning" -> R.string.site_status_warning
    "critical" -> R.string.site_status_critical
    else -> R.string.site_status_unknown
}
