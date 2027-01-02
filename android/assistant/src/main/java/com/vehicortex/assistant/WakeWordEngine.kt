package com.vehicortex.assistant

/** Independent PCM keyword classifier. No Vosk, microphone, or activation side effects. */
interface WakeWordEngine : AutoCloseable {
    val ready: Boolean
    fun detects(samples: ShortArray): Boolean
    override fun close()

    companion object {
        const val SAMPLE_RATE = 16000
        const val WINDOW_SAMPLES = 16000

        /** No trained/validated model is distributed in 0.14.0. */
        @JvmStatic fun unavailable(): WakeWordEngine = object : WakeWordEngine {
            override val ready = false
            override fun detects(samples: ShortArray) = false
            override fun close() {}
        }
    }
}

/** Scalar rules independent of TensorFlow/native libraries for host unit tests. */
internal object WakeWordPolicy {
    fun validThreshold(value: Float) = value.isFinite() && value > 0f && value <= 1f
    fun accepts(score: Float, threshold: Float) =
        validThreshold(threshold) && score.isFinite() && score in 0f..1f && score >= threshold

    fun normalize(sample: Short): Float = sample / 32768f
}
