package com.example.cybermind.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.cybermind.accessibility.AccessibilityBridge
import com.example.cybermind.vision.ScreenCaptureBridge

enum class PermissionKind {
    RUNTIME,
    ACCESSIBILITY,
    OVERLAY,
    NOTIFICATIONS,
    BATTERY,
    USAGE_ACCESS,
    NOTIFICATION_LISTENER,
    MEDIA_PROJECTION,
}

data class PermissionItemState(
    val id: String,
    val titleAr: String,
    val purposeAr: String,
    val activationHintAr: String,
    val kind: PermissionKind,
    val isGranted: Boolean,
    val isAvailableOnDevice: Boolean = true,
    val runtimePermission: String? = null,
)

class PermissionCenterManager(private val context: Context) {

    fun loadAllPermissions(): List<PermissionItemState> {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true

        val notifListenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

        val usageAccess = hasUsageStatsPermission()

        return listOf(
            PermissionItemState(
                id = "accessibility",
                titleAr = "خدمة إمكانية الوصول",
                purposeAr = "قراءة عناصر الشاشة وتنفيذ النقر والكتابة وإيماءات اللمس السداسي.",
                activationHintAr = "افتح إعدادات إمكانية الوصول وفعّل \"وكيل CyberMind 2.0 الذاتي\".",
                kind = PermissionKind.ACCESSIBILITY,
                isGranted = AccessibilityBridge.serviceInstance != null,
            ),
            PermissionItemState(
                id = "overlay",
                titleAr = "الظهور فوق التطبيقات (Overlay)",
                purposeAr = "عرض الكرة العائمة ثلاثية الأبعاد ومؤشرات اللمس الستة الشفافة.",
                activationHintAr = "اسمح بالظهور فوق التطبيقات الأخرى.",
                kind = PermissionKind.OVERLAY,
                isGranted = Settings.canDrawOverlays(context),
            ),
            PermissionItemState(
                id = "media_projection",
                titleAr = "التقاط الشاشة (MediaProjection)",
                purposeAr = "تحليل الصور واللقطات بصرياً عبر الذكاء الاصطناعي أثناء المهام المصرح بها.",
                activationHintAr = "امنح موافقة الالتقاط المؤقتة عند تفعيل الرؤية البصرية.",
                kind = PermissionKind.MEDIA_PROJECTION,
                isGranted = ScreenCaptureBridge.isCapturing.value,
            ),
            PermissionItemState(
                id = "mic",
                titleAr = "الميكروفون",
                purposeAr = "المحادثة الصوتية باللهجة السورية والتحكم الصوتي بالمهام في الوضع المتصل.",
                activationHintAr = "طلب إذن تشغيل مباشر من النظام.",
                kind = PermissionKind.RUNTIME,
                isGranted = isGranted(Manifest.permission.RECORD_AUDIO),
                runtimePermission = Manifest.permission.RECORD_AUDIO,
            ),
            PermissionItemState(
                id = "notifications",
                titleAr = "الإشعارات",
                purposeAr = "إظهار حالة الوكيل وزر الإيقاف الطارئ الدائم على Android 13/14+.",
                activationHintAr = "اسمح بإشعارات التطبيق.",
                kind = PermissionKind.NOTIFICATIONS,
                isGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    isGranted(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                },
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else null,
            ),
            PermissionItemState(
                id = "camera",
                titleAr = "الكاميرا",
                purposeAr = "تحليل المشاهد والوثائق المرئية عند طلبك فقط.",
                activationHintAr = "طلب إذن تشغيل مباشر من النظام.",
                kind = PermissionKind.RUNTIME,
                isGranted = isGranted(Manifest.permission.CAMERA),
                runtimePermission = Manifest.permission.CAMERA,
            ),
            PermissionItemState(
                id = "contacts",
                titleAr = "جهات الاتصال",
                purposeAr = "مساعدتك في العثور على اسم جهة اتصال عند طلب مهمة متعلقة بها (دون إرسال دون تأكيد).",
                activationHintAr = "طلب إذن تشغيل مباشر.",
                kind = PermissionKind.RUNTIME,
                isGranted = isGranted(Manifest.permission.READ_CONTACTS),
                runtimePermission = Manifest.permission.READ_CONTACTS,
            ),
            PermissionItemState(
                id = "location",
                titleAr = "الموقع الجغرافي",
                purposeAr = "مهام الخرائط أو الطقس والمعلومات القريبة عند الطلب.",
                activationHintAr = "طلب إذن الموقع التقريبي.",
                kind = PermissionKind.RUNTIME,
                isGranted = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                    isGranted(Manifest.permission.ACCESS_FINE_LOCATION),
                runtimePermission = Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            PermissionItemState(
                id = "nearby",
                titleAr = "الأجهزة القريبة (Bluetooth)",
                purposeAr = "الوعي بأجهزة الصوت والملحقات المتصلة دون تتبّع موقع.",
                activationHintAr = "متاح على Android 12 فأحدث.",
                kind = PermissionKind.RUNTIME,
                isGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    isGranted(Manifest.permission.BLUETOOTH_CONNECT)
                } else true,
                isAvailableOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                runtimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Manifest.permission.BLUETOOTH_CONNECT
                } else null,
            ),
            PermissionItemState(
                id = "battery",
                titleAr = "استثناء تحسين البطارية",
                purposeAr = "الحفاظ على استمرارية المهام الطويلة في الخلفية دون إغلاق مفاجئ.",
                activationHintAr = "افتح إعدادات البطارية واختر \"غير مقيد\".",
                kind = PermissionKind.BATTERY,
                isGranted = ignoringBattery,
            ),
            PermissionItemState(
                id = "usage",
                titleAr = "الوصول لاستخدام التطبيقات",
                purposeAr = "معرفة التطبيق النشط لتحسين دقة التخطيط والسياق.",
                activationHintAr = "افتح إعدادات الوصول للاستخدام وفعّل CyberMind 2.0.",
                kind = PermissionKind.USAGE_ACCESS,
                isGranted = usageAccess,
            ),
            PermissionItemState(
                id = "notif_listener",
                titleAr = "قراءة الإشعارات (اختياري)",
                purposeAr = "فهم التنبيهات والرسائل الواردة أثناء المهام الطويلة.",
                activationHintAr = "افتح إعدادات الوصول للإشعارات.",
                kind = PermissionKind.NOTIFICATION_LISTENER,
                isGranted = notifListenerEnabled,
            ),
        )
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasUsageStatsPermission(): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            }
            mode == android.app.AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun createSettingsIntent(kind: PermissionKind): Intent? {
        return when (kind) {
            PermissionKind.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            PermissionKind.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            PermissionKind.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            PermissionKind.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            PermissionKind.NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            PermissionKind.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            }
            else -> null
        }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
