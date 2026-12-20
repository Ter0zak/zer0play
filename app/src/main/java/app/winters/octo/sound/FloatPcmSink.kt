package app.winters.octo.sound

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.ToFloatPcmAudioProcessor
import com.google.common.primitives.ImmutableIntArray
import java.nio.ByteBuffer

// Media3 1.11.1 advertises float to MediaCodec with float output enabled,
// but omits the custom chain and speed controls for high-resolution input.
// Its other path inserts ToInt16 before the chain. Carry each float as two
// opaque 16-bit words there: ToInt16 is inactive, trimming still counts
// whole frames, and the first Octo processor restores the true format.
// No sample is cast to short. Keep the two words together in channel maps.
@UnstableApi
internal class FloatPcmSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private val converter = ToFloatPcmAudioProcessor()
    private var convert = false
    private var pending: ByteBuffer? = null

    @Suppress("DEPRECATION") // Preserve any explicit buffer size when rebuilding the config.
    override fun configure(config: AudioSink.AudioSinkConfig) {
        val format = config.format
        pending = null
        if (format.sampleMimeType != MimeTypes.AUDIO_RAW || !Util.isEncodingLinearPcm(format.pcmEncoding)) {
            convert = false
            return super.configure(config)
        }
        // One frame size across bit-depth changes: DefaultAudioSink counts
        // submitted bytes across gapless joins using the current frame size.
        convert = format.pcmEncoding != C.ENCODING_PCM_FLOAT
        if (convert) {
            converter.configure(AudioProcessor.AudioFormat(format))
            converter.flush(AudioProcessor.StreamMetadata.DEFAULT)
        }
        val words = format.buildUpon()
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .setChannelCount(format.channelCount * 2)
            .setChannelMask(Format.NO_VALUE)
            .build()
        val mapping = config.outputChannelMapping?.let { channels ->
            val pairs = ImmutableIntArray.builder(channels.length() * 2)
            for (i in 0 until channels.length()) pairs.add(channels[i] * 2).add(channels[i] * 2 + 1)
            pairs.build()
        }
        super.configure(
            AudioSink.AudioSinkConfig.Builder(words)
                .setOutputChannelMapping(mapping)
                .setPreferredBufferSizeOverride(config.preferredBufferSizeOverride)
                .setTimeline(config.timeline)
                .setMediaPeriodId(config.mediaPeriodId)
                .build(),
        )
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (!convert) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // On backpressure DefaultAudioSink must see the very same buffer
        // again. Leave the decoder's position alone until it is accepted.
        val floats = pending ?: run {
            converter.queueInput(buffer.duplicate().order(buffer.order()))
            converter.output.also { pending = it }
        }
        if (!super.handleBuffer(floats, presentationTimeUs, encodedAccessUnitCount)) return false
        pending = null
        buffer.position(buffer.limit())
        return true
    }

    override fun flush() {
        pending = null
        super.flush()
    }

    override fun reset() {
        pending = null
        converter.reset()
        convert = false
        super.reset()
    }
}
