// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.data.stats.shouldRecordListeningSample
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncognitoListeningPolicyTest {
    @Test
    fun normalPlaybackIsRecorded() {
        assertTrue(shouldRecordListeningSample(incognitoMode = false))
    }

    @Test
    fun privatePlaybackIsNeverRecorded() {
        assertFalse(shouldRecordListeningSample(incognitoMode = true))
    }
}
