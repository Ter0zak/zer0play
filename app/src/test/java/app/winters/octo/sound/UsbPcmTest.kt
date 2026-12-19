package app.winters.octo.sound

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

@UnstableApi
class UsbPcmTest {
    private val bytes = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
    private val samples = floatArrayOf(0f, 0f, -1f, 1f, -0.5f, 0.5f)

    @Test
    fun packedStereoStartsAtFrameOffsetAndClipsWithoutWrapping() {
        putStereoPcm(bytes, C.ENCODING_PCM_24BIT, samples, 1, 2)
        assertEquals(12, bytes.position())
        assertArrayEquals(
            byteArrayOf(0, 0, -128, -1, -1, 127, 0, 0, -64, 0, 0, 64),
            bytes.array().copyOf(12),
        )
    }

    @Test
    fun fullScaleAndHalfScaleInSignedPcm() {
        putStereoPcm(bytes, C.ENCODING_PCM_32BIT, samples, 1, 2)
        bytes.flip()
        assertEquals(Int.MIN_VALUE, bytes.int)
        assertEquals(Int.MAX_VALUE, bytes.int)
        assertEquals(-1_073_741_824, bytes.int)
        assertEquals(1_073_741_824, bytes.int)
        bytes.clear()
        putStereoPcm(bytes, C.ENCODING_PCM_16BIT, samples, 1, 2)
        bytes.flip()
        assertEquals(Short.MIN_VALUE, bytes.short)
        assertEquals(Short.MAX_VALUE, bytes.short)
        assertEquals(-16_384, bytes.short.toInt())
        assertEquals(16_384, bytes.short.toInt())
    }
}
