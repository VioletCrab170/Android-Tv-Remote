package com.minimal.tvremote.net

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * A tiny protobuf encoder/decoder. The Android TV remote protocol only uses a
 * handful of small messages, so this avoids pulling in protobuf codegen.
 */
class ProtoWriter {
    private val out = ByteArrayOutputStream()

    private fun varint(value: Long) {
        var v = value
        while (true) {
            if (v and 0x7FL.inv() == 0L) {
                out.write(v.toInt())
                return
            }
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
    }

    private fun tag(field: Int, wireType: Int) = varint(((field shl 3) or wireType).toLong())

    fun int(field: Int, value: Long) {
        tag(field, 0)
        varint(value)
    }

    fun int(field: Int, value: Int) = int(field, value.toLong())

    fun bool(field: Int, value: Boolean) = int(field, if (value) 1L else 0L)

    fun bytes(field: Int, value: ByteArray) {
        tag(field, 2)
        varint(value.size.toLong())
        out.write(value)
    }

    fun string(field: Int, value: String) = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, block: ProtoWriter.() -> Unit) = bytes(field, proto(block))

    fun toByteArray(): ByteArray = out.toByteArray()
}

fun proto(block: ProtoWriter.() -> Unit): ByteArray = ProtoWriter().apply(block).toByteArray()

class ProtoMessage private constructor(private val fields: Map<Int, List<Any>>) {
    fun has(field: Int) = fields.containsKey(field)
    fun long(field: Int, default: Long = 0): Long = fields[field]?.lastOrNull() as? Long ?: default
    fun int(field: Int, default: Int = 0): Int = long(field, default.toLong()).toInt()
    fun bool(field: Int): Boolean = long(field) != 0L
    fun bytes(field: Int): ByteArray? = fields[field]?.lastOrNull() as? ByteArray
    fun string(field: Int): String? = bytes(field)?.toString(Charsets.UTF_8)
    fun message(field: Int): ProtoMessage? = bytes(field)?.let(::parse)

    companion object {
        fun parse(data: ByteArray): ProtoMessage {
            val fields = mutableMapOf<Int, MutableList<Any>>()
            var pos = 0
            fun readVarint(): Long {
                var result = 0L
                var shift = 0
                while (true) {
                    if (pos >= data.size) throw IllegalArgumentException("Truncated varint")
                    val b = data[pos++].toInt() and 0xFF
                    result = result or ((b and 0x7F).toLong() shl shift)
                    if (b and 0x80 == 0) return result
                    shift += 7
                    if (shift > 63) throw IllegalArgumentException("Varint too long")
                }
            }
            fun readFixed(n: Int): Long {
                if (pos + n > data.size) throw IllegalArgumentException("Truncated fixed")
                var v = 0L
                for (i in 0 until n) v = v or ((data[pos + i].toLong() and 0xFF) shl (8 * i))
                pos += n
                return v
            }
            while (pos < data.size) {
                val key = readVarint()
                val field = (key ushr 3).toInt()
                val value: Any = when ((key and 7).toInt()) {
                    0 -> readVarint()
                    1 -> readFixed(8)
                    2 -> {
                        val len = readVarint().toInt()
                        if (len < 0 || pos + len > data.size) throw IllegalArgumentException("Bad length")
                        data.copyOfRange(pos, pos + len).also { pos += len }
                    }
                    5 -> readFixed(4)
                    else -> throw IllegalArgumentException("Unsupported wire type")
                }
                fields.getOrPut(field) { mutableListOf() }.add(value)
            }
            return ProtoMessage(fields)
        }
    }
}

/** Messages on both TV ports are prefixed with their varint-encoded length. */
object Framing {
    private const val MAX_MESSAGE = 1 shl 20

    fun frame(message: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(message.size + 5)
        var len = message.size
        while (len >= 0x80) {
            out.write((len and 0x7F) or 0x80)
            len = len ushr 7
        }
        out.write(len)
        out.write(message)
        return out.toByteArray()
    }

    fun write(output: OutputStream, message: ByteArray) {
        output.write(frame(message))
        output.flush()
    }

    fun read(input: InputStream): ByteArray {
        var len = 0
        var shift = 0
        while (true) {
            val b = input.read()
            if (b < 0) throw EOFException("Connection closed by TV")
            len = len or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) break
            shift += 7
            if (shift > 28) throw IllegalArgumentException("Bad frame length")
        }
        if (len > MAX_MESSAGE) throw IllegalArgumentException("Frame too large")
        val buf = ByteArray(len)
        var read = 0
        while (read < len) {
            val n = input.read(buf, read, len - read)
            if (n < 0) throw EOFException("Connection closed by TV")
            read += n
        }
        return buf
    }
}
