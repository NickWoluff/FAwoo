package com.nickwoluff.fawoo.data.preferences

import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.FilterMenu
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind

data class FeedOptions(
    val ratings: Set<ContentRating> = ContentRating.entries.toSet(),
    val type: String = "",
    val category: String = "",
    val species: String = "",
    val gender: String = "",
    val hideUntagged: Boolean = false,
    val blockedTags: Set<String> = emptySet(),
) {
    val fields: Map<FilterField, String>
        get() = mapOf(
            FilterField.TYPE to type, FilterField.CATEGORY to category,
            FilterField.SPECIES to species, FilterField.GENDER to gender,
        ).filterValues(String::isNotBlank)

    fun applyTo(state: FeedUiState, catalog: Map<FilterField, FilterMenu> = emptyMap()): FeedUiState {
        val page = (state.loadState as? LoadState.Ready)?.value ?: return state
        if (ratings.isEmpty()) return state.copy(loadState = LoadState.Ready(page.copy(items = emptyList(), nextUrl = null)))
        val visible = page.items.filter { allows(it, state.serverFilters, catalog) }
        return state.copy(loadState = LoadState.Ready(page.copy(items = visible)))
    }

    fun allows(
        item: SubmissionCard,
        serverFilters: Set<FilterField> = emptySet(),
        catalog: Map<FilterField, FilterMenu> = emptyMap(),
    ): Boolean {
        if (item.rating !in ratings) return false
        val kind = when (item.kind) {
            SubmissionKind.IMAGE -> "art"
            SubmissionKind.TEXT -> "story"
            SubmissionKind.AUDIO -> "music"
            SubmissionKind.VIDEO -> "video"
            SubmissionKind.OTHER -> ""
        }

        val blocked = blockedTags.filter(String::isNotBlank)
        if (blocked.isNotEmpty()) {
            if (hideUntagged && item.tags.isEmpty()) return false
            if (blocked.any { word -> item.tags.any { it.contains(word, ignoreCase = true) } }) return false
        }
        return fields.all { (field, filter) ->
            if (field in serverFilters) return@all true
            val raw = when (field) {
                FilterField.TYPE -> item.type.ifBlank { kind }
                FilterField.CATEGORY -> item.category
                FilterField.SPECIES -> item.species
                FilterField.GENDER -> item.gender
            }
            // 列表缩略图可能不包含筛选字段。仅排除明确不符合的作品。
            if (raw.isBlank()) return@all true
            if (field == FilterField.TYPE && item.type.isBlank() &&
                normalizeType(filter).lowercase() !in setOf("art", "story", "music", "video")
            ) return@all true
            val label = catalog[field]?.choices?.firstOrNull { it.value == raw }?.label ?: raw
            if (field == FilterField.TYPE) matchesType(filter, label)
            else matches(filter, label)
        }
    }

    fun matchesType(filter: String, value: String): Boolean =
        matches(normalizeType(filter), normalizeType(value))

    private fun normalizeType(value: String): String = when (value.lowercase()) {
        "artwork", "picture", "pictures", "image" -> "art"
        "stories" -> "story"
        else -> value
    }

    private fun matches(filter: String, value: String): Boolean =
        filter.isBlank() || value.equals(filter, ignoreCase = true)
}
