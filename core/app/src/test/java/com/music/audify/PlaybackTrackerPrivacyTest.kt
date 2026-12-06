// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.innertube.PlaybackTracker
import com.music.audify.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTrackerPrivacyTest {
    @Test
    fun incognitoDoesNotCreateOrContinueProviderHistory() {
        val previous = AppSettings.incognitoMode.value
        val playsBefore = PlaybackTracker.registeredPlays.value
        try {
            AppSettings.incognitoMode.value = true
            PlaybackTracker.onIncognitoModeChanged(true)
            PlaybackTracker.onPlaying("abcdefghijk")
            PlaybackTracker.onProgress("abcdefghijk", 120)
            PlaybackTracker.onTrackChanged(120)
            PlaybackTracker.onPlaybackFinished(120)

            assertEquals(playsBefore, PlaybackTracker.registeredPlays.value)
        } finally {
            AppSettings.incognitoMode.value = previous
            PlaybackTracker.onIncognitoModeChanged(previous)
        }
    }
}
