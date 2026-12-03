package com.example.twoaccmess.live.data

import com.example.twoaccmess.live.source.SourceType
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Mã hóa danh sách ô thành một chuỗi duy nhất để lưu trong DataStore.
 * Định dạng: `index \t type \t label \t url`, các ô cách nhau bằng xuống dòng.
 * Bản ghi hỏng bị bỏ qua thay vì làm hỏng toàn bộ danh sách.
 */
object LiveSlotCodec {

    private const val ROW_SEPARATOR = "\n"
    private const val FIELD_SEPARATOR = "\t"
    private const val FIELD_COUNT = 4

    fun encode(slots: List<LiveSlot>): String = LiveSlot.normalize(slots)
        .mapNotNull { slot ->
            val source = slot.source ?: return@mapNotNull null
            listOf(
                slot.index.toString(),
                source.type.name,
                encodeField(source.label),
                encodeField(source.url),
            ).joinToString(FIELD_SEPARATOR)
        }
        .joinToString(ROW_SEPARATOR)

    fun decode(raw: String?): List<LiveSlot> {
        if (raw.isNullOrBlank()) return LiveSlot.emptyGrid()
        val slots = raw.split(ROW_SEPARATOR).mapNotNull { row -> decodeRow(row) }
        return LiveSlot.normalize(slots)
    }

    private fun decodeRow(row: String): LiveSlot? {
        val fields = row.split(FIELD_SEPARATOR)
        if (fields.size < FIELD_COUNT) return null
        val index = fields[0].toIntOrNull() ?: return null
        if (index !in 0 until LiveSlot.COUNT) return null
        val type = runCatching { SourceType.valueOf(fields[1]) }.getOrNull() ?: return null
        val label = decodeField(fields[2]).trim()
        val url = decodeField(fields[3]).trim()
        if (url.isEmpty()) return null
        return LiveSlot(
            index = index,
            source = com.example.twoaccmess.live.source.StreamSource(
                type = type,
                url = url,
                label = label.ifEmpty { type.shortLabel },
            ),
        )
    }

    private fun encodeField(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decodeField(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
}
