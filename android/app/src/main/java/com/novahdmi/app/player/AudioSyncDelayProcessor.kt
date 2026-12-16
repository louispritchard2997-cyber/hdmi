package com.novahdmi.app.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Hardware-synced PCM ring-buffer delay processor for live HDMI-to-IP audio synchronisation.
 * Supports 0ms to +500ms real-time audio delay adjustment without re-preparing ExoPlayer.
 */
@OptIn(UnstableApi::class)
class AudioSyncDelayProcessor(initialDelayMs: Int = 0) : BaseAudioProcessor() {

    @Volatile
    private var delayMs: Int = initialDelayMs.coerceIn(0, 500)

    private var ringBuffer: ByteArray = ByteArray(0)
    private var ringSize: Int = 0
    private var writePos: Int = 0
    private var readPos: Int = 0
    private var bufferedBytes: Int = 0

    fun setDelayMs(ms: Int) {
        val clamped = ms.coerceIn(0, 500)
        if (clamped != delayMs) {
            delayMs = clamped
            resetRingForCurrentDelay()
        }
    }

    fun getDelayMs(): Int = delayMs

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        resetRingForCurrentDelay()
    }

    override fun onReset() {
        ringBuffer = ByteArray(0)
        ringSize = 0
        writePos = 0
        readPos = 0
        bufferedBytes = 0
    }

    private fun resetRingForCurrentDelay() {
        val fmt = inputAudioFormat
        if (fmt == AudioProcessor.AudioFormat.NOT_SET || fmt.bytesPerFrame <= 0) {
            ringSize = 0
            bufferedBytes = 0
            return
        }
        val targetDelayFrames = (fmt.sampleRate.toLong() * delayMs / 1000L).toInt()
        val targetBytes = targetDelayFrames * fmt.bytesPerFrame
        if (targetBytes <= 0) {
            ringSize = 0
            bufferedBytes = 0
            return
        }
        ringSize = targetBytes
        ringBuffer = ByteArray(targetBytes)
        writePos = 0
        readPos = 0
        // Pre-fill ring with silence equal to delay duration
        bufferedBytes = targetBytes
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val currentDelayBytes = ringSize
        if (currentDelayBytes <= 0 || delayMs == 0) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        var bytesToProcess = remaining
        while (bytesToProcess > 0) {
            val chunk = min(bytesToProcess, currentDelayBytes)
            for (i in 0 until chunk) {
                val delayedByte = if (bufferedBytes >= currentDelayBytes) {
                    val b = ringBuffer[readPos]
                    readPos = (readPos + 1) % currentDelayBytes
                    b
                } else {
                    bufferedBytes++
                    0
                }
                out.put(delayedByte)
                ringBuffer[writePos] = inputBuffer.get()
                writePos = (writePos + 1) % currentDelayBytes
            }
            bytesToProcess -= chunk
        }
        out.flip()
    }
}
