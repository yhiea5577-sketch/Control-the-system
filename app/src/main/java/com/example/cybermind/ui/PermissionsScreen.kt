package com.example.cybermind.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.cybermind.permissions.PermissionItemState
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SilentAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedEmerald

@Composable
fun PermissionsScreen(
    permissions: List<PermissionItemState>,
    onRequestPermission: (PermissionItemState) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val grantedCount = permissions.count { it.isGranted }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "مركز صلاحيات NEXUS AI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        StatusPill(
                            text = "$grantedCount/${permissions.size} مفعّلة",
                            color = if (grantedCount == permissions.size) VerifiedEmerald else CyberCyan
                        )
                    }
                    Text(
                        text = "يحترم التطبيق سياسات Android 14 وGoogle Play: لا يمكن لأي تطبيق عادي منح نفسه الصلاحيات تلقائياً، ويتم تفعيل كل صلاحية بموافقتك الصريحة فقط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("refresh_permissions_button")
                    ) {
                        Text("تحديث حالة الصلاحيات")
                    }
                }
            }
        }

        items(permissions, key = { it.id }) { item ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(
                    1.dp,
                    if (item.isGranted) VerifiedEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.titleAr,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = if (!item.isAvailableOnDevice) "غير مدعوم" else if (item.isGranted) "مفعّل" else "مطلوب",
                            color = if (item.isGranted) VerifiedEmerald else SilentAmber
                        )
                    }
                    Text(text = item.purposeAr, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(text = "طريقة التفعيل: ${item.activationHintAr}", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                    if (item.isAvailableOnDevice) {
                        Button(
                            onClick = { onRequestPermission(item) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (item.isGranted) MaterialTheme.colorScheme.surfaceContainerHigh else CyberCyan,
                                contentColor = if (item.isGranted) Color.White else ObsidianVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("perm_btn_${item.id}")
                        ) {
                            Text(if (item.isGranted) "إدارة / مراجعة الصلاحية" else "تفعيل الآن")
                        }
                    }
                }
            }
        }
    }
}
