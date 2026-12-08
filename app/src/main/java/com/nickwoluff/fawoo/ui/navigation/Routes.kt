package com.nickwoluff.fawoo.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface Route {
    @Serializable data object Home : Route
    @Serializable data object Browse : Route
    @Serializable data object Watch : Route
    @Serializable data object Inbox : Route
    @Serializable data object Me : Route
    @Serializable data object Favorites : Route
    @Serializable data object Manage : Route
    @Serializable data object Settings : Route
    @Serializable data class Submission(val id: String) : Route
    @Serializable data class User(
        val username: String,
        val initialTab: com.nickwoluff.fawoo.data.model.ProfileTab = com.nickwoluff.fawoo.data.model.ProfileTab.ABOUT,
        val folder: String? = null,
    ) : Route
    @Serializable data class Journal(val id: String, val fromSiteNews: Boolean = false) : Route
    @Serializable data class Note(val path: String) : Route
}

val topLevelRoutes = setOf("Home", "Browse", "Watch", "Inbox", "Me")
