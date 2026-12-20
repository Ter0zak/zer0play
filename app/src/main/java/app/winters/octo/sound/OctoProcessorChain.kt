package app.winters.octo.sound

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.ToFloatPcmAudioProcessor

// Media3 1.11.1 Sonic accepts float and is inactive at normal speed and
// pitch. Only its silence skipper needs replacing to keep float precision.
@UnstableApi
class OctoProcessorChain(val shaping: OctoDspProcessor, floatWords: Boolean = false) : AudioProcessorChain {
    private val times = ChainTimes()
    private val floatInput = FloatPcmInput(times)
    private val sonic = SonicAudioProcessor()

    // FloatPcmSink has already converted integer PCM. A standalone chain
    // accepts ordinary PCM and performs the same conversion here instead.
    private val processors = if (floatWords) {
        arrayOf<AudioProcessor>(floatInput, sonic, shaping)
    } else {
        arrayOf<AudioProcessor>(ToFloatPcmAudioProcessor(), floatInput, sonic, shaping)
    }

    init {
        shaping.useTimes(times)
    }

    override fun getAudioProcessors(): Array<AudioProcessor> = processors

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
        sonic.setSpeed(playbackParameters.speed)
        sonic.setPitch(playbackParameters.pitch)
        shaping.setSpeed(playbackParameters.speed)
        return playbackParameters
    }

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean {
        floatInput.skipSilence = skipSilenceEnabled
        return skipSilenceEnabled
    }

    override fun getMediaDuration(playoutDuration: Long): Long =
        if (sonic.isActive) sonic.getMediaDuration(playoutDuration) else playoutDuration

    override fun getSkippedOutputFrameCount(): Long = floatInput.skippedFrames
}
