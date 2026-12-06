package com.gilannae.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 복용약 정보.
 * prescribedDate: 처방받은 날짜, daysSupply: 처방 일수(며칠치)
 * → endDate() 가 약이 떨어지는 날, daysLeft() 가 오늘 기준 남은 일수입니다.
 */
data class Medication(
    val name: String,
    val prescribedDate: LocalDate,
    val daysSupply: Int
) {
    fun endDate(): LocalDate = prescribedDate.plusDays(daysSupply.toLong())

    fun daysLeft(today: LocalDate = LocalDate.now()): Int =
        ChronoUnit.DAYS.between(today, endDate()).toInt()

    fun prescribedDateText(): String = prescribedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)

    /** 화면에 쓰는 짧은 남은 일수 문구 */
    fun daysLeftText(today: LocalDate = LocalDate.now()): String {
        val left = daysLeft(today)
        return when {
            left > 0 -> "${left}일 뒤 떨어짐"
            left == 0 -> "오늘 떨어짐"
            else -> "기한이 ${-left}일 지났음"
        }
    }
}

/**
 * 워치·스마트링에서 받은 혈압·맥박 한 건.
 * device: "워치" / "스마트링", timeLabel: "12월 6일 오전 7:20"
 */
data class VitalRecord(
    val id: String,
    val timeLabel: String,
    val device: String,
    val systolic: Int,
    val diastolic: Int,
    val pulse: Int,
    val isAbnormal: Boolean = VitalRules.isAbnormal(systolic, diastolic, pulse)
) {
    fun bloodPressureText(): String = "$systolic/$diastolic"

    fun pulseText(): String = "${pulse}회"

    /** 화면·문자에 쓰는 한 줄 요약 */
    fun summaryText(): String = "혈압 $systolic/$diastolic · 맥박 ${pulse}회"
}

/**
 * 이상 수치 판정 기준.
 * 수축기 140 이상 또는 90 이하, 이완기 90 이상, 맥박 100 이상 또는 50 이하.
 */
object VitalRules {
    const val SYSTOLIC_HIGH = 140
    const val SYSTOLIC_LOW = 90
    const val DIASTOLIC_HIGH = 90
    const val PULSE_HIGH = 100
    const val PULSE_LOW = 50

    fun isAbnormal(systolic: Int, diastolic: Int, pulse: Int): Boolean =
        systolic >= SYSTOLIC_HIGH || systolic <= SYSTOLIC_LOW ||
            diastolic >= DIASTOLIC_HIGH || pulse >= PULSE_HIGH || pulse <= PULSE_LOW

    /** 무엇이 기준을 벗어났는지 쉬운 말로 알려 줍니다. 정상이면 빈 문자열. */
    fun abnormalReason(systolic: Int, diastolic: Int, pulse: Int): String {
        val parts = mutableListOf<String>()
        if (systolic >= SYSTOLIC_HIGH) parts.add("수축기 혈압이 높아요")
        if (systolic <= SYSTOLIC_LOW) parts.add("수축기 혈압이 낮아요")
        if (diastolic >= DIASTOLIC_HIGH) parts.add("이완기 혈압이 높아요")
        if (pulse >= PULSE_HIGH) parts.add("맥박이 빨라요")
        if (pulse <= PULSE_LOW) parts.add("맥박이 느려요")
        return parts.joinToString(", ")
    }

    fun verdictText(isAbnormal: Boolean): String = if (isAbnormal) "이상" else "정상"
}

/**
 * 길안내에 쓸 지도 앱.
 * 처음에는 고르지 않은 상태(null)이고, 한 번 고르면 기억해 두었다가 다음부터는 묻지 않습니다.
 */
enum class PreferredMapApp(val label: String) {
    NAVER("네이버지도"),
    KAKAO("카카오맵"),
    TMAP("티맵"),
    GOOGLE("구글지도")
}

/** 측정 시각을 화면에 쓰는 문구로 (예: 12월 6일 오후 6:42) */
fun vitalTimeText(now: LocalDateTime = LocalDateTime.now()): String =
    now.format(DateTimeFormatter.ofPattern("M월 d일 a h:mm", java.util.Locale.KOREAN))

/**
 * 자주 가는 병원, 복용약, 워치·스마트링 혈압·맥박 기록을 SharedPreferences 에 저장합니다.
 * (서버 없이 기기에만 저장. 회원가입·가족 공유는 다음 단계에서 연결)
 */
class GilannaeStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("gilannae_store", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_HOSPITAL = "favorite_hospital"
        private const val KEY_MEDICATIONS = "medications"
        private const val KEY_SEEDED = "sample_seeded"
        private const val KEY_BIRTH_YEAR = "birth_year"
        private const val KEY_VITALS = "vital_records"
        private const val KEY_VITALS_SEEDED = "vitals_seeded"
        private const val KEY_FAMILY_VITALS_LINKED = "family_vitals_linked"
        private const val KEY_PREFERRED_MAP = "preferred_map_app"
        private const val KEY_CUSTOM_TAGO_KEY = "custom_tago_key"

        /** 기기에 보관하는 최근 측정 기록 수 */
        const val MAX_VITALS = 30

        /** 약 떨어지기 며칠 전부터 안내할지 */
        const val REMIND_BEFORE_DAYS = 3

        /** 예시 가입자 출생연도 (1958년생 → 화면에서 바꿀 수 있습니다) */
        const val DEFAULT_BIRTH_YEAR = 1958
    }

    // ------------------------------------------------------------ 가입자 정보

    fun birthYear(): Int = prefs.getInt(KEY_BIRTH_YEAR, DEFAULT_BIRTH_YEAR)

    fun saveBirthYear(year: Int) {
        prefs.edit().putInt(KEY_BIRTH_YEAR, year.coerceIn(1900, 2020)).apply()
    }

    // ------------------------------------------------------- 선호 지도 앱

    /** 아직 고르지 않았으면 null 입니다. */
    fun preferredMapApp(): PreferredMapApp? {
        val raw = prefs.getString(KEY_PREFERRED_MAP, null) ?: return null
        return PreferredMapApp.values().firstOrNull { it.name == raw }
    }

    fun setPreferredMapApp(app: PreferredMapApp) {
        prefs.edit().putString(KEY_PREFERRED_MAP, app.name).apply()
    }

    // --------------------------------------------------- 공공데이터 인증키

    /**
     * 사용자가 화면에서 직접 넣은 공공데이터 인증키. 없으면 null.
     * (앱을 빌드할 때 넣은 키는 BuildConfig.TAGO_API_KEY 에 있고, 이 값이 있으면 그 키를 대신 씁니다.)
     */
    fun customTagoKey(): String? =
        prefs.getString(KEY_CUSTOM_TAGO_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    /** 빈 값으로 저장하면 직접 넣은 키를 지우고 빌드에 넣은 키를 씁니다. */
    fun setCustomTagoKey(key: String?) {
        val cleaned = key?.trim().orEmpty()
        prefs.edit().apply {
            if (cleaned.isEmpty()) remove(KEY_CUSTOM_TAGO_KEY) else putString(KEY_CUSTOM_TAGO_KEY, cleaned)
        }.apply()
    }

    /** 실제 조회에 쓰는 인증키 (직접 넣은 키 → 빌드에 넣은 키 순서). */
    fun tagoApiKey(): String = customTagoKey() ?: BuildConfig.TAGO_API_KEY.trim()

    // ------------------------------------------------------------ 병원

    fun favoriteHospital(): String? =
        prefs.getString(KEY_HOSPITAL, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveFavoriteHospital(name: String) {
        prefs.edit().putString(KEY_HOSPITAL, name.trim()).apply()
    }

    // ------------------------------------------------------------ 복용약

    fun medications(): List<Medication> {
        val raw = prefs.getString(KEY_MEDICATIONS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<Medication>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val name = item.optString("name").trim()
            val date = runCatching { LocalDate.parse(item.optString("prescribedDate")) }.getOrNull()
            val days = item.optInt("daysSupply", 0)
            if (name.isNotEmpty() && date != null && days > 0) {
                result.add(Medication(name, date, days))
            }
        }
        return result
    }

    /** 같은 이름의 약이 있으면 새 정보로 바꿉니다. */
    fun saveMedication(medication: Medication) {
        val list = medications().filter { it.name != medication.name }.toMutableList()
        list.add(medication)
        writeMedications(list)
    }

    fun removeMedication(name: String) {
        writeMedications(medications().filter { it.name != name })
    }

    /** 오늘 기준 3일 이하(0~3일)로 남은 약. 지난 약도 함께 알려 줍니다. */
    fun reminderMedications(today: LocalDate = LocalDate.now()): List<Medication> =
        medications()
            .filter { it.daysLeft(today) <= REMIND_BEFORE_DAYS }
            .sortedBy { it.daysLeft(today) }

    /** 앱을 처음 켰을 때 바로 확인할 수 있도록 만료 2일 전 약 1건을 한 번만 넣습니다. */
    fun seedSampleMedicationIfNeeded(today: LocalDate = LocalDate.now()) {
        if (prefs.getBoolean(KEY_SEEDED, false)) return
        if (medications().isEmpty()) {
            // 만료까지 2일 남은 샘플: 30일치를 28일 전에 처방받은 것으로 계산
            saveMedication(Medication(name = "혈압약", prescribedDate = today.minusDays(28), daysSupply = 30))
        }
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
    }

    // ------------------------------------------------- 워치·스마트링 혈압·맥박

    /** 최근 측정이 앞에 옵니다. */
    fun vitals(): List<VitalRecord> {
        val raw = prefs.getString(KEY_VITALS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<VitalRecord>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            if (id.isEmpty()) continue
            val systolic = item.optInt("systolic", 0)
            val diastolic = item.optInt("diastolic", 0)
            val pulse = item.optInt("pulse", 0)
            result.add(
                VitalRecord(
                    id = id,
                    timeLabel = item.optString("timeLabel"),
                    device = item.optString("device"),
                    systolic = systolic,
                    diastolic = diastolic,
                    pulse = pulse,
                    isAbnormal = item.optBoolean(
                        "isAbnormal",
                        VitalRules.isAbnormal(systolic, diastolic, pulse)
                    )
                )
            )
        }
        return result
    }

    fun latestVital(): VitalRecord? = vitals().firstOrNull()

    /** 기기별(워치·스마트링) 가장 최근 측정 한 건 */
    fun latestVitalOf(device: String): VitalRecord? = vitals().firstOrNull { it.device == device }

    fun saveVital(record: VitalRecord) {
        val list = vitals().filter { it.id != record.id }.toMutableList()
        list.add(0, record)
        writeVitals(list.take(MAX_VITALS))
    }

    /** 가족(보호자)에게 이상 수치 알림을 보낼지 여부 */
    fun isFamilyLinked(): Boolean = prefs.getBoolean(KEY_FAMILY_VITALS_LINKED, false)

    fun setFamilyLinked(linked: Boolean) {
        prefs.edit().putBoolean(KEY_FAMILY_VITALS_LINKED, linked).apply()
    }

    /** 앱을 처음 켰을 때 볼 수 있도록 정상 측정 2건(워치·스마트링)을 한 번만 넣습니다. */
    fun seedSampleVitalsIfNeeded(now: LocalDateTime = LocalDateTime.now()) {
        if (prefs.getBoolean(KEY_VITALS_SEEDED, false)) return
        if (vitals().isEmpty()) {
            val samples = listOf(
                VitalRecord(
                    id = "sample-watch",
                    timeLabel = vitalTimeText(now.minusHours(3)),
                    device = "워치",
                    systolic = 124,
                    diastolic = 78,
                    pulse = 72
                ),
                VitalRecord(
                    id = "sample-ring",
                    timeLabel = vitalTimeText(now.minusDays(1)),
                    device = "스마트링",
                    systolic = 119,
                    diastolic = 76,
                    pulse = 68
                )
            )
            writeVitals(samples)
        }
        prefs.edit().putBoolean(KEY_VITALS_SEEDED, true).apply()
    }

    private fun writeVitals(list: List<VitalRecord>) {
        val array = JSONArray()
        for (record in list) {
            val item = JSONObject()
            item.put("id", record.id)
            item.put("timeLabel", record.timeLabel)
            item.put("device", record.device)
            item.put("systolic", record.systolic)
            item.put("diastolic", record.diastolic)
            item.put("pulse", record.pulse)
            item.put("isAbnormal", record.isAbnormal)
            array.put(item)
        }
        prefs.edit().putString(KEY_VITALS, array.toString()).apply()
    }

    private fun writeMedications(list: List<Medication>) {
        val array = JSONArray()
        for (med in list) {
            val item = JSONObject()
            item.put("name", med.name)
            item.put("prescribedDate", med.prescribedDateText())
            item.put("daysSupply", med.daysSupply)
            array.put(item)
        }
        prefs.edit().putString(KEY_MEDICATIONS, array.toString()).apply()
    }
}
