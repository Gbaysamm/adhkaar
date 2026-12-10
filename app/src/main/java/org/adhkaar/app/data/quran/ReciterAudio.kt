package org.adhkaar.app.data.quran

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteOrder

/**
 * Al-Husary's recitation, an ayah at a time, for hearing an ayah before reciting it and as the
 * reference its lengths are checked against. Nothing is bundled with the app: each ayah (about
 * 40–80 KB) is fetched when first wanted and kept in the cache, the oldest let go past [CAP].
 */
object ReciterAudio {
    /** Al-Husary, murattal, from everyayah.com (the same recording quran.com times word by word). */
    private val SOURCES = listOf("https://everyayah.com/data/Husary_64kbps/", "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/")
    private const val CAP = 30L * 1024 * 1024

    private fun name(surah: Int, ayah: Int) = "%03d%03d.mp3".format(surah, ayah)

    private fun dir(context: Context) = File(context.cacheDir, "recite").apply { mkdirs() }

    /** The ayah's file if it is already on the phone. */
    fun cached(context: Context, surah: Int, ayah: Int): File? = File(dir(context), name(surah, ayah)).takeIf { it.length() > 0 }

    /** The ayah's file, fetched if need be; null offline or on failure. */
    suspend fun file(context: Context, surah: Int, ayah: Int): File? = withContext(Dispatchers.IO) {
        cached(context, surah, ayah)?.let { it.setLastModified(System.currentTimeMillis()); return@withContext it }
        val target = File(dir(context), name(surah, ayah))
        for (base in SOURCES) {
            val got = runCatching {
                val c = URL(base + name(surah, ayah)).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000; c.readTimeout = 20_000
                try {
                    if (c.responseCode != 200) return@runCatching false
                    val tmp = File(target.path + ".part")
                    c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    tmp.length() > 0 && tmp.renameTo(target)
                } finally { c.disconnect() }
            }.getOrDefault(false)
            if (got) { trim(context); return@withContext target }
        }
        null
    }

    private fun trim(context: Context) {
        val files = dir(context).listFiles()?.filter { it.isFile && it.extension == "mp3" }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) { if (total <= CAP) break; total -= f.length(); f.delete() }
    }

    /** The file's sound as 16 kHz mono samples, or null if it can't be read. */
    suspend fun pcm(file: File): FloatArray? = withContext(Dispatchers.Default) { runCatching { decode(file) }.getOrNull() }

    private fun decode(file: File): FloatArray {
        val ex = MediaExtractor()
        ex.setDataSource(file.path)
        val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        ex.selectTrack(track)
        val format = ex.getTrackFormat(track)
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()
        val out = ArrayList<Float>(rate * 10)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        try {
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputDone = true }
                        else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    o >= 0 -> {
                        val shorts = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frames = shorts.remaining() / channels
                        for (f in 0 until frames) {
                            var s = 0f
                            for (c in 0 until channels) s += shorts.get(f * channels + c)
                            out.add(s / channels / 32768f)
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
        } finally {
            codec.stop(); codec.release(); ex.release()
        }
        return resample(out.toFloatArray(), rate, Sound.RATE)
    }

    /** Linear resampling, enough for the shape of speech. */
    internal fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to || x.isEmpty()) return x
        // a running average first when going down, so the high notes don't fold into the low
        val w = (from / to).coerceAtLeast(1)
        if (w > 1) {
            val y = FloatArray(x.size)
            var sum = 0f
            for (i in x.indices) { sum += x[i]; if (i >= w) sum -= x[i - w]; y[i] = sum / minOf(i + 1, w) }
            return resampleRaw(y, from, to)
        }
        return resampleRaw(x, from, to)
    }

    private fun resampleRaw(x: FloatArray, from: Int, to: Int): FloatArray {
        val n = (x.size.toLong() * to / from).toInt()
        return FloatArray(n) { i ->
            val p = i.toDouble() * from / to
            val k = p.toInt().coerceAtMost(x.size - 1)
            val f = (p - k).toFloat()
            x[k] * (1 - f) + x[(k + 1).coerceAtMost(x.size - 1)] * f
        }
    }
}
