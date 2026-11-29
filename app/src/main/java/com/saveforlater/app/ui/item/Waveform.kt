package com.saveforlater.app.ui.item

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.LruCache
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** The loudness of a sound along its length, for drawing it like a voice message. */

internal const val WAVE_BARS = 48

/**
 * Turns the sum of the squared samples of each slice and their number into bar heights from 0 to 1: the loudest
 * slice is 1, silence is 0.
 */
internal fun waveHeights(squares: DoubleArray, counts: LongArray): FloatArray {
    val loudness = DoubleArray(squares.size) { if (counts[it] > 0) sqrt(squares[it] / counts[it]) else 0.0 }
    val loudest = loudness.maxOrNull() ?: 0.0
    return FloatArray(squares.size) { if (loudest > 0) (loudness[it] / loudest).toFloat() else 0f }
}

private val cache = LruCache<String, FloatArray>(32)

/** [WAVE_BARS] heights for the file at [uri], or null when it cannot be decoded. Long files take a few seconds. */
internal suspend fun loadWaveform(context: Context, uri: Uri): FloatArray? {
    cache.get(uri.toString())?.let { return it }
    return withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return@withContext null
            val format = extractor.getTrackFormat(track)
            val length = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            if (length <= 0) return@withContext null
            extractor.selectTrack(track)
            val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val squares = DoubleArray(WAVE_BARS)
            val counts = LongArray(WAVE_BARS)
            var floats = false
            var sentAll = false
            val info = MediaCodec.BufferInfo()
            var idle = 0
            var finished = false
            while (!finished && idle < 500) {
                ensureActive()
                // Give the decoder everything it has room for, without waiting for it.
                while (!sentAll) {
                    val index = decoder.dequeueInputBuffer(0)
                    if (index < 0) break
                    val read = extractor.readSampleData(decoder.getInputBuffer(index)!!, 0)
                    if (read < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        sentAll = true
                    } else {
                        decoder.queueInputBuffer(index, 0, read, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
                // Then take everything that is ready: wait only for the first piece.
                var wait = 5_000L
                while (!finished) {
                    val out = decoder.dequeueOutputBuffer(info, wait)
                    if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val output = decoder.outputFormat
                        floats = output.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            output.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    } else if (out >= 0) {
                        idle = 0
                        val slice = (info.presentationTimeUs * WAVE_BARS / length).toInt().coerceIn(0, WAVE_BARS - 1)
                        val buffer = decoder.getOutputBuffer(out)!!.apply {
                            position(info.offset)
                            limit(info.offset + info.size)
                        }.slice().order(ByteOrder.nativeOrder())
                        // One sample in eight is plenty for a drawing.
                        if (floats) {
                            val samples = buffer.asFloatBuffer()
                            for (i in 0 until samples.limit() step 8) {
                                val v = samples.get(i).toDouble()
                                squares[slice] += v * v
                                counts[slice]++
                            }
                        } else {
                            val samples = buffer.asShortBuffer()
                            for (i in 0 until samples.limit() step 8) {
                                val v = samples.get(i) / 32768.0
                                squares[slice] += v * v
                                counts[slice]++
                            }
                        }
                        decoder.releaseOutputBuffer(out, false)
                        finished = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        wait = 0
                    } else {
                        if (wait > 0) idle++
                        break
                    }
                }
            }
            if (counts.all { it == 0L }) null else waveHeights(squares, counts).also { cache.put(uri.toString(), it) }
        } catch (e: Exception) {
            ensureActive()
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
