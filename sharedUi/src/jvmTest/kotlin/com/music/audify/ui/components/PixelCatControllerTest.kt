package com.music.audify.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PixelCatControllerTest {
    @Test
    fun idleCompanionYawnsThenSleepsAfterThirtySeconds() {
        var now = 0L
        val cat = PixelCatController { now }
        cat.onActivity()

        now = 30_000L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)

        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)
    }

    @Test
    fun activityWakesSleepingCompanionAndReturnsToIdle() {
        var now = 0L
        val cat = PixelCatController { now }
        cat.onActivity()

        now = 30_000L
        cat.tick()
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onActivity()
        assertEquals(PixelCatPose.WAKE, cat.pose)

        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun playbackKeepsCompanionAwakeAndListening() {
        var now = 0L
        val cat = PixelCatController { now }
        cat.onPlaybackChanged(true)

        now = 120_000L
        cat.tick()
        assertEquals(PixelCatPose.BLINK, cat.pose)

        now += 900L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun pausingPlaybackTransitionsToSleepAndStaysThereUntilInteraction() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 99 })
        cat.onPlaybackChanged(true)
        now += 2_000L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)

        cat.onPlaybackChanged(false)
        assertEquals(PixelCatPose.YAWN, cat.pose)
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        now += 120_000L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onPet()
        assertEquals(PixelCatPose.WAKE, cat.pose)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.BLEP, cat.pose)
    }

    @Test
    fun touchDirectionTemporarilyChangesGaze() {
        var now = 0L
        val cat = PixelCatController { now }

        cat.lookAt(0.2f)
        assertEquals(PixelCatPose.LOOK_LEFT, cat.pose)

        now += 700L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.lookAt(0.8f)
        assertEquals(PixelCatPose.LOOK_RIGHT, cat.pose)
    }

    @Test
    fun playerOpenAndCloseUseCompanionTransitions() {
        var now = 0L
        val cat = PixelCatController { now }
        cat.onPlaybackChanged(true)

        cat.onPlayerVisibilityChanged(true)
        assertEquals(PixelCatPose.JUMP_PLAYER, cat.pose)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)

        cat.onPlayerVisibilityChanged(false)
        assertEquals(PixelCatPose.HOP, cat.pose)
        now += 550L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun openingPausedPlayerKeepsCompanionAsleep() {
        var now = 0L
        val cat = PixelCatController { now }

        now = 90_000L
        cat.onPlayerVisibilityChanged(true)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        now += 29_000L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)
    }

    @Test
    fun playbackUsesOnlyDeliberateListeningAndBlinkStates() {
        var now = 0L
        now = 180_000L
        val catWithDeterministicBlink = PixelCatController(emoteRoll = { 0 }, clockMs = { now })
        catWithDeterministicBlink.onPlaybackChanged(true)
        now += 41_999L
        catWithDeterministicBlink.tick()
        assertEquals(PixelCatPose.BLINK, catWithDeterministicBlink.pose)

        now += 181L
        catWithDeterministicBlink.tick()
        assertEquals(PixelCatPose.LISTEN, catWithDeterministicBlink.pose)
    }

    @Test
    fun pausedCompanionDoesNotPlayAmbientAnimations() {
        var now = 0L
        val cat = PixelCatController(emoteRoll = { 0 }, clockMs = { now })

        now = 5_000L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        now += 180L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)
    }

    @Test
    fun activityCancelsAnOldTransientReaction() {
        var now = 0L
        val cat = PixelCatController { now }

        cat.onPlayerVisibilityChanged(true)
        cat.onActivity()
        assertEquals(PixelCatPose.WAKE, cat.pose)

        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun pettingTriggersAPlayfulEmoteThenReturnsToBasePose() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onPet()
        assertEquals(PixelCatPose.WAKE, cat.pose)

        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.BLEP, cat.pose)
        now += 1_200L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun repeatedPettingMakesEveryTapEmoteReachable() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        val expected = listOf(PixelCatPose.BLEP, PixelCatPose.PAW_WAVE, PixelCatPose.SURPRISED)

        expected.forEachIndexed { index, pose ->
            cat.onPet()
            if (index == 0) {
                assertEquals(PixelCatPose.WAKE, cat.pose)
                now += 850L
                cat.tick()
            }
            assertEquals(pose, cat.pose, "Tap ${index + 1} should trigger $pose")
            now += 1_200L
            cat.tick()
        }
    }

    @Test
    fun danceEmoteRemainsActiveForItsFullDuration() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onDoublePet()
        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        now += 5_199L
        cat.tick()
        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        now += 1L
        cat.tick()
        assertNotEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
    }

    @Test
    fun doubleTapStartsAFullDanceAndReturnsToTheCurrentBasePose() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)

        cat.onDoublePet()
        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        now += 5_199L
        cat.tick()
        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun longPressNapsTheCatAndNextTapWakesIt() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onActivity()
        now += 850L
        cat.tick()
        cat.onNapToggle()
        assertEquals(PixelCatPose.YAWN, cat.pose)
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onPet()
        assertEquals(PixelCatPose.WAKE, cat.pose)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.BLEP, cat.pose)
        now += 1_200L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun longPressOnSleepingCatWakesIt() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onActivity()
        now += 850L
        cat.tick()
        cat.onNapToggle()
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onNapToggle()
        assertEquals(PixelCatPose.WAKE, cat.pose)
    }

    @Test
    fun classicNekoNapGestureSynchronizesTheCompanionState() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onActivity()
        now += 850L
        cat.tick()

        cat.onNapModeChanged(true)
        assertEquals(PixelCatPose.YAWN, cat.pose)
        assertEquals("Goodnight.", cat.speechText)
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onNapModeChanged(false)
        assertEquals(PixelCatPose.WAKE, cat.pose)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun pausedCompanionDoesNotWanderAcrossTheProgressBar() {
        var now = 0L
        val cat = PixelCatController(
            clockMs = { now },
            emoteRoll = { 99 },
            positionRoll = { 0f },
        )
        cat.onPlayerVisibilityChanged(true)

        now = 2_800L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)
        assertEquals(0.5f, cat.progressPosition)
    }

    @Test
    fun progressPositionChangesOnlyWhenExplicitlyFrozen() {
        var now = 0L
        val cat = PixelCatController(clockMs = { now }, positionRoll = { 0f })
        cat.onPlayerVisibilityChanged(true)
        now = 2_800L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.freezeProgressPosition(0.37f)
        now += 2_600L
        cat.tick()
        assertEquals(0.37f, cat.progressPosition)
        assertEquals(PixelCatPose.SLEEP, cat.pose)
    }

    @Test
    fun playbackAndTrackEventsProduceContextualReactions() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onPlaybackChanged(true)
        assertEquals("Let's listen.", cat.speechText)
        assertEquals(PixelCatPose.LISTEN, cat.pose)

        now += 2_000L
        cat.tick()
        cat.onTrackChanged("Midnight City")
        assertEquals(PixelCatPose.CURIOUS, cat.pose)
        assertEquals("What's this one? Midnight City", cat.speechText)
    }

    @Test
    fun directPetInteractionOutranksAmbientPlaybackReaction() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onDoublePet()
        assertEquals("Dance break!", cat.speechText)
        cat.onPlaybackChanged(true)

        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        assertEquals("Dance break!", cat.speechText)
    }

    @Test
    fun favouriteAndQueueEventsShowShortContextualMessages() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onFavouriteToggled(true)
        assertEquals("Added to your favourites!", cat.speechText)
        now += 2_300L
        cat.tick()
        cat.onQueueUpdated(playingNext = true)
        assertEquals("Coming up next!", cat.speechText)
        assertEquals(PixelCatPose.ALERT, cat.pose)
    }

    @Test
    fun speechBubbleExpiresWithoutChangingPlaybackState() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)

        now += 1_900L
        cat.tick()

        assertEquals(null, cat.speechText)
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun touchLooksTowardFingerThenPlaysPetEmote() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onTouchAt(0.9f)
        assertEquals(PixelCatPose.LOOK_RIGHT, cat.pose)
        assertEquals("Boop!", cat.speechText)

        now += 450L
        cat.tick()
        assertEquals(PixelCatPose.BLEP, cat.pose)
        assertEquals("That tickles!", cat.speechText)
    }

    @Test
    fun playbackChangeUpdatesReturnPoseWithoutInterruptingPetEmote() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onDoublePet()
        cat.onPlaybackChanged(true)
        now += 5_300L
        cat.tick()
        assertEquals(PixelCatPose.BLINK, cat.pose)
        now += 180L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun nighttimeModeUsesTheDedicatedSleepyPose() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.setNightMode(true)

        assertEquals(PixelCatPose.SLEEP, cat.pose)
        assertEquals(null, cat.speechText)
    }

    @Test
    fun everyDistinctAtlasCellHasAPoseMapping() {
        val mappedCells = PixelCatPose.values().map { it.column to it.row }.distinct()
        assertEquals(16, mappedCells.size)
    }
}
