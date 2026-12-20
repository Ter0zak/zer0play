package app.winters.octo.sound

import android.content.Context
import android.os.Handler
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

// Builds a deck's renderers with Octo's shaping in the audio path. Every
// audio output it builds gets its own shaping step, reading the shared
// settings. High-resolution PCM stays in float through the whole chain.
// The deck's sound goes into `mixer` on its `slot`: the shaping labels every
// stretch with its song time for it, and the mixer is where both decks meet
// and blends are shaped; speed goes through the shaping steps, never the
// output. `keepActive` keeps the shaping step running with nothing to shape
// (for crossfade), and `sound` is the latest shaping step, for the
// crossfade to read.
@UnstableApi
open class OctoRenderersFactory(
    context: Context,
    private val settings: () -> SoundSettings,
    private val albums: AlbumRun,
    private val keepActive: () -> Boolean = { false },
    private var mixer: DeckMixer? = null,
    private val slot: Int = 0,
) : DefaultRenderersFactory(context) {
    @Volatile var sound: DeckSound? = null
        private set

    private var provider: MixOutputProvider? = null

    internal fun replaceMixer(next: DeckMixer) {
        mixer = next
        provider?.replaceMixer(next)
    }

    // ALAC plays through Octo's own decoder first, so it plays the same on
    // every phone whether or not the phone has one. Then the phone's
    // decoders. Last, a renderer that fails a song whose sound none of them
    // can play, so it is skipped and reported instead of playing silence.
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        out.add(AlacAudioRenderer(eventHandler, eventListener, audioSink))
        super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out)
        out.add(UnplayableAudioRenderer())
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink {
        val labels = mixer?.let { DeckTimeQueue() }
        val shaping = OctoDspProcessor(keepActive, LiveTapFeed(), labels = labels, settings = settings)
        sound = shaping
        val output = mixer?.provider(slot, labels)?.also { provider = it }
        return deckAudioSink(context, shaping, albums, output, enableAudioOutputPlaybackParams)
    }
}

// Both the standalone decoder and the two mixed decks use the same input.
// Only a standalone AudioTrack can handle speed changes itself.
@UnstableApi
internal fun deckAudioSink(
    context: Context,
    shaping: OctoDspProcessor,
    albums: AlbumRun,
    output: AudioOutputProvider? = null,
    outputPlaybackParams: Boolean = false,
): AudioSink {
    val chain = OctoProcessorChain(shaping, floatWords = true)
    val builder = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(true)
        .setEnableAudioOutputPlaybackParameters(output == null && outputPlaybackParams)
        .setAudioProcessorChain(chain)
    if (output != null) builder.setAudioOutputProvider(output)
    return OctoAudioSink(FloatPcmSink(builder.build()), shaping, albums)
}
