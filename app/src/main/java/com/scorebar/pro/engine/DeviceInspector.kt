package com.scorebar.pro.engine

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.scorebar.pro.service.ScoreNotificationListener

data class DeviceProfile(
    val manufacturer: String,
    val model: String,
    val friendlyName: String,
    val isSamsung: Boolean,
    val androidVersion: String,
    val sdkInt: Int,
    val oneUiVersion: String?,
    val isArabicLocale: Boolean,
    val developerOptionsEnabled: Boolean,
    val postNotificationsGranted: Boolean,
    val notificationListenerGranted: Boolean,
    val promotedLiveUpdatesGranted: Boolean?,
    val overlayGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val lastNotificationPromotable: Boolean?
) {
    val allCoreReady: Boolean
        get() = postNotificationsGranted && overlayGranted && batteryUnrestricted
}

data class ExactSetupStep(
    val id: String,
    val title: String,
    val exactMenuPath: String,
    val whyItMatters: String,
    val isDone: Boolean,
    val buttonLabel: String,
    val isOptional: Boolean = false
)

object DeviceInspector {

    @Volatile
    var lastPromotableCheck: Boolean? = null

    fun inspect(context: Context): DeviceProfile {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val isSamsung = manufacturer.equals("samsung", ignoreCase = true)
        val oneUi = if (isSamsung) detectOneUiVersion() else null

        val friendly = when {
            isSamsung && model.contains("A16", ignoreCase = true) -> "Samsung Galaxy A16 ($model)"
            isSamsung -> "Samsung $model"
            else -> "$manufacturer $model".trim()
        }

        val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val enabledListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val expectedComponent = ComponentName(context, ScoreNotificationListener::class.java).flattenToString()
        val listenerGranted = enabledListeners.contains(expectedComponent) || enabledListeners.contains(context.packageName)

        val devEnabled = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Throwable) {
            false
        }

        val promoted = LiveUpdateCompat.canPostPromotedNotifications(context)
        val overlay = Settings.canDrawOverlays(context)
        val pm = context.getSystemService(PowerManager::class.java)
        val battery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

        val isArabic = context.resources.configuration.locales[0]?.language == "ar"

        return DeviceProfile(
            manufacturer = manufacturer,
            model = model,
            friendlyName = friendly,
            isSamsung = isSamsung,
            androidVersion = Build.VERSION.RELEASE ?: "${Build.VERSION.SDK_INT}",
            sdkInt = Build.VERSION.SDK_INT,
            oneUiVersion = oneUi,
            isArabicLocale = isArabic,
            developerOptionsEnabled = devEnabled,
            postNotificationsGranted = postNotif,
            notificationListenerGranted = listenerGranted,
            promotedLiveUpdatesGranted = promoted,
            overlayGranted = overlay,
            batteryUnrestricted = battery,
            lastNotificationPromotable = lastPromotableCheck
        )
    }

    fun buildExactSteps(profile: DeviceProfile): List<ExactSetupStep> {
        val steps = mutableListOf<ExactSetupStep>()

        // Step 1: Notifications + Lock screen content (Exact Samsung hint from Screenshot!)
        steps.add(
            ExactSetupStep(
                id = "notif_lockscreen",
                title = "1. إشعارات التطبيق وشاشة القفل",
                exactMenuPath = if (profile.isSamsung) {
                    "الضبط ← التطبيقات ← ScoreBar Pro ← الإشعارات ← فعّل (السماح بالإشعارات) و (إشعارات شاشة القفل ← إظهار المحتوى)"
                } else {
                    "الإعدادات ← التطبيقات ← ScoreBar Pro ← الإشعارات ← السماح + إظهار على شاشة القفل"
                },
                whyItMatters = "سامسونج بتشترط تشغيل إشعارات شاشة القفل وإظهار المحتوى عشان يظهر في الـ Now Bar.",
                isDone = profile.postNotificationsGranted,
                buttonLabel = "فتح إشعارات التطبيق"
            )
        )

        // Step 2: Wide Club-Logo Pill + Edge Glow Overlay
        steps.add(
            ExactSetupStep(
                id = "overlay",
                title = "2. كبسولة الشعارات العريضة جنب الساعة + توهّج الهدف",
                exactMenuPath = if (profile.isSamsung) {
                    "الضبط ← التطبيقات ← ScoreBar Pro ← الظهور في الأعلى ← فعّل المفتاح"
                } else {
                    "الإعدادات ← الظهور فوق التطبيقات الأخرى ← ScoreBar Pro ← سماح"
                },
                whyItMatters = "بتخلي كبسولة شعارات الناديين العريضة تظهر جنب الساعة وأنت بتتصفح الموبايل بالظبط زي جوجل + تأثير نيون لحظة الجون.",
                isDone = profile.overlayGranted,
                buttonLabel = "تفعيل الظهور في الأعلى"
            )
        )

        // Step 3: Samsung One UI Developer Options for 3rd-party Now Bar!
        if (profile.isSamsung) {
            steps.add(
                ExactSetupStep(
                    id = "samsung_dev_live",
                    title = "3. إظهار ScoreBar Pro جوه سامسونج Now Bar",
                    exactMenuPath = if (profile.developerOptionsEnabled) {
                        "الضبط ← خيارات المطور ← ابحث عن (إشعارات مباشرة لجميع التطبيقات / Live notifications for all apps) وفعّلها ← ثم افتح شاشة القفل و AOD ← Now bar ← إشعارات مباشرة"
                    } else {
                        "أولاً فعّل خيارات المطور: الضبط ← حول الهاتف ← معلومات البرنامج ← اضغط 7 مرات على (رقم الإصدار) ← ثم ادخل خيارات المطور ← فعّل (إشعارات مباشرة لجميع التطبيقات)"
                    },
                    whyItMatters = "سامسونج في One UI ${profile.oneUiVersion ?: "8+"} بتخفي التطبيقات الخارجية من قائمة (إشعارات مباشرة) لحد ما تفعل الخيار ده من خيارات المطور.",
                    isDone = profile.promotedLiveUpdatesGranted == true && profile.lastNotificationPromotable == true,
                    buttonLabel = if (profile.developerOptionsEnabled) "فتح خيارات المطور" else "فتح حول الهاتف"
                )
            )
        } else {
            steps.add(
                ExactSetupStep(
                    id = "live_updates",
                    title = "3. صلاحية التحديثات المباشرة (Live Updates)",
                    exactMenuPath = "الإعدادات ← التطبيقات ← ScoreBar Pro ← التحديثات المباشرة ← سماح",
                    whyItMatters = "تسمح للنظام بترقية إشعار الماتش لشاشة القفل وشريط الحالة.",
                    isDone = profile.promotedLiveUpdatesGranted == true,
                    buttonLabel = "فتح التحديثات المباشرة"
                )
            )
        }

        // Step 4: Samsung Now Bar Direct Switch
        if (profile.isSamsung) {
            steps.add(
                ExactSetupStep(
                    id = "now_bar_settings",
                    title = "4. استبدال الرياضات من Google في Now Bar",
                    exactMenuPath = "الضبط ← شاشة القفل و AOD ← Now bar ← إشعارات مباشرة ← اقفل (الرياضات من Google) وفعّل (ScoreBar Pro)",
                    whyItMatters = "عشان ما يظهرش إشعارين مع بعض ويكون ScoreBar Pro هو الأساسي.",
                    isDone = profile.promotedLiveUpdatesGranted == true,
                    buttonLabel = "فتح إعدادات القفل و Now Bar"
                )
            )
        }

        // Step 5: 365Scores Bridge (Optional now since live matches work directly too!)
        steps.add(
            ExactSetupStep(
                id = "listener_365",
                title = "5. ربط إشعارات 365Scores الفورية (اختياري وموصى به)",
                exactMenuPath = if (profile.isSamsung) {
                    "الضبط ← التطبيقات ← (النقاط الثلاث فوق) ← وصول خاص ← الوصول إلى الإشعارات ← فعّل ScoreBar Pro"
                } else {
                    "الإعدادات ← الوصول إلى الإشعارات ← فعّل ScoreBar Pro"
                },
                whyItMatters = "بيسرّع إشعار الأهداف لحظة بلحظة بجانب التحديث الحي المباشر من الإنترنت.",
                isDone = profile.notificationListenerGranted,
                buttonLabel = "فتح وصول الإشعارات",
                isOptional = true
            )
        )

        // Step 6: Unrestricted Battery
        steps.add(
            ExactSetupStep(
                id = "battery",
                title = "6. استثناء البطارية (عشان ما يفصلش في الخلفية)",
                exactMenuPath = if (profile.isSamsung) {
                    "الضبط ← التطبيقات ← ScoreBar Pro ← البطارية ← اختر (غير مقيد)"
                } else {
                    "الإعدادات ← البطارية ← غير مقيد"
                },
                whyItMatters = "يمنع نظام سامسونج من إغلاق التحديث الحي أثناء الـ 90 دقيقة.",
                isDone = profile.batteryUnrestricted,
                buttonLabel = "ضبط البطارية"
            )
        )

        return steps
    }

    fun executeStepAction(context: Context, stepId: String, profile: DeviceProfile) {
        when (stepId) {
            "notif_lockscreen" -> {
                safeStart(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                })
            }
            "overlay" -> {
                safeStart(context, Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ))
            }
            "samsung_dev_live" -> {
                if (profile.developerOptionsEnabled) {
                    safeStart(context, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                } else {
                    safeStart(context, Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
                }
            }
            "live_updates" -> {
                val ok = safeStart(context, Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                })
                if (!ok) {
                    safeStart(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    })
                }
            }
            "now_bar_settings" -> {
                // Try direct Samsung Now Bar / Lock Screen settings intents
                val candidates = listOf(
                    Intent().setComponent(ComponentName("com.android.settings", "com.samsung.android.settings.lockscreen.LockScreenSettings")),
                    Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    },
                    Intent(Settings.ACTION_SECURITY_SETTINGS),
                    Intent(Settings.ACTION_SETTINGS)
                )
                for (c in candidates) {
                    if (safeStart(context, c)) return
                }
            }
            "listener_365" -> {
                safeStart(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            "battery" -> {
                val ok = safeStart(context, Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}")
                ))
                if (!ok) {
                    safeStart(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }
    }

    private fun safeStart(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun detectOneUiVersion(): String? {
        return try {
            val field = Build.VERSION::class.java.getDeclaredField("SEM_PLATFORM_INT")
            val semInt = field.getInt(null)
            if (semInt >= 90000) {
                val major = (semInt - 90000) / 10000
                val minor = ((semInt - 90000) % 10000) / 100
                if (minor > 0) "$major.$minor" else "$major.0"
            } else null
        } catch (_: Throwable) {
            when {
                Build.VERSION.SDK_INT >= 36 -> "8.5 / 8.0"
                Build.VERSION.SDK_INT == 35 -> "7.0"
                Build.VERSION.SDK_INT == 34 -> "6.1"
                else -> null
            }
        }
    }
}
