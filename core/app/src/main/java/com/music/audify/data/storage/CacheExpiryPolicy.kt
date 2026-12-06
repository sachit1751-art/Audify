package com.music.audify.data.storage

/** A cache entry expires only after a real access timestamp exceeds its age budget. */
internal fun isCacheEntryExpired(lastAccessMs: Long?, nowMs: Long, maxAgeMs: Long): Boolean {
    if (maxAgeMs <= 0L || lastAccessMs == null || lastAccessMs <= 0L) return false
    if (lastAccessMs > nowMs) return false
    return nowMs - lastAccessMs >= maxAgeMs
}

/** Only analysis-only cache data is disposable; playback and played copies back offline use. */
internal fun isDisposableAnalysisCacheEntry(hasAnalysis: Boolean, hasPlayback: Boolean, hasBeenPlayed: Boolean): Boolean =
    hasAnalysis && !hasPlayback && !hasBeenPlayed
