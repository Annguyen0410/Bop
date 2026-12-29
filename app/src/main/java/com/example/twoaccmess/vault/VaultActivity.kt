package com.example.twoaccmess.vault

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.twoaccmess.ui.theme.TwoAccMessTheme
import java.io.File

/**
 * Két mật khẩu email — tính năng mới của Bop 2.5.0. Mật khẩu được mã hoá AES-256-GCM bằng
 * khoá Android Keystore ngay khi lưu; màn hình này chỉ giải mã lúc người dùng bấm "Hiện"
 * hoặc "Sao chép". Không có khoá chủ, không khôi phục qua mạng — đổi máy là mất két
 * (bản mã không giải mã được), không phải vì mất dữ liệu mà vì khoá không rời máy.
 */
class VaultActivity : ComponentActivity() {

    private val vault by lazy {
        EmailVault(File(filesDir, "vault.json"), VaultCrypto { AndroidVaultKey.get() })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwoAccMessTheme {
                val loaded = remember { runCatching { vault.load() } }
                VaultScreen(
                    initial = loaded.getOrDefault(emptyList()),
                    initialError = loaded.exceptionOrNull()?.let { failure ->
                        "Không đọc được file két: ${failure.message ?: "lỗi không rõ"}."
                    },
                    upsert = { entries, email, password, label ->
                        runCatching {
                            val next = vault.upsert(entries, email, password, label)
                            vault.save(next)
                            next
                        }
                    },
                    remove = { entries, id ->
                        runCatching {
                            val next = vault.delete(entries, id)
                            vault.save(next)
                            next
                        }
                    },
                    reveal = { entry -> runCatching { vault.reveal(entry) } },
                    back = ::finish,
                )
            }
        }
    }
}

@Composable
private fun VaultScreen(
    initial: List<EmailCredential>,
    initialError: String?,
    upsert: (List<EmailCredential>, String, String, String) -> Result<List<EmailCredential>>,
    remove: (List<EmailCredential>, String) -> Result<List<EmailCredential>>,
    reveal: (EmailCredential) -> Result<String>,
    back: () -> Unit,
) {
    var entries by remember { mutableStateOf(initial) }
    var revealedId by remember { mutableStateOf<String?>(null) }
    var revealedText by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(initialError) }
    val context = LocalContext.current

    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Két mật khẩu email",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = back) { Text("Quay lại") }
            }
            Text(
                "Mật khẩu được mã hoá bằng khoá của riêng máy này (Android Keystore). " +
                    "App không gửi đi đâu và không đọc khi bạn không bấm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            error?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Button(
                onClick = {
                    error = null
                    showForm = true
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Thêm tài khoản") }
            Spacer(Modifier.height(12.dp))
            if (entries.isEmpty()) {
                Text(
                    "Chưa có tài khoản nào. Bấm \"Thêm tài khoản\" để lưu email và mật khẩu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.id }) { entry ->
                    val shown = if (revealedId == entry.id) revealedText else "••••••••••"
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.email, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            if (entry.label.isNotBlank()) {
                                Text(entry.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(shown, style = MaterialTheme.typography.bodyMedium, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (revealedId == entry.id) {
                                            revealedId = null
                                            revealedText = ""
                                        } else {
                                            reveal(entry).fold(
                                                onSuccess = {
                                                    revealedId = entry.id
                                                    revealedText = it
                                                    error = null
                                                },
                                                onFailure = {
                                                    revealedId = null
                                                    revealedText = ""
                                                    error = "Không mở được mật khẩu: ${it.message ?: "lỗi không rõ"}."
                                                },
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                ) { Text(if (revealedId == entry.id) "Ẩn" else "Hiện") }
                                OutlinedButton(
                                    onClick = {
                                        reveal(entry).fold(
                                            onSuccess = { text ->
                                                val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clip.setPrimaryClip(ClipData.newPlainText("mật khẩu", text))
                                                error = null
                                            },
                                            onFailure = {
                                                error = "Không sao chép được mật khẩu: ${it.message ?: "lỗi không rõ"}."
                                            },
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                ) { Text("Sao chép") }
                                OutlinedButton(
                                    onClick = {
                                        remove(entries, entry.id).fold(
                                            onSuccess = {
                                                entries = it
                                                if (revealedId == entry.id) revealedId = null
                                                error = null
                                            },
                                            onFailure = {
                                                error = "Không xoá được tài khoản: ${it.message ?: "lỗi không rõ"}."
                                            },
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                ) { Text("Xoá") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        AddEntryDialog(
            dismiss = { showForm = false },
            save = { email, password, label ->
                upsert(entries, email, password, label).fold(
                    onSuccess = {
                        entries = it
                        showForm = false
                        revealedId = null
                        error = null
                    },
                    onFailure = {
                        error = "Không lưu được mật khẩu: ${it.message ?: "lỗi không rõ"}."
                    },
                )
            },
        )
    }
}

@Composable
private fun AddEntryDialog(
    dismiss: () -> Unit,
    save: (String, String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Thêm tài khoản") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { visible = !visible }) {
                    Text(if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu")
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Ghi chú (tuỳ chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (email.isNotBlank() && password.isNotBlank()) save(email, password, label) },
                enabled = email.isNotBlank() && password.isNotBlank(),
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Huỷ") } },
    )
}