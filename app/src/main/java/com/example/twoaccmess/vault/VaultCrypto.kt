package com.example.twoaccmess.vault

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Mã hoá mật khẩu email bằng AES-256-GCM. Khóa được cung cấp từ bên ngoài: trên máy thật
 * là khóa Android Keystore (không bao giờ rời vi bảo mật), trong test JVM là một khoá AES
 * sinh tạm — cùng một đường code, nên logic mã hoá được kiểm chứng đầy đủ trên JVM.
 *
 * Dạng bản mã: `v1:<iv base64>:<dữ liệu base64>` — IV ngẫu nhiên 12 byte cho mỗi lần mã hoá,
 * kèm authentication tag của GCM nên sửa một bit là giải mã thất bại (không âm thầm sai).
 */
class VaultCrypto(private val keyProvider: () -> SecretKey) {

    /** Mã hoá một chuỗi; mỗi lần gọi cho một IV mới nên cùng một mật khẩu cho ra bản mã khác nhau. */
    fun seal(plain: String): String {
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        // Ghi IV mà Cipher đã dùng (có thể khác IV truyền vào trên một số provider).
        return "$VERSION:${encode(cipher.iv)}:${encode(ciphertext)}"
    }

    /** Giải mã bản mã [seal] tạo ra; sai khoá hoặc dữ liệu bị sửa đều ném exception. */
    fun open(sealed: String): String {
        val parts = sealed.split(':')
        require(parts.size == 3 && parts[0] == VERSION) { "Dạng bản mã không được hỗ trợ." }
        val iv = decode(parts[1])
        val ciphertext = decode(parts[2])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun encode(bytes: ByteArray): String =
        Base64.getEncoder().withoutPadding().encodeToString(bytes)

    private fun decode(text: String): ByteArray =
        Base64.getDecoder().decode(text)

    companion object {
        const val VERSION = "v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
        private const val IV_BYTES = 12

        /** True khi một chuỗi đúng dạng bản mã của [seal] (dùng khi đọc file cũ). */
        fun isSealedFormat(text: String?): Boolean =
            text != null && text.startsWith("$VERSION:") && text.count { it == ':' } == 2
    }
}