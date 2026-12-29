package com.example.twoaccmess.vault

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Một tài khoản email trong két: mật khẩu lưu ở dạng bản mã, email là khoá tra cứu để
 * người dùng nhận ra tài khoản. Không ghi mật khẩu thô xuống đĩa ở bất kỳ đâu.
 */
data class EmailCredential(
    val id: String,
    val email: String,
    /** Bản mã `v1:iv:data` của mật khẩu — chỉ [VaultCrypto] mở được. */
    val sealedPassword: String,
    val label: String = "",
    val updatedAt: Long = 0L,
)

/**
 * Codec JSON của két mật khẩu. Thuần văn bản — kiểm thử trên JVM, không đụng Android.
 * Các trường lạ bị bỏ qua để file cũ/mới luôn đọc được (quy ước nâng cấp một chiều của repo).
 */
object EmailVaultCodec {
    const val VERSION = 1

    fun encode(entries: List<EmailCredential>): String {
        val root = JSONObject()
        root.put("version", VERSION)
        val array = JSONArray()
        for (entry in entries) {
            val item = JSONObject()
            item.put("id", entry.id)
            item.put("email", entry.email)
            item.put("cipher", entry.sealedPassword)
            item.put("label", entry.label)
            item.put("updatedAt", entry.updatedAt)
            array.put(item)
        }
        root.put("entries", array)
        return root.toString(2)
    }

    fun decode(json: String): List<EmailCredential> {
        if (json.isBlank()) return emptyList()
        val root = JSONObject(json)
        val array = root.optJSONArray("entries") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val email = item.optString("email")
                val cipher = item.optString("cipher")
                if (email.isEmpty() || !VaultCrypto.isSealedFormat(cipher)) continue
                add(
                    EmailCredential(
                        id = item.optString("id").ifEmpty { UUID.randomUUID().toString() },
                        email = email,
                        sealedPassword = cipher,
                        label = item.optString("label"),
                        updatedAt = item.optLong("updatedAt"),
                    ),
                )
            }
        }
    }
}

/**
 * Két mật khẩu: danh sách [EmailCredential] đọc/ghi qua một file JSON duy nhất trong
 * thư mục dữ liệu của app (không phải cache — không bao giờ bị dọn mất).
 */
class EmailVault(
    private val file: File,
    private val crypto: VaultCrypto,
) {

    fun load(): List<EmailCredential> = runCatching {
        if (!file.exists()) emptyList() else EmailVaultCodec.decode(file.readText(Charsets.UTF_8))
    }.getOrDefault(emptyList())

    /**
     * Writes the vault through a synced temporary file and an atomic rename, so a crash or kill
     * mid-write cannot truncate vault.json and lose every saved password.
     */
    fun save(entries: List<EmailCredential>) {
        val parent = file.parentFile
        parent?.mkdirs()
        val payload = EmailVaultCodec.encode(entries).toByteArray(Charsets.UTF_8)
        val temp = File(parent, "${file.name}.tmp")
        FileOutputStream(temp).use { stream ->
            stream.write(payload)
            stream.fd.sync()
        }
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Không ghi được file két mật khẩu.")
        }
    }

    /** Thêm/cập nhật một tài khoản: mật khẩu thô được mã hoá ngay tại đây. */
    fun upsert(entries: List<EmailCredential>, email: String, password: String, label: String): List<EmailCredential> {
        val normalized = email.trim().lowercase()
        val existing = entries.firstOrNull { it.email == normalized }
        val entry = EmailCredential(
            id = existing?.id ?: UUID.randomUUID().toString(),
            email = normalized,
            sealedPassword = crypto.seal(password),
            label = label.trim(),
            updatedAt = System.currentTimeMillis(),
        )
        return (entries.filterNot { it.id == entry.id } + entry).sortedBy { it.email }
    }

    fun delete(entries: List<EmailCredential>, id: String): List<EmailCredential> =
        entries.filterNot { it.id == id }

    /** Mở mật khẩu của một tài khoản; chỉ gọi khi người dùng bấm hiện/sao chép. */
    fun reveal(entry: EmailCredential): String = crypto.open(entry.sealedPassword)
}