package com.gilannae.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 식약처 "e약은요" (공공데이터포털 DrbEasyDrugInfoService) 조회.
 *
 * 내장 사전([MedicationDictionary])에 없는 약 이름일 때만, 그리고 인증키가 있을 때만 부릅니다.
 * 인증키가 이 서비스에 등록되어 있지 않으면(오류 30)나 인터넷이 없으면 그냥 null 을 돌려주고,
 * 앱은 내장 사전과 직접 입력으로 그대로 이어 갑니다.
 *
 * 네트워크를 타므로 반드시 IO 스레드에서 부르세요. (시간 제한 1.5초)
 */
object MedicationInfoApi {

    private const val ENDPOINT =
        "https://apis.data.go.kr/1471000/DrbEasyDrugInfoService/getDrbEasyDrugList"

    data class Result(val drug: DrugInfo?, val message: String = "")

    fun fetch(apiKey: String, name: String): Result {
        val key = apiKey.trim()
        val query = name.trim()
        if (key.isEmpty() || query.isEmpty()) return Result(null, "인증키가 없어요")

        var connection: HttpURLConnection? = null
        return try {
            val address = ENDPOINT +
                "?serviceKey=" + URLEncoder.encode(key, "UTF-8") +
                "&itemName=" + URLEncoder.encode(query, "UTF-8") +
                "&type=json&numOfRows=1"
            connection = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 900
                readTimeout = 900
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GilannaeAndroid (com.gilannae.app)")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return Result(null, "식약처 서버에 연결하지 못했어요 (${connection.responseCode})")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(name, body)
        } catch (error: Exception) {
            Result(null, "식약처 약 정보를 받아 오지 못했어요")
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    /** 성공: body.items[0].itemName / efcyQesitm(효능) · 실패: OpenAPI_ServiceResponse(오류 코드) */
    internal fun parse(query: String, body: String): Result {
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: return Result(null, "식약처 응답을 읽지 못했어요")

        val header = root.optJSONObject("OpenAPI_ServiceResponse")?.optJSONObject("cmmMsgHeader")
        if (header != null) {
            val code = header.optString("returnReasonCode")
            val message = when (code) {
                "30" -> "인증키가 'e약은요' 서비스에 등록되어 있지 않아 내장 사전으로 찾았어요 (오류 30)"
                else -> "식약처 약 정보를 받아 오지 못했어요 (오류 ${code.ifBlank { "?" }})"
            }
            return Result(null, message)
        }

        val items = root.optJSONObject("body")?.opt("items")
        val first = when (items) {
            is org.json.JSONArray -> items.optJSONObject(0)
            is JSONObject -> items
            else -> null
        } ?: return Result(null, "'$query' 를 식약처에서 찾지 못했어요")

        val itemName = first.optString("itemName").trim().ifBlank { query }
        val effect = first.optString("efcyQesitm").trim()
        if (effect.isEmpty()) return Result(null, "'$query' 의 효능 정보가 비어 있어요")

        val purpose = effect.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            .trimEnd('.', '。')
            .take(60)
        val drug = DrugInfo(name = itemName, purpose = purpose, category = "식약처 e약은요")
        return Result(drug, "식약처 e약은요에서 '${itemName}' 정보를 찾았어요")
    }
}
