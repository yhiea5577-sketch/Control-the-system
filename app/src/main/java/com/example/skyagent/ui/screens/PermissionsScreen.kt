package com.example.skyagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skyagent.data.ApprovalMatrix
import com.example.skyagent.data.PermissionSnapshot
import com.example.skyagent.ui.components.SoapBadgePill
import com.example.skyagent.ui.components.SoapButton
import com.example.skyagent.ui.components.SoapButtonStyle
import com.example.skyagent.ui.components.SoapCard
import com.example.skyagent.ui.components.SoapGlossDivider
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SoapBorder
import com.example.ui.theme.SoapDanger
import com.example.ui.theme.SoapDangerSoft
import com.example.ui.theme.SoapInk
import com.example.ui.theme.SoapInkMuted
import com.example.ui.theme.SoapInkSecondary
import com.example.ui.theme.SoapPearlBlue
import com.example.ui.theme.SoapPrimary
import com.example.ui.theme.SoapPrimarySoft
import com.example.ui.theme.SoapPureWhite
import com.example.ui.theme.SoapSuccess
import com.example.ui.theme.SoapSuccessInk
import com.example.ui.theme.SoapSuccessSoft
import com.example.ui.theme.SoapWarningInk
import com.example.ui.theme.SoapWarningSoft

@Composable
fun PermissionsScreen(
    permissions: PermissionSnapshot,
    approvalMatrix: ApprovalMatrix,
    protectedPackages: List<String>,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onUpdateApprovalMatrix: (ApprovalMatrix) -> Unit,
    onAddProtectedPackage: (String) -> Boolean,
    onRemoveProtectedPackage: (String) -> Unit
) {
    var packageInput by remember { mutableStateOf("") }

    val quickSuggestions = listOf(
        "com.android.settings",
        "com.android.vending",
        "com.google.android.apps.walletnfcrel"
    ).filter { suggestion -> protectedPackages.none { it.equals(suggestion, ignoreCase = true) } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("permissions_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "الصلاحيات وضوابط الأمان",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SoapInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تحكم كامل في أذونات النظام، وموافقة كل إجراء، والتطبيقات المحمية من الأتمتة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoapInkSecondary
                )
            }
        }

        // System Permissions Card
        item {
            SoapCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "حالة صلاحيات أندرويد",
                    style = MaterialTheme.typography.titleMedium,
                    color = SoapInk
                )
                Spacer(modifier = Modifier.height(10.dp))

                PermissionRowItem(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "خدمة إمكانية الوصول",
                    subtitle = "لقراءة شجرة عناصر الشاشة وتنفيذ الإيماءات",
                    granted = permissions.accessibilityEnabled,
                    buttonLabel = if (permissions.accessibilityEnabled) "إدارة" else "تفعيل",
                    testTag = "perm_accessibility_button",
                    onClick = onOpenAccessibility
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 10.dp))

                PermissionRowItem(
                    icon = Icons.Rounded.Layers,
                    title = "الظهور فوق التطبيقات",
                    subtitle = "لعرض الكرة والقائمة الصوتية العائمة",
                    granted = permissions.overlayGranted,
                    buttonLabel = if (permissions.overlayGranted) "إدارة" else "منح",
                    testTag = "perm_overlay_button",
                    onClick = onOpenOverlay
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 10.dp))

                PermissionRowItem(
                    icon = Icons.Rounded.Mic,
                    title = "الميكروفون",
                    subtitle = "للتعرّف الصوتي العربي داخل القائمة العائمة",
                    granted = permissions.microphoneGranted,
                    buttonLabel = if (permissions.microphoneGranted) "مفعّل" else "السماح",
                    testTag = "perm_mic_button",
                    onClick = onRequestMicrophone
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 10.dp))

                PermissionRowItem(
                    icon = Icons.Rounded.Notifications,
                    title = "الإشعارات",
                    subtitle = "لعرض شريط الإيقاف الطارئ أثناء التشغيل",
                    granted = permissions.notificationsGranted,
                    buttonLabel = if (permissions.notificationsGranted) "مفعّل" else "السماح",
                    testTag = "perm_notif_button",
                    onClick = onRequestNotifications
                )
            }
        }

        // Per-Action Approval Matrix
        item {
            SoapCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = SoapPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "مصفوفة الموافقة المسبقة",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoapInk
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "عند التفعيل، سيعرض الوكيل بطاقة «سماح / رفض» قبل تنفيذ هذا النوع من الإجراءات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoapInkMuted
                )
                Spacer(modifier = Modifier.height(10.dp))

                ApprovalToggleRow(
                    title = "النقر على الشاشة (Tap)",
                    subtitle = "طلب تأكيد قبل كل نقرة تلقائية",
                    checked = approvalMatrix.confirmTap,
                    testTag = "guardrail_tap_switch",
                    onCheckedChange = {
                        onUpdateApprovalMatrix(approvalMatrix.copy(confirmTap = it))
                    }
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 6.dp))

                ApprovalToggleRow(
                    title = "إدخال النص (Type)",
                    subtitle = "طلب تأكيد قبل الكتابة في أي حقل",
                    checked = approvalMatrix.confirmType,
                    testTag = "guardrail_type_switch",
                    onCheckedChange = {
                        onUpdateApprovalMatrix(approvalMatrix.copy(confirmType = it))
                    }
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 6.dp))

                ApprovalToggleRow(
                    title = "التمرير والسحب (Swipe)",
                    subtitle = "طلب تأكيد قبل تمرير القوائم",
                    checked = approvalMatrix.confirmSwipe,
                    testTag = "guardrail_swipe_switch",
                    onCheckedChange = {
                        onUpdateApprovalMatrix(approvalMatrix.copy(confirmSwipe = it))
                    }
                )
                SoapGlossDivider(modifier = Modifier.padding(vertical = 6.dp))

                ApprovalToggleRow(
                    title = "التنقل (الرجوع / الرئيسية)",
                    subtitle = "طلب تأكيد قبل أزرار Back و Home",
                    checked = approvalMatrix.confirmNavigation,
                    testTag = "guardrail_nav_switch",
                    onCheckedChange = {
                        onUpdateApprovalMatrix(approvalMatrix.copy(confirmNavigation = it))
                    }
                )
            }
        }

        // Protected Apps List
        item {
            SoapCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = SoapDanger,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "قائمة التطبيقات المحمية",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoapInk
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "إذا فُتح أي تطبيق مدرج هنا (مثل تطبيقات البنوك أو الإعدادات)، يتوقف الوكيل فوراً ويُشعرك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoapInkMuted
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = packageInput,
                        onValueChange = { packageInput = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("protected_package_input"),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 13.sp, color = SoapInk),
                        placeholder = {
                            Text(
                                text = "com.example.bank",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = SoapInkMuted
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SoapPrimary,
                            unfocusedBorderColor = SoapBorder,
                            focusedContainerColor = SoapPureWhite,
                            unfocusedContainerColor = Color(0xFFF9FBFF)
                        )
                    )
                    SoapButton(
                        onClick = {
                            if (onAddProtectedPackage(packageInput)) {
                                packageInput = ""
                            }
                        },
                        style = SoapButtonStyle.PRIMARY,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("add_protected_package_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "إضافة تطبيق محمي",
                            modifier = Modifier.size(20.dp)
                        )
                        Text("إضافة", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (quickSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickSuggestions.forEach { pkg ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(SoapPrimarySoft)
                                    .border(1.dp, SoapBorder, RoundedCornerShape(50))
                                    .clickable { onAddProtectedPackage(pkg) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ $pkg",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = SoapPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (protectedPackages.isEmpty()) {
                    Text(
                        text = "لا توجد تطبيقات محمية مضافة حالياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoapInkMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        protectedPackages.forEach { pkg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SoapPearlBlue)
                                    .border(1.dp, SoapBorder, RoundedCornerShape(16.dp))
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(SoapDanger)
                                )
                                Text(
                                    text = pkg,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = SoapInk,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)
                                )
                                IconButton(
                                    onClick = { onRemoveProtectedPackage(pkg) },
                                    modifier = Modifier.testTag("remove_pkg_$pkg")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(SoapDangerSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "إزالة $pkg",
                                            tint = SoapDanger,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (granted) SoapSuccessSoft else SoapPrimarySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) SoapSuccess else SoapPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SoapInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoapInkMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            SoapBadgePill(
                text = if (granted) "مفعّلة" else "تحتاج تفعيل",
                backgroundColor = if (granted) SoapSuccessSoft else SoapWarningSoft,
                contentColor = if (granted) SoapSuccessInk else SoapWarningInk
            )
        }

        SoapButton(
            onClick = onClick,
            style = if (granted) SoapButtonStyle.SECONDARY else SoapButtonStyle.PRIMARY,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(text = buttonLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ApprovalToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = SoapInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoapInkMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = SoapPureWhite,
                checkedTrackColor = SoapPrimary,
                uncheckedThumbColor = SoapPureWhite,
                uncheckedTrackColor = SoapBorder
            )
        )
    }
}
