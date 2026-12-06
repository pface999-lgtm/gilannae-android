package com.gilannae.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** 자녀(보호자)에게 보낸 "대신 신청" 요청 기록 */
data class FamilyRequest(
    val benefitId: String,
    val benefitTitle: String,
    val guardianName: String,
    val guardianPhone: String,
    val requestedAt: String,
    val channel: String
)

/** 발송 시도 결과. 화면·음성 안내에 그대로 씁니다. */
data class SendResult(val ok: Boolean, val message: String)

/**
 * 미수령 혜택을 자녀(보호자)에게 대신 신청해 달라고 알리는 연동 지점.
 *
 * 지금 구현:
 *  1) 보호자 연락처를 기기에 저장
 *  2) [requestApplication] 호출 시 문자 앱을 열어 내용을 미리 채워 줌 (사용자가 전송 버튼만 누르면 됨)
 *  3) 보낸 요청을 기기에 기록해 화면에서 확인
 *
 * 실제 서비스 연동 지점:
 *  - [PUSH_ENDPOINT] 에 서버 주소를 넣고 [pushToServer] 를 Retrofit/FCM 호출로 바꾸면
 *    자녀 앱으로 푸시 알림이 갑니다. (자녀 앱 설치 + 가족 연동 코드는 별도 단계)
 */
class FamilyNotificationHelper(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("gilannae_family", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "FamilyNotify"
        private const val KEY_REQUESTS = "family_requests"
        private const val KEY_GUARDIAN_NAME = "guardian_name"
        private const val KEY_GUARDIAN_PHONE = "guardian_phone"

        /** 예: "https://api.gilannae.app/family/benefit-request" — 비어 있으면 기기 기록만 남깁니다. */
        private const val PUSH_ENDPOINT = ""
        private const val MAX_REQUESTS = 20
    }

    fun guardianName(): String? =
        prefs.getString(KEY_GUARDIAN_NAME, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun guardianPhone(): String? =
        prefs.getString(KEY_GUARDIAN_PHONE, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun hasGuardian(): Boolean = !guardianPhone().isNullOrBlank()

    fun saveGuardian(name: String, phone: String) {
        prefs.edit()
            .putString(KEY_GUARDIAN_NAME, name.trim())
            .putString(KEY_GUARDIAN_PHONE, phone.trim())
            .apply()
    }

    fun buildMessage(benefit: WelfareBenefit): String =
        "[길안내] 어르신이 아직 '${benefit.title}' 혜택을 받지 않으셨어요. " +
            "대신 신청을 도와주세요. (${benefit.agency} / ${benefit.howTo})"

    /** 워치·스마트링 혈압·맥박이 기준을 벗어났을 때 가족에게 보낼 문자 내용 */
    fun buildAbnormalVitalsMessage(record: VitalRecord): String {
        val reason = VitalRules.abnormalReason(record.systolic, record.diastolic, record.pulse)
        val reasonText = if (reason.isNotBlank()) " ($reason)" else ""
        return "[길안내] 어르신 건강 이상 알림입니다. " +
            "${record.device} 측정 ${record.summaryText()} (${record.timeLabel})$reasonText. " +
            "확인 부탁드립니다."
    }

    /**
     * 이상 수치(혈압·맥박) 가족 알림 훅.
     * 가족 연동이 꺼져 있거나 연락처가 없으면 아무 것도 보내지 않고 이유를 돌려줍니다.
     * 보낸 알림은 '가족에게 보낸 기록'과 같은 목록에 남습니다.
     */
    fun notifyAbnormalVitals(record: VitalRecord, familyLinked: Boolean = true): SendResult {
        val phone = guardianPhone()
        val name = guardianName() ?: "보호자"
        if (!familyLinked) {
            return SendResult(false, "가족 연동이 꺼져 있어 이상 수치를 알리지 않았어요. 건강관리 화면에서 가족 연동을 켜 주세요.")
        }
        if (phone.isNullOrBlank()) {
            return SendResult(false, "등록된 가족 연락처가 없어 이상 수치를 알리지 못했어요. 자녀 연락처를 먼저 등록해 주세요.")
        }

        val message = buildAbnormalVitalsMessage(record)
        record(FamilyRequest(
            benefitId = "vital:${record.id}",
            benefitTitle = "건강 이상 알림 · ${record.summaryText()}",
            guardianName = name,
            guardianPhone = phone,
            requestedAt = nowText(),
            channel = "문자(건강)"
        ))
        pushVitalsToServer(record, phone, message)

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$phone")
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            SendResult(true, "${name}님($phone)에게 이상 수치 알림 문자를 준비했어요. 문자 앱에서 보내기를 눌러 주세요.")
        }.getOrElse { error ->
            Log.w(TAG, "이상 수치 알림 문자 앱을 열지 못했습니다.", error)
            SendResult(true, "${name}님에게 보낼 이상 수치 알림을 기록했어요. 문자 앱을 열지 못해 직접 연락해 주세요.")
        }
    }

    /** 자녀에게 대신 신청 알림을 보냅니다. */
    fun requestApplication(benefit: WelfareBenefit): SendResult {
        val phone = guardianPhone()
        val name = guardianName() ?: "보호자"
        if (phone.isNullOrBlank()) {
            return SendResult(false, "등록된 자녀 연락처가 없어요. 자녀 연락처를 먼저 등록해 주세요.")
        }

        val message = buildMessage(benefit)
        record(FamilyRequest(benefit.id, benefit.title, name, phone, nowText(), "문자"))
        pushToServer(benefit, phone, message)

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$phone")
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            SendResult(true, "${name}님($phone)에게 대신 신청 알림 문자를 준비했어요. 문자 앱에서 보내기를 눌러 주세요.")
        }.getOrElse { error ->
            Log.w(TAG, "문자 앱을 열지 못했습니다.", error)
            SendResult(true, "${name}님에게 보낼 요청을 기록했어요. 문자 앱을 열지 못해 직접 연락해 주세요.")
        }
    }

    fun requests(): List<FamilyRequest> {
        val raw = prefs.getString(KEY_REQUESTS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<FamilyRequest>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            result.add(
                FamilyRequest(
                    benefitId = item.optString("benefitId"),
                    benefitTitle = item.optString("benefitTitle"),
                    guardianName = item.optString("guardianName"),
                    guardianPhone = item.optString("guardianPhone"),
                    requestedAt = item.optString("requestedAt"),
                    channel = item.optString("channel")
                )
            )
        }
        return result
    }

    fun lastRequestFor(benefitId: String): FamilyRequest? =
        requests().firstOrNull { it.benefitId == benefitId }

    private fun record(request: FamilyRequest) {
        val list = requests().toMutableList()
        list.add(0, request)
        val trimmed = list.take(MAX_REQUESTS)
        val array = JSONArray()
        for (item in trimmed) {
            val json = JSONObject()
            json.put("benefitId", item.benefitId)
            json.put("benefitTitle", item.benefitTitle)
            json.put("guardianName", item.guardianName)
            json.put("guardianPhone", item.guardianPhone)
            json.put("requestedAt", item.requestedAt)
            json.put("channel", item.channel)
            array.put(json)
        }
        prefs.edit().putString(KEY_REQUESTS, array.toString()).apply()
    }

    /**
     * 서버 푸시 연동 지점.
     * PUSH_ENDPOINT 가 비어 있어 지금은 아무 것도 하지 않습니다.
     * 실제 연동 시: 가족 연동 토큰과 함께 benefitId 를 POST 하면 자녀 앱에 FCM 푸시가 갑니다.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun pushToServer(benefit: WelfareBenefit, phone: String, message: String) {
        if (PUSH_ENDPOINT.isBlank()) return
        // TODO(서버 연동): HttpURLConnection 또는 Retrofit 으로 PUSH_ENDPOINT 에 요청
    }

    /**
     * 이상 수치 서버 푸시 연동 지점.
     * PUSH_ENDPOINT 가 비어 있어 지금은 기기 기록만 남기고,
     * 실제 연동 시 가족 연동 토큰과 함께 수치를 POST 하면 자녀 앱에 FCM 푸시가 갑니다.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun pushVitalsToServer(record: VitalRecord, phone: String, message: String) {
        if (PUSH_ENDPOINT.isBlank()) return
        // TODO(서버 연동): HttpURLConnection 또는 Retrofit 으로 PUSH_ENDPOINT 에 요청
    }

    private fun nowText(): String =
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
}
