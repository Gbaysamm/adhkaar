package org.adhkaar.app.ui.quran

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import org.adhkaar.app.R

/**
 * Listening to a recitation with the phone's own speech recognition, in Arabic: nothing is
 * downloaded by the app, and nothing is kept. On the phone itself when it can (Android 12+ with
 * Arabic on the device); otherwise the phone's usual recogniser, which may send the audio to its
 * provider to be understood.
 *
 * What is heard gathers in [heard] as it comes. The recogniser stops at a pause; while [active]
 * it starts again, so an ayah can be recited at its own pace, until [stop] or [done] says enough.
 *
 * With [keepSound] (Android 13+), the app takes the microphone itself and hands the same sound to
 * the recogniser, keeping it in [recording] once listening ends, for the lengths to be checked.
 * It stays in memory only, and is let go with the next start or [release].
 */
class Listening(private val context: Context) {
    var heard by mutableStateOf("")
        internal set
    var active by mutableStateOf(false)
        private set
    /** A string resource saying why listening can't go on, or null. */
    var problem by mutableStateOf<Int?>(null)
        private set

    /** Asked after each stretch heard: true when everything wanted was heard, so listening ends. */
    var done: () -> Boolean = { false }

    /** Keep the sound of the recitation (when the phone allows it). */
    var keepSound = false
    /** The recitation's sound (16 kHz) once listening has ended, when it was kept. */
    var recording by mutableStateOf<FloatArray?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var recorder: AudioRecord? = null
    private var reader: Thread? = null
    @Volatile private var pipe: ParcelFileDescriptor.AutoCloseOutputStream? = null
    private val captured = java.io.ByteArrayOutputStream()
    private var sourceRefused = false
    private var onDevice = false
    private var settled = ""

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        problem = null
        heard = ""
        settled = ""
        recording = null
        active = true
        sourceRefused = false
        if (keepSound && Build.VERSION.SDK_INT >= 33) startRecorder()
        onDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        listen()
    }

    fun stop() {
        active = false
        recognizer?.stopListening()
        stopRecorder()
    }

    fun release() {
        active = false
        recognizer?.destroy()
        recognizer = null
        stopRecorder(keep = false)
    }

    @SuppressLint("MissingPermission") // asked for before listening starts
    private fun startRecorder() {
        val min = AudioRecord.getMinBufferSize(16_000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16_000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400))
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return
        synchronized(captured) { captured.reset() }
        recorder = r
        r.startRecording()
        reader = Thread {
            val buf = ByteArray(3200) // 100 ms
            while (recorder === r) {
                val n = r.read(buf, 0, buf.size)
                if (n <= 0) continue
                synchronized(captured) { if (captured.size() < 16_000 * 2 * 600) captured.write(buf, 0, n) } // up to ten minutes
                pipe?.let { out -> runCatching { out.write(buf, 0, n) }.onFailure { pipe = null } }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun stopRecorder(keep: Boolean = true) {
        val r = recorder ?: return
        recorder = null
        runCatching { r.stop() }
        r.release()
        runCatching { pipe?.close() }
        pipe = null
        reader = null
        val bytes = synchronized(captured) { captured.toByteArray().also { captured.reset() } }
        if (keep && !sourceRefused && bytes.size > 16_000) {
            val shorts = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            recording = FloatArray(shorts.remaining()) { shorts.get(it) / 32768f }
        }
    }

    private fun listen() {
        recognizer?.destroy()
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partial: Bundle?) {
                val text = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                heard = (settled + " " + text).trim()
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                settled = (settled + " " + text).trim()
                heard = settled
                again()
            }

            override fun onError(error: Int) {
                // Some recognisers can't take a sound handed to them: listen without it.
                if (recorder != null && settled.isEmpty() && error in listOf(SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_AUDIO, 5, 11) && withoutSource()) return
                when (error) {
                    // A pause, or nothing understood: carry on listening.
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> again()
                    // Arabic isn't on the device: the phone's usual recogniser instead.
                    12, 13 -> if (onDevice) {
                        onDevice = false
                        if (active) listen()
                    } else fail(R.string.hifz_listen_no_arabic)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail(R.string.hifz_listen_no_mic)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> fail(R.string.hifz_listen_offline)
                    SpeechRecognizer.ERROR_CLIENT -> if (active) again() else Unit
                    else -> fail(R.string.hifz_listen_failed)
                }
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_500L)
        // Our own microphone, shared with the recogniser through a pipe.
        var readSide: ParcelFileDescriptor? = null
        if (recorder != null && Build.VERSION.SDK_INT >= 33) {
            val (read, write) = ParcelFileDescriptor.createPipe()
            readSide = read
            runCatching { pipe?.close() }
            pipe = ParcelFileDescriptor.AutoCloseOutputStream(write)
            intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16_000)
        }
        r.startListening(intent)
        runCatching { readSide?.close() }
    }

    /** The recogniser wouldn't take our sound: let it have the microphone, and go without the lengths. */
    private fun withoutSource(): Boolean {
        if (recorder == null) return false
        sourceRefused = true
        stopRecorder(keep = false)
        if (active) listen()
        return true
    }

    private fun again() {
        if (active && !done()) listen() else { active = false; stopRecorder() }
    }

    private fun fail(message: Int) {
        problem = message
        active = false
        stopRecorder(keep = false)
    }
}

@Composable
fun rememberListening(): Listening {
    val context = LocalContext.current
    val listening = remember { Listening(context.applicationContext).also { l -> HifzPreview.heard?.let { l.heard = it } } }
    DisposableEffect(Unit) { onDispose { listening.release() } }
    return listening
}
