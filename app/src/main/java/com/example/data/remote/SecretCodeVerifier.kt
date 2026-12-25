package com.example.data.remote

import java.security.MessageDigest

/**
 * Verifies the secret publish code using a salted SHA-256 digest and constant-time comparison
 * so the plain code is never exposed in source strings, hints, or logs.
 */
object SecretCodeVerifier {
    private const val SALT = "youtubems_publish_v1:"
    private const val EXPECTED_DIGEST_HEX =
        "c190ff75a3bcfa326d59aa7179fa61e1fdcb8bead70998d1d05cd43399cac042"

    fun verify(inputCode: String): Boolean {
        val trimmed = inputCode.trim()
        if (trimmed.isEmpty()) return false
        val md = MessageDigest.getInstance("SHA-256")
        val actualDigest = md.digest((SALT + trimmed).toByteArray(Charsets.UTF_8))
        val expectedBytes = hexToBytes(EXPECTED_DIGEST_HEX)
        return MessageDigest.isEqual(actualDigest, expectedBytes)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) +
                Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }
}
