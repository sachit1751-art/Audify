// Adapted from Audire (https://github.com/alexmercerind/audire), GPL-3.0-only.
// Original work: Audire contributors; see THIRD_PARTY_NOTICES.md.
package com.music.audify.recognition.mappers

import com.music.audify.recognition.api.shazam.models.ShazamResponse
import com.music.audify.recognition.models.Music

fun ShazamResponse.toMusic() = track?.let { track ->
    val title = track.title ?: return@let null
    val artists = track.subtitle ?: return@let null
    val cover = track.images?.coverarthq ?: track.images?.coverart ?: return@let null
    Music(
        title,
        artists,
        cover,
        track.sections
            ?.firstOrNull { section -> section.type?.uppercase() == "SONG" }
            ?.metadata
            ?.firstOrNull { metadata -> metadata.title?.uppercase() == "ALBUM" }
            ?.text,
        track.sections
            ?.firstOrNull { section -> section.type?.uppercase() == "SONG" }
            ?.metadata
            ?.firstOrNull { metadata -> metadata.title?.uppercase() == "LABEL" }
            ?.text,
        track.sections
            ?.firstOrNull { section -> section.type?.uppercase() == "SONG" }
            ?.metadata
            ?.firstOrNull { metadata -> metadata.title?.uppercase() == "RELEASED" }
            ?.text,
        track.sections
            ?.firstOrNull { section -> section.type?.uppercase() == "LYRICS" }
            ?.text
            ?.joinToString("\n")
    )
}
