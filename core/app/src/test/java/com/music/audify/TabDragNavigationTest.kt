// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.ui.navigation.resolveTabDragSegment
import com.music.audify.ui.navigation.resolveTabDragTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class TabDragNavigationTest {
    @Test
    fun forwardDragTracksFractionAcrossAdjacentPages() {
        val firstPage = resolveTabDragSegment(position = 0.25f, startIndex = 0, lastIndex = 2)
        assertEquals(1, firstPage.targetIndex)
        assertEquals(0.25f, firstPage.fraction, 0.001f)

        val secondPage = resolveTabDragSegment(position = 1.25f, startIndex = 0, lastIndex = 2)
        assertEquals(2, secondPage.targetIndex)
        assertEquals(0.25f, secondPage.fraction, 0.001f)
    }

    @Test
    fun backwardDragTracksFractionAcrossAdjacentPages() {
        val firstPage = resolveTabDragSegment(position = 1.75f, startIndex = 2, lastIndex = 2)
        assertEquals(1, firstPage.targetIndex)
        assertEquals(0.25f, firstPage.fraction, 0.001f)

        val secondPage = resolveTabDragSegment(position = 0.75f, startIndex = 2, lastIndex = 2)
        assertEquals(0, secondPage.targetIndex)
        assertEquals(0.25f, secondPage.fraction, 0.001f)
    }

    @Test
    fun exactTabPositionSnapsToThatPage() {
        val segment = resolveTabDragSegment(position = 1f, startIndex = 0, lastIndex = 2)
        assertEquals(1, segment.exactIndex)
    }

    @Test
    fun forwardDragCanReachSettingsAfterLibrary() {
        val segment = resolveTabDragSegment(position = 2.75f, startIndex = 0, lastIndex = 3)
        assertEquals(3, segment.targetIndex)
        assertEquals(0.75f, segment.fraction, 0.001f)
        assertEquals(3, resolveTabDragTarget(2.7f, 0.2f, 3))
    }

    @Test
    fun backwardDragFromSettingsTracksLibraryContinuously() {
        val segment = resolveTabDragSegment(position = 2.75f, startIndex = 3, lastIndex = 3)
        assertEquals(2, segment.targetIndex)
        assertEquals(0.25f, segment.fraction, 0.001f)
    }

    @Test
    fun slowReleaseChoosesNearestTab() {
        assertEquals(0, resolveTabDragTarget(0.49f, 0.2f, 2))
        assertEquals(1, resolveTabDragTarget(0.51f, 0.2f, 2))
    }

    @Test
    fun fastReleaseUsesSwipeDirection() {
        assertEquals(1, resolveTabDragTarget(0.1f, 2.2f, 2))
        assertEquals(0, resolveTabDragTarget(0.9f, -2.2f, 2))
    }

    @Test
    fun releaseTargetIsClampedAtBothEnds() {
        assertEquals(0, resolveTabDragTarget(0f, -8f, 2))
        assertEquals(2, resolveTabDragTarget(2f, 8f, 2))
    }
}
