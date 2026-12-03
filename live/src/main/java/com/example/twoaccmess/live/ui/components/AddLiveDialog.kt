package com.example.twoaccmess.live.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.ui.theme.LiveQuadDanger
import com.example.twoaccmess.live.ui.theme.LiveQuadMuted
import com.example.twoaccmess.live.ui.theme.LiveQuadSurface
import com.example.twoaccmess.live.ui.theme.LiveQuadSurfaceHigh
import com.example.twoaccmess.live.ui.theme.LiveQuadText
import com.example.twoaccmess.live.ui.theme.LiveQuadViolet
import com.example.twoaccmess.live.viewmodel.AddLiveDraft

class AddLiveActions(
    val setType: (SourceType) -> Unit = {},
    val setUrl: (String) -> Unit = { _ -> },
    val setLabel: (String) -> Unit = { _ -> },
    val setSlot: (Int) -> Unit = {},
    val connect: () -> Unit = {},
    val dismiss: () -> Unit = {},
)

@Composable
fun AddLiveDialog(
    draft: AddLiveDraft,
    occupiedSlots: Set<Int>,
    actions: AddLiveActions,
) {
    Dialog(onDismissRequest = actions.dismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LiveQuadSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Thêm livestream",
                    color = LiveQuadText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Chọn ô, nguồn phát rồi dán URL livestream.",
                    color = LiveQuadMuted,
                    fontSize = 11.sp,
                )

                Spacer(Modifier.height(14.dp))
                FieldLabel("Ô hiển thị")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (index in 0 until 4) {
                        FilterChip(
                            selected = draft.slotIndex == index,
                            onClick = { actions.setSlot(index) },
                            label = {
                                Text(
                                    text = "Ô ${index + 1}" + if (occupiedSlots.contains(index)) " •" else "",
                                    fontSize = 11.sp,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LiveQuadViolet.copy(alpha = 0.25f),
                                selectedLabelColor = LiveQuadText,
                                labelColor = LiveQuadMuted,
                                containerColor = LiveQuadSurfaceHigh,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                FieldLabel("Nguồn phát")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (type in SourceType.CHOICES) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actions.setType(type) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = draft.type == type,
                                onClick = { actions.setType(type) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.title,
                                    color = LiveQuadText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = descriptionFor(type),
                                    color = LiveQuadMuted,
                                    fontSize = 9.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft.url,
                    onValueChange = actions.setUrl,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("URL livestream", fontSize = 11.sp) },
                    placeholder = { Text(hintFor(draft.type), fontSize = 11.sp) },
                    isError = draft.error != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { actions.connect() }),
                )
                if (draft.error != null) {
                    Text(
                        text = draft.error,
                        color = LiveQuadDanger,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = hintFor(draft.type),
                    color = LiveQuadMuted,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft.label,
                    onValueChange = actions.setLabel,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nhãn hiển thị (tùy chọn)", fontSize = 11.sp) },
                    placeholder = { Text("Ví dụ: TikTok ca sĩ A", fontSize = 11.sp) },
                )

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = actions.dismiss) {
                        Text("Hủy", color = LiveQuadMuted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = actions.connect,
                        enabled = draft.url.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LiveQuadViolet,
                            contentColor = Color(0xFF0B0C10),
                        ),
                    ) {
                        Text("Kết nối", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .background(LiveQuadSurfaceHigh, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = "TikTok có thể bắt buộc đăng nhập để xem LIVE trên web; đăng nhập một lần " +
                            "là cả 4 ô dùng chung phiên. LiveQuad chỉ dùng trang TikTok chính thức trong WebView, " +
                            "không trích xuất luồng video, không đọc cookie và không vượt qua cơ chế bảo vệ.",
                        color = LiveQuadMuted,
                        fontSize = 9.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = LiveQuadMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

private fun descriptionFor(type: SourceType): String = when (type) {
    SourceType.TIKTOK_WEB -> "Mở trang LIVE chính thức; đăng nhập một lần trong màn hình riêng, dùng chung các ô TikTok. Link chia sẻ có thể mở TikTok Lite, không vào phòng LIVE."
    SourceType.YOUTUBE_WEB -> "Mở trang LIVE/video chính thức của YouTube; ô cùng YouTube dùng chung đăng nhập Google."
    SourceType.FACEBOOK_WEB -> "Mở video/LIVE chính thức của Facebook; ô cùng Facebook dùng chung đăng nhập."
    SourceType.WEB -> "Mở trang web bất kỳ (Instagram, Kick, Twitch…). Không kiểm tra được trạng thái LIVE — chỉ báo trang đã tải."
    SourceType.HLS -> "Phát bằng ExoPlayer; cần URL .m3u8 bạn có quyền truy cập"
    SourceType.DASH -> "Phát bằng ExoPlayer; cần URL .mpd bạn có quyền truy cập"
}

private fun hintFor(type: SourceType): String = when (type) {
    SourceType.TIKTOK_WEB -> "https://www.tiktok.com/@ten-nguoi-dung/live — ưu tiên link LIVE đầy đủ; link chia sẻ có thể mở TikTok Lite"
    SourceType.YOUTUBE_WEB -> "https://www.youtube.com/@kenh/live hoặc https://www.youtube.com/watch?v=…"
    SourceType.FACEBOOK_WEB -> "https://www.facebook.com/…/videos/… hoặc link chia sẻ fb.watch/…"
    SourceType.WEB -> "https://ten-mxh-khac.com/…"
    SourceType.HLS -> "https://ví-dụ.com/live/stream.m3u8"
    SourceType.DASH -> "https://ví-dụ.com/live/manifest.mpd"
}
