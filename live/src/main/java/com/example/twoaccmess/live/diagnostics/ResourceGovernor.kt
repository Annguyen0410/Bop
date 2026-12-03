package com.example.twoaccmess.live.diagnostics

import com.example.twoaccmess.live.data.QualityPreset

enum class LoadLevel {
    NORMAL,
    REDUCED,
    CRITICAL,
}

data class ResourceSignals(
    val thermalStatus: Int = 0,
    val availableRamMb: Long = 4096,
    val totalRamMb: Long = 12288,
    val maxAvcInstances: Int = 8,
)

data class ResourceDecision(
    val level: LoadLevel = LoadLevel.NORMAL,
    val maxConcurrentNativePlayers: Int = 4,
    val qualityCap: QualityPreset? = null,
    val reason: String? = null,
) {
    val isDegraded: Boolean
        get() = level != LoadLevel.NORMAL
}

/**
 * Quyết định mức tải cho phép dựa trên nhiệt độ, RAM còn trống và số decoder AVC.
 * Thuần logic để unit test; không đọc cảm biến trực tiếp.
 */
class ResourceGovernor {

    fun evaluate(signals: ResourceSignals): ResourceDecision {
        val optimalSlots = if (signals.maxAvcInstances > 0) {
            signals.maxAvcInstances.coerceAtMost(4)
        } else {
            1
        }
        val ramFloorMb = (signals.totalRamMb * 0.06).toLong().coerceAtLeast(180L)
        val ramLowMb = (signals.totalRamMb * 0.12).toLong().coerceAtLeast(320L)

        if (signals.thermalStatus >= THERMAL_CRITICAL || signals.availableRamMb < ramFloorMb) {
            return ResourceDecision(
                level = LoadLevel.CRITICAL,
                maxConcurrentNativePlayers = 1,
                qualityCap = QualityPreset.P360,
                reason = "Thiết bị quá nóng hoặc thiếu RAM nghiêm trọng: chỉ giữ 1 luồng native ở 360p.",
            )
        }

        val decoderLimited = signals.maxAvcInstances in 1..2
        if (signals.thermalStatus >= THERMAL_SEVERE || signals.availableRamMb < ramLowMb || decoderLimited) {
            return ResourceDecision(
                level = LoadLevel.REDUCED,
                maxConcurrentNativePlayers = optimalSlots.coerceAtMost(2).coerceAtLeast(1),
                qualityCap = QualityPreset.P360,
                reason = if (decoderLimited) {
                    "Thiết bị chỉ báo ${signals.maxAvcInstances} decoder AVC: giảm số luồng native đồng thời."
                } else {
                    "Thiết bị nóng hoặc thiếu RAM: giảm số luồng native và hạ chất lượng về 360p."
                },
            )
        }

        return ResourceDecision(
            level = LoadLevel.NORMAL,
            maxConcurrentNativePlayers = optimalSlots,
            qualityCap = null,
            reason = if (optimalSlots < 4) {
                "Thiết bị báo tối đa $optimalSlots decoder AVC khả dụng."
            } else {
                null
            },
        )
    }

    private companion object {
        // PowerManager.THERMAL_STATUS_SEVERE / CRITICAL (API 29+).
        const val THERMAL_SEVERE = 3
        const val THERMAL_CRITICAL = 4
    }
}
