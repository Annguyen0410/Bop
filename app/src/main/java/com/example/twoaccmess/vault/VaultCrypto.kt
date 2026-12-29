package com.example.twoaccmess.vault

import java.io.ByteArrayOutputStream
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
 * Base64 là codec thuần Kotlin (không dùng `java.util.Base64`, API 26, vì minSdk là 24).
 */
class VaultCrypto(private val keyProvider: () -> SecretKey) {

    /**
     * Mã hoá một chuỗi; mỗi lần gọi cho một IV mới nên cùng một mật khẩu cho ra bản mã khác nhau.
     * Không truyền IV tự tạo: AndroidKeyStore (mặc định bắt buộc randomized encryption) từ chối
     * IV do người gọi cung cấp và tự sinh IV, nên đọc lại IV qua `cipher.iv`.
     */
    fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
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

    private fun encode(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size * 4 + 2) / 3)
        var index = 0
        while (index < bytes.size) {
            val b0 = bytes[index++].toInt() and 0xFF
            val has1 = index < bytes.size
            val b1 = if (has1) bytes[index++].toInt() and 0xFF else 0
            val has2 = index < bytes.size
            val b2 = if (has2) bytes[index++].toInt() and 0xFF else 0
            out.append(ALPHABET[b0 ushr 2])
            out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (has1) out.append(ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            if (has2) out.append(ALPHABET[b2 and 0x3F])
        }
        return out.toString()
    }

    private fun decode(text: String): ByteArray {
        val clean = text.trimEnd('=')
        require(clean.length % 4 != 1) { "Dữ liệu base64 không hợp lệ." }
        val out = ByteArrayOutputStream(clean.length * 3 / 4)
        var index = 0
        while (index < clean.length) {
            val c0 = valueOf(clean[index++])
            val c1 = if (index < clean.length) valueOf(clean[index++]) else -1
            val c2 = if (index < clean.length) valueOf(clean[index++]) else -1
            val c3 = if (index < clean.length) valueOf(clean[index++]) else -1
            require(c1 >= 0) { "Dữ liệu base64 không hợp lệ." }
            out.write((c0 shl 2) or (c1 ushr 4))
            if (c2 >= 0) {
                out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
                if (c3 >= 0) out.write(((c2 and 0x03) shl 6) or c3)
            }
        }
        return out.toByteArray()
    }

    private fun valueOf(char: Char): Int = when (char) {
        in 'A'..'Z' -> char - 'A'
        in 'a'..'z' -> char - 'a' + 26
        in '0'..'9' -> char - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> throw IllegalArgumentException("Dữ liệu base64 không hợp lệ.")
    }

    companion object {
        const val VERSION = "v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
        private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        /** True khi một chuỗi đúng dạng bản mã của [seal] (dùng khi đọc file cũ). */
        fun isSealedFormat(text: String?): Boolean =
            text != null && text.startsWith("$VERSION:") && text.count { it == ':' } == 2
    }
}
