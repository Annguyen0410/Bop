package com.example.twoaccmess.live.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.os.PowerManager
import android.view.Display
import java.util.Locale

data class DecoderSummary(
    val codecName: String,
    val maxInstances: Int,
    val hardwareAccelerated: Boolean,
)

data class DeviceCapabilities(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val displayRefreshRateHz: Float,
    val avcDecoders: List<DecoderSummary>,
    val hevcDecoders: List<DecoderSummary>,
    val maxAvcInstances: Int,
    val maxHevcInstances: Int,
    val recommendedSlotCount: Int,
    val isGalaxyS21Ultra: Boolean,
    val thermalStatus: Int,
) {
    companion object {
        /** Giá trị dùng cho preview/test khi chưa đọc được thiết bị. */
        val UNKNOWN = DeviceCapabilities(
            manufacturer = "—",
            model = "—",
            androidRelease = "—",
            sdkInt = 0,
            totalRamMb = 0,
            availableRamMb = 0,
            displayRefreshRateHz = 0f,
            avcDecoders = emptyList(),
            hevcDecoders = emptyList(),
            maxAvcInstances = 0,
            maxHevcInstances = 0,
            recommendedSlotCount = 1,
            isGalaxyS21Ultra = false,
            thermalStatus = -1,
        )
    }
}

/**
 * Nguồn thông tin thiết bị cho ViewModel. Cho phép unit test thay bằng fake
 * mà không cần Android framework.
 */
interface DeviceInfoProvider {
    fun readCapabilities(): DeviceCapabilities
    fun readResourceSignals(maxAvcInstances: Int): ResourceSignals
}

/**
 * Đọc khả năng thực tế của thiết bị bằng MediaCodecList, RAM và display.
 * Không giả định 4 luồng luôn giải mã được.
 */
class DeviceCapabilityChecker(private val context: Context) : DeviceInfoProvider {

    override fun readCapabilities(): DeviceCapabilities {
        val codecInfos = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.toList()
        }.getOrDefault(emptyList())

        val avc = decodersFor(codecInfos, "video/avc")
        val hevc = decodersFor(codecInfos, "video/hevc")
        val maxAvcInstances = avc.filter { it.hardwareAccelerated }
            .maxOfOrNull { it.maxInstances }
            ?.takeIf { it > 0 }
            ?: (avc.maxOfOrNull { it.maxInstances } ?: 0)
        val maxHevcInstances = hevc.maxOfOrNull { it.maxInstances } ?: 0
        val memory = readMemory()

        return DeviceCapabilities(
            manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.titlecase(Locale.US) },
            model = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            totalRamMb = memory.first / MEGABYTE,
            availableRamMb = memory.second / MEGABYTE,
            displayRefreshRateHz = currentRefreshRate(),
            avcDecoders = avc,
            hevcDecoders = hevc,
            maxAvcInstances = maxAvcInstances,
            maxHevcInstances = maxHevcInstances,
            recommendedSlotCount = recommendedSlots(maxAvcInstances),
            isGalaxyS21Ultra = Build.MODEL.orEmpty().uppercase(Locale.US).startsWith("SM-G998"),
            thermalStatus = thermalStatus(),
        )
    }

    override fun readResourceSignals(maxAvcInstances: Int): ResourceSignals {
        val memory = readMemory()
        return ResourceSignals(
            thermalStatus = thermalStatus(),
            availableRamMb = memory.second / MEGABYTE,
            totalRamMb = memory.first / MEGABYTE,
            maxAvcInstances = maxAvcInstances,
        )
    }

    private fun decodersFor(
        codecInfos: List<MediaCodecInfo>,
        mimeType: String,
    ): List<DecoderSummary> = codecInfos
        .filter { !it.isEncoder && it.supportedTypes.contains(mimeType) }
        .mapNotNull { info ->
            val capabilities = runCatching { info.getCapabilitiesForType(mimeType) }.getOrNull()
                ?: return@mapNotNull null
            DecoderSummary(
                codecName = info.name,
                maxInstances = capabilities.maxSupportedInstances,
                hardwareAccelerated = isHardware(info),
            )
        }

    private fun isHardware(info: MediaCodecInfo): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated
        } else {
            val name = info.name.lowercase(Locale.US)
            !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
        }

    private fun recommendedSlots(maxAvcInstances: Int): Int {
        if (maxAvcInstances <= 0) return 1
        return maxAvcInstances.coerceAtMost(4)
    }

    private fun readMemory(): Pair<Long, Long> {
        val info = ActivityManager.MemoryInfo()
        runCatching {
            context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
        }
        return info.totalMem to info.availMem
    }

    private fun currentRefreshRate(): Float = runCatching {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        display?.mode?.refreshRate ?: display?.refreshRate ?: 0f
    }.getOrDefault(0f)

    private fun thermalStatus(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return -1
        return runCatching {
            context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: -1
        }.getOrDefault(-1)
    }

    private companion object {
        const val MEGABYTE = 1024L * 1024L
    }
}
