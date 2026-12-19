package com.genoma.territoryconqueror.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Minimal 16-bit mono PCM WAV reader/writer used to cache the synthesised sounds. */
object WavWriter {
    const val HEADER_BYTES = 44

    fun encode(pcm: ShortArray, sampleRate: Int): ByteArray {
        val dataBytes = pcm.size * 2
        val buffer = ByteBuffer.allocate(HEADER_BYTES + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)                 // PCM chunk size
        buffer.putShort(1)                // PCM format
        buffer.putShort(1)                // mono
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)     // byte rate
        buffer.putShort(2)                // block align
        buffer.putShort(16)               // bits per sample
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataBytes)
        for (s in pcm) buffer.putShort(s)
        return buffer.array()
    }

    /** Writes atomically (temp file + rename) so a crash never leaves a half-written cache file. */
    fun write(file: File, pcm: ShortArray, sampleRate: Int) {
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeBytes(encode(pcm, sampleRate))
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
    }

    /** Reads the PCM samples of a file produced by [write], or null if it is not valid. */
    fun readPcm(file: File): ShortArray? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.size <= HEADER_BYTES) return null
        if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        val buffer = ByteBuffer.wrap(bytes, HEADER_BYTES, bytes.size - HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray((bytes.size - HEADER_BYTES) / 2) { buffer.short }
    }
}
