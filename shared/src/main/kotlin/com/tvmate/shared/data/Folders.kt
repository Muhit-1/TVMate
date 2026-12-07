package com.tvmate.shared.data

/**
 * A ready-made group of channels. A channel is in the folder when it has one of [categories] (if any are
 * given) AND speaks one of [languages] or comes from one of [countries] (if any of those are given).
 * Folders are only filters over the cached channel list; no channel names or streams are stored here.
 */
data class ChannelFolder(
    val id: String,
    val name: String,
    val caption: String,
    val categories: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    val countries: Set<String> = emptySet(),
)

object ChannelFolders {
    private val mine = setOf("eng", "hin", "ben")

    val all: List<ChannelFolder> = listOf(
        ChannelFolder("sports", "Sports", "English, Hindi, Bangla", setOf("sports"), mine, setOf("BD")),
        ChannelFolder("bangla", "Bangla", "All Bangla channels", languages = setOf("ben"), countries = setOf("BD")),
        ChannelFolder("english_movies", "English Movies", "Films in English", setOf("movies"), setOf("eng")),
        ChannelFolder("hindi_movies", "Hindi Movies", "Films in Hindi", setOf("movies"), setOf("hin")),
        ChannelFolder("english_series", "English Series", "Series in English", setOf("series"), setOf("eng")),
        ChannelFolder("english_entertainment", "English Entertainment", "Shows and comedy", setOf("entertainment", "comedy"), setOf("eng")),
        ChannelFolder("kids", "Kids & Cartoons", "English, Hindi, Bangla", setOf("kids", "animation"), mine),
        ChannelFolder("hindi", "Hindi", "All Hindi channels", languages = setOf("hin")),
        ChannelFolder("english", "All English", "Every English channel", languages = setOf("eng")),
        ChannelFolder("all_sports", "All Sports", "Every language", setOf("sports")),
    )

    /** Shown first in the filter lists. */
    val pinnedCountries = listOf("BD", "IN", "UK", "US")
    val pinnedLanguages = listOf("ben", "eng", "hin")
}
