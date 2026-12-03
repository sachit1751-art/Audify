// Adapted from Audire (https://github.com/alexmercerind/audire), GPL-3.0-only.
// Original work: Audire contributors; see THIRD_PARTY_NOTICES.md.
package com.music.audify.recognition.mappers

fun ByteArray.toShortArray(): ShortArray {
    val result = ShortArray(size / 2)
    // Iterate over byte offsets, not the half-sized ShortArray. The upstream
    // inclusive range also touched one extra pair; this keeps every PCM sample.
    for (i in 0 until size step 2) {
        result[i / 2] = (this[i].toInt() and 0xFF or (this[i + 1].toInt() shl 8)).toShort()
    }
    return result
}
