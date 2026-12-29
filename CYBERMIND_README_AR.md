# توثيق مشروع CyberMind 2.0 (تطبيق أندرويد أصيل)

## نظرة عامة
**CyberMind 2.0** هو وكيل تشغيل أندرويد ذاتي أصيل مبني باستخدام **Kotlin** و**Jetpack Compose** و**Material 3** ومُحسّن للأجهزة المتوسطة (مثل **MediaTek Helio G37 / 6GB RAM / Android 14**).

## البنية البرمجية (Modules تحت `com.example.cybermind`)
- `core/` — النماذج الأساسية، أوضاع التشغيل (`ONLINE_AUTONOMOUS` و `OFFLINE_SILENT`)، حاوية الحقن اليدوي `CyberMindContainer`.
- `ai/` — تهيئة `Firebase App Check`، عميل `FirebaseAiClient` (`gemini-4-hydrogen` مع تحويل احتياطي تلقائي إلى `gemini-3.5-flash-lite` ومخطط JSON منظم وتدفق مباشر)، وعميل اختياري `OpenAiCompatibleClient` (DeepSeek / OpenAI).
- `execution/` — آلة الحالة ومحرك التنفيذ الذاتي `ExecutionEngine` مع الإيقاف المؤقت والاستئناف والإيقاف الطارئ.
- `safety/` — محرك أمان مستقل تماماً عن الذكاء الاصطناعي (`SafetyEngine`) يفرض تأكيد المستخدم قبل الإجراءات الحساسة (رسائل، مدفوعات، حذف، كلمات مرور).
- `accessibility/` — خدمة `CyberMindAccessibilityService` وجسر `AccessibilityBridge` لقراءة الشاشة والنقر والكتابة والتمرير بسرعة محلية.
- `multitouch/` — محرك `SixFingerController` بكافة مكوناته (إدارة 6 نقاط، الجدولة، التركيب، التوقيت، التحقق).
- `vision/` و `ocr/` — لقطات الشاشة، تحليل التغيير `ScreenDiffAnalyzer`، خدمة `ScreenCaptureService` (`MediaProjection` المتوافقة مع Android 14)، و`LocalOcrEngine` الخفيف.
- `voice/` — محرك الصوت السوري الشامي `SyrianVoiceManager` (`ar-SY`) مع فحص الأصوات المثبّتة فعلياً على الجهاز واختيار أقرب بديل عربي عند غياب `ar-SY`.
- `offline/` — محرك الوضع الصامت دون إنترنت `OfflineSilentEngine` (بدون أي شبكة أو صوت).
- `overlay/` و `ui3d/` — خدمة `FloatingOverlayService` للكرة العائمة ثلاثية الأبعاد وطبقة مؤشرات الأسهم الستة الشفافة، بالإضافة إلى `InteractiveOrbStage` والقائمة الشعاعية التفاعلية ذات 7 أوامر.
- `permissions/` — مركز الصلاحيات الموحد `PermissionCenterManager`.
- `storage/` و `memory/` — قاعدة بيانات **Room** لحفظ المهام وسجل الإجراءات والذاكرة المحلية.
- `monitoring/` — قياس زمن الإقلاع، الرام، زمن اللمس، OCR، الذكاء السحابي، وحد مسارات الإيماءات الفعلية.

## أوامر البناء الطرفية (Gradle)
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## ملاحظة حول الميزات المعتمدة على الجهاز والصلاحيات
- **إمكانية الوصول والظهور فوق التطبيقات وMediaProjection**: تتطلب تفعيل المستخدم يدوياً من إعدادات النظام وفق سياسات Android 14.
- **الصوت السوري (ar-SY)**: يفحص التطبيق الأصوات المثبتة فعلياً في محرك TTS بالجهاز ويعرض النتيجة الحقيقية داخل شاشة المحادثة والتشخيص.
- **اللمس السداسي (6 نقاط)**: يعرض 6 مؤشرات شفافة ويستخدم التزامن الحقيقي أو الجدولة المتتابعة حسب قيمة `GestureDescription.getMaxStrokeCount()` في الجهاز الفعلي.
- **مفاتيح API**: لا يحتاج Gemini عبر Firebase AI Logic إلى أي مفتاح API؛ وأي مزوّد إضافي (DeepSeek / OpenAI) يُدخل مفتاحه من شاشة الإعدادات ويُحفظ محلياً فقط.
