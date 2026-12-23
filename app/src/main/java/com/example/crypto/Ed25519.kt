package com.example.crypto

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin RFC 8032 Ed25519 digital signature implementation.
 * Works identically on Android API 24-37 and plain JVM unit tests with zero external dependencies.
 */
object Ed25519 {

    private val TWO = BigInteger.valueOf(2)
    private val THREE = BigInteger.valueOf(3)
    private val FOUR = BigInteger.valueOf(4)
    private val FIVE = BigInteger.valueOf(5)
    private val EIGHT = BigInteger.valueOf(8)

    // Field prime p = 2^255 - 19
    private val P: BigInteger = TWO.pow(255).subtract(BigInteger.valueOf(19))

    // Subgroup order L = 2^252 + 27742317777372353535851937790883648493
    private val L: BigInteger = TWO.pow(252)
        .add(BigInteger("27742317777372353535851937790883648493"))

    // Curve parameter d = -121665 / 121666 mod p
    private val D: BigInteger = BigInteger.valueOf(-121665)
        .multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P)

    // sqrt(-1) mod p = 2^((p-1)/4) mod p
    private val SQRT_M1: BigInteger = TWO.modPow(P.subtract(BigInteger.ONE).divide(FOUR), P)

    private val P_MINUS_2 = P.subtract(TWO)
    private val P_PLUS_3_DIV_8 = P.add(THREE).divide(EIGHT)

    // Base point B = (Bx, By) in extended homogeneous coordinates (X, Y, Z, T)
    private val BASE_POINT: ExtPoint by lazy {
        val by = FOUR.multiply(FIVE.modInverse(P)).mod(P)
        val bx = recoverX(by, 0) ?: error("Invalid Ed25519 base point")
        ExtPoint(bx, by, BigInteger.ONE, bx.multiply(by).mod(P))
    }

    private val IDENTITY = ExtPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)

    data class KeyPairBytes(
        val seed32: ByteArray,
        val publicKey32: ByteArray,
    )

    private class ExtPoint(
        val x: BigInteger,
        val y: BigInteger,
        val z: BigInteger,
        val t: BigInteger,
    )

    fun generateKeyPair(random: SecureRandom = SecureRandom()): KeyPairBytes {
        val seed = ByteArray(32)
        random.nextBytes(seed)
        val pub = derivePublicKey(seed)
        return KeyPairBytes(seed, pub)
    }

    fun derivePublicKey(seed32: ByteArray): ByteArray {
        require(seed32.size == 32) { "Ed25519 seed tokony ho 32 bytes (nahita ${seed32.size})" }
        val h = sha512(seed32)
        val scalar = clampAndDecodeScalar(h.copyOfRange(0, 32))
        val point = scalarMult(scalar, BASE_POINT)
        return encodePoint(point)
    }

    /**
     * Accepts either a 32-byte seed or a 64-byte RFC 8032 secret key (seed || publicKey).
     */
    fun sign(message: ByteArray, secretKey: ByteArray): ByteArray {
        val seed32 = when (secretKey.size) {
            32 -> secretKey
            64 -> secretKey.copyOfRange(0, 32)
            else -> throw IllegalArgumentException(
                "Ed25519 private key tokony ho 32 bytes (seed) na 64 bytes (nahita ${secretKey.size})"
            )
        }
        val h = sha512(seed32)
        val a = clampAndDecodeScalar(h.copyOfRange(0, 32))
        val prefix = h.copyOfRange(32, 64)
        val pubKey = encodePoint(scalarMult(a, BASE_POINT))

        val rHash = sha512(concat(prefix, message))
        val r = decodeLittleEndian(rHash).mod(L)
        val rPoint = encodePoint(scalarMult(r, BASE_POINT))

        val kHash = sha512(concat(rPoint, pubKey, message))
        val k = decodeLittleEndian(kHash).mod(L)
        val s = r.add(k.multiply(a)).mod(L)
        val sBytes = encodeLittleEndian32(s)

        return concat(rPoint, sBytes)
    }

    /**
     * Strict RFC 8032 Ed25519 verification. Returns false on invalid encoding, wrong lengths,
     * non-canonical S >= L, or points not on the curve.
     */
    fun verify(message: ByteArray, signature64: ByteArray, publicKey32: ByteArray): Boolean {
        if (signature64.size != 64 || publicKey32.size != 32) return false
        val aPoint = decodePoint(publicKey32) ?: return false
        val rBytes = signature64.copyOfRange(0, 32)
        val rPoint = decodePoint(rBytes) ?: return false
        val sBytes = signature64.copyOfRange(32, 64)
        val s = decodeLittleEndian(sBytes)
        if (s >= L || s < BigInteger.ZERO) return false

        val kHash = sha512(concat(rBytes, publicKey32, message))
        val k = decodeLittleEndian(kHash).mod(L)

        // Check [8][S]B == [8]R + [8][k]A (cofactored verification per RFC 8032 §5.1.7)
        val lhs = scalarMult(s, BASE_POINT)
        val rhs = pointAdd(rPoint, scalarMult(k, aPoint))
        val diff = pointAdd(lhs, pointNegate(rhs))
        val scaled = scalarMult(EIGHT, diff)
        return isIdentity(scaled)
    }

    private fun isIdentity(pt: ExtPoint): Boolean {
        val xMod = pt.x.mod(P)
        val yMinusZ = pt.y.subtract(pt.z).mod(P)
        return xMod.signum() == 0 && yMinusZ.signum() == 0
    }

    private fun pointNegate(pt: ExtPoint): ExtPoint =
        ExtPoint(P.subtract(pt.x).mod(P), pt.y, pt.z, P.subtract(pt.t).mod(P))

    private fun pointAdd(p1: ExtPoint, p2: ExtPoint): ExtPoint {
        val a = p1.y.subtract(p1.x).multiply(p2.y.subtract(p2.x)).mod(P)
        val b = p1.y.add(p1.x).multiply(p2.y.add(p2.x)).mod(P)
        val c = p1.t.multiply(TWO).multiply(D).multiply(p2.t).mod(P)
        val d = p1.z.multiply(TWO).multiply(p2.z).mod(P)
        val e = b.subtract(a).mod(P)
        val f = d.subtract(c).mod(P)
        val g = d.add(c).mod(P)
        val h = b.add(a).mod(P)
        return ExtPoint(
            x = e.multiply(f).mod(P),
            y = g.multiply(h).mod(P),
            z = f.multiply(g).mod(P),
            t = e.multiply(h).mod(P),
        )
    }

    private fun pointDouble(p1: ExtPoint): ExtPoint = pointAdd(p1, p1)

    private fun scalarMult(k: BigInteger, point: ExtPoint): ExtPoint {
        var result = IDENTITY
        var addend = point
        var n = k
        while (n.signum() > 0) {
            if (n.testBit(0)) {
                result = pointAdd(result, addend)
            }
            addend = pointDouble(addend)
            n = n.shiftRight(1)
        }
        return result
    }

    private fun encodePoint(pt: ExtPoint): ByteArray {
        val zInv = pt.z.modPow(P_MINUS_2, P)
        val x = pt.x.multiply(zInv).mod(P)
        val y = pt.y.multiply(zInv).mod(P)
        val out = encodeLittleEndian32(y)
        if (x.testBit(0)) {
            out[31] = (out[31].toInt() or 0x80).toByte()
        }
        return out
    }

    private fun decodePoint(bytes: ByteArray): ExtPoint? {
        if (bytes.size != 32) return null
        val copy = bytes.copyOf()
        val xSign = (copy[31].toInt() ushr 7) and 1
        copy[31] = (copy[31].toInt() and 0x7F).toByte()
        val y = decodeLittleEndian(copy)
        if (y >= P) return null
        val x = recoverX(y, xSign) ?: return null
        return ExtPoint(x, y, BigInteger.ONE, x.multiply(y).mod(P))
    }

    private fun recoverX(y: BigInteger, sign: Int): BigInteger? {
        if (y >= P) return null
        val y2 = y.multiply(y).mod(P)
        // x^2 = (y^2 - 1) / (d*y^2 + 1) mod p
        val num = y2.subtract(BigInteger.ONE).mod(P)
        val den = D.multiply(y2).add(BigInteger.ONE).mod(P)
        val x2 = num.multiply(den.modPow(P_MINUS_2, P)).mod(P)
        if (x2.signum() == 0) {
            return if (sign == 1) null else BigInteger.ZERO
        }
        var x = x2.modPow(P_PLUS_3_DIV_8, P)
        val check = x.multiply(x).mod(P)
        if (check != x2) {
            x = x.multiply(SQRT_M1).mod(P)
        }
        if (x.multiply(x).mod(P) != x2) return null
        if ((x.testBit(0) && sign == 0) || (!x.testBit(0) && sign == 1)) {
            x = P.subtract(x)
        }
        return x
    }

    private fun clampAndDecodeScalar(first32: ByteArray): BigInteger {
        val clamped = first32.copyOf()
        clamped[0] = (clamped[0].toInt() and 248).toByte()
        clamped[31] = (clamped[31].toInt() and 127).toByte()
        clamped[31] = (clamped[31].toInt() or 64).toByte()
        return decodeLittleEndian(clamped)
    }

    private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
        val be = ByteArray(bytes.size)
        for (i in bytes.indices) {
            be[i] = bytes[bytes.size - 1 - i]
        }
        return BigInteger(1, be)
    }

    private fun encodeLittleEndian32(v: BigInteger): ByteArray {
        val out = ByteArray(32)
        val be = v.toByteArray()
        var outIdx = 0
        for (i in be.size - 1 downTo 0) {
            if (outIdx >= 32) break
            out[outIdx++] = be[i]
        }
        return out
    }

    private fun sha512(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-512").digest(input)

    private fun concat(vararg arrays: ByteArray): ByteArray {
        val total = arrays.sumOf { it.size }
        val out = ByteArray(total)
        var pos = 0
        for (arr in arrays) {
            arr.copyInto(out, pos)
            pos += arr.size
        }
        return out
    }
}
