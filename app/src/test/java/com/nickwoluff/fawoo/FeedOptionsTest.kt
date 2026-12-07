package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.data.preferences.FeedOptions
import org.junit.Test

class FeedOptionsTest {
    private val item = SubmissionCard("1", "Female in title", "", ContentRating.GENERAL,
        SubmissionKind.IMAGE, "", "", tags = listOf("landscape"))

    @Test
    fun blocksMatchingTagsAndKeepsUntaggedByDefault() {
        val options = FeedOptions(blockedTags = setOf("female"))
        assertThat(options.allows(item)).isTrue()
        assertThat(options.allows(item.copy(tags = listOf("solo_FEMALE")))).isFalse()
        assertThat(options.allows(item.copy(tags = emptyList()))).isTrue()
        assertThat(options.copy(hideUntagged = true).allows(item.copy(tags = emptyList()))).isFalse()
        assertThat(FeedOptions(hideUntagged = true).allows(item.copy(tags = emptyList()))).isTrue()
    }

    @Test
    fun ratingsAreIndependentAndDefaultToEverythingTheSiteReturns() {
        val adult = item.copy(rating = ContentRating.ADULT)
        val mature = item.copy(rating = ContentRating.MATURE)
        assertThat(FeedOptions().allows(adult)).isTrue()
        val ratings = FeedOptions(ratings = setOf(ContentRating.GENERAL, ContentRating.ADULT))
        assertThat(ratings.allows(item)).isTrue()
        assertThat(ratings.allows(adult)).isTrue()
        assertThat(ratings.allows(mature)).isFalse()
        assertThat(FeedOptions(ratings = emptySet()).allows(item)).isFalse()
    }

    @Test
    fun metadataFiltersMatchOptionsWithoutSubstringOverlap() {
        val option = FeedOptions(category = "Artwork (Digital)", gender = "Male", species = "Wolf", type = "art")
        val card = item.copy(category = "Artwork (Digital)", gender = "Male", species = "Wolf")
        assertThat(option.allows(card)).isTrue()
        assertThat(option.allows(card.copy(gender = "Female"))).isFalse()
        assertThat(option.allows(card.copy(species = "Werewolf"))).isFalse()
    }

    @Test
    fun keepsUnlabeledTilesAndTrustsServerAppliedFilters() {
        val options = FeedOptions(type = "Anime", category = "Artwork (Digital)", species = "Wolf", gender = "Male")
        assertThat(options.allows(item)).isTrue()
        assertThat(options.allows(item.copy(gender = "Female"))).isFalse()
        assertThat(options.allows(item.copy(gender = "Female"), setOf(FilterField.GENDER))).isTrue()
    }
}
