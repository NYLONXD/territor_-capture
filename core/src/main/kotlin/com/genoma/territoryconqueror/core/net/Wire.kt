package com.genoma.territoryconqueror.core.net

/** A message that does not follow the protocol: malformed, truncated or out of range. */
class ProtocolException(message: String) : Exception(message)

/**
 * Growable little-endian-free byte buffer for building messages. Reusable: call [reset] between
 * messages to avoid allocation on hot paths (snapshots are encoded 30 times a second).
 */
class ByteWriter(initialCapacity: Int = 256) {
    private var buffer = ByteArray(initialCapacity)

    var size: Int = 0
        private set

    fun reset() {
        size = 0
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)

    private fun ensure(extra: Int) {
        if (size + extra <= buffer.size) return
        var newSize = buffer.size * 2
        while (newSize < size + extra) newSize *= 2
        buffer = buffer.copyOf(newSize)
    }

    fun byte(value: Int) {
        ensure(1)
        buffer[size++] = value.toByte()
    }

    fun bool(value: Boolean) = byte(if (value) 1 else 0)

    /** Unsigned 16-bit value (0..65535). */
    fun u16(value: Int) {
        require(value in 0..0xFFFF) { "u16 out of range: $value" }
        ensure(2)
        buffer[size++] = (value ushr 8).toByte()
        buffer[size++] = value.toByte()
    }

    fun int(value: Int) {
        ensure(4)
        buffer[size++] = (value ushr 24).toByte()
        buffer[size++] = (value ushr 16).toByte()
        buffer[size++] = (value ushr 8).toByte()
        buffer[size++] = value.toByte()
    }

    fun float(value: Float) = int(value.toRawBits())

    /** Unsigned LEB128 for non-negative values: 1 byte below 128, at most 5 bytes. */
    fun varInt(value: Int) {
        require(value >= 0) { "varInt must be non-negative: $value" }
        var v = value
        while (v >= 0x80) {
            byte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        byte(v)
    }

    /** Signed values, zigzag-encoded so small negatives stay small. */
    fun zigZag(value: Int) {
        val encoded = (value shl 1) xor (value shr 31)
        // Encoded as an unsigned 32-bit pattern.
        var v = encoded
        while (v and 0x7F.inv() != 0) {
            byte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        byte(v)
    }

    fun string(value: String, maxBytes: Int) {
        val bytes = value.encodeToByteArray()
        require(bytes.size <= maxBytes) { "String longer than $maxBytes bytes" }
        varInt(bytes.size)
        ensure(bytes.size)
        bytes.copyInto(buffer, size)
        size += bytes.size
    }
}

/** Reads what [ByteWriter] wrote. Every read is bounds-checked and throws [ProtocolException]. */
class ByteReader(private val bytes: ByteArray) {
    private var position = 0

    val remaining: Int get() = bytes.size - position

    private fun need(count: Int) {
        if (count > remaining) throw ProtocolException("Message truncated")
    }

    fun byte(): Int {
        need(1)
        return bytes[position++].toInt()
    }

    fun uByte(): Int = byte() and 0xFF

    fun bool(): Boolean = when (uByte()) {
        0 -> false
        1 -> true
        else -> throw ProtocolException("Invalid boolean")
    }

    fun u16(): Int {
        need(2)
        val hi = bytes[position++].toInt() and 0xFF
        val lo = bytes[position++].toInt() and 0xFF
        return (hi shl 8) or lo
    }

    fun int(): Int {
        need(4)
        var v = 0
        repeat(4) { v = (v shl 8) or (bytes[position++].toInt() and 0xFF) }
        return v
    }

    fun float(): Float {
        val f = Float.fromBits(int())
        if (f.isNaN()) throw ProtocolException("NaN is not allowed")
        return f
    }

    private fun rawVarInt(): Int {
        var result = 0
        var shift = 0
        while (true) {
            if (shift > 28) throw ProtocolException("varInt too long")
            val b = uByte()
            result = result or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
        }
    }

    fun varInt(): Int {
        val v = rawVarInt()
        if (v < 0) throw ProtocolException("varInt out of range")
        return v
    }

    fun zigZag(): Int {
        val v = rawVarInt()
        return (v ushr 1) xor -(v and 1)
    }

    /** A count or length that must lie in 0..[max]. */
    fun count(max: Int): Int {
        val n = varInt()
        if (n > max) throw ProtocolException("Count $n exceeds $max")
        return n
    }

    fun string(maxBytes: Int): String {
        val length = count(maxBytes)
        need(length)
        val s = bytes.decodeToString(position, position + length)
        position += length
        return s
    }

    fun <T : Enum<T>> enum(values: Array<T>): T {
        val ordinal = uByte()
        if (ordinal >= values.size) throw ProtocolException("Unknown ${values.first()::class.simpleName} $ordinal")
        return values[ordinal]
    }

    fun requireEnd() {
        if (remaining != 0) throw ProtocolException("$remaining unexpected trailing bytes")
    }
}

fun <T : Enum<T>> ByteWriter.enum(value: T) = byte(value.ordinal)
