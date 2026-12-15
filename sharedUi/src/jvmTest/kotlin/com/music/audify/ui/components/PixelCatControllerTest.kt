package com.music.audify.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PixelCatControllerTest {
    @Test
    fun idleCompanionYawnsThenSleepsAfterThirtySeconds() {
        var now = 0L
        val cat = PixelCatController { now }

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
        assertEquals(PixelCatPose.TAIL_WAG, cat.pose)

        now += 900L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun touchDirectionTemporarilyChangesGaze() {
        var now = 0L
        val cat = PixelCatController { now }

        cat.lookAt(0.2f)
        assertEquals(PixelCatPose.LOOK_LEFT, cat.pose)

        now += 700L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)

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
        now += 650L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        cat.onPlayerVisibilityChanged(false)
        assertEquals(PixelCatPose.HOP, cat.pose)
        now += 550L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun openingPlayerResetsIdleClockBeforeReturningToProgressPose() {
        var now = 0L
        val cat = PixelCatController { now }

        now = 90_000L
        cat.onPlayerVisibilityChanged(true)
        now += 650L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 29_000L
        cat.tick()
        assertNotEquals(PixelCatPose.YAWN, cat.pose)

        now += 1_000L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)
    }

    @Test
    fun startingPlaybackResetsTailWagSchedule() {
        var now = 0L
        now = 180_000L
        val catWithDeterministicBlink = PixelCatController(emoteRoll = { 0 }, clockMs = { now })
        catWithDeterministicBlink.onPlaybackChanged(true)
        now += 41_999L
        catWithDeterministicBlink.tick()
        assertEquals(PixelCatPose.BLINK, catWithDeterministicBlink.pose)

        now += 181L
        catWithDeterministicBlink.tick()
        assertEquals(PixelCatPose.TAIL_WAG, catWithDeterministicBlink.pose)
    }

    @Test
    fun idleCompanionBlinksBrieflyAndReturnsToItsCurrentPose() {
        var now = 0L
        val cat = PixelCatController(emoteRoll = { 0 }, clockMs = { now })

        now = 5_000L
        cat.tick()
        assertEquals(PixelCatPose.BLINK, cat.pose)

        now += 180L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun activityCancelsAnOldTransientReaction() {
        var now = 0L
        val cat = PixelCatController { now }

        cat.onPlayerVisibilityChanged(true)
        cat.onActivity()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 650L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
    }

    @Test
    fun pettingTriggersAPlayfulEmoteThenReturnsToBasePose() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onPet()
        assertEquals(PixelCatPose.BLEP, cat.pose)

        now += 1_200L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun repeatedPettingMakesEveryTapEmoteReachable() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        val expected = listOf(
            PixelCatPose.BLEP,
            PixelCatPose.PAW_WAVE,
            PixelCatPose.SURPRISED,
            PixelCatPose.BREAD_MODE,
            PixelCatPose.STRETCH,
            PixelCatPose.IMPATIENT,
            PixelCatPose.SLEEPY,
            PixelCatPose.MUSIC_DANCE,
        )

        expected.forEachIndexed { index, pose ->
            cat.onPet()
            assertEquals(pose, cat.pose, "Tap ${index + 1} should trigger $pose")
            now += if (pose == PixelCatPose.MUSIC_DANCE) 5_200L else 1_200L
            cat.tick()
        }
    }

    @Test
    fun danceEmoteRemainsActiveForItsFullDuration() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        repeat(7) {
            cat.onPet()
            now += 1_200L
            cat.tick()
        }

        cat.onPet()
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

        cat.onNapToggle()
        assertEquals(PixelCatPose.YAWN, cat.pose)
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onPet()
        assertEquals(PixelCatPose.BLEP, cat.pose)
        now += 1_200L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun longPressOnSleepingCatWakesIt() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onNapToggle()
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onNapToggle()
        assertEquals(PixelCatPose.WAKE, cat.pose)
    }

    @Test
    fun progressBarCompanionWalksAndRestsAtDifferentPositions() {
        var now = 0L
        val cat = PixelCatController(
            clockMs = { now },
            emoteRoll = { 99 },
            positionRoll = { 0f },
        )
        cat.onPlayerVisibilityChanged(true)

        now = 2_800L
        cat.tick()
        assertEquals(PixelCatPose.WALKING, cat.pose)
        assertEquals(0.12f, cat.progressPosition)

        now += 2_600L
        cat.tick()
        now += 180L // Let a coincident blink finish before checking the resting pose.
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        // Resolve the scheduled blink before the next walk is due.
        now = 9_000L
        cat.tick()
        now += 180L
        cat.tick()
        now = 13_400L
        cat.tick()
        assertEquals(PixelCatPose.WALKING, cat.pose)
        assertEquals(0.88f, cat.progressPosition)
    }

    @Test
    fun interruptedProgressWalkKeepsTheCatAtItsRenderedPosition() {
        var now = 0L
        val cat = PixelCatController(clockMs = { now }, positionRoll = { 0f })
        cat.onPlayerVisibilityChanged(true)
        now = 2_800L
        cat.tick()
        assertEquals(PixelCatPose.WALKING, cat.pose)

        cat.freezeProgressPosition(0.37f)
        now += 2_600L
        cat.tick()
        assertEquals(0.37f, cat.progressPosition)
        assertNotEquals(PixelCatPose.WALKING, cat.pose)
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

        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun nighttimeModeUsesTheDedicatedSleepyPose() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.setNightMode(true)

        assertEquals(PixelCatPose.MIDNIGHT, cat.pose)
        assertEquals("The stars are out. Shhh…", cat.speechText)
    }

    @Test
    fun everyDistinctAtlasCellHasAPoseMapping() {
        val mappedCells = PixelCatPose.values().map { it.column to it.row }.distinct()
        assertEquals(16, mappedCells.size)
    }
}
