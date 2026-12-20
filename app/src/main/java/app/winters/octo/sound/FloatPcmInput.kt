package app.winters.octo.sound

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor as Skipper
import java.nio.ByteBuffer
import kotlin.math.abs

// First step after FloatPcmSink. Restore the float format even when all
// optional processing is off. Media3 owns the incoming buffer and may
// reuse it as soon as it is consumed, so copy into our reusable output.
@UnstableApi
internal class FloatPcmInput(private val times: ChainTimes) : BaseAudioProcessor() {
    var skipSilence = false
    var skippedFrames = 0L
        private set

    private val floorGain = Skipper.DEFAULT_MIN_VOLUME_TO_KEEP_PERCENTAGE / 100f
    private val threshold = Skipper.DEFAULT_SILENCE_THRESHOLD_LEVEL / 32_768f
    private var outputFrames = 0L
    private var quiet = FloatArray(0)
    private var held = 0
    private var draining = false
    private var kept = 0
    private var halfWindow = 0
    private var maxKept = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) return inputAudioFormat
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount % 2 != 0) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return AudioFormat(inputAudioFormat.sampleRate, inputAudioFormat.channelCount / 2, C.ENCODING_PCM_FLOAT)
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        times.flushed()
        draining = false
        skippedFrames = 0
        outputFrames = 0
        held = 0
        kept = 0
        if (!skipSilence) return
        val rate = outputAudioFormat.sampleRate
        halfWindow = (rate * Skipper.DEFAULT_MINIMUM_SILENCE_DURATION_US / 2_000_000).toInt().coerceAtLeast(1)
        maxKept = (rate * Skipper.DEFAULT_MAX_SILENCE_TO_KEEP_DURATION_US / 1_000_000).toInt()
        val size = 2 * halfWindow * outputAudioFormat.channelCount
        if (quiet.size < size) quiet = FloatArray(size)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        if (!skipSilence) {
            replaceOutputBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
            return
        }
        val channels = outputAudioFormat.channelCount
        val stride = outputAudioFormat.bytesPerFrame
        val start = inputBuffer.position()
        // Pass through as far as the last audible frame in this window.
        // A short quiet stretch within it cannot be long enough to skip.
        if (held == 0) {
            var end = minOf(inputBuffer.limit(), start + 2 * halfWindow * stride)
            while (end > start && isQuiet(inputBuffer, end - stride)) end -= stride
            if (end > start) {
                val limit = inputBuffer.limit()
                inputBuffer.limit(end)
                output((end - start) / stride).put(inputBuffer).flip()
                inputBuffer.limit(limit)
                return
            }
        }
        while (inputBuffer.hasRemaining() && held < 2 * halfWindow) {
            if (!isQuiet(inputBuffer, inputBuffer.position())) {
                finishQuiet()
                return
            }
            repeat(channels) { quiet[held * channels + it] = inputBuffer.float }
            held++
        }
        if (held == 2 * halfWindow) {
            // Fade out the first half, shorten the middle, and always
            // keep the last half for a fade back in when music resumes.
            val first = kept == 0
            val count = if (first) halfWindow else retained(halfWindow)
            skippedFrames += halfWindow - count
            emitQuiet(0, count, if (first) 1f else floorGain, floorGain)
            kept += count
            quiet.copyInto(quiet, 0, halfWindow * channels, held * channels)
            held = halfWindow
        }
    }

    private fun isQuiet(buffer: ByteBuffer, at: Int): Boolean {
        repeat(outputAudioFormat.channelCount) {
            if (abs(buffer.getFloat(at + it * Float.SIZE_BYTES)) > threshold) return false
        }
        return true
    }

    private fun retained(frames: Int) =
        minOf((frames * Skipper.DEFAULT_SILENCE_RETENTION_RATIO).toInt(), maxKept - kept - halfWindow).coerceAtLeast(0)

    private fun finishQuiet() {
        if (held == 0) return
        val count = if (kept == 0) held else halfWindow + retained(held - halfWindow)
        skippedFrames += held - count
        emitQuiet(held - count, count, if (kept == 0) 1f else floorGain, 1f)
        held = 0
        kept = 0
    }

    private fun emitQuiet(start: Int, count: Int, from: Float, to: Float) {
        if (count == 0) return
        val buffer = output(count)
        val channels = outputAudioFormat.channelCount
        for (i in 0 until count) {
            val gain = from + (to - from) * i / maxOf(1, count - 1)
            repeat(channels) { buffer.putFloat(quiet[(start + i) * channels + it] * gain) }
        }
        buffer.flip()
    }

    private fun output(frames: Int): ByteBuffer {
        times.chunk(outputFrames, skippedFrames)
        outputFrames += frames
        return replaceOutputBuffer(frames * outputAudioFormat.bytesPerFrame)
    }

    // The previous buffer may still be awaiting the next stage at EOS.
    override fun onQueueEndOfStream() {
        draining = held > 0
    }

    override fun getOutput(): ByteBuffer {
        if (draining && !hasPendingOutput()) {
            draining = false
            finishQuiet()
        }
        return super.getOutput()
    }

    override fun isEnded(): Boolean = !draining && super.isEnded()

    override fun onReset() {
        skipSilence = false
        quiet = FloatArray(0)
    }
}
