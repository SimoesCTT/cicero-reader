package com.simoesctt.cicero

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Cicero's real on-device voice engine.
 *
 * The 53 narrator voices are synthesised on the phone by the Cicero voice
 * model (sherpa-onnx runtime, ONNX int8). Each picker entry maps to a
 * distinct speaker id in the model, so every voice genuinely sounds
 * different. The phone's system text-to-speech voice is never used.
 *
 * The voice pack (about 132 MB) downloads once on first use, is verified
 * by SHA-256, and then narration works fully offline.
 */
object CiceroEngine {
    const val PACK_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/" +
            "kokoro-int8-multi-lang-v1_0.tar.bz2"
    const val PACK_SHA256 =
        "72c347230107ef8a31098ec4d468a605244beef5f1ed00db97efa13518800653"
    const val PACK_MB = 132

    private var tts: OfflineTts? = null
    @Volatile private var track: AudioTrack? = null
    @Volatile var stopRequested = false

    fun modelDir(context: Context): File = File(context.filesDir, "cicero-voice")

    fun isInstalled(context: Context): Boolean {
        val dir = modelDir(context)
        return File(dir, "model.int8.onnx").length() > 10_000_000 &&
            File(dir, "voices.bin").exists() &&
            File(dir, "tokens.txt").exists() &&
            File(dir, "espeak-ng-data").isDirectory
    }

    /** Download + verify + unpack the voice pack. Blocking; call off UI thread. */
    fun download(context: Context, onProgress: (Int) -> Unit) {
        val dir = modelDir(context).apply { mkdirs() }
        val archive = File(dir, "pack.tar.bz2")
        val conn = URL(PACK_URL).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 30_000
        conn.readTimeout = 60_000
        conn.connect()
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("Voice pack download failed (HTTP ${conn.responseCode}).")
        }
        val total = conn.contentLengthLong
        val digest = MessageDigest.getInstance("SHA-256")
        conn.inputStream.use { input ->
            FileOutputStream(archive).use { out ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    digest.update(buf, 0, n)
                    done += n
                    if (total > 0) onProgress((done * 100 / total).toInt())
                }
            }
        }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        if (sha != PACK_SHA256) {
            archive.delete()
            throw IllegalStateException("Voice pack checksum mismatch. Please try again.")
        }
        // Unpack, stripping the top-level folder, guarding against zip-slip.
        TarArchiveInputStream(
            BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))
        ).use { tar ->
            var entry = tar.nextEntry
            while (entry != null) {
                val rel = entry.name.substringAfter('/', "")
                if (rel.isNotEmpty()) {
                    val target = File(dir, rel)
                    val canon = target.canonicalPath
                    if (!canon.startsWith(dir.canonicalPath)) {
                        throw IllegalStateException("Bad path in voice pack.")
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { tar.copyTo(it) }
                    }
                }
                entry = tar.nextEntry
            }
        }
        archive.delete()
        if (!isInstalled(context)) {
            throw IllegalStateException("Voice pack did not unpack correctly.")
        }
    }

    @Synchronized
    private fun engine(context: Context): OfflineTts {
        tts?.let { return it }
        val dir = modelDir(context)
        val lexicon = listOf("lexicon-us-en.txt", "lexicon-gb-en.txt", "lexicon-zh.txt")
            .map { File(dir, it).absolutePath }.joinToString(",")
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = File(dir, "model.int8.onnx").absolutePath,
                    voices = File(dir, "voices.bin").absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath,
                    dataDir = File(dir, "espeak-ng-data").absolutePath,
                    lexicon = lexicon,
                    lang = "en",
                    dictDir = File(dir, "dict").absolutePath
                ),
                numThreads = 4,
                debug = false,
                provider = "cpu"
            ),
            maxNumSentences = 1
        )
        val created = OfflineTts(config = config)
        if (created.numSpeakers() < 53) {
            throw IllegalStateException(
                "Voice model loaded with only ${created.numSpeakers()} speakers."
            )
        }
        tts = created
        return created
    }

    /**
     * Synthesise [text] in the voice at [pickerIndex] (0 = The Orator).
     * Returns samples + sample rate. Blocking; call off UI thread.
     */
    fun synthesize(
        context: Context, text: String, pickerIndex: Int, speed: Float
    ): Pair<FloatArray, Int> {
        val sid = Voices.sidAt(pickerIndex)
        val effectiveSpeed =
            if (pickerIndex <= 0) speed * Voices.ORATOR_SPEED else speed
        val audio = engine(context).generate(text, sid, effectiveSpeed)
        var samples = audio.samples
        if (pickerIndex <= 0) {
            // The Orator: deepen the already-deep male base voice.
            samples = pitchShift(samples, Voices.ORATOR_PITCH)
        }
        return samples to audio.sampleRate
    }

    /** Simple resampling pitch shift (factor < 1 lowers pitch and lengthens). */
    fun pitchShift(samples: FloatArray, factor: Float): FloatArray {
        if (factor == 1.0f || samples.isEmpty()) return samples
        val outLen = (samples.size / factor).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * factor
            val idx = pos.toInt().coerceAtMost(samples.size - 1)
            val frac = pos - idx
            val next = if (idx + 1 < samples.size) samples[idx + 1] else samples[idx]
            out[i] = samples[idx] * (1 - frac) + next * frac
        }
        return out
    }

    /** Play samples to completion (or until [stop]). Blocking. */
    fun play(samples: FloatArray, sampleRate: Int) {
        stopRequested = false
        val pcm = ShortArray(samples.size) {
            (samples[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track = audioTrack
        try {
            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.play()
            val durationMs = pcm.size * 1000L / sampleRate
            var waited = 0L
            while (!stopRequested && waited < durationMs + 250) {
                Thread.sleep(50)
                waited += 50
            }
        } finally {
            try { audioTrack.stop() } catch (_: Exception) { }
            audioTrack.release()
            if (track === audioTrack) track = null
        }
    }

    fun stop() {
        stopRequested = true
        try { track?.pause(); track?.flush() } catch (_: Exception) { }
    }

    /** Write 16-bit mono WAV. */
    fun writeWav(file: File, samples: FloatArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        FileOutputStream(file).use { out ->
            fun writeIntLE(v: Int) {
                out.write(v and 0xff); out.write(v shr 8 and 0xff)
                out.write(v shr 16 and 0xff); out.write(v shr 24 and 0xff)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xff); out.write(v shr 8 and 0xff)
            }
            out.write("RIFF".toByteArray()); writeIntLE(36 + dataSize)
            out.write("WAVE".toByteArray()); out.write("fmt ".toByteArray())
            writeIntLE(16); writeShortLE(1); writeShortLE(1)
            writeIntLE(sampleRate); writeIntLE(sampleRate * 2)
            writeShortLE(2); writeShortLE(16)
            out.write("data".toByteArray()); writeIntLE(dataSize)
            val buf = ByteArray(8192)
            var pos = 0
            for (s in samples) {
                val v = (s.coerceIn(-1f, 1f) * 32767f).toInt()
                buf[pos++] = (v and 0xff).toByte()
                buf[pos++] = (v shr 8 and 0xff).toByte()
                if (pos == buf.size) { out.write(buf); pos = 0 }
            }
            if (pos > 0) out.write(buf, 0, pos)
        }
    }
}
