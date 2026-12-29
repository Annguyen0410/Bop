package com.example.twoaccmess.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Két mật khẩu: codec JSON đọc/ghi tròn trịa, bản lưu KHÔNG bao giờ chứa mật khẩu thô,
 * và thao tác thêm/xoá hoạt động trên file thật (TemporaryFolder).
 */
class EmailVaultTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // Một khoá cho mỗi test: lazy để TemporaryFolder đã tạo thư mục, và mọi lời gọi
    // upsert/reveal dùng cùng một khoá như trên máy thật.
    private val testKey: SecretKey by lazy {
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }

    private val vault: EmailVault by lazy {
        EmailVault(tmp.root.resolve("vault.json"), VaultCrypto { testKey })
    }

    @Test
    fun codecRoundTripsEntries() {
        val entries = listOf(
            EmailCredential("id-1", "a@example.com", "v1:iv:data", "tài khoản chính", 100L),
            EmailCredential("id-2", "b@example.com", "v1:iv:data2", "", 200L),
        )
        val decoded = EmailVaultCodec.decode(EmailVaultCodec.encode(entries))
        assertEquals(entries, decoded)
    }

    @Test
    fun savedFileNeverContainsTheRawPassword() {
        val vault = this.vault
        var entries = vault.upsert(emptyList(), "An@Example.com", "mat-khau-rat-bi-mat", "chính")
        vault.save(entries)
        val onDisk = tmp.root.resolve("vault.json").readText(Charsets.UTF_8)
        assertTrue(onDisk.contains("an@example.com"))
        assertTrue(!onDisk.contains("mat-khau-rat-bi-mat"))
        // The atomic write leaves no temporary file behind.
        assertTrue(!tmp.root.resolve("vault.json.tmp").exists())
        // Mật khẩu mở lại được qua két.
        entries = vault.load()
        assertEquals(1, entries.size)
        assertEquals("an@example.com", entries[0].email) // chuẩn hoá chữ thường
        assertEquals("mat-khau-rat-bi-mat", vault.reveal(entries[0]))
    }

    @Test
    fun upsertReplacesByEmailAndDeleteRemoves() {
        val vault = this.vault
        var entries = vault.upsert(emptyList(), "a@example.com", "mat-khau-1", "")
        entries = vault.upsert(entries, "A@example.com", "mat-khau-2", "cập nhật")
        assertEquals(1, entries.size)
        assertEquals("mat-khau-2", vault.reveal(entries[0]))
        assertEquals("cập nhật", entries[0].label)

        entries = vault.delete(entries, entries[0].id)
        assertTrue(entries.isEmpty())
    }

    @Test
    fun decoderSkipsBrokenRowsInsteadOfDroppingTheWholeFile() {
        val json = """
            {"version":1,"entries":[
              {"id":"ok","email":"a@example.com","cipher":"v1:iv:data","label":"","updatedAt":1},
              {"id":"bad","email":"b@example.com","cipher":"plaintext-not-sealed"},
              {"id":"empty","email":"","cipher":"v1:iv:data"}
            ]}
        """.trimIndent()
        val decoded = EmailVaultCodec.decode(json)
        assertEquals(listOf("a@example.com"), decoded.map { it.email })
    }
}