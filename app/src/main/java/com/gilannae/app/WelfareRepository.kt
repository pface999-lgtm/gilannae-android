package com.gilannae.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.time.LocalDate
import java.time.Period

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
    val category: String
)

enum class BenefitStatus(val label: String) {
    NOT_RECEIVED("미수령"),
    RECEIVED("수령 완료")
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
                summary = "만 65세 이상은 가을·겨울철 독감 예방접종을 무료로 맞습니다.",
                agency = "질병관리청 · 보건소",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "가까운 보건소나 지정 위탁의료기관 방문 (신분증 지참)",
                category = "건강"
            ),
            WelfareBenefit(
                id = "pneumococcus_vaccine",
                title = "폐렴구균 무료 예방접종",
                summary = "만 65세 이상은 폐렴구균 예방접종을 한 번 무료로 맞을 수 있습니다.",
                agency = "질병관리청 · 보건소",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "보건소 또는 지정 위탁의료기관 방문",
                category = "건강"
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
                summary = "만 65세 이상이면 틀니와 임플란트 시술비 일부를 건강보험이 지원합니다.",
                agency = "보건복지부",
                minAge = 65,
                basisDate = POLICY_BASIS_DATE,
                howTo = "치과 병·의원에서 대상자 확인 후 시술",
                category = "건강"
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

    /**
     * 생년월일로 만 나이를 계산합니다. (v0.7.0 회원가입 생년월일 기준)
     * 생일이 지나야 한 살 더 먹습니다.
     */
    fun ageOfBirthDate(birthDate: LocalDate, today: LocalDate = LocalDate.now()): Int =
        Period.between(birthDate, today).years

    fun benefitsFor(birthYear: Int, today: LocalDate = LocalDate.now()): List<WelfareBenefit> =
        benefitsForAge(ageOf(birthYear, today))

    /** 만 나이로 받을 수 있는 혜택 목록 */
    fun benefitsForAge(age: Int): List<WelfareBenefit> =
        ALL.filter { age >= it.minAge }.sortedBy { it.minAge }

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

    fun notReceived(birthYear: Int, today: LocalDate = LocalDate.now()): List<WelfareBenefit> =
        notReceivedForAge(ageOf(birthYear, today))

    fun notReceivedForAge(age: Int): List<WelfareBenefit> =
        benefitsForAge(age).filter { statusOf(it.id) == BenefitStatus.NOT_RECEIVED }

    fun receivedCount(birthYear: Int, today: LocalDate = LocalDate.now()): Int =
        benefitsFor(birthYear, today).count { statusOf(it.id) == BenefitStatus.RECEIVED }

    fun receivedCountForAge(age: Int): Int =
        benefitsForAge(age).count { statusOf(it.id) == BenefitStatus.RECEIVED }
}
