// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify

import com.music.audify.ui.navigation.resolveAdjacentTabDragStep
import com.music.audify.ui.navigation.resolveTabDragTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class TabDragNavigationTest {
    @Test
    fun forwardDragTracksFractionAcrossAdjacentPages() {
        val firstPage = resolveAdjacentTabDragStep(position = 0.25f, previousPosition = 0f, lastIndex = 2)
        assertEquals(0, firstPage.fromIndex)
        assertEquals(1, firstPage.toIndex)
        assertEquals(0.25f, firstPage.fraction, 0.001f)

        val secondPage = resolveAdjacentTabDragStep(position = 1.25f, previousPosition = 0.25f, lastIndex = 2)
        assertEquals(1, secondPage.fromIndex)
        assertEquals(2, secondPage.toIndex)
        assertEquals(0.25f, secondPage.fraction, 0.001f)
    }

    @Test
    fun backwardDragTracksFractionAcrossAdjacentPages() {
        val firstPage = resolveAdjacentTabDragStep(position = 1.75f, previousPosition = 2f, lastIndex = 2)
        assertEquals(2, firstPage.fromIndex)
        assertEquals(1, firstPage.toIndex)
        assertEquals(0.25f, firstPage.fraction, 0.001f)

        val secondPage = resolveAdjacentTabDragStep(position = 0.75f, previousPosition = 1.75f, lastIndex = 2)
        assertEquals(1, secondPage.fromIndex)
        assertEquals(0, secondPage.toIndex)
        assertEquals(0.25f, secondPage.fraction, 0.001f)
    }

    @Test
    fun exactTabPositionSnapsToThatPage() {
        val step = resolveAdjacentTabDragStep(position = 1f, previousPosition = 0.75f, lastIndex = 2)
        assertEquals(1, step.fromIndex)
        assertEquals(1, step.toIndex)
        assertEquals(0f, step.fraction, 0.001f)
    }

    @Test
    fun forwardDragCanReachSettingsAfterLibrary() {
        val step = resolveAdjacentTabDragStep(position = 2.75f, previousPosition = 2f, lastIndex = 3)
        assertEquals(2, step.fromIndex)
        assertEquals(3, step.toIndex)
        assertEquals(0.75f, step.fraction, 0.001f)
        assertEquals(3, resolveTabDragTarget(2.7f, 0.2f, 3))
    }

    @Test
    fun backwardDragFromSettingsTracksLibraryContinuously() {
        val step = resolveAdjacentTabDragStep(position = 2.75f, previousPosition = 3f, lastIndex = 3)
        assertEquals(3, step.fromIndex)
        assertEquals(2, step.toIndex)
        assertEquals(0.25f, step.fraction, 0.001f)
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
