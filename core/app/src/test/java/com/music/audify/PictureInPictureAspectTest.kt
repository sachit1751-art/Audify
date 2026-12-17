package com.music.audify

import org.junit.Assert.assertEquals
import org.junit.Test

class PictureInPictureAspectTest {
    @Test
    fun validVideoAspectIsPreservedWithinAndroidBounds() {
        assertEquals(16f / 9f, pictureInPictureAspectRatio(16f / 9f), 0.001f)
        assertEquals(0.8f, pictureInPictureAspectRatio(0.8f), 0.001f)
        assertEquals(1f / 2.39f, pictureInPictureAspectRatio(0.2f), 0.001f)
        assertEquals(2.39f, pictureInPictureAspectRatio(3f), 0.001f)
    }

    @Test
    fun pictureInPictureRequiresAVisibleVideoAndAnActiveSurface() {
        assertEquals(true, isPictureInPictureEligible("video-id", true, true))
        assertEquals(false, isPictureInPictureEligible(null, true, true))
        assertEquals(false, isPictureInPictureEligible("video-id", false, true))
        assertEquals(false, isPictureInPictureEligible("video-id", true, false))
        assertEquals(false, isPictureInPictureEligible("", true, true))
    }

    @Test
    fun invalidAspectFallsBackToLandscape() {
        assertEquals(16f / 9f, pictureInPictureAspectRatio(Float.NaN), 0.001f)
        assertEquals(16f / 9f, pictureInPictureAspectRatio(0f), 0.001f)
    }
}
