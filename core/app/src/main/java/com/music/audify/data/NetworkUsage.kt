package com.music.audify.data

import android.net.TrafficStats
import android.os.Process

/** Per-UID byte counters from the kernel. These include all Audify processes and interfaces. */
data class NetworkUsageSnapshot(
    val receivedBytes: Long?,
    val sentBytes: Long?,
    val sampledAtMs: Long,
) {
    val isSupported: Boolean get() = receivedBytes != null && sentBytes != null
    val totalBytes: Long?
        get() {
            val received = receivedBytes ?: return null
            val sent = sentBytes ?: return null
            return if (Long.MAX_VALUE - received < sent) Long.MAX_VALUE else received + sent
        }

    companion object {
        fun read(uid: Int = Process.myUid(), nowMs: Long = System.currentTimeMillis()): NetworkUsageSnapshot {
            val received = TrafficStats.getUidRxBytes(uid).takeIf { it >= 0L }
            val sent = TrafficStats.getUidTxBytes(uid).takeIf { it >= 0L }
            return NetworkUsageSnapshot(received, sent, nowMs)
        }
    }
}

internal fun formatNetworkBytes(bytes: Long?, locale: java.util.Locale = java.util.Locale.getDefault()): String {
    if (bytes == null || bytes < 0L) return "—"
    if (bytes < 1_000L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1_000.0 && unit < units.lastIndex) {
        value /= 1_000.0
        unit++
    }
    return String.format(locale, "%.1f %s", value, units[unit])
}
