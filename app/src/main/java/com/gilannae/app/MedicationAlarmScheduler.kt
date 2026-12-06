package com.gilannae.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

/**
 * 약 복용 시간 알림을 예약합니다.
 *
 * 하루 복용 횟수에 따라 기본 시각이 정해집니다.
 *   하루 1번 → 08:30
 *   하루 2번 → 08:30, 19:30
 *   하루 3번 → 08:30, 12:30, 19:30
 *
 * AlarmManager 의 매일 반복(setInexactRepeating)을 씁니다. 정확한 시각이 필요한 알람이 아니라
 * (분 단위로 충분한 복용 알림) 별도의 정확한 알람 권한(SCHEDULE_EXACT_ALARM) 없이도 동작합니다.
 * 기기를 다시 켜면 반복 알람이 지워지므로 [scheduleAll] 을 부팅(BOOT_COMPLETED)과 앱 실행 때 다시 부릅니다.
 */
object MedicationAlarmScheduler {

    private const val TAG = "MedAlert"

    /** "이름|몇 번째 복용" 을 담아 두는 알람 액션 */
    const val ACTION_MEDICATION_ALARM = "com.gilannae.app.action.MEDICATION_ALARM"

    const val EXTRA_MED_NAME = "med_name"
    const val EXTRA_MED_PURPOSE = "med_purpose"
    const val EXTRA_MED_TIME = "med_time"
    const val EXTRA_DOSE_INDEX = "dose_index"

    /** 시각(0시부터 몇 분) */
    val ONCE_A_DAY = listOf(8 * 60 + 30)
    val TWICE_A_DAY = listOf(8 * 60 + 30, 19 * 60 + 30)
    val THREE_TIMES_A_DAY = listOf(8 * 60 + 30, 12 * 60 + 30, 19 * 60 + 30)

    /** 하루 복용 횟수(1/2/3)에 맞는 기본 알림 시각 */
    fun defaultTimes(dailyDoses: Int): List<Int> = when (dailyDoses.coerceIn(1, 3)) {
        1 -> ONCE_A_DAY
        2 -> TWICE_A_DAY
        else -> THREE_TIMES_A_DAY
    }

    /** 8시 30분 → "아침 08:30" */
    fun timeText(minute: Int): String {
        val hour = (minute / 60) % 24
        val min = minute % 60
        val part = when (hour) {
            in 5..10 -> "아침"
            in 11..15 -> "점심"
            in 16..20 -> "저녁"
            else -> "밤"
        }
        return "%s %02d:%02d".format(part, hour, min)
    }

    /** "아침 08:30, 저녁 19:30" */
    fun timesText(dailyDoses: Int): String =
        defaultTimes(dailyDoses).joinToString(", ") { timeText(it) }

    /** 약 하나의 알람을 모두 지우고, 켜져 있으면 다시 예약합니다. */
    fun schedule(context: Context, medication: Medication) {
        cancel(context, medication.name)
        if (!medication.alarmEnabled) return
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val times = defaultTimes(medication.dailyDoses)
        times.forEachIndexed { index, minute ->
            val pending = pendingIntent(context, medication, index, minute, PendingIntent.FLAG_UPDATE_CURRENT)
            runCatching {
                manager.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    nextTriggerMillis(minute),
                    AlarmManager.INTERVAL_DAY,
                    pending
                )
            }.onFailure { Log.w(TAG, "복용 알림을 예약하지 못했습니다: ${medication.name}", it) }
        }
    }

    /** 약 하나의 알람을 모두 취소합니다. */
    fun cancel(context: Context, name: String) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        defaultTimes(3).forEachIndexed { index, minute ->
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode(name, index),
                alarmIntent(context, name, "", minute, index),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
        }
    }

    /** 기기에 저장된 약 전체를 다시 예약합니다. (부팅·앱 실행·저장 직후) */
    fun scheduleAll(context: Context) {
        val store = GilannaeStore(context)
        store.medications().forEach { schedule(context, it) }
    }

    /** 지금보다 뒤인 가장 가까운 그 시각 (오늘 이미 지났으면 내일) */
    fun nextTriggerMillis(minute: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, (minute / 60) % 24)
            set(Calendar.MINUTE, minute % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (calendar.timeInMillis <= nowMillis) calendar.add(Calendar.DAY_OF_YEAR, 1)
        return calendar.timeInMillis
    }

    /** 알림을 눌렀을 때 열 앱 화면에 실어 보내는 값 ("이름|효능|시각") */
    fun reminderPayload(medication: Medication, minute: Int): String {
        val purpose = medication.purpose.trim().replace("|", "/")
        return "${medication.name}|$purpose|${timeText(minute)}"
    }

    private fun alarmIntent(context: Context, name: String, purpose: String, minute: Int, index: Int): Intent =
        Intent(context, MedicationAlarmReceiver::class.java).apply {
            action = ACTION_MEDICATION_ALARM
            putExtra(EXTRA_MED_NAME, name)
            putExtra(EXTRA_MED_PURPOSE, purpose)
            putExtra(EXTRA_MED_TIME, timeText(minute))
            putExtra(EXTRA_DOSE_INDEX, index)
        }

    private fun pendingIntent(
        context: Context,
        medication: Medication,
        index: Int,
        minute: Int,
        baseFlags: Int
    ): PendingIntent {
        val intent = alarmIntent(context, medication.name, medication.purpose, minute, index)
        val flags = baseFlags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode(medication.name, index), intent, flags)
    }

    /** 약 이름과 복용 순번으로 알람을 구분하는 번호 */
    private fun requestCode(name: String, index: Int): Int =
        (name.hashCode() * 31 + index) and 0x0FFFFFFF

    /** Android 13 이상에서 알림 권한이 있는지 */
    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }
}
