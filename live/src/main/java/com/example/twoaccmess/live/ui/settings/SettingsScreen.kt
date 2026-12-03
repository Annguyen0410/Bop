package com.example.twoaccmess.live.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.twoaccmess.live.data.QualityPreset
import com.example.twoaccmess.live.diagnostics.DeviceCapabilities
import com.example.twoaccmess.live.diagnostics.SlotDiagnostics
import com.example.twoaccmess.live.ui.components.ControlIcon
import com.example.twoaccmess.live.ui.components.Glyph
import com.example.twoaccmess.live.ui.theme.LiveQuadBackground
import com.example.twoaccmess.live.ui.theme.LiveQuadCyan
import com.example.twoaccmess.live.ui.theme.LiveQuadDanger
import com.example.twoaccmess.live.ui.theme.LiveQuadMuted
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.ui.theme.LiveQuadOutline
import com.example.twoaccmess.live.ui.theme.LiveQuadSurface
import com.example.twoaccmess.live.ui.theme.LiveQuadSurfaceHigh
import com.example.twoaccmess.live.ui.theme.LiveQuadText
import com.example.twoaccmess.live.ui.theme.LiveQuadViolet
import com.example.twoaccmess.live.viewmodel.LiveQuadUiState

class SettingsActions(
    val back: () -> Unit = {},
    val setQuality: (QualityPreset) -> Unit = {},
    val setAutoReconnect: (Boolean) -> Unit = {},
    val setAutoSave: (Boolean) -> Unit = {},
    val setDataSaver: (Boolean) -> Unit = {},
    val setSingleAudioOnly: (Boolean) -> Unit = {},
    val setDesktopWebLayout: (Boolean) -> Unit = {},
    val stopAllPlayers: () -> Unit = {},
    val closeAll: () -> Unit = {},
    val saveNow: () -> Unit = {},
    val refreshCapabilities: () -> Unit = {},
    // Mở màn hình đăng nhập của đúng nền tảng (TikTok/YouTube/Facebook) — mỗi nền tảng
    // đăng nhập một lần, các ô cùng nền tảng dùng chung phiên WebView.
    val login: (SourceType) -> Unit = {},
)

@Composable
fun SettingsScreen(
    uiState: LiveQuadUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LiveQuadBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = actions.back) {
                Glyph(ControlIcon.BACK, tint = LiveQuadCyan)
                Spacer(Modifier.width(4.dp))
                Text("Quay lại", color = LiveQuadCyan, fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "Cài đặt",
                color = LiveQuadText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = actions.refreshCapabilities) {
                Text("Làm mới", color = LiveQuadMuted, fontSize = 11.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SettingsCard {
                    SectionTitle("Tài khoản các nền tảng")
                    Text(
                        text = "TikTok bắt buộc đăng nhập để xem LIVE trên web; YouTube/Facebook có thể yêu cầu " +
                            "đăng nhập với LIVE hạn chế. Mỗi nền tảng đăng nhập một lần, các ô cùng nền tảng dùng " +
                            "chung phiên; cookie được WebView lưu cục bộ, app không đọc cookie/mật khẩu.",
                        color = LiveQuadMuted,
                        fontSize = 10.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    PlatformLoginButton("Đăng nhập TikTok", SourceType.TIKTOK_WEB, actions.login)
                    PlatformLoginButton("Đăng nhập YouTube", SourceType.YOUTUBE_WEB, actions.login)
                    PlatformLoginButton("Đăng nhập Facebook", SourceType.FACEBOOK_WEB, actions.login)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(
                        title = "Ưu tiên giao diện desktop",
                        subtitle = "Bật (mặc định) để dùng giao diện desktop cho cả lưới 2×2 và chế độ một ô, có cột chat bên phải. Tắt để dùng layout điện thoại vừa màn hình hơn, nhưng TikTok có thể trả preview và bạn cần chạm vào thẻ LIVE.",
                        checked = uiState.settings.desktopWebLayout,
                        onCheckedChange = actions.setDesktopWebLayout,
                    )
                    Text(
                        text = "Khi xem một ô, nút “Bình luận” chuyển riêng ô đó sang layout mobile để thử gửi comment; bấm “Xem desktop” để quay lại. Các ô khác không đổi.",
                        color = LiveQuadMuted,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Chất lượng video mặc định")
                    for (preset in QualityPreset.entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actions.setQuality(preset) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = uiState.settings.qualityPreset == preset,
                                onClick = { actions.setQuality(preset) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.displayName +
                                        if (uiState.settings.dataSaverMode && preset != QualityPreset.P360) {
                                            " (bị hạ xuống 360p do tiết kiệm tài nguyên)"
                                        } else {
                                            ""
                                        },
                                    color = LiveQuadText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = preset.description,
                                    color = LiveQuadMuted,
                                    fontSize = 9.sp,
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Kết nối & lưu trữ")
                    SwitchRow(
                        title = "Tự động kết nối lại",
                        subtitle = "Thử lại với backoff khi mất mạng hoặc player lỗi (tối đa ${uiState.settings.reconnectMaxAttempts} lần)",
                        checked = uiState.settings.autoReconnect,
                        onCheckedChange = actions.setAutoReconnect,
                    )
                    SwitchRow(
                        title = "Tự động lưu danh sách",
                        subtitle = "Lưu URL và vị trí ô vào DataStore mỗi khi thay đổi",
                        checked = uiState.settings.autoSaveSlots,
                        onCheckedChange = actions.setAutoSave,
                    )
                    SwitchRow(
                        title = "Chế độ tiết kiệm tài nguyên",
                        subtitle = "Luôn dùng 360p và hạn chế số luồng khi thiết bị nóng",
                        checked = uiState.settings.dataSaverMode,
                        onCheckedChange = actions.setDataSaver,
                    )
                    SwitchRow(
                        title = "Chỉ một nguồn âm thanh",
                        subtitle = "Tự mute ô cũ khi bật tiếng ô khác; video vẫn phát. Tắt để nghe nhiều nguồn cùng lúc",
                        checked = uiState.settings.singleAudioOnly,
                        onCheckedChange = actions.setSingleAudioOnly,
                    )
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Thiết bị & codec")
                    val capabilities = uiState.capabilities ?: DeviceCapabilities.UNKNOWN
                    InfoRow("Thiết bị", "${capabilities.manufacturer} ${capabilities.model}")
                    InfoRow("Android", "${capabilities.androidRelease} (API ${capabilities.sdkInt})")
                    InfoRow("RAM", "${capabilities.totalRamMb} MB · còn ${capabilities.availableRamMb} MB")
                    InfoRow("Tần số quét", "${capabilities.displayRefreshRateHz.toInt()} Hz")
                    InfoRow("Decoder AVC tối đa", capabilities.maxAvcInstances.toString())
                    InfoRow("Decoder HEVC tối đa", capabilities.maxHevcInstances.toString())
                    InfoRow("Luồng khuyến nghị", "${capabilities.recommendedSlotCount} / 4")
                    InfoRow("Galaxy S21 Ultra", if (capabilities.isGalaxyS21Ultra) "Có · preset 360p" else "Không")
                    InfoRow("Nhiệt độ", thermalLabel(capabilities.thermalStatus))
                    val decoders = capabilities.avcDecoders.take(3)
                    if (decoders.isNotEmpty()) {
                        HorizontalDivider(color = LiveQuadOutline, modifier = Modifier.padding(vertical = 6.dp))
                        for (decoder in decoders) {
                            InfoRow(
                                decoder.codecName.take(28),
                                "${decoder.maxInstances} inst · ${if (decoder.hardwareAccelerated) "HW" else "SW"}",
                            )
                        }
                    }
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Chẩn đoán theo ô")
                    val occupied = uiState.slots.filter { it.source != null }
                    if (occupied.isEmpty()) {
                        Text(
                            text = "Chưa có nguồn phát nào.",
                            color = LiveQuadMuted,
                            fontSize = 10.sp,
                        )
                    } else {
                        for (slot in occupied) {
                            val diagnostics = uiState.diagnostics[slot.index] ?: SlotDiagnostics()
                            InfoRow(
                                "Ô ${slot.index + 1} · ${slot.source?.label}",
                                "${diagnostics.droppedFrames} dropped · ${diagnostics.decoderErrors} lỗi decode · " +
                                    "${diagnostics.rebufferCount} rebuffer" +
                                    if (diagnostics.videoMimeType != null) " · ${diagnostics.videoMimeType}" else "",
                            )
                        }
                    }
                    Text(
                        text = "Dropped frame và lỗi decoder lấy từ AnalyticsListener của Media3.",
                        color = LiveQuadMuted,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Điều khiển toàn bộ")
                    OutlinedButton(
                        onClick = actions.stopAllPlayers,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text("Dừng toàn bộ player", color = LiveQuadText, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = actions.closeAll,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text("Đóng toàn bộ livestream", color = LiveQuadDanger, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = actions.saveNow,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text("Lưu danh sách ngay", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Giới hạn của TikTok WebView")
                    Text(
                        text = "• Ứng dụng chỉ tải trang tiktok.com chính thức trong WebView.\n" +
                            "• Không trích xuất URL stream, không đọc cookie/token, không inject JavaScript.\n" +
                            "• Nút loa tắt tiếng riêng từng ô WebView (cần WebView 121+); không có API tạm dừng phát.\n" +
                            "• Khi \"Chỉ một nguồn âm thanh\" bật, app tự mute WebView đang có tiếng trước khi bật tiếng ô khác; video ô cũ vẫn phát.\n" +
                            "• Ô TikTok mặc định dùng UA desktop để ưu tiên mở thẳng phòng LIVE; có thể tắt \"Ưu tiên giao diện desktop\" ở trên để dùng layout điện thoại vừa màn hình hơn (có thể phải chạm vào thẻ LIVE).\n" +
                            "• Nếu TikTok vẫn hiện preview, chạm vào video để vào phòng.\n" +
                            "• TikTok khóa gửi bình luận khi phiên LIVE đã kết thúc; hãy kiểm tra phòng còn đang LIVE và đã đăng nhập.\n" +
                            "• TikTok có thể bắt buộc đăng nhập để xem LIVE web; app chỉ mở trang đăng nhập chính thức, " +
                            "không vượt qua cơ chế bảo vệ.\n" +
                            "• TikTok có thể chặn phát đồng thời nhiều LIVE; khi đó ô hiển thị trạng thái " +
                            "\"trang đã tải\" chứ không báo \"đang phát\".",
                        color = LiveQuadMuted,
                        fontSize = 10.sp,
                    )
                }
            }

            item {
                SettingsCard {
                    SectionTitle("Quyền riêng tư")
                    Text(
                        text = "Toàn bộ cấu hình và URL được lưu cục bộ bằng DataStore. " +
                            "Ứng dụng không có backend và không gửi dữ liệu người dùng ra ngoài. " +
                            "Mật khẩu TikTok không bao giờ được lưu.",
                        color = LiveQuadMuted,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LiveQuadSurface)
            .padding(12.dp),
        content = content,
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = LiveQuadText,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = LiveQuadText, fontSize = 12.sp)
            Text(text = subtitle, color = LiveQuadMuted, fontSize = 9.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = LiveQuadMuted,
            fontSize = 10.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = LiveQuadText,
            fontSize = 10.sp,
            modifier = Modifier.weight(1.1f),
        )
    }
}

private fun thermalLabel(status: Int): String = when (status) {
    -1 -> "Không đọc được (API < 29)"
    0 -> "Nguội (NONE)"
    1 -> "Nhẹ (LIGHT)"
    2 -> "Vừa (MODERATE)"
    3 -> "Cao (SEVERE) · tự giảm tải"
    4 -> "Nghiêm trọng (CRITICAL) · chỉ 1 luồng"
    5 -> "Tắt máy (SHUTDOWN)"
    6 -> "Dưới ngưỡng (EMERGENCY)"
    else -> "Không xác định ($status)"
}

@Composable
private fun PlatformLoginButton(
    label: String,
    type: SourceType,
    login: (SourceType) -> Unit,
) {
    OutlinedButton(
        onClick = { login(type) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
    ) {
        Text(label, color = LiveQuadText, fontSize = 12.sp)
    }
    Spacer(Modifier.height(6.dp))
}
