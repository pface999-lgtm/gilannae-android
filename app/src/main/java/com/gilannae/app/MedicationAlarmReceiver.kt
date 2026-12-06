package com.gilannae.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * 약 복용 알림을 띄우는 곳입니다.
 *
 * - 예약된 복용 시각이 되면 알림을 띄웁니다. (알림을 누르면 앱이 열리고 TTS 로 안내합니다)
 * - 기기가 다시 켜지거나(BOOT_COMPLETED) 앱이 업데이트되면, 지워진 반복 알람을 다시 예약합니다.
 */
class MedicationAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "MedAlert"
        const val CHANNEL_ID = "medication_alarm"
        const val CHANNEL_NAME = "약 복용 알림"
        const val EXTRA_MEDICATION_DOSE = "com.gilannae.app.extra.MEDICATION_DOSE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> {
                runCatching { MedicationAlarmScheduler.scheduleAll(context) }
                    .onFailure { Log.w(TAG, "부팅 후 복용 알림을 다시 예약하지 못했습니다.", it) }
            }
            else -> showDoseNotification(context, intent)
        }
    }

    private fun showDoseNotification(context: Context, intent: Intent) {
        val name = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_MED_NAME)?.trim().orEmpty()
        if (name.isEmpty()) return
        val purpose = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_MED_PURPOSE)?.trim().orEmpty()
        val timeText = intent.getStringExtra(MedicationAlarmScheduler.EXTRA_MED_TIME)?.trim().orEmpty()
        val index = intent.getIntExtra(MedicationAlarmScheduler.EXTRA_DOSE_INDEX, 0)

        val body = doseMessage(name, purpose)
        createChannel(context)

        val openApp = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(
                EXTRA_MEDICATION_DOSE,
                listOf(name, purpose.replace("|", "/"), timeText).joinToString("|")
            )
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            (name.hashCode() * 31 + index) and 0x0FFFFFFF,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_medication_alarm)
            .setContentTitle("💊 약 드실 시간이에요")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            manager.notify((name.hashCode() * 31 + index) and 0x0FFFFFFF, notification)
        }.onFailure { Log.w(TAG, "복용 알림을 띄우지 못했습니다: $name", it) }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "약 드실 시간을 알려 드립니다."
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }
}

/** 알림 본문: "어르신, 심바스테롤(고지혈증·콜레스테롤 관리) 드실 시간이에요!" */
fun doseMessage(name: String, purpose: String): String {
    val purposeText = purpose.trim()
    return if (purposeText.isBlank()) {
        "어르신, $name 드실 시간이에요!"
    } else {
        "어르신, $name($purposeText) 드실 시간이에요!"
    }
}
