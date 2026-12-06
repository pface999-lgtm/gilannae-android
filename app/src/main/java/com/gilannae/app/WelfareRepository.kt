package com.gilannae.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/**
 * 국가·지자체 복지 혜택 1건.
 * minAge: 이 혜택을 받을 수 있는 만 나이 기준
 * basisDate: 정책 기준일 (이 날짜 기준으로 정리한 내용)
 */
data class WelfareBenefit(
    val id: String,
    val title: String,
    val summary: String,
    val agency: String,
    val minAge: Int,
    val basisDate: String,
    val howTo: String,
    val category: String,
    /** "여성" 이면 여성만 받는 항목, 빈 값이면 모두 */
    val gender: String = "",
    /** 홈 화면 위 알림 배너에 띄울지 */
    val remind: Boolean = false,
    val remindTitle: String = "",
    val remindDetail: String = ""
)

enum class BenefitStatus(val label: String) {
    NOT_RECEIVED("미수령"),
    RECEIVED("수령 완료")
}

/**
 * 국가건강검진 대상 판정.
 * 출생연도 홀짝이 검진 연도 홀짝과 같고 만 20세 이상이면 올해 대상입니다.
 * (짝수년생은 짝수 해, 홀수년생은 홀수 해 · 마감은 매년 12월 31일, 연장 없음)
 * Android 에 기대지 않는 순수 Kotlin 이라 JVM 단위 테스트로 확인합니다.
 */
object CheckupRules {
    const val MIN_AGE = 20
    const val DEADLINE_MONTH = 12
    const val DEADLINE_DAY = 31

    fun ageOf(birthYear: Int, today: LocalDate = LocalDate.now()): Int = today.year - birthYear

    fun isEligible(birthYear: Int, today: LocalDate = LocalDate.now()): Boolean =
        ageOf(birthYear, today) >= MIN_AGE && birthYear % 2 == today.year % 2

    fun deadline(today: LocalDate = LocalDate.now()): LocalDate =
        LocalDate.of(today.year, DEADLINE_MONTH, DEADLINE_DAY)

    fun daysLeft(today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(today, deadline(today))
}

/**
 * 나이별 국가정책 혜택 매칭 저장소.
 *
 * - 출생연도로 만 나이를 계산해 받을 수 있는 혜택만 골라 줍니다.
 * - 혜택별 수령 상태(미수령 / 수령 완료)를 기기에 저장합니다.
 * - 정책 목록과 기준일은 앱 업데이트 또는 서버 동기화로 갱신하는 구조이며,
 *   지금은 내장 목록을 사용합니다. (서버 연동 시 ALL 을 API 응답으로 교체)
 */
class WelfareRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("gilannae_welfare", Context.MODE_PRIVATE)

    companion object {
        /** 이 목록을 정리한 정책 기준일 */
        const val POLICY_BASIS_DATE = "2026-11-01"

        /** 앱에 반영된 마지막 업데이트 날짜 */
        const val POLICY_UPDATED_AT = "2026-11-28"

        /** 국가건강검진은 만 20세 이상부터 받습니다. */
        const val CHECKUP_MIN_AGE = 20

        /** 검진 마감일 (매년 12월 31일, 연장 없음) */
        const val CHECKUP_DEADLINE_MONTH = 12
        const val CHECKUP_DEADLINE_DAY = 31

        /** 건강보험 치과 스케일링은 만 19세 이상 매년 1회 */
        const val SCALING_MIN_AGE = 19

        private const val KEY_STATUS = "benefit_status"

        val ALL: List<WelfareBenefit> = listOf(
            WelfareBenefit(
                id = "basic_pension",
                title = "기초연금",
                summary = "만 65세 이상, 소득인정액 기준을 충족하면 매달 연금을 받습니다.",
                agency = "보건복지부 · 주민센터",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "주민센터 방문 신청 또는 복지로(bokjiro.go.kr) 온라인 신청",
                category = "소득"
            ),
            WelfareBenefit(
                id = "senior_transit",
                title = "어르신 지하철 무임 승차",
                summary = "만 65세 이상이면 경기도·서울 지하철을 무료로 이용할 수 있습니다.",
                agency = "경기도 · 서울시",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "주민센터에서 경로우대 교통카드 발급",
                category = "교통"
            ),
            WelfareBenefit(
                id = "flu_vaccine",
                title = "독감(인플루엔자) 무료 예방접종",
                summary = "만 65세 이상은 해마다 가을·겨울철 독감 예방접종을 무료로 맞습니다.",
                agency = "질병관리청 · 보건소",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "가까운 보건소나 지정 위탁의료기관 방문 (신분증 지참)",
                category = "건강",
                remind = true,
                remindTitle = "💉 어르신 독감 예방접종 무료 대상이에요",
                remindDetail = "보건소·지정 병원에서 맞으세요 (12월까지 권장)"
            ),
            WelfareBenefit(
                id = "pneumococcus_vaccine",
                title = "폐렴구균 무료 예방접종",
                summary = "만 65세 이상은 폐렴구균(23가) 예방접종을 평생 한 번 무료로 맞을 수 있습니다.",
                agency = "질병관리청 · 보건소",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "보건소 또는 지정 위탁의료기관 방문",
                category = "건강",
                remind = true,
                remindTitle = "💉 폐렴구균 예방접종 무료 (평생 1회)",
                remindDetail = "보건소·지정 병원에서 맞으세요"
            ),
            WelfareBenefit(
                id = "energy_voucher",
                title = "에너지 바우처",
                summary = "생계·의료급여를 받는 어르신 가구에 냉·난방비를 지원합니다.",
                agency = "산업통상자원부 · 한국에너지공단",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "주민센터 방문 신청 또는 복지로 온라인 신청",
                category = "생활비"
            ),
            WelfareBenefit(
                id = "dementia_screening",
                title = "치매 조기검진",
                summary = "만 60세 이상이면 보건소에서 치매 선별검사를 무료로 받습니다.",
                agency = "보건복지부 · 치매안심센터",
                minAge = 60,
                basisDate = POLICY_BASIS_DATE,
                howTo = "가까운 치매안심센터나 보건소에 전화해 예약",
                category = "건강"
            ),
            WelfareBenefit(
                id = "dental_implant",
                title = "틀니·치과 임플란트 지원",
                summary = "만 65세 이상이면 틀니와 임플란트 시술비의 본인부담을 30%로 낮춰 드립니다.",
                agency = "보건복지부 · 국민건강보험공단",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "치과 병·의원에서 대상자 확인 후 시술 (본인부담 30%)",
                category = "건강",
                remind = true,
                remindTitle = "🦷 틀니·임플란트 본인부담 30% 지원",
                remindDetail = "만 65세 이상 · 치과에서 대상 확인"
            ),
            WelfareBenefit(
                id = "senior_jobs",
                title = "노인 일자리 사업",
                summary = "만 65세 이상이면 공익 활동·사회서비스 일자리에 참여할 수 있습니다.",
                agency = "보건복지부 · 부천시니어클럽",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "부천시니어클럽 또는 주민센터에 참여 신청",
                category = "일자리"
            ),
            WelfareBenefit(
                id = "long_term_care",
                title = "노인장기요양보험",
                summary = "일상생활이 어려운 어르신은 방문요양·복지용구 등 서비스를 받을 수 있습니다.",
                agency = "국민건강보험공단",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "국민건강보험공단(1577-1000)에 인정신청",
                category = "돌봄"
            ),
            WelfareBenefit(
                id = "emergency_safety",
                title = "응급안전안심서비스",
                summary = "혼자 사시는 어르신 댁에 응급호출기를 설치해 119와 연결해 드립니다.",
                agency = "보건복지부 · 부천시",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "주민센터에 설치 신청",
                category = "돌봄"
            ),
            WelfareBenefit(
                id = "bucheon_health_program",
                title = "부천시 어르신 건강 프로그램",
                summary = "만 60세 이상 부천시민은 보건소·노인복지관 건강 프로그램을 이용할 수 있습니다.",
                agency = "부천시 보건소",
                minAge = 60,
                basisDate = POLICY_BASIS_DATE,
                howTo = "부천시 보건소 또는 가까운 노인복지관에 문의",
                category = "건강"
            ),
            WelfareBenefit(
                id = "national_checkup",
                title = "국가건강검진",
                summary = "만 60세 이상은 2년마다 국가건강검진을 무료로 받을 수 있습니다.",
                agency = "국민건강보험공단",
                minAge = 60,
                basisDate = POLICY_BASIS_DATE,
                howTo = "건강보험공단 홈페이지 또는 전화(1577-1000)로 예약",
                category = "건강"
            )
        )
    }

    /** 출생연도로 만 나이를 계산합니다. (1월 1일 기준) */
    fun ageOf(birthYear: Int, today: LocalDate = LocalDate.now()): Int =
        Period.between(LocalDate.of(birthYear, 1, 1), today).years

    // ------------------------------------------------- 국가건강검진 (v0.7.4)

    /**
     * 국가건강검진은 출생연도의 홀짝에 맞춰 2년마다 돌아옵니다.
     * (짝수년생은 짝수 해, 홀수년생은 홀수 해 · 만 20세 이상)
     */
    fun isCheckupYear(birthYear: Int, today: LocalDate = LocalDate.now()): Boolean =
        CheckupRules.isEligible(birthYear, today)

    /** 올해 검진 마감일 (12월 31일, 연장 없음) */
    fun checkupDeadline(today: LocalDate = LocalDate.now()): LocalDate =
        CheckupRules.deadline(today)

    /** 검진 마감까지 남은 날 (지났으면 음수) */
    fun checkupDaysLeft(today: LocalDate = LocalDate.now()): Long =
        CheckupRules.daysLeft(today)

    /**
     * 올해 국가건강검진 대상이면 복지 혜택 목록 맨 위에 넣을 항목을 만듭니다.
     * 대상이 아니면 null.
     */
    fun checkupBenefit(birthYear: Int, today: LocalDate = LocalDate.now()): WelfareBenefit? {
        if (!isCheckupYear(birthYear, today)) return null
        val age = ageOf(birthYear, today)
        val year = today.year
        val parity = if (year % 2 == 0) "짝수" else "홀수"
        val tests = if (age >= 40) {
            "일반건강검진과 위암검진(만 40세 이상)을 무료로 받을 수 있어요."
        } else {
            "일반건강검진을 무료로 받을 수 있어요."
        }
        val daysLeft = checkupDaysLeft(today)
        return WelfareBenefit(
            id = "national_checkup_$year",
            title = "🏥 ${year}년 국가건강검진 대상 (무료 · ${CHECKUP_DEADLINE_MONTH}월 ${CHECKUP_DEADLINE_DAY}일 마감)",
            summary = "${birthYear}년생은 ${parity}해에 검진을 받아요. $tests 연장은 없어요.",
            agency = "국민건강보험공단",
            minAge = CHECKUP_MIN_AGE,
            basisDate = POLICY_BASIS_DATE,
            howTo = "건강보험공단 홈페이지나 전화(1577-1000)로 검진기관 예약 후, 신분증을 챙겨 방문하세요",
            category = "건강",
            remind = true,
            remindTitle = "🏥 올해(${year}년) ${parity}년생 무료 국가건강검진 대상자예요!",
            remindDetail = "${CHECKUP_DEADLINE_MONTH}월 ${CHECKUP_DEADLINE_DAY}일 마감" +
                (if (daysLeft >= 0) " · D-${daysLeft}" else "") +
                (if (age >= 40) " · 일반검진+위암검진" else "")
        )
    }

    /** 건강보험 치과 스케일링 (만 19세 이상, 해마다 1회 · 12월 31일 마감) */
    fun scalingBenefit(age: Int, today: LocalDate = LocalDate.now()): WelfareBenefit? {
        if (age < SCALING_MIN_AGE) return null
        val year = today.year
        val daysLeft = checkupDaysLeft(today)
        return WelfareBenefit(
            id = "dental_scaling_$year",
            title = "🦷 ${year}년 치과 스케일링 (건강보험 · 12월 31일 마감)",
            summary = "만 19세 이상은 해마다 스케일링을 건강보험으로 받을 수 있어요. 올해 받지 않으면 내년으로 넘어가지 않고 사라져요.",
            agency = "국민건강보험공단",
            minAge = SCALING_MIN_AGE,
            basisDate = POLICY_BASIS_DATE,
            howTo = "치과에 '스케일링 건강보험'으로 예약하세요 (연 1회, 본인부담 약 1만원대)",
            category = "건강",
            remind = true,
            remindTitle = "🦷 올해 치과 스케일링 아직 안 받았어요",
            remindDetail = "12월 31일까지 · 연 1회 (건강보험)" +
                (if (daysLeft >= 0) " · D-${daysLeft}" else "")
        )
    }

    /**
     * 국가 암검진 중 올해 해당하는 항목.
     * 위암·유방암은 2년마다(출생연도 홀짝), 대장암은 만 50세 이상 매년입니다.
     */
    fun cancerScreeningBenefits(
        birthYear: Int,
        age: Int,
        gender: String = "",
        today: LocalDate = LocalDate.now()
    ): List<WelfareBenefit> {
        val year = today.year
        val everyOtherYear = birthYear % 2 == year % 2
        val list = mutableListOf<WelfareBenefit>()

        if (age >= 40 && everyOtherYear) {
            list.add(
                WelfareBenefit(
                    id = "cancer_stomach_$year",
                    title = "🩺 위암 검진 (국가암검진 · 2년마다)",
                    summary = "만 40세 이상은 2년마다 위내시경 또는 위장조영검사로 위암 검진을 받아요. 올해가 검진해예요.",
                    agency = "국민건강보험공단 · 국가암검진",
                    minAge = 40,
                    basisDate = POLICY_BASIS_DATE,
                    howTo = "건강보험공단이나 검진기관에 예약하고 신분증을 챙겨 방문하세요",
                    category = "건강"
                )
            )
        }
        if (age >= 40 && everyOtherYear && gender == "여성") {
            list.add(
                WelfareBenefit(
                    id = "cancer_breast_$year",
                    title = "🩺 유방암 검진 (여성 · 2년마다)",
                    summary = "만 40세 이상 여성은 2년마다 유방촬영으로 유방암 검진을 받아요.",
                    agency = "국민건강보험공단 · 국가암검진",
                    minAge = 40,
                    basisDate = POLICY_BASIS_DATE,
                    howTo = "건강보험공단이나 검진기관에 예약하고 방문하세요",
                    category = "건강",
                    gender = "여성"
                )
            )
        }
        if (age >= 50) {
            list.add(
                WelfareBenefit(
                    id = "cancer_colorectal_$year",
                    title = "🩺 대장암 검진 (만 50세 이상 · 매년)",
                    summary = "만 50세 이상은 해마다 분변잠혈검사로 대장암 검진을 받아요. 이상이 있으면 대장내시경을 받아요.",
                    agency = "국민건강보험공단 · 국가암검진",
                    minAge = 50,
                    basisDate = POLICY_BASIS_DATE,
                    howTo = "건강보험공단이나 검진기관에서 분변검사 키트를 받아 검사하세요",
                    category = "건강"
                )
            )
        }
        return list
    }

    /** 해마다 돌아오는 검진·지원 (국가건강검진 · 스케일링 · 암검진) */
    fun yearlyBenefits(
        birthYear: Int,
        age: Int,
        gender: String = "",
        today: LocalDate = LocalDate.now()
    ): List<WelfareBenefit> = buildList {
        checkupBenefit(birthYear, today)?.let { add(it) }
        scalingBenefit(age, today)?.let { add(it) }
        addAll(cancerScreeningBenefits(birthYear, age, gender, today))
    }

    /**
     * 화면에 보여 줄 혜택 전체: 해마다 다시 계산하는 항목을 앞에 두고,
     * 나이·성별에 맞는 고정 혜택을 뒤에 붙입니다. (같은 항목은 중복되지 않게)
     */
    fun benefitsForProfile(
        birthYear: Int,
        age: Int,
        gender: String = "",
        today: LocalDate = LocalDate.now()
    ): List<WelfareBenefit> {
        val yearly = yearlyBenefits(birthYear, age, gender, today)
        val replaced = yearly.map { it.id.substringBeforeLast('_') }.toSet()
        return yearly + benefitsForAge(age, gender).filterNot { it.id in replaced }
    }

    /**
     * 생년월일로 만 나이를 계산합니다. (v0.7.0 회원가입 생년월일 기준)
     * 생일이 지나야 한 살 더 먹습니다.
     */
    fun ageOfBirthDate(birthDate: LocalDate, today: LocalDate = LocalDate.now()): Int =
        Period.between(birthDate, today).years

    fun benefitsFor(birthYear: Int, gender: String = "", today: LocalDate = LocalDate.now()): List<WelfareBenefit> =
        benefitsForProfile(birthYear, ageOf(birthYear, today), gender, today)

    /** 만 나이로 받을 수 있는 혜택 목록 (성별 항목은 gender 와 같을 때만) */
    fun benefitsForAge(age: Int, gender: String = ""): List<WelfareBenefit> =
        ALL.filter { age >= it.minAge && (it.gender.isBlank() || it.gender == gender) }
            .sortedBy { it.minAge }

    fun statusOf(benefitId: String): BenefitStatus {
        val raw = prefs.getString(KEY_STATUS, null) ?: return BenefitStatus.NOT_RECEIVED
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return BenefitStatus.NOT_RECEIVED
        return if (json.optBoolean(benefitId, false)) BenefitStatus.RECEIVED else BenefitStatus.NOT_RECEIVED
    }

    fun setStatus(benefitId: String, status: BenefitStatus) {
        val raw = prefs.getString(KEY_STATUS, null)
        val json = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
        json.put(benefitId, status == BenefitStatus.RECEIVED)
        prefs.edit().putString(KEY_STATUS, json.toString()).apply()
    }

    fun notReceived(birthYear: Int, gender: String = "", today: LocalDate = LocalDate.now()): List<WelfareBenefit> =
        benefitsFor(birthYear, gender, today).filter { statusOf(it.id) == BenefitStatus.NOT_RECEIVED }

    fun notReceivedForAge(age: Int): List<WelfareBenefit> =
        benefitsForAge(age).filter { statusOf(it.id) == BenefitStatus.NOT_RECEIVED }

    fun receivedCount(birthYear: Int, gender: String = "", today: LocalDate = LocalDate.now()): Int =
        benefitsFor(birthYear, gender, today).count { statusOf(it.id) == BenefitStatus.RECEIVED }

    fun receivedCountForAge(age: Int): Int =
        benefitsForAge(age).count { statusOf(it.id) == BenefitStatus.RECEIVED }
}
