package com.example.twoaccmess.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Logic mã hoá của két mật khẩu chạy trên JVM bằng khoá AES tạm — cùng đường code với
 * khoá Android Keystore trên máy thật. Pin: bản mã là `v1:iv:data`, IV khác nhau mỗi lần,
 * sai khoá/sửa dữ liệu là thất bại chứ không âm thầm cho ra sai.
 */
class VaultCryptoTest {

    private val key: SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val crypto = VaultCrypto { key }

    @Test
    fun sealThenOpenRoundTrips() {
        val sealed = crypto.seal("mat-khau-bi-mat-123")
        assertTrue(VaultCrypto.isSealedFormat(sealed))
        assertEquals("mat-khau-bi-mat-123", crypto.open(sealed))
    }

    @Test
    fun everySealUsesAFreshIv() {
        val first = crypto.seal("cung-mat-khau")
        val second = crypto.seal("cung-mat-khau")
        // Cùng dữ liệu nhưng bản mã khác nhau (IV ngẫu nhiên) — không dò được mẫu.
        assertTrue(first != second)
        assertEquals(crypto.open(first), crypto.open(second))
    }

    @Test
    fun tamperedCiphertextFailsInsteadOfReturningWrongPassword() {
        val sealed = crypto.seal("mat-khau")
        val parts = sealed.split(':')
        // Change the first base64 character, which always changes real ciphertext bits. Replacing the
        // last character was flaky: when only the unused padding bits of the final base64 character
        // change, the decoded ciphertext is identical and GCM correctly accepts it.
        val first = parts[2].first()
        val replacement = if (first == 'A') 'B' else 'A'
        val flipped = parts[0] + ':' + parts[1] + ':' + replacement + parts[2].drop(1)
        assertTrue(flipped != sealed)
        val result = runCatching { crypto.open(flipped) }
        assertTrue(result.isFailure)
    }

    @Test
    fun wrongKeyFails() {
        val sealed = crypto.seal("mat-khau")
        val other = VaultCrypto {
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        }
        assertTrue(runCatching { other.open(sealed) }.isFailure)
    }

    @Test
    fun formatCheckAcceptsOnlySealedStrings() {
        assertTrue(VaultCrypto.isSealedFormat("v1:abc:def"))
        assertFalse(VaultCrypto.isSealedFormat(null))
        assertFalse(VaultCrypto.isSealedFormat("mat-khau-tho"))
        assertFalse(VaultCrypto.isSealedFormat("v2:abc:def"))
    }

    @Test
    fun unicodePasswordsRoundTripThroughThePureKotlinBase64Codec() {
        val secret = "mật-khẩu-🔐-tiếngViệt"
        val sealed = crypto.seal(secret)
        assertEquals(secret, crypto.open(sealed))
        val parts = sealed.split(':')
        assertEquals(3, parts.size)
        // The IV is 12 bytes: 16 unpadded base64 characters; no java.util.Base64 (API 26) is involved.
        assertEquals(16, parts[1].length)
        assertTrue(parts[1].all { it.isLetterOrDigit() || it == '+' || it == '/' })
    }

    @Test
    fun malformedBase64FailsInsteadOfDecryptingGarbage() {
        assertTrue(runCatching { crypto.open("v1:!!!!:!!!!") }.isFailure)
        assertTrue(runCatching { crypto.open("v1:abc:def") }.isFailure)
    }
}