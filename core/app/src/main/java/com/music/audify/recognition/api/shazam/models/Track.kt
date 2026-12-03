// Adapted from Audire (https://github.com/alexmercerind/audire), GPL-3.0-only.
// Original work: Audire contributors; see THIRD_PARTY_NOTICES.md.
package com.music.audify.recognition.api.shazam.models


import com.google.gson.annotations.SerializedName

data class Track(
    @SerializedName("genres")
    val genres: Genres?,
    @SerializedName("images")
    val images: Images?,
    @SerializedName("sections")
    val sections: List<Section>?,
    @SerializedName("subtitle")
    val subtitle: String?,
    @SerializedName("title")
    val title: String?,
)
