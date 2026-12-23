package com.example.crypto

import java.security.MessageDigest

/**
 * Pure-Kotlin byte encoding, hashing, constant-time comparison, and RFC 8785-style
 * canonical JSON formatting. Safe on Android API 24-37 and plain JVM unit tests.
 */
object ByteCodecs {

    private const val BASE64_STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val BASE64_URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    fun encodeBase64Url(bytes: ByteArray): String = encodeBase64Internal(bytes, BASE64_URL, pad = false)

    fun encodeBase64(bytes: ByteArray): String = encodeBase64Internal(bytes, BASE64_STD, pad = true)

    fun encodeHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    fun decodeBase64Flexible(input: String): ByteArray {
        val cleaned = input.trim().replace("\\s+".toRegex(), "")
        if (cleaned.isEmpty()) return ByteArray(0)
        // Normalize URL-safe to standard and strip padding for unified decoding
        val noPad = cleaned.trimEnd('=')
        val values = IntArray(noPad.length) { idx ->
            val ch = noPad[idx]
            when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '+', '-' -> 62
                '/', '_' -> 63
                else -> throw IllegalArgumentException("Endika Base64 tsy manan-kery: '$ch'")
            }
        }
        if (values.size % 4 == 1) {
            throw IllegalArgumentException("Halavan'ny Base64 tsy manan-kery (${values.size})")
        }
        val outLen = (values.size * 3) / 4
        val out = ByteArray(outLen)
        var i = 0
        var o = 0
        while (i < values.size) {
            val remaining = values.size - i
            val b0 = values[i]
            val b1 = values[i + 1]
            out[o++] = ((b0 shl 2) or (b1 ushr 4)).toByte()
            if (remaining > 2) {
                val b2 = values[i + 2]
                out[o++] = (((b1 and 0x0F) shl 4) or (b2 ushr 2)).toByte()
                if (remaining > 3) {
                    val b3 = values[i + 3]
                    out[o++] = (((b2 and 0x03) shl 6) or b3).toByte()
                }
            }
            i += 4
        }
        return out
    }

    fun decodeHex(input: String): ByteArray {
        val cleaned = input.trim().removePrefix("0x").removePrefix("0X").replace("[:\\s-]+".toRegex(), "")
        if (cleaned.isEmpty()) return ByteArray(0)
        if (cleaned.length % 2 != 0) {
            throw IllegalArgumentException("Halavan'ny Hex tokony ho isa tsy mampisara-tsinahy (pair)")
        }
        val out = ByteArray(cleaned.length / 2)
        for (i in out.indices) {
            val hi = hexVal(cleaned[i * 2])
            val lo = hexVal(cleaned[i * 2 + 1])
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    fun decode(input: String, encoding: ByteEncoding): ByteArray = when (encoding) {
        ByteEncoding.BASE64URL, ByteEncoding.BASE64 -> decodeBase64Flexible(input)
        ByteEncoding.HEX -> decodeHex(input)
    }

    fun encode(bytes: ByteArray, encoding: ByteEncoding): String = when (encoding) {
        ByteEncoding.BASE64URL -> encodeBase64Url(bytes)
        ByteEncoding.BASE64 -> encodeBase64(bytes)
        ByteEncoding.HEX -> encodeHex(bytes)
    }

    fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun sha256Hex(bytes: ByteArray): String = encodeHex(sha256(bytes))

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun shortFingerprint(bytes: ByteArray): String {
        val hex = sha256Hex(bytes).uppercase()
        return "${hex.take(4)}:${hex.substring(4, 8)}:${hex.substring(8, 12)}:${hex.substring(12, 16)}"
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

    /**
     * Formats or canonicalizes JSON (sorts object keys lexicographically, compacts whitespace).
     * Throws IllegalArgumentException if input is not valid JSON.
     */
    fun canonicalizeJson(input: String): String {
        val parser = MiniJsonParser(input.trim())
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Endrika JSON diso eo amin'ny toerana ${parser.pos}")
        }
        return writeCanonicalJson(value)
    }

    fun prettyJson(input: String): String {
        val parser = MiniJsonParser(input.trim())
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Endrika JSON diso eo amin'ny toerana ${parser.pos}")
        }
        return writePrettyJson(value, 0)
    }

    private fun hexVal(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> throw IllegalArgumentException("Endika Hex tsy manan-kery: '$c'")
    }

    private fun encodeBase64Internal(bytes: ByteArray, alphabet: String, pad: Boolean): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                sb.append(alphabet[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            } else if (pad) {
                sb.append('=')
            }
            if (hasB2) {
                sb.append(alphabet[b2 and 0x3F])
            } else if (pad) {
                sb.append('=')
            }
            i += 3
        }
        return sb.toString()
    }

    private fun writeCanonicalJson(value: Any?): String = when (value) {
        null -> "null"
        is Boolean -> value.toString()
        is JsonRawNumber -> value.raw
        is String -> quoteJsonString(value)
        is List<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { writeCanonicalJson(it) }
        is Map<*, *> -> {
            @Suppress("UNCHECKED_CAST")
            val sorted = (value as Map<String, Any?>).entries.sortedBy { it.key }
            sorted.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
                "${quoteJsonString(k)}:${writeCanonicalJson(v)}"
            }
        }
        else -> throw IllegalArgumentException("Karazana sanda JSON tsy fantatra")
    }

    private fun writePrettyJson(value: Any?, indent: Int): String {
        val pad = "  ".repeat(indent)
        val childPad = "  ".repeat(indent + 1)
        return when (value) {
            null -> "null"
            is Boolean -> value.toString()
            is JsonRawNumber -> value.raw
            is String -> quoteJsonString(value)
            is List<*> -> {
                if (value.isEmpty()) "[]"
                else value.joinToString(
                    prefix = "[\n",
                    postfix = "\n$pad]",
                    separator = ",\n"
                ) { "$childPad${writePrettyJson(it, indent + 1)}" }
            }
            is Map<*, *> -> {
                if (value.isEmpty()) "{}"
                else {
                    @Suppress("UNCHECKED_CAST")
                    val sorted = (value as Map<String, Any?>).entries.sortedBy { it.key }
                    sorted.joinToString(
                        prefix = "{\n",
                        postfix = "\n$pad}",
                        separator = ",\n"
                    ) { (k, v) -> "$childPad${quoteJsonString(k)}: ${writePrettyJson(v, indent + 1)}" }
                }
            }
            else -> throw IllegalArgumentException("Karazana sanda JSON tsy fantatra")
        }
    }

    private fun quoteJsonString(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private data class JsonRawNumber(val raw: String)

    private class MiniJsonParser(private val src: String) {
        var pos = 0

        fun isAtEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length && (src[pos] == ' ' || src[pos] == '\n' || src[pos] == '\r' || src[pos] == '\t')) {
                pos++
            }
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (isAtEnd()) throw IllegalArgumentException("Tapitra tsy nampoizina ny JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Endika JSON tsy mety '${src[pos]}' @ $pos")
            }
        }

        private fun expectLiteral(lit: String, result: Any?): Any? {
            if (src.startsWith(lit, pos)) {
                pos += lit.length
                return result
            }
            throw IllegalArgumentException("Andrasana '$lit' @ $pos")
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (!isAtEnd() && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (isAtEnd() || src[pos] != '"') throw IllegalArgumentException("Key JSON tsy mety @ $pos")
                val key = parseString()
                skipWhitespace()
                if (isAtEnd() || src[pos] != ':') throw IllegalArgumentException("Andrasana ':' @ $pos")
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (isAtEnd()) throw IllegalArgumentException("Tsy mihidy ny '{'")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Andrasana ',' na '}' @ $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (!isAtEnd() && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (isAtEnd()) throw IllegalArgumentException("Tsy mihidy ny '['")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Andrasana ',' na ']' @ $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Escape tsy feno")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Unicode escape tsy feno")
                                val code = src.substring(pos, pos + 4).toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Unicode escape tsy mety")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Escape tsy fantatra '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Tsy mihidy ny string JSON")
        }

        private fun parseNumber(): JsonRawNumber {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
            if (pos < src.length && src[pos] == '.') {
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') throw IllegalArgumentException("Isa JSON tsy mety @ $pos")
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') throw IllegalArgumentException("Exposant JSON tsy mety @ $pos")
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val raw = src.substring(start, pos)
            if (raw.isEmpty() || raw == "-") throw IllegalArgumentException("Isa JSON tsy mety @ $start")
            return JsonRawNumber(raw)
        }
    }
}
