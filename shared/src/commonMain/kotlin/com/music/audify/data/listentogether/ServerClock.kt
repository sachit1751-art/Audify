package com.music.audify.data.listentogether

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.TimeSource

/**
 * This device's offset from the party server's clock.
 *
 * Everything the party shares is expressed on the server's timeline — a
 * position and the server time it was true at — so a device that cannot
 * translate that timeline into its own cannot be in sync, however fast its
 * connection is. This is the translation.
 *
 * The method is NTP's, cut down to the part that matters over one WebSocket.
 * Each sample is a ping stamped on the way out and a pong carrying the server's
 * own reading:
 *
 * ```
 * offset     = serverMs - (t0 + t1) / 2
 * roundTrip  = t1 - t0
 * ```
 *
 * and the error on that offset is at most half the round trip, because the only
 * thing being assumed is that the two legs took the same time. Which is why the
 * sample with the *smallest* round trip wins rather than the newest or the
 * average: on mobile data a single request delayed behind a radio wake-up is
 * wrong by hundreds of milliseconds, and averaging folds that error in instead
 * of discarding it. A short burst of pings on connect therefore converges
 * faster than a long series would.
 *
 * The local half of every sample is a monotonic reading, not
 * `System.currentTimeMillis`. The wall clock is stepped — by the network
 * operator, by the user setting the time, by a DST change — and any step lands
 * directly in the offset and moves this device's playhead relative to everyone
 * else's. `elapsedRealtime` is monotonic since boot and counts through deep
 * sleep, which is exactly the timeline a playhead should be measured against.
 */
@OptIn(ExperimentalAtomicApi::class)
class ServerClock(
    /**
     * This device's monotonic milliseconds. Injected because the right source differs per platform:
     * Android injects `SystemClock.elapsedRealtime`, which counts through deep sleep. The common
     * default uses Kotlin's monotonic time source for platforms without a more suitable clock.
     */
    private val localNowMs: () -> Long = { MONOTONIC_ORIGIN.elapsedNow().inWholeMilliseconds },
) {

    private data class Sample(val offsetMs: Long, val roundTripMs: Long, val takenAtMs: Long)

    private data class Snapshot(
        val samples: List<Sample> = emptyList(),
        val offsetMs: Long? = null,
        val roundTripMs: Long = 0,
    )

    private val snapshot = AtomicReference(Snapshot())

    val offsetMs: Long? get() = snapshot.load().offsetMs

    val roundTripMs: Long get() = snapshot.load().roundTripMs

    /** True once at least one round trip has completed. */
    val synced: Boolean get() = offsetMs != null

    @OptIn(ExperimentalAtomicApi::class)
    fun record(sentAtLocalMs: Long, serverMs: Long, receivedAtLocalMs: Long) {
        val roundTrip = (receivedAtLocalMs - sentAtLocalMs).coerceAtLeast(0)
        val midpoint = sentAtLocalMs + roundTrip / 2
        val sample = Sample(serverMs - midpoint, roundTrip, receivedAtLocalMs)
        while (true) {
            val previous = snapshot.load()
            val samples = (previous.samples + sample).takeLast(WINDOW)

            // Stale samples are dropped before choosing, or one lucky round trip
            // early in a session would pin the offset for the whole of it — and
            // clocks do drift, on a phone by milliseconds per minute.
            val cutoff = receivedAtLocalMs - SAMPLE_TTL_MS
            val usable = samples.filter { it.takenAtMs >= cutoff }.ifEmpty { samples }
            val best = usable.minBy { it.roundTripMs }
            val next = Snapshot(samples, best.offsetMs, best.roundTripMs)
            if (snapshot.compareAndSet(previous, next)) return
        }
    }

    /** The server's clock, read from here. Null until the first pong lands. */
    fun serverNowMs(): Long? = offsetMs?.let { localNowMs() + it }

    fun reset() {
        snapshot.store(Snapshot())
    }

    /** This device's monotonic reading, for stamping a ping on its way out. */
    fun nowMs(): Long = localNowMs()

    companion object {
        private val MONOTONIC_ORIGIN = TimeSource.Monotonic.markNow()
        private const val WINDOW = 12
        private const val SAMPLE_TTL_MS = 120_000L
    }
}
