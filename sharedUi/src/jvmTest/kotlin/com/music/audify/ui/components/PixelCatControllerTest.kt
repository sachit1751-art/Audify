package com.music.audify.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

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
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        cat.onPlayerVisibilityChanged(false)
        assertEquals(PixelCatPose.HOP, cat.pose)
        now += 550L
        cat.tick()
        assertEquals(PixelCatPose.LISTEN, cat.pose)
    }

    @Test
    fun openingPausedPlayerKeepsNekoAwakeUntilThePlayerIdleTimerExpires() {
        var now = 0L
        val cat = PixelCatController { now }

        now = 90_000L
        cat.onPlayerVisibilityChanged(true)
        now += 850L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 14_149L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)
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
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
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
    fun everyPetShowsANewDialogueAndKeepsItVisibleLongEnoughToRead() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onPet()
        val firstMessage = cat.speechText
        assertTrue(!firstMessage.isNullOrBlank())

        now += 500L
        cat.onPet()
        val secondMessage = cat.speechText
        assertTrue(!secondMessage.isNullOrBlank())
        assertNotEquals(firstMessage, secondMessage)

        now += 2_399L
        cat.tick()
        assertEquals(secondMessage, cat.speechText)
        now += 1L
        cat.tick()
        assertEquals(null, cat.speechText)
    }

    @Test
    fun repeatedDoubleTapsRotateDanceDialogue() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })

        cat.onDoublePet()
        val firstMessage = cat.speechText
        now += 500L
        cat.onDoublePet()

        assertNotEquals(firstMessage, cat.speechText)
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
    fun playerCompanionStartsAtTheMeasuredProgressBarRestPosition() {
        var now = 0L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 99 })
        cat.setProgressRestPosition(0.5f, 0.76f)
        cat.onPlayerVisibilityChanged(true)

        now = 850L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
        assertEquals(0.5f, cat.playerPositionX)
        assertEquals(0.76f, cat.playerPositionY)
    }

    @Test
    fun playbackDoesNotMakeNekoMoveAndTheFullPlayerIdleTimerStillRuns() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)
        cat.onPlayerVisibilityChanged(true)

        now += 650L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 14_349L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)
    }

    @Test
    fun playerPageTouchMovesNekoInBothAxesAndResetsTheFifteenSecondNapTimer() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)
        cat.setProgressRestPosition(0.5f, 0.78f)
        cat.onPlayerVisibilityChanged(true)
        now += 650L
        cat.tick()

        cat.onPlayerTouchStarted()
        cat.onPlayerTap(0.82f, 0.22f)
        assertEquals(0.82f, cat.playerPositionX)
        assertEquals(0.22f, cat.playerPositionY)
        assertEquals(PixelCatPose.WALKING, cat.pose)
        assertEquals(true, cat.isWalkingToTouchTarget)
        cat.onPlayerWalkArrived()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 30_000L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
        cat.onPlayerTouchEnded()

        now += 14_999L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.WALKING, cat.pose)
        assertEquals(0.5f, cat.playerPositionX)
        assertEquals(0.78f, cat.playerPositionY)
        assertEquals(true, cat.isReturningToProgress)

        cat.onProgressRestReached()
        assertEquals(PixelCatPose.YAWN, cat.pose)
        assertEquals(false, cat.isReturningToProgress)

        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)
    }

    @Test
    fun touchingANappingPlayerCompanionWakesItAndRestartsTheIdleTimer() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)
        cat.onPlayerVisibilityChanged(true)

        now += 15_000L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)
        now += 1_400L
        cat.tick()
        assertEquals(PixelCatPose.SLEEP, cat.pose)

        cat.onPlayerTouchStarted()
        cat.onPlayerTap(0.24f, 0.62f)
        assertEquals(PixelCatPose.WALKING, cat.pose)
        assertEquals(0.24f, cat.playerPositionX)
        assertEquals(0.62f, cat.playerPositionY)
        assertEquals(true, cat.isWalkingToTouchTarget)
        cat.onPlayerTouchEnded()
        cat.onPlayerWalkArrived()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 14_999L
        cat.tick()
        assertNotEquals(PixelCatPose.SLEEP, cat.pose)
        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.WALKING, cat.pose)
    }

    @Test
    fun playbackChangesKeepTheirPopupMessagesWithoutMovingNekoOrResettingTheTimer() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlayerVisibilityChanged(true)
        now += 650L
        cat.tick()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        cat.onPlaybackChanged(true)
        assertEquals("Let's listen.", cat.speechText)
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
        cat.onTrackChanged("Midnight City")
        assertEquals("What's this one? Midnight City", cat.speechText)

        now += 14_350L
        cat.onPlaybackChanged(false)
        assertEquals("Taking a little break.", cat.speechText)
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)

        now += 1L
        cat.tick()
        assertEquals(PixelCatPose.YAWN, cat.pose)
    }

    @Test
    fun playerPressAndHoldDragMovesNekoDirectlyButATapCreatesAWalkingTarget() {
        var now = 1L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 })
        cat.onPlaybackChanged(true)
        cat.onPlayerVisibilityChanged(true)
        now += 650L
        cat.tick()

        cat.onPlayerTouchStarted()
        cat.onPlayerTap(0.8f, 0.2f)
        assertEquals(true, cat.isWalkingToTouchTarget)
        cat.onPlayerWalkArrived()
        cat.onPlayerTouchEnded()

        now += 500L
        cat.onPlayerTouchStarted()
        cat.onPlayerDrag(0.3f, 0.7f)
        assertEquals(0.3f, cat.playerPositionX)
        assertEquals(0.7f, cat.playerPositionY)
        assertEquals(false, cat.isWalkingToTouchTarget)
        assertEquals(PixelCatPose.WALKING, cat.pose)
        cat.onPlayerTouchEnded()
        assertEquals(PixelCatPose.SIT_PROGRESS, cat.pose)
    }

    @Test
    fun mainPageShowsOneOfThirtyRandomIdleChatMessagesWithoutChangingTheCatActivityClock() {
        var now = 0L
        val cat = PixelCatController(clockMs = { now }, emoteRoll = { 0 }, chatRoll = { 0 })
        cat.onActivity()
        now += 850L
        cat.tick()

        now = 25_000L
        cat.tick()

        assertEquals(30, PIXEL_CAT_IDLE_CHAT_MESSAGES.size)
        assertEquals(PIXEL_CAT_IDLE_CHAT_MESSAGES.first(), cat.speechText)
        assertEquals(PixelCatPose.IDLE, cat.pose)
    }

    @Test
    fun playerTapTravelsToTheTappedPointButDraggingOnlyStartsWhenTouchBeginsOnNeko() {
        val taps = mutableListOf<Pair<Float, Float>>()
        val drags = mutableListOf<Pair<Float, Float>>()
        var pets = 0
        var touchEnds = 0
        val tapCallback: (Float, Float) -> Unit = { x, y -> taps += x to y }

        PixelCatTouchRelay.updatePlayerBounds(100f, 200f, 1_000f, 800f)
        PixelCatTouchRelay.updateCatBounds(500f, 500f, 548f, 548f)
        PixelCatTouchRelay.register(
            onTap = tapCallback,
            onDrag = { x, y -> drags += x to y },
            onPet = { pets += 1 },
            onDoublePet = { pets += 2 },
            onTouchStarted = {},
            onTouchEnded = { touchEnds += 1 },
        )

        PixelCatTouchRelay.dispatch(PixelCatPointerAction.DOWN, 200f, 400f, 8f)
        assertEquals(0, taps.size)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.UP, 200f, 400f, 8f)
        assertEquals(0.1f to 0.25f, taps.single())
        assertEquals(1, touchEnds)

        PixelCatTouchRelay.dispatch(PixelCatPointerAction.DOWN, 524f, 524f, 8f)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.MOVE, 560f, 560f, 8f)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.UP, 560f, 560f, 8f)
        assertEquals(0.46f to 0.45f, drags.single())
        assertEquals(0, pets)

        PixelCatTouchRelay.dispatch(PixelCatPointerAction.DOWN, 524f, 524f, 8f)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.UP, 524f, 524f, 8f)
        assertEquals(1, pets)
        assertEquals(3, touchEnds)

        PixelCatTouchRelay.unregister(tapCallback)
        PixelCatTouchRelay.clearPlayerBounds()
    }

    @Test
    fun playerCompanionFollowsBackgroundDragsButIgnoresConsumedControls() {
        val taps = mutableListOf<Pair<Float, Float>>()
        val drags = mutableListOf<Pair<Float, Float>>()
        val tapCallback: (Float, Float) -> Unit = { x, y -> taps += x to y }
        PixelCatTouchRelay.updatePlayerBounds(0f, 0f, 1_000f, 800f)
        PixelCatTouchRelay.updateCatBounds(900f, 700f, 948f, 748f)
        PixelCatTouchRelay.register(
            onTap = tapCallback,
            onDrag = { x, y -> drags += x to y },
            onPet = {},
            onDoublePet = {},
            onTouchStarted = {},
            onTouchEnded = {},
        )

        // A control consumes the press, so Neko must not start following it.
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.DOWN, 100f, 100f, 8f, interactionBlocked = true)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.UP, 100f, 100f, 8f, interactionBlocked = true)
        assertTrue(taps.isEmpty())
        assertTrue(drags.isEmpty())

        // An unconsumed background drag is tracked continuously, before release.
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.DOWN, 100f, 100f, 8f)
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.MOVE, 180f, 160f, 8f)
        assertEquals(0.18f to 0.2f, drags.single())
        PixelCatTouchRelay.dispatch(PixelCatPointerAction.UP, 180f, 160f, 8f)
        assertTrue(taps.isEmpty())

        PixelCatTouchRelay.unregister(tapCallback)
        PixelCatTouchRelay.clearPlayerBounds()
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
        val danceMessage = cat.speechText
        assertTrue(!danceMessage.isNullOrBlank())
        cat.onPlaybackChanged(true)

        assertEquals(PixelCatPose.MUSIC_DANCE, cat.pose)
        assertEquals(danceMessage, cat.speechText)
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
    fun mainPageTouchWakesAndLooksTowardFingerWithoutSpeakingUntilAnIdleChatIsDue() {
        var now = 1L
        val cat = PixelCatController(
            clockMs = { now },
            emoteRoll = { 0 },
            chatRoll = { 0 },
        )

        cat.onTouchAt(0.9f)
        assertEquals(PixelCatPose.LOOK_RIGHT, cat.pose)
        assertEquals(null, cat.speechText)

        now += 420L
        cat.tick()
        assertEquals(PixelCatPose.IDLE, cat.pose)
        assertEquals(null, cat.speechText)

        now += 14_579L
        cat.tick()
        assertEquals(null, cat.speechText)

        now += 1L
        cat.tick()
        assertEquals(PIXEL_CAT_IDLE_CHAT_MESSAGES.first(), cat.speechText)
        assertEquals(PixelCatPose.IDLE, cat.pose)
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
