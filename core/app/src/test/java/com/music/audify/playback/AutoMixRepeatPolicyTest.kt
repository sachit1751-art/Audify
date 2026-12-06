package com.music.audify.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMixRepeatPolicyTest {
    @Test
    fun repeatOneWarmsFollowingTrackWithoutCrossfadingTheLoop() {
        assertEquals(
            AutoMixRepeatAction.ANALYSE_NEXT,
            decideAutoMixRepeatAction(true, Player.REPEAT_MODE_ONE, smartFadeEnabled = true),
        )
        assertEquals(
            AutoMixRepeatAction.NONE,
            decideAutoMixRepeatAction(true, Player.REPEAT_MODE_ONE, smartFadeEnabled = false),
        )
    }

    @Test
    fun repeatAllAndOffPlanOnlyWhenPlayerHasANextItem() {
        assertEquals(
            AutoMixRepeatAction.PLAN_TRANSITION,
            decideAutoMixRepeatAction(true, Player.REPEAT_MODE_ALL, smartFadeEnabled = true),
        )
        assertEquals(
            AutoMixRepeatAction.PLAN_TRANSITION,
            decideAutoMixRepeatAction(true, Player.REPEAT_MODE_OFF, smartFadeEnabled = false),
        )
        assertEquals(
            AutoMixRepeatAction.NONE,
            decideAutoMixRepeatAction(false, Player.REPEAT_MODE_ALL, smartFadeEnabled = true),
        )
    }

    @Test
    fun sameMediaItemIsNeverPlannedAsAnIncomingDeck() {
        assertFalse(shouldPlanAutoMixBetween("same-track", "same-track"))
        assertFalse(shouldPlanAutoMixBetween(null, "next-track"))
        assertFalse(shouldPlanAutoMixBetween("current-track", " "))
        assertTrue(shouldPlanAutoMixBetween("current-track", "next-track"))
    }

    @Test
    fun repeatOneAnalysisUsesTheFollowingQueueItemNotTheRepeatedCurrentItem() {
        assertEquals(
            4,
            autoMixAnalysisNextIndex(
                repeatMode = Player.REPEAT_MODE_ONE,
                nextMediaItemIndex = 2,
                nextWindowIndexWithoutRepeat = 4,
            ),
        )
        assertEquals(
            2,
            autoMixAnalysisNextIndex(
                repeatMode = Player.REPEAT_MODE_OFF,
                nextMediaItemIndex = 2,
                nextWindowIndexWithoutRepeat = 4,
            ),
        )
    }
}
