package com.devpulse.data.remote

import android.util.Base64
import org.bouncycastle.crypto.digests.Blake2bDigest
import org.bouncycastle.crypto.engines.Salsa20Engine
import org.bouncycastle.crypto.engines.XSalsa20Engine
import org.bouncycastle.crypto.macs.Poly1305
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.ParametersWithIV
import org.bouncycastle.math.ec.rfc7748.X25519
import java.security.SecureRandom

/**
 * Pure-Java implementation of libsodium's `crypto_box_seal` (X25519 + XSalsa20-Poly1305 + Blake2b-192)
 * for encrypting GitHub Actions Secrets against the repository's public key.
 */
object SealedBoxEncryptor {

    fun sealToBase64(plainText: String, recipientPublicKeyBase64: String): String {
        val recipientPk = Base64.decode(recipientPublicKeyBase64.trim(), Base64.DEFAULT)
        require(recipientPk.size == 32) { "Invalid GitHub Actions public key length" }

        val random = SecureRandom()
        val ephemeralSk = ByteArray(32).also { random.nextBytes(it) }
        val ephemeralPk = ByteArray(32)
        X25519.scalarMultBase(ephemeralSk, 0, ephemeralPk, 0)

        // 1. Shared secret via X25519
        val sharedSecret = ByteArray(32)
        X25519.scalarMult(ephemeralSk, 0, recipientPk, 0, sharedSecret, 0)

        // 2. HSalsa20(sharedSecret, 0_16) -> box key
        val boxKey = hsalsa20(sharedSecret, ByteArray(16))

        // 3. Nonce = Blake2b-192(ephemeralPk || recipientPk)
        val nonce = ByteArray(24)
        val blake = Blake2bDigest(192)
        blake.update(ephemeralPk, 0, 32)
        blake.update(recipientPk, 0, 32)
        blake.doFinal(nonce, 0)

        // 4. NaCl secretbox (XSalsa20-Poly1305): first 32 bytes of keystream = Poly1305 one-time key
        val msgBytes = plainText.toByteArray(Charsets.UTF_8)
        val zeroPrefixAndMsg = ByteArray(32 + msgBytes.size)
        System.arraycopy(msgBytes, 0, zeroPrefixAndMsg, 32, msgBytes.size)

        val streamOut = ByteArray(zeroPrefixAndMsg.size)
        val xsalsa = XSalsa20Engine()
        xsalsa.init(true, ParametersWithIV(KeyParameter(boxKey), nonce))
        xsalsa.processBytes(zeroPrefixAndMsg, 0, zeroPrefixAndMsg.size, streamOut, 0)

        val polyKey = streamOut.copyOfRange(0, 32)
        val cipherText = streamOut.copyOfRange(32, streamOut.size)

        val mac = ByteArray(16)
        val poly1305 = Poly1305()
        poly1305.init(KeyParameter(polyKey))
        poly1305.update(cipherText, 0, cipherText.size)
        poly1305.doFinal(mac, 0)

        // 5. Output = ephemeralPk (32) || mac (16) || cipherText
        val sealed = ByteArray(32 + 16 + cipherText.size)
        System.arraycopy(ephemeralPk, 0, sealed, 0, 32)
        System.arraycopy(mac, 0, sealed, 32, 16)
        System.arraycopy(cipherText, 0, sealed, 48, cipherText.size)

        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun hsalsa20(key: ByteArray, input16: ByteArray): ByteArray {
        val state = IntArray(16)
        // "expand 32-byte k"
        state[0] = 0x61707865
        state[5] = 0x3320646e
        state[10] = 0x79622d32
        state[15] = 0x6b206574

        state[1] = le32(key, 0)
        state[2] = le32(key, 4)
        state[3] = le32(key, 8)
        state[4] = le32(key, 12)
        state[11] = le32(key, 16)
        state[12] = le32(key, 20)
        state[13] = le32(key, 24)
        state[14] = le32(key, 28)

        state[6] = le32(input16, 0)
        state[7] = le32(input16, 4)
        state[8] = le32(input16, 8)
        state[9] = le32(input16, 12)

        val x = state.copyOf()
        Salsa20Engine.salsaCore(20, x, state)
        // Note: salsaCore adds initial state; for HSalsa20 we want pure rounds without feed-forward
        // Wait: Salsa20Engine.salsaCore adds x[i] + state[i]. Subtracting x[i] recovers pure rounds!
        val out = ByteArray(32)
        putLe32(out, 0, state[0] - x[0])
        putLe32(out, 4, state[5] - x[5])
        putLe32(out, 8, state[10] - x[10])
        putLe32(out, 12, state[15] - x[15])
        putLe32(out, 16, state[6] - x[6])
        putLe32(out, 20, state[7] - x[7])
        putLe32(out, 24, state[8] - x[8])
        putLe32(out, 28, state[9] - x[9])
        return out
    }

    private fun le32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xff) or
            ((b[off + 1].toInt() and 0xff) shl 8) or
            ((b[off + 2].toInt() and 0xff) shl 16) or
            ((b[off + 3].toInt() and 0xff) shl 24)

    private fun putLe32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xff).toByte()
        b[off + 1] = ((v ushr 8) and 0xff).toByte()
        b[off + 2] = ((v ushr 16) and 0xff).toByte()
        b[off + 3] = ((v ushr 24) and 0xff).toByte()
    }
}
