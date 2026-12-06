package com.music.audify.data.settings

/** Selects the catalogue used to build Home. Search and audio resolution remain independent. */
enum class HomeProvider {
    YOUTUBE,
    SPOTIFY;

    companion object {
        fun fromStored(value: String?): HomeProvider =
            entries.firstOrNull { it.name == value } ?: YOUTUBE
    }
}
