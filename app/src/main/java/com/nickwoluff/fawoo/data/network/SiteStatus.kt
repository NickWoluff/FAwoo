package com.nickwoluff.fawoo.data.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SiteStatus(
    @SerialName("overall_status") val overallStatus: String,
    @SerialName("generated_at") val generatedAt: String,
    val monitors: List<SiteMonitor>,
    @SerialName("active_alerts") val alerts: List<SiteAlert>,
    @SerialName("active_incidents") val incidents: List<SiteIncident>,
    @SerialName("active_maintenance") val maintenance: List<SiteMaintenance>,
)

@Serializable
data class SiteMonitor(
    val name: String,
    val status: String,
    val description: String = "",
    val group: SiteMonitorGroup? = null,
    @SerialName("last_checked") val lastChecked: String? = null,
    @SerialName("uptime_24h") val uptimeDay: Double? = null,
    @SerialName("uptime_72h") val uptimeThreeDays: Double? = null,
    @SerialName("uptime_7d") val uptimeWeek: Double? = null,
)

@Serializable
data class SiteMonitorGroup(val name: String, val order: Int = 0)

@Serializable
data class SiteAlert(
    val title: String,
    val message: String,
    @SerialName("alert_type") val level: String = "info",
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("affected_monitors") val monitors: List<SiteMonitorName> = emptyList(),
)

@Serializable
data class SiteIncident(
    val title: String,
    val description: String = "",
    val status: String = "investigating",
    @SerialName("started_at") val startedAt: String,
    val monitor: SiteMonitorName? = null,
    val updates: List<SiteIncidentUpdate> = emptyList(),
)

@Serializable
data class SiteIncidentUpdate(val status: String, val message: String, @SerialName("created_at") val createdAt: String)

@Serializable
data class SiteMaintenance(
    val title: String,
    val description: String = "",
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val monitors: List<SiteMonitorName> = emptyList(),
)

@Serializable
data class SiteMonitorName(val name: String)
