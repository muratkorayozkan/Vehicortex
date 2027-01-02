package com.vehicortex.assistant

import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Dormant CPU-only adapter for a future trusted, validated model.
 * Proposed model contract: float32 [1,16000] normalized PCM -> float32 [1,1]
 * keyword probability. Threshold/calibration and streaming validation are future work.
 * Only construct on a worker, with a verified model; never load arbitrary user ZIPs.
 */
internal class TfliteWakeWordEngine(model: ByteBuffer, private val threshold: Float) : WakeWordEngine {
    private val interpreter: Interpreter
    private val modelBuffer: ByteBuffer
    private val input = Array(1) { FloatArray(WakeWordEngine.WINDOW_SAMPLES) }
    private val output = Array(1) { FloatArray(1) }
    private var closed = false

    init {
        require(WakeWordPolicy.validThreshold(threshold))
        require(model.isDirect && model.order() == ByteOrder.nativeOrder() && model.position() == 0)
        modelBuffer = model
        val candidate = Interpreter(modelBuffer, Interpreter.Options().setNumThreads(1))
        try {
            require(candidate.inputTensorCount == 1 && candidate.outputTensorCount == 1)
            val source = candidate.getInputTensor(0)
            val target = candidate.getOutputTensor(0)
            require(source.dataType() == DataType.FLOAT32 && source.shape().contentEquals(intArrayOf(1, WakeWordEngine.WINDOW_SAMPLES)))
            require(target.dataType() == DataType.FLOAT32 && target.shape().contentEquals(intArrayOf(1, 1)))
        } catch (failure: Exception) {
            candidate.close()
            throw failure
        }
        interpreter = candidate
    }

    override val ready: Boolean
        @Synchronized get() = !closed

    @Synchronized override fun detects(samples: ShortArray): Boolean {
        if (closed || samples.size != WakeWordEngine.WINDOW_SAMPLES) return false
        try {
            for (i in samples.indices) input[0][i] = WakeWordPolicy.normalize(samples[i])
            output[0][0] = Float.NaN
            interpreter.run(input, output)
            val score = output[0][0]
            return WakeWordPolicy.accepts(score,threshold)
        } finally {
            input[0].fill(0f)
            output[0].fill(0f)
        }
    }

    @Synchronized override fun close() {
        if (!closed) {
            closed = true
            interpreter.close()
        }
    }
}
