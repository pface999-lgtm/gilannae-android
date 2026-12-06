package com.gilannae.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 복용약 정보.
 * prescribedDate: 처방받은 날짜, daysSupply: 처방 일수(며칠치)
 * → endDate() 가 약이 떨어지는 날, daysLeft() 가 오늘 기준 남은 일수입니다.
 *
 * v0.7.2 부터는 복용 알림에 쓰는 정보도 함께 저장합니다.
 * - purpose: 무엇 때문에 먹는 약인지 (예: "고지혈증·콜레스테롤 관리")
 * - dailyDoses: 하루 복용 횟수 (1/2/3)
 * - alarmEnabled: 복용 시간 알림을 울릴지
 *
 * v0.8.0 부터는 언제 먹는 약인지도 함께 저장합니다.
 * - mealTiming: "식전" / "식후" / "식사 무관"
 * - timeSlots: "아침" / "점심" / "저녁" / "자기전" (예: 아침·저녁)
 *   예전에 저장한 약은 비어 있어서, 하루 횟수에 맞춰 자동으로 채웁니다. ([slots])
 */
data class Medication(
    val name: String,
    val prescribedDate: LocalDate,
    val daysSupply: Int,
    val purpose: String = "",
    val dailyDoses: Int = 1,
    val alarmEnabled: Boolean = true,
    val mealTiming: String = MEAL_AFTER,
    val timeSlots: List<String> = emptyList()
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

    /** 하루 복용 횟수 (1~3으로 맞춥니다) */
    fun doses(): Int = dailyDoses.coerceIn(1, 3)

    /** 효능이 비어 있으면 "복용 중인 약" 으로 대신합니다. */
    fun purposeText(): String = purpose.trim().ifBlank { "복용 중인 약" }

    /** 언제 먹는 약인지. 비어 있으면 "식후" 로 봅니다. */
    fun mealText(): String = mealTiming.trim().ifBlank { MEAL_AFTER }

    /**
     * 실제로 알림을 울릴 시간대 (아침→점심→저녁→자기전 차례).
     * 시간대를 저장하지 않은 예전 약은 하루 횟수에 맞춰 채웁니다.
     */
    fun slots(): List<String> {
        val saved = timeSlots.filter { it in SLOT_ORDER }
        if (saved.isEmpty()) return defaultTimeSlotsFor(doses())
        val ordered = SLOT_ORDER.filter { it in saved }
        return if (ordered.size == doses()) ordered else ordered.take(doses()).ifEmpty { defaultTimeSlotsFor(doses()) }
    }

    fun slotsText(): String = slots().joinToString("·")

    /**
     * 저장된 약 카드의 큰 글씨:
     * "하루 1번 · 저녁 · 식후 · 고지혈증·콜레스테롤 관리 때문에 먹는 약"
     */
    fun doseSummaryText(): String =
        "하루 ${doses()}번 · ${slotsText()} · ${mealText()} · ${purposeText()} 때문에 먹는 약"

    /** "아침 08:30, 저녁 19:30" / 알림을 꺼 두었으면 안내 문구 */
    fun alarmTimesText(): String =
        if (alarmEnabled) MedicationAlarmScheduler.timesText(this) else "알림 꺼짐"

    companion object {
        const val MEAL_BEFORE = "식전"
        const val MEAL_AFTER = "식후"
        const val MEAL_ANY = "식사 무관"
        val MEAL_TIMINGS = listOf(MEAL_BEFORE, MEAL_AFTER, MEAL_ANY)

        const val SLOT_MORNING = "아침"
        const val SLOT_LUNCH = "점심"
        const val SLOT_EVENING = "저녁"
        const val SLOT_BED = "자기전"
        val SLOT_ORDER = listOf(SLOT_MORNING, SLOT_LUNCH, SLOT_EVENING, SLOT_BED)
    }
}

/** 요구사항의 이름(MedicationRecord)으로도 같은 약 정보를 가리킵니다. */
typealias MedicationRecord = Medication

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
 * 반려동물 병원 일정 한 건. (v0.8.0)
 * petName: 반려동불 이름 (예: 콩이), clinicName: 동물병원 이름
 */
data class PetVetAppointment(
    val id: String,
    val petName: String,
    val clinicName: String,
    val date: LocalDate,
    val time: String = "",
    val memo: String = ""
) {
    fun dateText(): String = "${date.monthValue}월 ${date.dayOfMonth}일 (${weekdayKorean(date)})"

    fun whenText(): String = listOf(dateText(), time).filter { it.isNotBlank() }.joinToString(" ")

    fun dDayText(today: LocalDate = LocalDate.now()): String {
        val days = ChronoUnit.DAYS.between(today, date).toInt()
        return when {
            days > 0 -> "${days}일 뒤"
            days == 0 -> "오늘"
            else -> "${-days}일 지남"
        }
    }
}

/** 사용자가 직접 넣은 일반 일정 한 건. (v0.8.0) */
data class SavedSchedule(
    val id: String,
    val title: String,
    val date: LocalDate,
    val time: String = "",
    val place: String = "",
    val memo: String = ""
) {
    fun dateText(): String = "${date.monthValue}월 ${date.dayOfMonth}일 (${weekdayKorean(date)})"

    fun whenText(): String = listOf(dateText(), time).filter { it.isNotBlank() }.joinToString(" ")

    fun dDayText(today: LocalDate = LocalDate.now()): String {
        val days = ChronoUnit.DAYS.between(today, date).toInt()
        return when {
            days > 0 -> "${days}일 뒤"
            days == 0 -> "오늘"
            else -> "${-days}일 지남"
        }
    }
}

/** 가족 공금 내역 한 건. amount 가 + 면 입금, - 면 지출. (v0.8.0) */
data class FundEntry(
    val id: String,
    val title: String,
    val amount: Long,
    val date: LocalDate,
    val memo: String = ""
) {
    fun dateText(): String = "${date.monthValue}월 ${date.dayOfMonth}일"

    fun amountText(): String = (if (amount >= 0) "+" else "-") + wonText(kotlin.math.abs(amount)) + "원"
}

/** 1,250원 처럼 천 단위로 끊어 씁니다. */
fun wonText(amount: Long): String = String.format(java.util.Locale.KOREA, "%,d", amount)

/** 12월 9일 (화) 에 쓰는 요일 */
fun weekdayKorean(date: LocalDate): String =
    listOf("월", "화", "수", "목", "금", "토", "일")[date.dayOfWeek.value - 1]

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
 * 가입한 사용자 한 명.
 * - birthDate: 생년월일 (만 나이를 정확히 계산하는 기준)
 * - phone: 연락처
 * - userId: 로그인 아이디
 * - passwordHash: 비밀번호 SHA-256 해시 (원문은 저장하지 않습니다)
 * - role: "어르신" 또는 "자녀/보호자"
 *
 * v0.7.2 에서 상세정보를 더했습니다. (모두 비어 있어도 동작합니다)
 * - gender: "남성"/"여성"/""
 * - bloodType: "A형"/"B형"/"O형"/"AB형"/"모름"/""
 * - address: 주소
 * - conditions: 질환 정보 (예: "고혈압, 고지혈증")
 * - guardianName / guardianPhone: 가족(보호자) 연락처 (가족 알림과 같은 값)
 */
data class UserProfile(
    val name: String,
    val birthDate: LocalDate,
    val phone: String,
    val userId: String,
    val passwordHash: String,
    val role: String,
    val gender: String = "",
    val bloodType: String = "",
    val address: String = "",
    val conditions: String = "",
    val guardianName: String = "",
    val guardianPhone: String = ""
) {
    /** 만 나이. 생일이 지나야 한 살 더 먹습니다. */
    fun age(today: LocalDate = LocalDate.now()): Int = Period.between(birthDate, today).years

    fun birthDateText(): String = birthDate.format(DateTimeFormatter.ISO_LOCAL_DATE)

    /** 화면용: 1955년 3월 15일생 · 만 71세 */
    fun birthSummary(today: LocalDate = LocalDate.now()): String =
        "${birthDate.year}년 ${birthDate.monthValue}월 ${birthDate.dayOfMonth}일생 · 만 ${age(today)}세"

    val isSenior: Boolean get() = role == ROLE_SENIOR

    /** 혈액형·질환·주소 중 하나라도 입력했는지 (회원가입 직후 상세정보 안내에 씁니다) */
    val hasDetails: Boolean
        get() = gender.isNotBlank() || bloodType.isNotBlank() || address.isNotBlank() || conditions.isNotBlank()

    companion object {
        const val ROLE_SENIOR = "어르신"
        const val ROLE_GUARDIAN = "자녀/보호자"
        val ROLES = listOf(ROLE_SENIOR, ROLE_GUARDIAN)

        val GENDERS = listOf("남성", "여성")
        val BLOOD_TYPES = listOf("A형", "B형", "O형", "AB형", "모름")

        /** 질환 정보 빠른 입력 (어르신이 흔히 갖고 있는 질환) */
        val COMMON_CONDITIONS = listOf("고혈압", "당뇨", "고지혈증", "심장질환", "관절염", "골다공증")
    }
}

/** 회원가입·로그인 결과 */
sealed class AuthResult {
    data class Success(val profile: UserProfile) : AuthResult()
    data class Failure(val message: String) : AuthResult()
}

/**
 * 입력값을 화면에서 쓰기 좋게 다듬는 도우미들.
 * 생년월일·연락처는 화면 상태에는 **숫자만** 담아 두고(커서가 튀지 않게),
 * 보여 줄 때와 저장할 때만 하이픈을 넣습니다. (v0.7.3)
 */
object AccountInput {

    /** 숫자만 남기고 8자리까지만 (생년월일) */
    fun birthDateDigits(raw: String): String = raw.filter { it.isDigit() }.take(8)

    /**
     * 생년월일에 하이픈이 들어갈 자리(숫자 기준 위치).
     * 19550315 → 4, 6  /  195503 → 4  /  1955 → 없음
     */
    fun birthDateGroupEnds(raw: String): List<Int> {
        val digits = birthDateDigits(raw)
        return listOf(4, 6).filter { it < digits.length }
    }

    /** 19550315 → 1955-03-15 처럼 입력하는 동안 자동으로 하이픈을 넣습니다. */
    fun formatBirthDate(raw: String): String = joinWithHyphen(birthDateDigits(raw), birthDateGroupEnds(raw))

    /** "1955-03-15" 또는 "19550315" 를 날짜로. 형식이 틀리면 null. */
    fun parseBirthDate(raw: String): LocalDate? {
        val text = raw.trim()
        val formatter = DateTimeFormatter.ISO_LOCAL_DATE
        val parsed = if (text.length == 8 && text.all { it.isDigit() }) {
            runCatching { LocalDate.parse("${text.substring(0, 4)}-${text.substring(4, 6)}-${text.substring(6)}") }
        } else {
            runCatching { LocalDate.parse(text, formatter) }
        }
        return parsed.getOrNull()
    }

    /** 숫자만 남기고 11자리까지 (연락처) */
    fun phoneDigits(raw: String): String = raw.filter { it.isDigit() }.take(11)

    /**
     * 연락처에 하이픈이 들어갈 자리(숫자 기준 위치).
     * 02로 시작하면 02-1234-5678(2-4-4), 그 밖의 11자리는 010-1234-5678(3-4-4),
     * 10자리 지역번호는 031-123-4567(3-3-4)로 나눕니다.
     */
    fun phoneGroupEnds(raw: String): List<Int> {
        val digits = phoneDigits(raw)
        return when {
            digits.startsWith("02") -> listOf(2, 6)
            digits.length == 10 -> listOf(3, 6)
            else -> listOf(3, 7)
        }.filter { it < digits.length }
    }

    /** 01012345678 → 010-1234-5678 / 0212345678 → 02-1234-5678 */
    fun formatPhone(raw: String): String = joinWithHyphen(phoneDigits(raw), phoneGroupEnds(raw))

    /** 숫자 문자열을 정해진 자리에서 '-'로 끊어 보여 줍니다. */
    fun joinWithHyphen(digits: String, ends: List<Int>): String {
        if (ends.isEmpty()) return digits
        return buildString {
            var start = 0
            for (end in ends) {
                if (end > digits.length || end <= start) continue
                if (length > 0) append('-')
                append(digits, start, end)
                start = end
            }
            if (start < digits.length) {
                if (length > 0) append('-')
                append(digits, start, digits.length)
            }
        }
    }
}

/** 비밀번호는 원문 대신 SHA-256 해시로만 저장합니다. (아이디를 섞어 같은 비밀번호도 다르게 보이게) */
fun hashPassword(userId: String, password: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest("gilannae|${userId.trim().lowercase()}|$password".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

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
        private const val KEY_BIRTH_YEAR = "birth_year"
        private const val KEY_VITALS = "vital_records"
        private const val KEY_FAMILY_VITALS_LINKED = "family_vitals_linked"
        private const val KEY_PREFERRED_MAP = "preferred_map_app"
        private const val KEY_CUSTOM_TAGO_KEY = "custom_tago_key"

        // ---- 회원가입·로그인 (v0.7.0)
        private const val KEY_USERS = "user_profiles"
        private const val KEY_CURRENT_USER = "current_user_id"

        // ---- v0.3~v0.6 예시 데이터 정리 (v0.7.0 최초 실행 1회)
        private const val KEY_SAMPLE_WIPED_070 = "sample_wiped_070"
        private const val LEGACY_KEY_SAMPLE_SEEDED = "sample_seeded"
        private const val LEGACY_KEY_VITALS_SEEDED = "vitals_seeded"

        // ---- v0.8.0 최근 다녀온 곳·자주 가는 곳·가족 단톡방·반려동물·일정·공금
        private const val KEY_RECENT_PLACES = "recent_places"
        private const val KEY_FAVORITE_PLACES = "favorite_places"
        private const val KEY_FAMILY_CHAT_URL = "family_chat_url"
        private const val KEY_PET_APPOINTMENTS = "pet_vet_appointments"
        private const val KEY_SCHEDULES = "saved_schedules"
        private const val KEY_FUND_ENTRIES = "fund_entries"

        /** 최근 다녀온 곳은 이 개수까지만 기억합니다. */
        const val MAX_RECENT_PLACES = 10

        /** v0.3~v0.6 이 처음 실행 때 넣던 예시 약·측정값 */
        private const val SAMPLE_MED_NAME = "혈압약"
        private const val SAMPLE_MED_DAYS = 30
        private val SAMPLE_VITAL_IDS = listOf("sample-watch", "sample-ring")

        /** 기기에 보관하는 최근 측정 기록 수 */
        const val MAX_VITALS = 30

        /** 약 떨어지기 며칠 전부터 안내할지 */
        const val REMIND_BEFORE_DAYS = 3

        /** 로그인 전 화면에서만 쓰는 기본 출생연도 */
        const val DEFAULT_BIRTH_YEAR = 1958

        /** 아이디·비밀번호 길이 기준 */
        const val MIN_USER_ID_LENGTH = 4
        const val MAX_USER_ID_LENGTH = 20
        const val MIN_PASSWORD_LENGTH = 4
    }

    // ------------------------------------------------------- 회원가입·로그인

    /** 이 기기에 가입된 계정 전체 */
    fun users(): List<UserProfile> {
        val raw = prefs.getString(KEY_USERS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<UserProfile>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val userId = item.optString("userId").trim()
            val name = item.optString("name").trim()
            val birthDate = AccountInput.parseBirthDate(item.optString("birthDate"))
            if (userId.isEmpty() || name.isEmpty() || birthDate == null) continue
            result.add(
                UserProfile(
                    name = name,
                    birthDate = birthDate,
                    phone = item.optString("phone"),
                    userId = userId,
                    passwordHash = item.optString("passwordHash"),
                    role = item.optString("role", UserProfile.ROLE_SENIOR),
                    gender = item.optString("gender"),
                    bloodType = item.optString("bloodType"),
                    address = item.optString("address"),
                    conditions = item.optString("conditions"),
                    guardianName = item.optString("guardianName"),
                    guardianPhone = item.optString("guardianPhone")
                )
            )
        }
        return result
    }

    /** 지금 로그인한 사용자. 로그아웃 상태이거나 계정이 없으면 null. */
    fun currentUser(): UserProfile? {
        val id = prefs.getString(KEY_CURRENT_USER, null)?.trim().orEmpty()
        if (id.isEmpty()) return null
        return users().firstOrNull { it.userId.equals(id, ignoreCase = true) }
    }

    fun hasAccount(): Boolean = users().isNotEmpty()

    /**
     * 회원가입. 빈 칸·형식·중복 아이디를 모두 확인하고, 통과하면 바로 로그인 상태로 만듭니다.
     * (휴대폰 본인인증은 다음 단계에서 붙일 자리입니다.)
     */
    fun signUp(
        name: String,
        birthDateText: String,
        phone: String,
        userId: String,
        password: String,
        passwordConfirm: String,
        role: String
    ): AuthResult {
        val cleanedName = name.trim()
        val cleanedId = userId.trim()
        val cleanedPhone = AccountInput.phoneDigits(phone)
        val cleanedRole = if (role == UserProfile.ROLE_GUARDIAN) UserProfile.ROLE_GUARDIAN else UserProfile.ROLE_SENIOR

        if (cleanedName.isEmpty()) return AuthResult.Failure("이름을 입력해 주세요.")
        if (cleanedName.length < 2) return AuthResult.Failure("이름을 두 글자 이상 입력해 주세요.")

        val birthDate = AccountInput.parseBirthDate(birthDateText)
            ?: return AuthResult.Failure("생년월일을 8자리로 입력해 주세요. 예: 1955-03-15 또는 19550315")
        val today = LocalDate.now()
        if (birthDate.isAfter(today)) return AuthResult.Failure("생년월일이 오늘보다 뒤일 수 없어요. 다시 확인해 주세요.")
        if (birthDate.year < 1900) return AuthResult.Failure("생년월일을 다시 확인해 주세요. 1900년 이후로 입력해 주세요.")
        if (Period.between(birthDate, today).years > 120) return AuthResult.Failure("생년월일을 다시 확인해 주세요.")

        if (cleanedPhone.isEmpty()) return AuthResult.Failure("연락처를 입력해 주세요.")
        if (cleanedPhone.length < 9 || cleanedPhone.length > 11 || !cleanedPhone.startsWith("0")) {
            return AuthResult.Failure("연락처를 다시 확인해 주세요. 예: 010-1234-5678")
        }

        if (cleanedId.isEmpty()) return AuthResult.Failure("아이디를 입력해 주세요.")
        if (cleanedId.length < MIN_USER_ID_LENGTH || cleanedId.length > MAX_USER_ID_LENGTH) {
            return AuthResult.Failure("아이디는 ${MIN_USER_ID_LENGTH}~${MAX_USER_ID_LENGTH}자로 입력해 주세요.")
        }
        if (!cleanedId.all { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' }) {
            return AuthResult.Failure("아이디는 영문·숫자·_ . - 만 쓸 수 있어요.")
        }
        if (users().any { it.userId.equals(cleanedId, ignoreCase = true) }) {
            return AuthResult.Failure("이미 가입된 아이디예요. 다른 아이디를 입력하거나 로그인해 주세요.")
        }

        if (password.isEmpty()) return AuthResult.Failure("비밀번호를 입력해 주세요.")
        if (password.length < MIN_PASSWORD_LENGTH) {
            return AuthResult.Failure("비밀번호는 ${MIN_PASSWORD_LENGTH}자 이상으로 정해 주세요.")
        }
        if (password != passwordConfirm) return AuthResult.Failure("비밀번호와 비밀번호 확인이 서로 달라요.")

        val profile = UserProfile(
            name = cleanedName,
            birthDate = birthDate,
            phone = AccountInput.formatPhone(cleanedPhone),
            userId = cleanedId,
            passwordHash = hashPassword(cleanedId, password),
            role = cleanedRole
        )
        writeUsers(users() + profile)
        prefs.edit().putString(KEY_CURRENT_USER, profile.userId).apply()
        return AuthResult.Success(profile)
    }

    /** 아이디·비밀번호 로그인. 아이디는 대소문자를 가리지 않습니다. */
    fun login(userId: String, password: String): AuthResult {
        val cleanedId = userId.trim()
        if (cleanedId.isEmpty()) return AuthResult.Failure("아이디를 입력해 주세요.")
        if (password.isEmpty()) return AuthResult.Failure("비밀번호를 입력해 주세요.")
        val profile = users().firstOrNull { it.userId.equals(cleanedId, ignoreCase = true) }
            ?: return AuthResult.Failure("가입된 아이디가 아니에요. 회원가입을 먼저 해 주세요.")
        if (profile.passwordHash != hashPassword(profile.userId, password)) {
            return AuthResult.Failure("비밀번호가 맞지 않아요. 다시 입력해 주세요.")
        }
        prefs.edit().putString(KEY_CURRENT_USER, profile.userId).apply()
        return AuthResult.Success(profile)
    }

    fun logout() {
        prefs.edit().remove(KEY_CURRENT_USER).apply()
    }

    private fun writeUsers(list: List<UserProfile>) {
        val array = JSONArray()
        for (profile in list) {
            val item = JSONObject()
            item.put("name", profile.name)
            item.put("birthDate", profile.birthDateText())
            item.put("phone", profile.phone)
            item.put("userId", profile.userId)
            item.put("passwordHash", profile.passwordHash)
            item.put("role", profile.role)
            item.put("gender", profile.gender)
            item.put("bloodType", profile.bloodType)
            item.put("address", profile.address)
            item.put("conditions", profile.conditions)
            item.put("guardianName", profile.guardianName)
            item.put("guardianPhone", profile.guardianPhone)
            array.put(item)
        }
        prefs.edit().putString(KEY_USERS, array.toString()).apply()
    }

    /**
     * 내 상세정보(성별·혈액형·주소·질환·가족 연락처)를 저장합니다.
     * 이름·생년월일·연락처도 회원가입 때와 같은 기준으로 다시 확인합니다.
     * 아이디·비밀번호·역할은 바꾸지 않습니다.
     */
    fun updateProfile(
        userId: String,
        name: String,
        birthDateText: String,
        phone: String,
        gender: String,
        bloodType: String,
        address: String,
        conditions: String,
        guardianName: String,
        guardianPhone: String
    ): AuthResult {
        val target = users().firstOrNull { it.userId.equals(userId.trim(), ignoreCase = true) }
            ?: return AuthResult.Failure("로그인 정보를 찾지 못했어요. 다시 로그인해 주세요.")

        val cleanedName = name.trim()
        val cleanedPhone = AccountInput.phoneDigits(phone)
        if (cleanedName.isEmpty()) return AuthResult.Failure("이름을 입력해 주세요.")
        if (cleanedName.length < 2) return AuthResult.Failure("이름을 두 글자 이상 입력해 주세요.")

        val birthDate = AccountInput.parseBirthDate(birthDateText)
            ?: return AuthResult.Failure("생년월일을 8자리로 입력해 주세요. 예: 1955-03-15 또는 19550315")
        val today = LocalDate.now()
        if (birthDate.isAfter(today)) return AuthResult.Failure("생년월일이 오늘보다 뒤일 수 없어요. 다시 확인해 주세요.")
        if (birthDate.year < 1900) return AuthResult.Failure("생년월일을 다시 확인해 주세요. 1900년 이후로 입력해 주세요.")

        if (cleanedPhone.isEmpty()) return AuthResult.Failure("연락처를 입력해 주세요.")
        if (cleanedPhone.length < 9 || cleanedPhone.length > 11 || !cleanedPhone.startsWith("0")) {
            return AuthResult.Failure("연락처를 다시 확인해 주세요. 예: 010-1234-5678")
        }

        val cleanedGender = if (gender in UserProfile.GENDERS) gender else ""
        val cleanedBloodType = if (bloodType in UserProfile.BLOOD_TYPES) bloodType else ""

        val updated = target.copy(
            name = cleanedName,
            birthDate = birthDate,
            phone = AccountInput.formatPhone(cleanedPhone),
            gender = cleanedGender,
            bloodType = cleanedBloodType,
            address = address.trim(),
            conditions = conditions.trim(),
            guardianName = guardianName.trim(),
            guardianPhone = AccountInput.formatPhone(guardianPhone)
        )
        writeUsers(users().map { if (it.userId.equals(target.userId, ignoreCase = true)) updated else it })
        return AuthResult.Success(updated)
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
                result.add(
                    Medication(
                        name = name,
                        prescribedDate = date,
                        daysSupply = days,
                        purpose = item.optString("purpose"),
                        dailyDoses = item.optInt("dailyDoses", 1).coerceIn(1, 3),
                        alarmEnabled = item.optBoolean("alarmEnabled", true),
                        // v0.8.0: 예전에 저장한 약에는 아래 두 값이 없습니다. (기본값으로 동작)
                        mealTiming = item.optString("mealTiming").ifBlank { Medication.MEAL_AFTER },
                        timeSlots = readTimeSlots(item.optJSONArray("timeSlots"))
                    )
                )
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

    /** 복용 알림만 켜고 끕니다. (다른 정보는 그대로 둡니다) */
    fun setMedicationAlarm(name: String, enabled: Boolean) {
        val list = medications().map {
            if (it.name == name) it.copy(alarmEnabled = enabled) else it
        }
        writeMedications(list)
    }

    /** 오늘 기준 3일 이하(0~3일)로 남은 약. 지난 약도 함께 알려 줍니다. */
    fun reminderMedications(today: LocalDate = LocalDate.now()): List<Medication> =
        medications()
            .filter { it.daysLeft(today) <= REMIND_BEFORE_DAYS }
            .sortedBy { it.daysLeft(today) }

    /**
     * v0.7.0 최초 실행 때 한 번만 부릅니다.
     *
     * v0.3~v0.6 은 앱을 처음 켜면 보여 주기용 예시 데이터(혈압약 1건, 워치·스마트링 측정 2건)를
     * 자동으로 넣었습니다. 이제는 예시를 넣지 않고 사용자가 직접 등록하므로,
     * 예전에 들어간 예시만 골라 지워 아무 데이터도 없는 상태에서 시작하게 합니다.
     * - 사용자가 직접 등록·측정한 값은 그대로 둡니다.
     *   (측정값은 id 가 "sample-watch" / "sample-ring" 인 것만, 약은 예시 그대로인 1건만 지웁니다.)
     */
    fun wipeLegacySampleDataIfNeeded() {
        if (prefs.getBoolean(KEY_SAMPLE_WIPED_070, false)) return

        val hadMedicationSample = prefs.getBoolean(LEGACY_KEY_SAMPLE_SEEDED, false)
        val hadVitalsSample = prefs.getBoolean(LEGACY_KEY_VITALS_SEEDED, false)

        if (hadMedicationSample) {
            val current = medications()
            val onlyTheSample = current.size == 1 &&
                current.first().name == SAMPLE_MED_NAME &&
                current.first().daysSupply == SAMPLE_MED_DAYS
            if (onlyTheSample) writeMedications(emptyList())
        }

        if (hadVitalsSample) {
            val current = vitals()
            val kept = current.filter { it.id !in SAMPLE_VITAL_IDS }
            if (kept.size != current.size) writeVitals(kept)
        }

        prefs.edit()
            .putBoolean(KEY_SAMPLE_WIPED_070, true)
            .remove(LEGACY_KEY_SAMPLE_SEEDED)
            .remove(LEGACY_KEY_VITALS_SEEDED)
            .apply()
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
            item.put("purpose", med.purpose)
            item.put("dailyDoses", med.doses())
            item.put("alarmEnabled", med.alarmEnabled)
            item.put("mealTiming", med.mealText())
            item.put("timeSlots", JSONArray().apply { med.slots().forEach { put(it) } })
            array.put(item)
        }
        prefs.edit().putString(KEY_MEDICATIONS, array.toString()).apply()
    }

    /** JSON 배열에서 복용 시간대만 읽습니다. 없거나 깨졌으면 빈 목록. */
    private fun readTimeSlots(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = mutableListOf<String>()
        for (index in 0 until array.length()) {
            val slot = array.optString(index).trim()
            if (slot in Medication.SLOT_ORDER && slot !in result) result.add(slot)
        }
        return result
    }

    // ======================================================== v0.8.0 최근·자주 가는 곳

    /** 최근 다녀온 곳. 최근에 간 곳이 앞에 오고, 최대 [MAX_RECENT_PLACES] 개입니다. */
    fun recentPlaces(): List<String> = readStringList(KEY_RECENT_PLACES)

    /** 길안내를 시작할 때마다 목적지를 기록합니다. 같은 곳은 맨 앞으로 올립니다. */
    fun addRecentPlace(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        val list = (listOf(cleaned) + recentPlaces().filter { it != cleaned }).take(MAX_RECENT_PLACES)
        writeStringList(KEY_RECENT_PLACES, list)
    }

    fun removeRecentPlace(name: String) {
        writeStringList(KEY_RECENT_PLACES, recentPlaces().filter { it != name })
    }

    /** 자주 가는 곳(즐겨찾기). 등록한 차례대로 보여 줍니다. */
    fun favoritePlaces(): List<String> = readStringList(KEY_FAVORITE_PLACES)

    fun isFavoritePlace(name: String): Boolean = favoritePlaces().any { it == name.trim() }

    /** 이미 있으면 그대로 두고, 없으면 맨 뒤에 붙입니다. */
    fun addFavoritePlace(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        val list = favoritePlaces()
        if (list.any { it == cleaned }) return
        writeStringList(KEY_FAVORITE_PLACES, list + cleaned)
    }

    fun removeFavoritePlace(name: String) {
        writeStringList(KEY_FAVORITE_PLACES, favoritePlaces().filter { it != name })
    }

    // ======================================================== v0.8.0 가족 단톡방

    /** 가족 오채팅방 링크. 없으면 null. */
    fun familyChatUrl(): String? = prefs.getString(KEY_FAMILY_CHAT_URL, null)
        ?.trim()?.takeIf { it.isNotEmpty() }

    /** 빈 값으로 저장하면 링크를 지웁니다. */
    fun saveFamilyChatUrl(url: String) {
        val cleaned = url.trim()
        prefs.edit().apply {
            if (cleaned.isEmpty()) remove(KEY_FAMILY_CHAT_URL) else putString(KEY_FAMILY_CHAT_URL, cleaned)
        }.apply()
    }

    // ======================================================== v0.8.0 반려동물 병원 일정

    /** 반려동물 병원 일정. 가까운 날짜가 앞에 옵니다. */
    fun petAppointments(): List<PetVetAppointment> {
        val array = runCatching { JSONArray(prefs.getString(KEY_PET_APPOINTMENTS, null) ?: "[]") }.getOrNull()
            ?: return emptyList()
        val result = mutableListOf<PetVetAppointment>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val petName = item.optString("petName").trim()
            val clinicName = item.optString("clinicName").trim()
            val date = runCatching { LocalDate.parse(item.optString("date")) }.getOrNull()
            if (id.isEmpty() || clinicName.isEmpty() || date == null) continue
            result.add(
                PetVetAppointment(
                    id = id,
                    petName = petName,
                    clinicName = clinicName,
                    date = date,
                    time = item.optString("time"),
                    memo = item.optString("memo")
                )
            )
        }
        return result.sortedBy { it.date }
    }

    fun savePetAppointment(appointment: PetVetAppointment) {
        val list = petAppointments().filter { it.id != appointment.id }.toMutableList()
        list.add(appointment)
        writePetAppointments(list)
    }

    fun removePetAppointment(id: String) {
        writePetAppointments(petAppointments().filter { it.id != id })
    }

    private fun writePetAppointments(list: List<PetVetAppointment>) {
        val array = JSONArray()
        for (appointment in list.sortedBy { it.date }) {
            val item = JSONObject()
            item.put("id", appointment.id)
            item.put("petName", appointment.petName)
            item.put("clinicName", appointment.clinicName)
            item.put("date", appointment.date.toString())
            item.put("time", appointment.time)
            item.put("memo", appointment.memo)
            array.put(item)
        }
        prefs.edit().putString(KEY_PET_APPOINTMENTS, array.toString()).apply()
    }

    // ======================================================== v0.8.0 일정

    fun schedules(): List<SavedSchedule> {
        val array = runCatching { JSONArray(prefs.getString(KEY_SCHEDULES, null) ?: "[]") }.getOrNull()
            ?: return emptyList()
        val result = mutableListOf<SavedSchedule>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val title = item.optString("title").trim()
            val date = runCatching { LocalDate.parse(item.optString("date")) }.getOrNull()
            if (id.isEmpty() || title.isEmpty() || date == null) continue
            result.add(
                SavedSchedule(
                    id = id,
                    title = title,
                    date = date,
                    time = item.optString("time"),
                    place = item.optString("place"),
                    memo = item.optString("memo")
                )
            )
        }
        return result.sortedBy { it.date }
    }

    fun saveSchedule(schedule: SavedSchedule) {
        val list = schedules().filter { it.id != schedule.id }.toMutableList()
        list.add(schedule)
        writeSchedules(list)
    }

    fun removeSchedule(id: String) {
        writeSchedules(schedules().filter { it.id != id })
    }

    private fun writeSchedules(list: List<SavedSchedule>) {
        val array = JSONArray()
        for (schedule in list.sortedBy { it.date }) {
            val item = JSONObject()
            item.put("id", schedule.id)
            item.put("title", schedule.title)
            item.put("date", schedule.date.toString())
            item.put("time", schedule.time)
            item.put("place", schedule.place)
            item.put("memo", schedule.memo)
            array.put(item)
        }
        prefs.edit().putString(KEY_SCHEDULES, array.toString()).apply()
    }

    // ======================================================== v0.8.0 가족 공금

    /** 공금 내역. 최근 날짜가 앞에 옵니다. */
    fun fundEntries(): List<FundEntry> {
        val array = runCatching { JSONArray(prefs.getString(KEY_FUND_ENTRIES, null) ?: "[]") }.getOrNull()
            ?: return emptyList()
        val result = mutableListOf<FundEntry>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val title = item.optString("title").trim()
            val date = runCatching { LocalDate.parse(item.optString("date")) }.getOrNull()
            if (id.isEmpty() || title.isEmpty() || date == null) continue
            result.add(
                FundEntry(
                    id = id,
                    title = title,
                    amount = item.optLong("amount", 0L),
                    date = date,
                    memo = item.optString("memo")
                )
            )
        }
        return result.sortedByDescending { it.date }
    }

    /** 지금까지 넣고 쓴 것을 더한 잔액 */
    fun fundBalance(): Long = fundEntries().sumOf { it.amount }

    fun saveFundEntry(entry: FundEntry) {
        val list = fundEntries().filter { it.id != entry.id }.toMutableList()
        list.add(entry)
        writeFundEntries(list)
    }

    fun removeFundEntry(id: String) {
        writeFundEntries(fundEntries().filter { it.id != id })
    }

    private fun writeFundEntries(list: List<FundEntry>) {
        val array = JSONArray()
        for (entry in list) {
            val item = JSONObject()
            item.put("id", entry.id)
            item.put("title", entry.title)
            item.put("amount", entry.amount)
            item.put("date", entry.date.toString())
            item.put("memo", entry.memo)
            array.put(item)
        }
        prefs.edit().putString(KEY_FUND_ENTRIES, array.toString()).apply()
    }

    // ------------------------------------------------------------ 문자열 목록

    private fun readStringList(key: String): List<String> {
        val array = runCatching { JSONArray(prefs.getString(key, null) ?: "[]") }.getOrNull()
            ?: return emptyList()
        val result = mutableListOf<String>()
        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }

    private fun writeStringList(key: String, list: List<String>) {
        prefs.edit().putString(key, JSONArray().apply { list.forEach { put(it) } }.toString()).apply()
    }
}
