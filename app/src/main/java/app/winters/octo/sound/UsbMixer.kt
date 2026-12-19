package app.winters.octo.sound

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor

// Main thread, one per service. Never pin a route: Android's selected music
// device wins over a connected but unused USB DAC. Before play (including
// a paused player's next start), ask policy where music would be routed.
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal class UsbMixer(
    private val audio: AudioManager,
    private val attributes: AudioAttributes,
    main: Executor,
    onLost: () -> Unit,
) {
    private var device: AudioDeviceInfo? = null
    private var chosen: AudioMixerAttributes? = null
    private var rejectedId: Int? = null

    val format: AudioFormat? get() = chosen?.format

    private val listener = AudioManager.OnPreferredMixerAttributesChangedListener { _, changed, _ ->
        // Check the current preference, as the callback may describe an
        // earlier set/clear that was queued before a new output was built.
        if (changed.id == device?.id && update(changed)) onLost()
    }

    init {
        runCatching { audio.addOnPreferredMixerAttributesChangedListener(main, listener) }
    }

    fun release() {
        runCatching { audio.removeOnPreferredMixerAttributesChangedListener(listener) }
        clear()
    }

    private fun confirmed(target: AudioDeviceInfo, expected: AudioMixerAttributes): Boolean =
        runCatching { audio.getPreferredMixerAttributes(attributes, target) == expected }.getOrDefault(false)

    fun update(routed: AudioDeviceInfo?): Boolean {
        val target = (routed ?: runCatching {
            audio.getAudioDevicesForAttributes(attributes).singleOrNull()
        }.getOrNull())?.takeIf {
            it.isSink && (it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET)
        }
        if (target?.id != rejectedId) rejectedId = null
        if (target != null && target.id == device?.id) {
            val current = chosen ?: return false
            if (confirmed(target, current)) return false
            // Another client or the system changed the preference. Don't
            // fight it or keep claiming our old output rate.
            rejectedId = target.id
            device = null
            chosen = null
            return true
        }
        val wasUsb = chosen != null
        clear()
        if (target == null || target.id == rejectedId) return wasUsb

        // One clock for both decks, even when different-rate songs overlap.
        // Prefer 96 kHz, then another supported high rate. BIT_PERFECT can
        // bypass volume, ducking and effects and isn't appropriate here.
        val candidates = runCatching { audio.getSupportedMixerAttributes(target) }.getOrDefault(emptyList())
            .filter {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_DEFAULT &&
                    it.format.channelMask == AudioFormat.CHANNEL_OUT_STEREO &&
                    it.format.sampleRate in 48_001..192_000 && it.format.encoding in encodings
            }
            .sortedWith(compareBy({ it.format.sampleRate != 96_000 }, { -it.format.sampleRate }, { encodings.indexOf(it.format.encoding) }))
        for (candidate in candidates) {
            if (!runCatching { audio.setPreferredMixerAttributes(attributes, target, candidate) }.getOrDefault(false)) continue
            device = target
            chosen = candidate
            if (confirmed(target, candidate)) return true
            clear()
        }
        rejectedId = target.id
        return wasUsb
    }

    // Don't loop on a driver that advertises a format but won't open it.
    fun reject() {
        rejectedId = device?.id
        clear()
    }

    private fun clear() {
        val previous = device ?: return
        device = null
        chosen = null
        runCatching { audio.clearPreferredMixerAttributes(attributes, previous) }
    }

    private companion object {
        val encodings = listOf(
            AudioFormat.ENCODING_PCM_FLOAT,
            AudioFormat.ENCODING_PCM_32BIT,
            AudioFormat.ENCODING_PCM_24BIT_PACKED,
            AudioFormat.ENCODING_PCM_16BIT,
        )
    }
}
