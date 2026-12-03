// Adapted from Audire (https://github.com/alexmercerind/audire), GPL-3.0-only.
// Original work: Audire contributors; see THIRD_PARTY_NOTICES.md.
package com.music.audify.recognition.api.shazam.models


import com.google.gson.annotations.SerializedName

data class ShazamRequestBody(
    @SerializedName("geolocation")
    val geolocation: Geolocation,
    @SerializedName("signature")
    val signature: Signature,
    @SerializedName("timestamp")
    val timestamp: Int,
    @SerializedName("timezone")
    val timezone: String
)
