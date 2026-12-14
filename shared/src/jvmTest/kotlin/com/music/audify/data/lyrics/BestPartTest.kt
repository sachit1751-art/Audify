package com.music.audify.data.lyrics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BestPartTest {
    private val segmentMs = 2_000L

    private fun curve(hot: IntRange, base: Float = 0.3f) = BestPartHeatmap(
        segmentMs,
        List(100) { index -> when { index == 0 -> 1f; index in hot -> 0.9f; else -> base } },
    )

    @Test fun sustainedReplayPeakWinsOverOpening() {
        assertEquals(80_000L, BestPart.peakMs(curve(40..48), 200_000L))
    }

    @Test fun openingOnlyIsIgnored() {
        assertNull(BestPart.peakMs(BestPartHeatmap(segmentMs, List(100) { if (it == 0) 1f else 0.3f }), 200_000L))
    }

    @Test fun flatCurveHasNoBestPart() {
        assertNull(BestPart.peakMs(BestPartHeatmap(segmentMs, List(100) { 0.5f + (it % 3) * 0.01f }), 200_000L))
    }

    @Test fun isolatedSpikeDoesNotBeatSustainedChorus() {
        val values = List(100) { index -> when { index == 0 || index == 60 -> 1f; index in 30..37 -> 0.8f; else -> 0.2f } }
        assertTrue(BestPart.peakMs(BestPartHeatmap(segmentMs, values), 200_000L)!! / segmentMs in 29..31)
    }

    @Test fun ignoresOutroPeak() {
        assertNull(BestPart.peakMs(curve(90..99), 200_000L))
    }

    @Test fun repeatedTimedLyricsFindFirstChorus() {
        val lines = listOf(
            LyricLine(2_000, "Intro line here"),
            LyricLine(10_000, "First verse goes"), LyricLine(14_000, "Another verse line"),
            LyricLine(30_000, "This is the chorus"), LyricLine(34_000, "Sing it all together"),
            LyricLine(50_000, "Second verse now"),
            LyricLine(70_000, "This is the chorus"), LyricLine(74_000, "Sing it all together"),
            LyricLine(100_000, "This is the chorus"), LyricLine(104_000, "Sing it all together"),
        )
        assertEquals(30_000L, BestPart.chorusMs(lines, 200_000L))
    }

    @Test fun uniqueLyricsDoNotInventChorus() {
        val lines = (1..8).map { LyricLine(it * 10_000L, "Unique lyric line $it") }
        assertNull(BestPart.chorusMs(lines, 200_000L))
    }

    @Test fun snapsToLyricAndBar() {
        assertEquals(41_750L, BestPart.snap(43_000L, listOf(20_000L, 42_000L, 50_000L)))
        assertEquals(42_500L, BestPart.snap(43_000L, emptyList(), bpm = 120.0, firstBeatMs = 500L, beatConfidence = 0.9))
        assertEquals(42_000L, BestPart.snap(43_000L, emptyList()))
    }

    @Test fun neverSnapsAnEarlyPeakBackToTheOpeningLine() {
        // A chorus detected around 5 s must not snap to the 0 s lyric and
        // restart playback from the beginning.
        assertEquals(4_000L, BestPart.snap(5_000L, listOf(0L, 1_000L)))
    }

    @Test fun parsesAndRoundTripsYouTubeHeatMarkers() {
        val markers = (0 until 100).joinToString(",") { index ->
            """{"startMillis":"${index * 3600}","durationMillis":"3600","intensityScoreNormalized":${if (index == 50) 1 else 0.25}}"""
        }
        val response = Json.parseToJsonElement(
            """{"frameworkUpdates":{"entityBatchUpdate":{"mutations":[{"payload":{"macroMarkersListEntity":{"markersList":{"markerType":"MARKER_TYPE_HEATMAP","markers":[$markers]}}}}]}}}""",
        ).jsonObject
        val heat = BestPart.parse(response)!!
        assertEquals(3_600L, heat.segmentMs)
        assertEquals(100, heat.intensity.size)
        assertEquals(1f, heat.intensity[50], 0f)
        assertEquals(heat.intensity, BestPartHeatmap.decode(heat.segmentMs, heat.encode())!!.intensity)
    }

    @Test fun rejectsShortTracks() {
        assertNull(BestPart.peakMs(curve(40..48), 50_000L))
        assertNull(BestPart.chorusMs(listOf(LyricLine(10_000, "chorus"), LyricLine(20_000, "chorus")), 50_000L))
    }
}
