package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.nio.ByteOrder
import kotlin.math.roundToInt

class LocalAudioDecoderPlayer(
    private val context: Context,
    private val fftProcessor: FftProcessor,
    private val onDurationReady: (Long) -> Unit,
    private val onProgress: (Long) -> Unit,
    private val onCompleted: () -> Unit,
    private val onError: (String) -> Unit
) {
    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    @Volatile
    private var volume = 0.85f

    @Volatile
    private var pendingSeekMs: Long = -1L

    private var workerThread: Thread? = null

    fun play(uri: Uri, masterVolume: Float) {
        stop()
        volume = masterVolume
        paused = false
        pendingSeekMs = -1L
        running = true
        fftProcessor.isAudioActive = true

        workerThread = Thread({ decodeAndPlayLoop(uri) }, "MilkDropAudioDecoder").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        fftProcessor.isAudioActive = running && !isPaused
    }

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
    }

    fun seekTo(ms: Long) {
        pendingSeekMs = ms.coerceAtLeast(0L)
    }

    fun stop() {
        running = false
        workerThread?.let { t ->
            try {
                t.join(500)
            } catch (_: InterruptedException) {
            }
        }
        workerThread = null
    }

    private fun decodeAndPlayLoop(uri: Uri) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var audioTrack: AudioTrack? = null
        var completedNormally = false

        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) {
                onError("No audio stream found in file")
                return
            }

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            onDurationReady(durationUs / 1000L)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            fun buildTrack(sr: Int, ch: Int, enc: Int): AudioTrack {
                val chMask = if (ch >= 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
                val minBuf = AudioTrack.getMinBufferSize(sr, chMask, enc).coerceAtLeast(4096)
                return AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(enc)
                            .setSampleRate(sr)
                            .setChannelMask(chMask)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build().apply { play() }
            }

            audioTrack = buildTrack(sampleRate, channelCount, pcmEncoding)

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastProgressMs = -1L

            while (running && !outputDone) {
                val seekTarget = pendingSeekMs
                if (seekTarget >= 0L) {
                    pendingSeekMs = -1L
                    extractor.seekTo(seekTarget * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.play()
                    inputDone = false
                    outputDone = false
                }

                if (paused) {
                    audioTrack?.pause()
                    Thread.sleep(30)
                    continue
                } else if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    audioTrack?.play()
                }

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                            newFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            newFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                        audioTrack?.stop()
                        audioTrack?.release()
                        audioTrack = buildTrack(sampleRate, channelCount, pcmEncoding)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)

                            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val floatCount = bufferInfo.size / 4
                                val floats = FloatArray(floatCount)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(floats)
                                val shorts = ShortArray(floatCount)
                                val gain = volume
                                for (i in 0 until floatCount) {
                                    shorts[i] = (floats[i] * gain * 32767f).roundToInt()
                                        .coerceIn(-32768, 32767).toShort()
                                }
                                fftProcessor.pushPcm16(shorts, floatCount, channelCount)
                                audioTrack?.write(shorts, 0, floatCount)
                            } else {
                                val shortCount = bufferInfo.size / 2
                                val shorts = ShortArray(shortCount)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                                // Feed un-attenuated PCM to FFT so visuals stay vivid at low volume
                                fftProcessor.pushPcm16(shorts, shortCount, channelCount)
                                val gain = volume
                                if (gain < 0.99f) {
                                    for (i in 0 until shortCount) {
                                        shorts[i] = (shorts[i] * gain).roundToInt()
                                            .coerceIn(-32768, 32767).toShort()
                                    }
                                }
                                audioTrack?.write(shorts, 0, shortCount)
                            }

                            val posMs = bufferInfo.presentationTimeUs / 1000L
                            if (posMs - lastProgressMs >= 120L || posMs < lastProgressMs) {
                                lastProgressMs = posMs
                                onProgress(posMs)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                            completedNormally = true
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            if (running) {
                onError(t.message ?: "Unable to decode audio file")
            }
        } finally {
            try { codec?.stop() } catch (_: Throwable) {}
            try { codec?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
            try { audioTrack?.stop() } catch (_: Throwable) {}
            try { audioTrack?.release() } catch (_: Throwable) {}
        }

        if (running && completedNormally) {
            onCompleted()
        }
    }
}
