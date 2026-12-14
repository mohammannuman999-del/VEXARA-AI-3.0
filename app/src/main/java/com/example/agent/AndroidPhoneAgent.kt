package com.example.agent

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
)

class AndroidPhoneAgent(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun getPermissionStatusSnapshot(): PermissionStatusSnapshot {
        val audioGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        val cameraGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED

        val cameraHardwareAvailable = appContext.packageManager
            .hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val writeSettingsGranted = Settings.System.canWrite(appContext)
        val speechAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)

        return PermissionStatusSnapshot(
            audioGranted = audioGranted,
            cameraGranted = cameraGranted,
            cameraHardwareAvailable = cameraHardwareAvailable,
            notificationsGranted = notificationsGranted,
            writeSettingsGranted = writeSettingsGranted,
            speechRecognitionAvailable = speechAvailable,
        )
    }

    fun getDeviceTelemetrySnapshot(): DeviceTelemetrySnapshot {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else null
        val batteryStatus = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            batteryStatus == BatteryManager.BATTERY_STATUS_FULL

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = if (activeNet != null) cm.getNetworkCapabilities(activeNet) else null
        val isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val timeLabel = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH))

        return DeviceTelemetrySnapshot(
            batteryPercent = pct,
            isCharging = isCharging,
            isOnline = isOnline,
            currentTimeLabel = timeLabel,
        )
    }

    fun getLaunchableApps(): List<InstalledAppInfo> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) null else InstalledAppInfo(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun getBatterySummary(): String {
        val statusIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "ব্যাটারির তথ্য এই মুহূর্তে পাওয়া যাচ্ছে না।"

        val level = statusIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = statusIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else -1

        val status = statusIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val chargingState = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "চার্জিং চলছে"
            BatteryManager.BATTERY_STATUS_FULL -> "সম্পূর্ণ চার্জড"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "ডিসচার্জিং"
            else -> "স্বাভাবিক"
        }

        val tempTenths = statusIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val tempCelsius = tempTenths / 10.0

        return if (pct >= 0) {
            "ব্যাটারি: $pct% ($chargingState, তাপমাত্রা ${String.format(Locale.US, "%.1f", tempCelsius)}°C)"
        } else {
            "ব্যাটারি স্ট্যাটাস: $chargingState"
        }
    }

    fun getDateTimeSummary(): String {
        val now = LocalDateTime.now()
        val formatter = DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy • hh:mm a", Locale.ENGLISH)
        return now.format(formatter)
    }

    fun buildDeviceSummary(): String {
        val perms = getPermissionStatusSnapshot()
        return buildString {
            appendLine("Date/Time: ${getDateTimeSummary()}")
            appendLine("Battery: ${getBatterySummary()}")
            appendLine(
                "Permissions -> Mic: ${perms.audioGranted}, Notifications: ${perms.notificationsGranted}, WriteSettings(Brightness): ${perms.writeSettingsGranted}, SpeechRec: ${perms.speechRecognitionAvailable}"
            )
        }.trim()
    }

    fun execute(action: PhoneActionRequest): PhoneActionOutcome {
        return when (action.type) {
            PhoneActionType.CHECK_BATTERY ->
                PhoneActionOutcome(success = true, message = getBatterySummary())

            PhoneActionType.CHECK_DATETIME ->
                PhoneActionOutcome(success = true, message = "বর্তমান সময় ও তারিখ: ${getDateTimeSummary()}")

            PhoneActionType.OPEN_APP -> openInstalledApp(action.target)

            PhoneActionType.OPEN_URL -> openWebUrl(action.target)

            PhoneActionType.OPEN_SETTINGS -> openAndroidSettings(action.target)

            PhoneActionType.SET_ALARM -> setAlarm(action.value ?: action.target, action.target)

            PhoneActionType.SET_TIMER -> setTimer(action.value ?: action.target, action.target)

            PhoneActionType.CREATE_REMINDER -> postReminderNotification(
                title = action.target.ifBlank { "VEXARA Reminder" },
                message = action.value ?: action.target,
            )

            PhoneActionType.ADJUST_VOLUME -> adjustVolume(action.value ?: action.target)

            PhoneActionType.ADJUST_BRIGHTNESS -> adjustBrightness(action.value ?: action.target)

            PhoneActionType.DIAL_PHONE -> openDialer(action.target)
        }
    }

    fun openWriteSettingsPermissionScreen() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${appContext.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openTtsSettings() {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { appContext.startActivity(intent) }.isSuccess
        if (!started) {
            openAndroidSettings("general")
        }
    }

    private fun openInstalledApp(query: String): PhoneActionOutcome {
        val clean = query.trim()
        if (clean.isBlank()) {
            return PhoneActionOutcome(false, "কোন অ্যাপ খুলতে হবে তা উল্লেখ করুন।")
        }
        val apps = getLaunchableApps()
        val match = apps.firstOrNull { it.label.equals(clean, ignoreCase = true) }
            ?: apps.firstOrNull { it.packageName.equals(clean, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.contains(clean, ignoreCase = true) }
            ?: apps.firstOrNull { clean.contains(it.label, ignoreCase = true) && it.label.length >= 3 }

        if (match == null) {
            return PhoneActionOutcome(false, "\"$clean\" নামে কোনো ইনস্টল করা অ্যাপ খুঁজে পাওয়া যায়নি।")
        }

        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(match.packageName)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return PhoneActionOutcome(false, "\"${match.label}\" অ্যাপটি চালু করা যায়নি।")

        return runCatching {
            appContext.startActivity(launchIntent)
            PhoneActionOutcome(true, "${match.label} চালু করা হয়েছে, Numan boss।")
        }.getOrElse { err ->
            PhoneActionOutcome(false, "${match.label} চালু করতে সমস্যা হয়েছে: ${err.localizedMessage}")
        }
    }

    private fun openWebUrl(rawUrl: String): PhoneActionOutcome {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return PhoneActionOutcome(false, "খোলার জন্য একটি বৈধ ওয়েবসাইট বা লিংক দিন।")
        }
        val normalized = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains("://") || trimmed.matches(Regex("^[A-Za-z][A-Za-z0-9+.-]*:.*")) ->
                return PhoneActionOutcome(false, "নিরাপত্তার কারণে শুধুমাত্র HTTPS/HTTP ওয়েব লিংক খোলা অনুমোদিত।")
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            PhoneActionOutcome(true, "ব্রাউজারে খোলা হয়েছে: $normalized")
        }.getOrElse {
            PhoneActionOutcome(false, "ডিভাইসে কোনো ওয়েব ব্রাউজার পাওয়া যায়নি।")
        }
    }

    private fun openAndroidSettings(section: String): PhoneActionOutcome {
        val normalized = section.trim().lowercase()
        val action = when {
            "wifi" in normalized || "wi-fi" in normalized -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" in normalized -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" in normalized || "brightness" in normalized -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" in normalized || "volume" in normalized -> Settings.ACTION_SOUND_SETTINGS
            "battery" in normalized -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "app" in normalized -> Settings.ACTION_APPLICATION_SETTINGS
            "notification" in normalized -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            "tts" in normalized || "voice" in normalized || "language" in normalized -> Settings.ACTION_LOCALE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            PhoneActionOutcome(true, "Android Settings খোলা হয়েছে।")
        }.getOrElse {
            runCatching {
                appContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                PhoneActionOutcome(true, "Android Settings খোলা হয়েছে।")
            }.getOrElse { err ->
                PhoneActionOutcome(false, "Settings খোলা যায়নি: ${err.localizedMessage}")
            }
        }
    }

    private fun setAlarm(timeInput: String, label: String): PhoneActionOutcome {
        val parsed = parseHourMinute(timeInput)
            ?: return PhoneActionOutcome(false, "অ্যালার্মের সঠিক সময় (যেমন 07:30 বা 7:30 AM) বুঝতে পারিনি।")
        val (hour, minute) = parsed
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "VEXARA Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
            PhoneActionOutcome(true, "$formatted সময়ের জন্য অ্যালার্ম স্ক্রিন খোলা হয়েছে।")
        }.getOrElse {
            PhoneActionOutcome(false, "এই ডিভাইসে সাপোর্টেড Alarm অ্যাপ পাওয়া যায়নি।")
        }
    }

    private fun setTimer(durationInput: String, label: String): PhoneActionOutcome {
        val seconds = parseDurationSeconds(durationInput)
        if (seconds <= 0 || seconds > 86_400) {
            return PhoneActionOutcome(false, "টাইমারের সঠিক সময় (১ সেকেন্ড থেকে ২৪ ঘণ্টা) উল্লেখ করুন।")
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "VEXARA Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            PhoneActionOutcome(true, "$seconds সেকেন্ডের টাইমার সেট করার স্ক্রিন খোলা হয়েছে।")
        }.getOrElse {
            PhoneActionOutcome(false, "এই ডিভাইসে সাপোর্টেড Timer অ্যাপ পাওয়া যায়নি।")
        }
    }

    private fun postReminderNotification(title: String, message: String): PhoneActionOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return PhoneActionOutcome(
                    success = false,
                    message = "রিমাইন্ডার নোটিফিকেশন দেখাতে POST_NOTIFICATIONS অনুমতি প্রয়োজন। Settings থেকে অনুমতি দিন।",
                    missingPermission = Manifest.permission.POST_NOTIFICATIONS,
                )
            }
        }

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            appContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = appContext.getString(R.string.notification_channel_desc)
        }
        manager.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(appContext, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt().coerceAtLeast(1)
        manager.notify(id, notification)
        return PhoneActionOutcome(true, "রিমাইন্ডার নোটিফিকেশন পাঠানো হয়েছে: \"$title\"")
    }

    private fun adjustVolume(value: String): PhoneActionOutcome {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val clean = value.trim().lowercase()
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        when {
            "mute" in clean || "silent" in clean || clean == "0" -> {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                return PhoneActionOutcome(true, "মিডিয়া ভলিউম মিউট (০%) করা হয়েছে।")
            }
            "up" in clean || "increase" in clean || "বাড়াও" in clean -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI,
                )
                return PhoneActionOutcome(true, "মিডিয়া ভলিউম বাড়ানো হয়েছে।")
            }
            "down" in clean || "decrease" in clean || "কমাও" in clean -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI,
                )
                return PhoneActionOutcome(true, "মিডিয়া ভলিউম কমানো হয়েছে।")
            }
            else -> {
                val pct = Regex("""\d+""").find(clean)?.value?.toIntOrNull()?.coerceIn(0, 100)
                if (pct != null) {
                    val targetLevel = ((pct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetLevel, AudioManager.FLAG_SHOW_UI)
                    return PhoneActionOutcome(true, "মিডিয়া ভলিউম $pct% এ সেট করা হয়েছে।")
                }
            }
        }
        return PhoneActionOutcome(false, "ভলিউমের মাত্রা (up/down/mute অথবা ০-১০০%) স্পষ্ট নয়।")
    }

    private fun adjustBrightness(value: String): PhoneActionOutcome {
        if (!Settings.System.canWrite(appContext)) {
            return PhoneActionOutcome(
                success = false,
                message = "স্ক্রিনের ব্রাইটনেস পরিবর্তন করতে Android 'Modify System Settings' (WRITE_SETTINGS) অনুমতি প্রয়োজন।",
                missingPermission = Manifest.permission.WRITE_SETTINGS,
                opensWriteSettingsScreen = true,
            )
        }
        val clean = value.trim().lowercase()
        val current = runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128)

        val nextBrightness = when {
            "up" in clean || "increase" in clean || "বাড়াও" in clean -> (current + 45).coerceIn(10, 255)
            "down" in clean || "decrease" in clean || "কমাও" in clean -> (current - 45).coerceIn(10, 255)
            else -> {
                val pct = Regex("""\d+""").find(clean)?.value?.toIntOrNull()?.coerceIn(5, 100)
                    ?: return PhoneActionOutcome(false, "ব্রাইটনেসের মাত্রা (যেমন ৫০% বা up/down) উল্লেখ করুন।")
                ((pct / 100f) * 255).toInt().coerceIn(10, 255)
            }
        }

        Settings.System.putInt(
            appContext.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        Settings.System.putInt(
            appContext.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            nextBrightness,
        )
        val pctOut = ((nextBrightness / 255f) * 100).toInt()
        return PhoneActionOutcome(true, "স্ক্রিন ব্রাইটনেস প্রায় $pctOut% এ সেট করা হয়েছে।")
    }

    private fun openDialer(phoneNumber: String): PhoneActionOutcome {
        val clean = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (clean.isBlank()) {
            return PhoneActionOutcome(false, "ডায়াল করার জন্য সঠিক ফোন নম্বর দিন।")
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            PhoneActionOutcome(true, "ফোন ডায়ালারে $clean নম্বর প্রস্তুত করা হয়েছে।")
        }.getOrElse {
            PhoneActionOutcome(false, "ফোন ডায়ালার খোলা যায়নি।")
        }
    }

    companion object {
        private const val REMINDER_CHANNEL_ID = "vexara_reminders_channel"

        internal fun parseHourMinute(input: String): Pair<Int, Int>? {
            val clean = input.trim().lowercase()
            val match = Regex("""(\d{1,2})(?::(\d{1,2}))?\s*(am|pm)?""").find(clean) ?: return null
            var hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val meridiem = match.groupValues[3]
            if (minute !in 0..59) return null

            if (meridiem == "pm" && hour in 1..11) {
                hour += 12
            } else if (meridiem == "am" && hour == 12) {
                hour = 0
            }
            if (hour !in 0..23) return null
            return hour to minute
        }

        internal fun parseDurationSeconds(input: String): Int {
            val clean = input.trim().lowercase()
            val num = Regex("""\d+""").find(clean)?.value?.toIntOrNull() ?: return -1
            return when {
                "hour" in clean || "hr" in clean || "ঘণ্টা" in clean -> num * 3600
                "min" in clean || "মিনিট" in clean -> num * 60
                else -> num
            }
        }
    }
}
