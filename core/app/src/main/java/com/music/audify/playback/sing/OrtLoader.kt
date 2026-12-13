package com.music.audify.playback.sing

import ai.onnxruntime.OrtEnvironment
import android.util.Log

/** Uses AUDIFY's existing ONNX Runtime Android dependency; no second native runtime is downloaded. */
object OrtLoader {
    @Volatile private var environment: OrtEnvironment? = null

    @Synchronized
    fun environment(): OrtEnvironment {
        environment?.let { return it }
        return try {
            OrtEnvironment.getEnvironment().also {
                runCatching { it.setTelemetry(false) }
                    .onFailure { error -> Log.w(TAG, "Could not disable ONNX telemetry", error) }
                environment = it
            }
        } catch (error: Throwable) {
            Log.w(TAG, "ONNX Runtime failed to start", error)
            throw IllegalStateException("The AI vocal-separation engine could not start", error)
        }
    }

    private const val TAG = "AudifySing"
}
