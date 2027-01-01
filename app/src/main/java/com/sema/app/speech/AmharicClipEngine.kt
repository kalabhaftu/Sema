package com.sema.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Offline Amharic speech engine that concatenates:
 * - pre-recorded mono 22.05 kHz 16-bit PCM WAV bank/number/template clips (`assets/audio/am/`), and
 * - pre-recorded mono 16 kHz Opus OGG name clips (`assets/audio/am_names/`, decoded on demand
 *   and resampled to 22.05 kHz)
 * directly into a single gapless [AudioTrack] buffer.
 */
class AmharicClipEngine(private val context: Context) : SpeechEngine {

    sealed class AudioSegment {
        data class Wav(val clipId: String) : AudioSegment()
        data class NameOgg(val clipId: String) : AudioSegment()
    }

    private val wavCache = mutableMapOf<String, ShortArray>()
    private val nameCache = LruCache<String, ShortArray>(128)
    private var targetSampleRate: Int = DEFAULT_SAMPLE_RATE

    private val trackLock = Any()

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    @Volatile
    private var ready: Boolean = false

    override suspend fun warmup(): Boolean = withContext(Dispatchers.IO) {
        if (ready) return@withContext true
        try {
            val files = context.assets.list(WAV_ASSET_DIR).orEmpty()
            for (name in files) {
                if (!name.endsWith(".wav", ignoreCase = true)) continue
                val id = name.removeSuffix(".wav")
                loadWavClip(id)
            }
            ready = wavCache.isNotEmpty()
            Log.i(TAG, "Loaded ${wavCache.size} Amharic WAV clips @ $targetSampleRate Hz")
            ready
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load Amharic WAV clips", t)
            false
        }
    }

    override fun isReady(): Boolean = ready

    suspend fun speakClips(
        clipIds: List<String>,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult = speakSegments(
        segments = clipIds.map { AudioSegment.Wav(it) },
        speed = speed,
        volume = volume,
        overrideSilentMode = overrideSilentMode
    )

    suspend fun speakSegments(
        segments: List<AudioSegment>,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        if (segments.isEmpty()) {
            return@withContext SpeechResult(
                success = false,
                errorMessage = "No audio clips to play"
            )
        }

        val arrays = mutableListOf<ShortArray>()
        var totalSamples = 0
        for (seg in segments) {
            val pcm = when (seg) {
                is AudioSegment.Wav -> loadWavClip(seg.clipId)
                is AudioSegment.NameOgg -> loadNameOggClip(seg.clipId)
            }
            if (pcm == null || pcm.isEmpty()) {
                Log.w(TAG, "Missing or unreadable audio segment: $seg")
                continue
            }
            arrays += pcm
            totalSamples += pcm.size
        }

        if (arrays.isEmpty() || totalSamples == 0) {
            return@withContext SpeechResult(
                success = false,
                errorMessage = "Could not load any matching Amharic audio clips"
            )
        }

        val gain = volume.coerceIn(0.05f, 1.5f)
        val merged = ShortArray(totalSamples)
        var offset = 0
        for (pcm in arrays) {
            if (gain == 1.0f) {
                pcm.copyInto(merged, destinationOffset = offset)
            } else {
                for (i in pcm.indices) {
                    merged[offset + i] = (pcm[i] * gain).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
            }
            offset += pcm.size
        }

        val latencyMs = System.currentTimeMillis() - startMs
        Log.i(TAG, "Prepared ${arrays.size} segments ($totalSamples samples) in ${latencyMs} ms")
        playPcmBlocking(
            pcm = merged,
            sampleRate = targetSampleRate,
            speed = speed.coerceIn(0.6f, 1.8f),
            overrideSilentMode = overrideSilentMode
        )
        SpeechResult(success = true, latencyMs = latencyMs)
    }

    override suspend fun speak(
        text: String,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult {
        return speakClips(
            clipIds = listOf("tx_generic"),
            speed = speed,
            volume = volume,
            overrideSilentMode = overrideSilentMode
        )
    }

    private fun loadWavClip(clipId: String): ShortArray? {
        synchronized(wavCache) {
            wavCache[clipId]?.let { return it }
        }
        return runCatching {
            val bytes = context.assets.open("$WAV_ASSET_DIR/$clipId.wav").use { it.readBytes() }
            val parsed = parseWavPcm16(bytes) ?: return null
            targetSampleRate = parsed.sampleRate
            synchronized(wavCache) {
                wavCache[clipId] = parsed.samples
            }
            parsed.samples
        }.onFailure {
            Log.e(TAG, "Error loading WAV clip $clipId", it)
        }.getOrNull()
    }

    private fun loadNameOggClip(clipId: String): ShortArray? {
        synchronized(nameCache) {
            nameCache.get(clipId)?.let { return it }
        }
        val decoded = runCatching {
            decodeOggAssetToPcm16("$NAMES_ASSET_DIR/$clipId.ogg")
        }.onFailure {
            Log.e(TAG, "Error decoding OGG name clip $clipId", it)
        }.getOrNull() ?: return null

        val resampled = if (decoded.sampleRate == targetSampleRate) {
            decoded.samples
        } else {
            resampleLinear(decoded.samples, decoded.sampleRate, targetSampleRate)
        }
        synchronized(nameCache) {
            nameCache.put(clipId, resampled)
        }
        return resampled
    }

    private data class PcmData(val sampleRate: Int, val samples: ShortArray)

    private fun decodeOggAssetToPcm16(assetPath: String): PcmData? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val afd = context.assets.openFd(assetPath)
            afd.use {
                extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            var trackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (trackIndex < 0 || inputFormat == null) return null
            extractor.selectTrack(trackIndex)

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var sr = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                DEFAULT_OPUS_RATE
            }
            var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val outBytes = ByteArrayOutputStream(32768)
            var inputDone = false
            var outputDone = false
            val decodeDeadlineMs = System.currentTimeMillis() + DECODE_TIMEOUT_MS

            while (!outputDone && System.currentTimeMillis() < decodeDeadlineMs) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIdx, 0, sampleSize, extractor.sampleTime, 0
                            )
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            outBuf.get(chunk)
                            outBytes.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sr = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                }
            }

            if (!outputDone) {
                Log.w(TAG, "Timed out decoding OGG asset: $assetPath")
                return null
            }

            val raw = outBytes.toByteArray()
            if (raw.size < 2) return null
            val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val totalShorts = raw.size / 2
            val monoSamples = if (channels <= 1) {
                ShortArray(totalShorts) { bb.getShort(it * 2) }
            } else {
                val frames = totalShorts / channels
                ShortArray(frames) { f ->
                    var sum = 0
                    for (c in 0 until channels) {
                        sum += bb.getShort((f * channels + c) * 2).toInt()
                    }
                    (sum / channels).toShort()
                }
            }
            return PcmData(sampleRate = sr, samples = monoSamples)
        } finally {
            runCatching {
                codec?.stop()
                codec?.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate == toRate) return input
        val outLen = ((input.size.toLong() * toRate) / fromRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = fromRate.toDouble() / toRate.toDouble()
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx = pos.toInt()
            val frac = pos - idx
            val s0 = input[idx.coerceIn(0, input.lastIndex)].toDouble()
            val s1 = input[(idx + 1).coerceIn(0, input.lastIndex)].toDouble()
            out[i] = (s0 + (s1 - s0) * frac).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun parseWavPcm16(bytes: ByteArray): PcmData? {
        if (bytes.size < 44) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != 0x46464952) return null // "RIFF"
        if (buf.getInt(8) != 0x45564157) return null // "WAVE"

        var pos = 12
        var sr = DEFAULT_SAMPLE_RATE
        while (pos + 8 <= bytes.size) {
            val chunkId = buf.getInt(pos)
            val chunkSize = buf.getInt(pos + 4)
            val dataStart = pos + 8
            if (chunkSize < 0 || dataStart + chunkSize > bytes.size) break

            when (chunkId) {
                0x20746d66 -> { // "fmt "
                    if (chunkSize >= 16) {
                        sr = buf.getInt(dataStart + 4)
                    }
                }
                0x61746164 -> { // "data"
                    val sampleCount = chunkSize / 2
                    val samples = ShortArray(sampleCount)
                    var i = 0
                    var p = dataStart
                    while (i < sampleCount) {
                        samples[i] = buf.getShort(p)
                        i++
                        p += 2
                    }
                    return PcmData(sampleRate = sr, samples = samples)
                }
            }
            pos = dataStart + chunkSize + (chunkSize and 1)
        }
        return null
    }

    private fun playPcmBlocking(
        pcm: ShortArray,
        sampleRate: Int,
        speed: Float,
        overrideSilentMode: Boolean
    ) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val usage = if (overrideSilentMode) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_MEDIA
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val focusReq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
                .also { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                if (overrideSilentMode) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
            null
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        synchronized(trackLock) {
            activeAudioTrack = track
        }
        try {
            track.write(pcm, 0, pcm.size)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                runCatching {
                    track.playbackParams = PlaybackParams().setSpeed(speed)
                }
            }
            track.play()
            val expectedDurationMs = ((pcm.size * 1000L) / (sampleRate * speed)).toLong() + 180L
            val deadline = System.currentTimeMillis() + expectedDurationMs
            while (System.currentTimeMillis() < deadline) {
                val stillPlaying = runCatching {
                    track.playState == AudioTrack.PLAYSTATE_PLAYING &&
                        track.playbackHeadPosition < pcm.size
                }.getOrDefault(false)
                if (!stillPlaying) break
                Thread.sleep(25L)
            }
        } catch (_: InterruptedException) {
            // Stopped cleanly
        } finally {
            synchronized(trackLock) {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.release()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusReq != null) {
                audioManager.abandonAudioFocusRequest(focusReq)
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }

    override fun stop() {
        val track = synchronized(trackLock) {
            activeAudioTrack.also { activeAudioTrack = null }
        } ?: return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.release()
        }
    }

    companion object {
        private const val TAG = "AmharicClipEngine"
        private const val WAV_ASSET_DIR = "audio/am"
        private const val NAMES_ASSET_DIR = "audio/am_names"
        private const val DEFAULT_SAMPLE_RATE = 22050
        private const val DEFAULT_OPUS_RATE = 16000
        private const val TIMEOUT_US = 10_000L
        private const val DECODE_TIMEOUT_MS = 5_000L
    }
}
