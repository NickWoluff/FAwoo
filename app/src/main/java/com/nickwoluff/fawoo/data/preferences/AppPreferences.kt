package com.nickwoluff.fawoo.data.preferences

import android.content.Context
import com.nickwoluff.fawoo.data.model.ContentRating
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nickwoluff.fawoo.data.local.CacheCategory
import com.nickwoluff.fawoo.data.local.CachePolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "faw_preferences")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AccentColor { CLASSIC, ORANGE, TEAL, BLUE, PURPLE }

enum class PaletteStyle { TONAL_SPOT, VIBRANT, EXPRESSIVE, NEUTRAL }

enum class AppLanguage { SYSTEM, CHINESE, ENGLISH }

internal const val TERMS_REVISION = "2026-12-08"

data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val accent: AccentColor = AccentColor.CLASSIC,
    val paletteStyle: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val showRatingBadges: Boolean = true,
    val predictiveBackEnabled: Boolean = true,
)

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ratings = stringSetPreferencesKey("feed_ratings")
        val submissionType = stringPreferencesKey("feed_type")
        val category = stringPreferencesKey("feed_category")
        val species = stringPreferencesKey("feed_species")
        val gender = stringPreferencesKey("feed_gender")
        val hideUntagged = booleanPreferencesKey("feed_hide_untagged")
        val blocked = stringSetPreferencesKey("feed_blocked")
        val profileTitles = booleanPreferencesKey("profile_titles")
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val accent = stringPreferencesKey("accent_color")
        val paletteStyle = stringPreferencesKey("palette_style")
        val language = stringPreferencesKey("language")
        val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
        val autoCheckUpdates = booleanPreferencesKey("auto_check_updates")
        val showRatingBadges = booleanPreferencesKey("show_rating_badges")
        val predictiveBack = booleanPreferencesKey("predictive_back")
        val notificationWatermark = longPreferencesKey("notification_watermark")
        val notificationSeenIds = stringSetPreferencesKey("notification_seen_ids")
        val notificationNoteSeenIds = stringSetPreferencesKey("notification_note_seen_ids")
        val acceptedTerms = stringPreferencesKey("accepted_terms_revision")
        val hideSiteNewsHint = booleanPreferencesKey("hide_site_news_hint")
        val showWatchListAvatars = booleanPreferencesKey("show_watch_list_avatars")
        val showInboxAvatars = booleanPreferencesKey("fetch_inbox_avatars")
        fun cacheSize(category: CacheCategory) = longPreferencesKey("cache_${category.key}_mib")
        fun cacheAge(category: CacheCategory) = longPreferencesKey("cache_${category.key}_days")
    }

    val termsAccepted = context.dataStore.data.map { it[Keys.acceptedTerms] == TERMS_REVISION }

    val hideSiteNewsHint = context.dataStore.data.map { it[Keys.hideSiteNewsHint] ?: false }

    val showWatchListAvatars = context.dataStore.data.map { it[Keys.showWatchListAvatars] ?: false }
    val showInboxAvatars = context.dataStore.data.map { it[Keys.showInboxAvatars] ?: false }

    suspend fun setShowInboxAvatars(enabled: Boolean) {
        context.dataStore.edit { it[Keys.showInboxAvatars] = enabled }
    }

    suspend fun setShowWatchListAvatars(enabled: Boolean) {
        context.dataStore.edit { it[Keys.showWatchListAvatars] = enabled }
    }

    suspend fun hideSiteNewsHint() {
        context.dataStore.edit { it[Keys.hideSiteNewsHint] = true }
    }

    suspend fun acceptTerms() {
        context.dataStore.edit { it[Keys.acceptedTerms] = TERMS_REVISION }
    }

    val cachePolicies = context.dataStore.data.map { prefs ->
        CacheCategory.entries.associateWith { category ->
            CachePolicy(
                sizeMiB = prefs[Keys.cacheSize(category)] ?: category.defaultSizeMiB,
                days = prefs[Keys.cacheAge(category)] ?: category.defaultDays,
            )
        }
    }

    suspend fun setCachePolicy(category: CacheCategory, policy: CachePolicy) {
        context.dataStore.edit {
            it[Keys.cacheSize(category)] = policy.sizeMiB
            it[Keys.cacheAge(category)] = policy.days
        }
    }

    val theme: Flow<ThemePreferences> = context.dataStore.data.map { prefs ->
        ThemePreferences(
            themeMode = prefs[Keys.themeMode].toEnumOrDefault(ThemeMode.DARK),
            dynamicColor = prefs[Keys.dynamicColor] ?: false,
            language = prefs[Keys.language].toEnumOrDefault(AppLanguage.SYSTEM),
            accent = prefs[Keys.accent].toEnumOrDefault(AccentColor.CLASSIC),
            paletteStyle = prefs[Keys.paletteStyle].toEnumOrDefault(PaletteStyle.TONAL_SPOT),
            showRatingBadges = prefs[Keys.showRatingBadges] ?: true,
            predictiveBackEnabled = prefs[Keys.predictiveBack] ?: true,
        )
    }

    val feedOptions: Flow<FeedOptions> = context.dataStore.data.map {
        FeedOptions(
            ratings = it[Keys.ratings]?.let { names ->
                ContentRating.entries.filterTo(mutableSetOf()) { rating -> rating.name in names }
            } ?: ContentRating.entries.toSet(),
            type = when (val stored = it[Keys.submissionType].orEmpty()) {
                "ALL" -> ""
                "ART" -> "art"
                "STORY" -> "story"
                "MUSIC" -> "music"
                else -> stored
            },
            category = it[Keys.category].orEmpty(),
            species = it[Keys.species].orEmpty(),
            gender = it[Keys.gender].orEmpty(),
            hideUntagged = it[Keys.hideUntagged] ?: false,
            blockedTags = it[Keys.blocked].orEmpty(),
        )
    }

    val submissionTitles: Flow<Boolean?> = context.dataStore.data.map { it[Keys.profileTitles] }

    suspend fun setSubmissionTitles(value: Boolean) {
        context.dataStore.edit { it[Keys.profileTitles] = value }
    }

    suspend fun setFeedOptions(options: FeedOptions) {
        context.dataStore.edit {
            it[Keys.ratings] = options.ratings.mapTo(mutableSetOf()) { rating -> rating.name }
            it[Keys.submissionType] = options.type
            it[Keys.category] = options.category.trim()
            it[Keys.species] = options.species.trim()
            it[Keys.gender] = options.gender.trim()
            it[Keys.hideUntagged] = options.hideUntagged
            it[Keys.blocked] = options.blockedTags
        }
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.notificationsEnabled] ?: false
    }

    val autoCheckUpdates: Flow<Boolean> = context.dataStore.data.map { it[Keys.autoCheckUpdates] ?: true }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.autoCheckUpdates] = enabled }
    }

    suspend fun setShowRatingBadges(enabled: Boolean) {
        context.dataStore.edit { it[Keys.showRatingBadges] = enabled }
    }

    suspend fun setPredictiveBackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.predictiveBack] = enabled }
    }

    val notificationWatermark: Flow<Long> = context.dataStore.data.map {
        it[Keys.notificationWatermark] ?: 0L
    }

    val notificationSeenIds: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.notificationSeenIds].orEmpty()
    }

    val notificationNoteSeenIds: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.notificationNoteSeenIds].orEmpty()
    }

    suspend fun setThemeMode(value: ThemeMode) {
        context.dataStore.edit { it[Keys.themeMode] = value.name }
    }

    suspend fun setDynamicColor(value: Boolean) {
        context.dataStore.edit { it[Keys.dynamicColor] = value }
    }

    suspend fun setAccent(value: AccentColor) {
        context.dataStore.edit { prefs ->
            prefs[Keys.accent] = value.name
        }
    }

    suspend fun setPaletteStyle(value: PaletteStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.paletteStyle] = value.name
        }
    }

    suspend fun setLanguage(value: AppLanguage) {
        context.dataStore.edit { it[Keys.language] = value.name }
    }

    suspend fun setNotificationsEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.notificationsEnabled] = value }
    }

    suspend fun setNotificationWatermark(value: Long) {
        context.dataStore.edit { it[Keys.notificationWatermark] = value }
    }

    suspend fun setNotificationSeenIds(value: Set<String>) {
        context.dataStore.edit { it[Keys.notificationSeenIds] = value }
    }

    suspend fun setNotificationNoteSeenIds(value: Set<String>) {
        context.dataStore.edit { it[Keys.notificationNoteSeenIds] = value }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        runCatching { enumValueOf<T>(this.orEmpty()) }.getOrDefault(default)
}
