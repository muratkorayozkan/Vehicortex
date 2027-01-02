package com.vehicortex.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import kotlin.math.sqrt

/** One audio worker, no service, network or audio persistence. All callbacks on the main thread. */
class CortexAudio(context: Context, private val listener: Listener) {
    enum class Mode { PANEL, WAKE }
    enum class State { IDLE, STARTING, LISTENING, WAKE_READY, ERROR, FINISHED }
    interface Listener {
        fun onCortexState(state: State)
        fun onCortexLevel(level: Float)
        fun onCortexWake()
        fun onCortexReleased()
        fun onCortexTranscript(text: String)
    }
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var generation = 0L
    private var worker: Thread? = null
    private var requested: Mode? = null
    private val meterPending = java.util.concurrent.atomic.AtomicBoolean()
    @Volatile private var recorder: AudioRecord? = null

    fun busy(): Boolean = worker != null
    fun mode(): Mode? = requested

    /** Main thread only; repeated requests are idempotent and never overlap recorders. */
    fun request(mode: Mode?) {
        if (requested == mode) return
        requested = mode
        generation++
        try { recorder?.stop() } catch (_: RuntimeException) {}
        if (worker == null) launch()
    }

    private fun launch() {
        val mode = requested ?: return
        val id = generation
        listener.onCortexState(State.STARTING)
        worker = Thread({ runCapture(id,mode) }, "cortex-audio").also { it.start() }
    }

    private fun post(id: Long, action: () -> Unit) {
        main.post { if (id == generation) action() }
    }

    @SuppressLint("MissingPermission")
    private fun runCapture(id: Long, mode: Mode) {
        var model: Model? = null
        var recognition: Recognizer? = null
        var audio: AudioRecord? = null
        var wake = false
        var failed = false
        try {
            if (mode == Mode.WAKE || CortexModel.ready(app)) {
                check(CortexModel.ready(app))
                model = Model(CortexModel.directory(app).absolutePath)
                recognition = Recognizer(model,16000f)
            }
            if (id != generation) return
            val size = AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
            check(size > 0)
            val input = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,
                AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(size,4096))
            audio = input
            recorder = input
            check(input.state == AudioRecord.STATE_INITIALIZED && id == generation)
            input.startRecording()
            check(input.recordingState == AudioRecord.RECORDSTATE_RECORDING)
            post(id) { listener.onCortexState(if (mode == Mode.PANEL) State.LISTENING else State.WAKE_READY) }
            val samples = ShortArray(1024)
            val deadline = SystemClock.elapsedRealtime() + 15000
            var stable = ""
            var previous = ""
            var lastTranscript = 0L
            fun publish(partial: String) {
                val text = CortexPolicy.transcript(stable, partial)
                if (text != previous) {
                    previous = text
                    post(id) { listener.onCortexTranscript(text) }
                }
            }
            while (id == generation && (mode != Mode.PANEL || SystemClock.elapsedRealtime() < deadline)) {
                val n = input.read(samples,0,samples.size)
                if (id != generation) break
                check(n > 0)
                if (mode == Mode.PANEL) {
                    var sum = 0.0
                    for (i in 0 until n) { val x = samples[i] / 32768.0; sum += x*x }
                    val level = (sqrt(sum/n)*5).coerceIn(0.0,1.0).toFloat()
                    if (meterPending.compareAndSet(false,true)) main.post {
                        meterPending.set(false)
                        if (id == generation) listener.onCortexLevel(level)
                    }
                    recognition?.let { recognizer ->
                        if (recognizer.acceptWaveForm(samples,n)) {
                            stable = CortexPolicy.transcript(stable, JSONObject(recognizer.result).optString("text"))
                            publish("")
                        } else if (SystemClock.elapsedRealtime()-lastTranscript >= 250) {
                            lastTranscript = SystemClock.elapsedRealtime()
                            publish(JSONObject(recognizer.partialResult).optString("partial"))
                        }
                    }
                } else if (recognition?.acceptWaveForm(samples,n) == true) {
                    val result = JSONObject(requireNotNull(recognition).result).optString("text")
                    if (CortexPolicy.wakePhrase(result)) { wake = true; break }
                }
            }
            if (id == generation && mode == Mode.PANEL) recognition?.let {
                stable = CortexPolicy.transcript(stable, JSONObject(it.finalResult).optString("text"))
                publish("")
            }
            samples.fill(0)
        } catch (_: Exception) {
            failed = true
        } catch (_: LinkageError) {
            failed = true
        } finally {
            try { audio?.stop() } catch (_: RuntimeException) {}
            try { audio?.release() } catch (_: RuntimeException) {}
            recorder = null
            try { recognition?.close() } catch (_: Exception) {}
            try { model?.close() } catch (_: Exception) {}
            main.post {
                worker = null
                if (id == generation) {
                    requested = null
                    listener.onCortexLevel(0f)
                    if (wake) listener.onCortexWake()
                    else listener.onCortexState(if (failed) State.ERROR else State.FINISHED)
                } else if (requested != null) launch()
                listener.onCortexReleased()
            }
        }
    }
}
