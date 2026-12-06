package com.gilannae.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 식약처에서 찾은 약 한 건.
 * name: 허가된 제품 이름 (예: "심바스테롤정20밀리그람(심바스타틴)")
 * purpose: 어르신이 읽기 쉬운 효능 요약 (2줄 이내)
 * company / otcType: 업체명 · "전문의약품"/"일반의약품"
 * dailyDoses: 용법·용량에서 뽑은 하루 복용 횟수 (1~3, 못 찾으면 null)
 */
data class DrugLookup(
    val name: String,
    val purpose: String,
    val company: String = "",
    val otcType: String = "",
    val dailyDoses: Int? = null,
    val source: String = "",
    /** v0.8.0: 식전/식후 (언급이 없으면 null) */
    val mealTiming: String? = null,
    /** v0.8.0: 복용 시간대 (아침·점심·저녁·자기전) */
    val timeSlots: List<String> = emptyList()
)

/** 약 이름 입력칸 아래에 띄우는 자동완성 후보 한 건 */
data class DrugSuggestion(
    val name: String,
    val company: String = "",
    val otcType: String = "",
    val purpose: String = "",
    val dailyDoses: Int? = null,
    /** v0.8.0: 식전/식후, 복용 시간대 */
    val mealTiming: String? = null,
    val timeSlots: List<String> = emptyList()
)

/**
 * 식약처 의약품 정보 조회 (공공데이터포털).
 *
 * 1) 전문의약품(처방약) 허가정보 `DrugPrdtPrmsnInfoService08/getDrugPrdtPrmsnDtlInq08` 를 먼저 봅니다.
 *    - 허가정보에는 효능(EE_DOC_DATA)·용법(UD_DOC_DATA)이 XML(CDATA)로 들어 있어,
 *      태그를 걷어 내고 어르신이 읽기 좋은 요약과 하루 복용 횟수를 뽑습니다.
 * 2) 없으면 기존 "e약은요"(DrbEasyDrugInfoService)를 봅니다.
 * 3) 인증키가 없거나 인터넷이 없으면 조용히 null 을 돌려주고, 앱은 내장 사전과 직접 입력으로 이어 갑니다.
 *
 * 네트워크를 타므로 반드시 IO 스레드에서 부르세요.
 */
object MedicationInfoApi {

    private const val PRESCRIPTION_ENDPOINT =
        "https://apis.data.go.kr/1471000/DrugPrdtPrmsnInfoService08/getDrugPrdtPrmsnDtlInq08"

    private const val EASY_ENDPOINT =
        "https://apis.data.go.kr/1471000/DrbEasyDrugInfoService/getDrbEasyDrugList"

    data class Result(val drug: DrugLookup?, val message: String = "")

    // ------------------------------------------------------------------ 조회

    /** 전문의약품 허가정보 → e약은요 순서로 한 건을 찾습니다. */
    fun fetch(apiKey: String, name: String): Result {
        val key = apiKey.trim()
        val query = name.trim()
        if (key.isEmpty() || query.isEmpty()) return Result(null, "인증키가 없어요")

        val prescription = fetchPrescription(key, query)
        if (prescription.drug != null) return prescription

        val easy = fetchEasyDrug(key, query)
        if (easy.drug != null) return easy

        return Result(null, prescription.message.ifBlank { easy.message })
    }

    /**
     * 자동완성 후보. 입력한 글자가 들어 있는 전문의약품 허가정보를 최대 [limit] 건 돌려줍니다.
     * (이름이 비슷한 순서로 정렬)
     */
    fun suggest(apiKey: String, name: String, limit: Int = 5): List<DrugSuggestion> {
        val key = apiKey.trim()
        val query = name.trim()
        if (key.isEmpty() || query.length < 2) return emptyList()
        val body = request(
            PRESCRIPTION_ENDPOINT +
                "?serviceKey=" + URLEncoder.encode(key, "UTF-8") +
                "&type=json&item_name=" + URLEncoder.encode(query, "UTF-8") +
                "&numOfRows=" + limit.coerceIn(1, 10)
        ) ?: return emptyList()
        return parseSuggestions(query, body, limit)
    }

    private fun fetchPrescription(key: String, query: String): Result {
        val body = request(
            PRESCRIPTION_ENDPOINT +
                "?serviceKey=" + URLEncoder.encode(key, "UTF-8") +
                "&type=json&item_name=" + URLEncoder.encode(query, "UTF-8") +
                "&numOfRows=3"
        ) ?: return Result(null, "식약처 전문의약품 정보를 받아 오지 못했어요")
        return parsePrescription(query, body)
    }

    private fun fetchEasyDrug(key: String, query: String): Result {
        val body = request(
            EASY_ENDPOINT +
                "?serviceKey=" + URLEncoder.encode(key, "UTF-8") +
                "&itemName=" + URLEncoder.encode(query, "UTF-8") +
                "&type=json&numOfRows=1"
        ) ?: return Result(null, "식약처 e약은요 정보를 받아 오지 못했어요")
        return parseEasyDrug(query, body)
    }

    private fun request(address: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1500
                readTimeout = 2500
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GilannaeAndroid (com.gilannae.app)")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (error: Exception) {
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    // ------------------------------------------------------- 전문의약품 허가정보 파싱

    /** 성공: body.items[] / 실패: OpenAPI_ServiceResponse(오류 코드) 또는 header.resultCode */
    internal fun parsePrescription(query: String, body: String): Result {
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: return Result(null, "식약처 응답을 읽지 못했어요")

        errorMessage(root)?.let { return Result(null, it) }

        val items = itemsOf(root)
        if (items.length() == 0) {
            return Result(null, "'$query' 를 식약처 전문의약품 허가정보에서 찾지 못했어요")
        }

        val item = bestItem(query, items)
        val drug = toLookup(item)
        if (drug.name.isBlank()) return Result(null, "'$query' 의 약 이름이 비어 있어요")
        return Result(drug, "식약처 전문의약품 허가정보에서 '${drug.name}' 을 찾았어요")
    }

    /** 자동완성 목록 파싱 (단위 테스트에서 실제 응답으로 확인) */
    internal fun parseSuggestions(query: String, body: String, limit: Int = 5): List<DrugSuggestion> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        if (errorMessage(root) != null) return emptyList()
        val items = itemsOf(root)
        if (items.length() == 0) return emptyList()

        val list = mutableListOf<Pair<JSONObject, Double>>()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val name = item.optString("ITEM_NAME").trim()
            if (name.isEmpty()) continue
            list.add(item to MedicationDictionary.similarity(query, name))
        }
        return list
            .sortedByDescending { it.second }
            .map { (item, _) ->
                val ee = item.optString("EE_DOC_DATA").orEmpty()
                val usage = cleanText(item.optString("UD_DOC_DATA").orEmpty())
                val doses = DoseText.dailyDoses(usage)
                DrugSuggestion(
                    name = item.optString("ITEM_NAME").trim(),
                    company = item.optString("ENTP_NAME").trim(),
                    otcType = item.optString("ETC_OTC_CODE").trim(),
                    purpose = summaryFromEffectDoc(ee),
                    dailyDoses = doses,
                    mealTiming = DoseText.mealTiming(usage),
                    timeSlots = if (doses == null) emptyList() else DoseText.timeSlots(usage, doses)
                )
            }
            .distinctBy { it.name }
            .take(limit.coerceAtLeast(1))
    }

    /** "허가정보" 한 건을 [DrugLookup] 으로 */
    private fun toLookup(item: JSONObject): DrugLookup {
        val usage = cleanText(item.optString("UD_DOC_DATA").orEmpty())
        val doses = DoseText.dailyDoses(usage)
        return DrugLookup(
            name = item.optString("ITEM_NAME").trim(),
            purpose = summaryFromEffectDoc(item.optString("EE_DOC_DATA").orEmpty()),
            company = item.optString("ENTP_NAME").trim(),
            otcType = item.optString("ETC_OTC_CODE").trim(),
            dailyDoses = doses,
            source = "식약처 전문의약품 허가정보",
            mealTiming = DoseText.mealTiming(usage),
            timeSlots = if (doses == null) emptyList() else DoseText.timeSlots(usage, doses)
        )
    }

    /** 조회어와 가장 비슷한 제품을 고릅니다. (여러 건이 오면 이름 유사도 순) */
    private fun bestItem(query: String, items: JSONArray): JSONObject {
        var best: JSONObject? = null
        var bestScore = -1.0
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val name = item.optString("ITEM_NAME").trim()
            val score = MedicationDictionary.similarity(query, name)
            if (score > bestScore) {
                bestScore = score
                best = item
            }
        }
        return best ?: items.optJSONObject(0)
    }

    private fun itemsOf(root: JSONObject): JSONArray {
        val body = root.optJSONObject("body") ?: return JSONArray()
        return when (val items = body.opt("items")) {
            is JSONArray -> items
            is JSONObject -> JSONArray().put(items)
            else -> JSONArray()
        }
    }

    /** 인증키 오류·요청 한도 초과 같은 안내. 정상이면 null. */
    private fun errorMessage(root: JSONObject): String? {
        root.optJSONObject("OpenAPI_ServiceResponse")?.optJSONObject("cmmMsgHeader")?.let { header ->
            val code = header.optString("returnReasonCode")
            return when (code) {
                "30" -> "인증키가 식약처 약 정보 서비스에 등록되어 있지 않아요 (오류 30)"
                "22" -> "오늘 조회할 수 있는 횟수를 넘었어요. 내일 다시 찾아볼게요 (오류 22)"
                else -> "식약처 약 정보를 받아 오지 못했어요 (오류 ${code.ifBlank { "?" }})"
            }
        }
        val code = root.optJSONObject("header")?.optString("resultCode").orEmpty()
        if (code.isNotBlank() && code != "00") {
            val message = root.optJSONObject("header")?.optString("resultMsg").orEmpty()
            return "식약처 약 정보를 받아 오지 못했어요 (${code.ifBlank { message.ifBlank { "?" } }})"
        }
        return null
    }

    // ------------------------------------------------------------- e약은요 파싱

    internal fun parseEasyDrug(query: String, body: String): Result {
        val root = runCatching { JSONObject(body) }.getOrNull()
            ?: return Result(null, "식약처 응답을 읽지 못했어요")

        errorMessage(root)?.let { return Result(null, it) }

        val items = itemsOf(root)
        val first = items.optJSONObject(0)
            ?: return Result(null, "'$query' 를 식약처에서 찾지 못했어요")

        val itemName = first.optString("itemName").trim().ifBlank { query }
        val effect = first.optString("efcyQesitm").trim()
        if (effect.isEmpty()) return Result(null, "'$query' 의 효능 정보가 비어 있어요")

        val purpose = firstSentence(effect, 70)
        // e약은요의 "사용법"(useMethodQesitm)에도 복용 횟수·식전식후가 적혀 있습니다. (v0.8.0)
        val usage = cleanText(first.optString("useMethodQesitm").orEmpty())
        val doses = DoseText.dailyDoses(usage)
        val drug = DrugLookup(
            name = itemName,
            purpose = purpose,
            company = first.optString("entpName").trim(),
            source = "식약처 e약은요",
            dailyDoses = doses,
            mealTiming = DoseText.mealTiming(usage),
            timeSlots = if (doses == null) emptyList() else DoseText.timeSlots(usage, doses)
        )
        return Result(drug, "식약처 e약은요에서 '${itemName}' 정보를 찾았어요")
    }

    // ----------------------------------------------------------- 효능 요약 뽑기

    private val articleTitleRegex = Regex("<ARTICLE\\s+[^>]*title=\"([^\"]*)\"", RegexOption.IGNORE_CASE)

    private val paragraphRegex = Regex(
        "<(?:PARAGRAGH|PARAGRAPH|TR|TD)[^>]*>(.*?)</(?:PARAGRAPH|TR|TD)>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    /** 어르신이 읽기 좋은 효능 한두 줄. 태그·CDATA 를 걷어 내고 핵심만 남깁니다. */
    internal fun summaryFromEffectDoc(xml: String): String {
        if (xml.isBlank()) return ""

        val headings = articleTitleRegex.findAll(xml)
            .map { cleanHeading(cleanText(it.groupValues[1])) }
            .filter { it.length >= 2 && !isGenericHeading(it) }
            .distinct()
            .toList()

        val paragraphs = paragraphRegex.findAll(xml)
            .map { cleanText(it.groupValues[1]) }
            .filter { it.length >= 4 }
            .toList()

        // 1) 본문에서 병 이름(고혈압·고지혈증…)이 보이면 그 말로 요약합니다.
        val keywords = symptomLabels((headings + paragraphs).joinToString(" "))
        if (keywords.isNotEmpty()) return keywords.take(2).joinToString(" · ")

        // 2) 짧은 소제목이 있으면 그대로
        val short = headings.filter { it.length <= 30 }
        if (short.isNotEmpty()) return short.take(2).joinToString(" · ")

        // 3) 긴 소제목은 앞부분만
        headings.firstOrNull()?.let { return shorten(it, 40) }

        // 4) 소제목이 없으면 첫 문단의 첫 문장
        paragraphs.firstOrNull()?.let { return firstSentence(it, 60) }
        return ""
    }

    /**
     * 용법·용량 문서에서 "1일 1회/2회/3회" 를 뽑습니다. 없으면 null.
     * (v0.8.0 부터 [DoseText] 가 "하루 두 번", "매 식후", "아침·저녁" 같은 표현까지 함께 읽습니다)
     */
    internal fun dailyDosesFromUsageDoc(xml: String): Int? {
        val text = cleanText(xml)
        if (text.isBlank()) return null
        // v0.8.0: "하루 두 번", "매 식후", "아침·저녁" 같은 표현까지 DoseText 가 함께 읽습니다.
        return DoseText.dailyDoses(text)
    }

    /** 용법·용량 문서에서 식전/식후. 언급이 없으면 null. (v0.8.0) */
    internal fun mealTimingFromUsageDoc(xml: String): String? {
        val text = cleanText(xml)
        if (text.isBlank()) return null
        return DoseText.mealTiming(text)
    }

    /** 용법·용량 문서에서 복용 시간대. 하루 횟수를 모르면 빈 목록. (v0.8.0) */
    internal fun timeSlotsFromUsageDoc(xml: String): List<String> {
        val text = cleanText(xml)
        if (text.isBlank()) return emptyList()
        val doses = DoseText.dailyDoses(text) ?: return emptyList()
        return DoseText.timeSlots(text, doses)
    }

    // ------------------------------------------------------------------ 글 다듬기

    private fun cleanText(raw: String): String {
        var text = raw
            .replace("<![CDATA[", " ")
            .replace("]]>", " ")
            .replace(Regex("<[^>]+>"), " ")
        text = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        return text.replace(Regex("\\s+"), " ").trim()
    }

    /** "1. 다음의 고지혈증" → "고지혈증" 처럼 번호와 군더더기를 뗍니다. */
    private fun cleanHeading(raw: String): String {
        var text = raw.trim()
        repeat(3) {
            text = text.replace(Regex("^\\s*(?:[0-9]+\\s*[.)]|\\([0-9]+\\)|[①-⑳]|[-•·])\\s*"), "")
        }
        text = text.trim().trimEnd(':', '.', '。', ' ')
        text = text.replace(Regex("^다음의\\s+"), "")
        return text.trim()
    }

    private fun isGenericHeading(text: String): Boolean {
        val generic = listOf("효능효과", "효능·효과", "용법용량", "용법·용량", "사용상의 주의사항", "주의사항")
        return generic.any { text == it || text == "${it}:" }
    }

    private fun shorten(text: String, limit: Int): String {
        if (text.length <= limit) return text
        val cut = text.take(limit)
        val lastSpace = cut.lastIndexOf(' ')
        val body = if (lastSpace >= limit / 2) cut.take(lastSpace) else cut
        return body.trimEnd(',', '.', ' ', '·') + "…"
    }

    private fun firstSentence(text: String, limit: Int): String {
        val flattened = text.replace(Regex("\\([^)]*\\)"), "").replace(Regex("\\s+"), " ").trim()
        val end = Regex("(?<=[.!?])\\s|다\\.\\s").find(flattened)?.range?.first ?: flattened.length
        val sentence = flattened.take(end).trim().trimEnd('.', '。')
        return shorten(sentence.ifBlank { flattened }, limit)
    }

    /** 효능 본문에 나오는 병 이름을 어르신이 아는 말로 바꿔 줍니다. (문서에 나온 순서대로) */
    private fun symptomLabels(text: String): List<String> {
        val table = listOf(
            "심부전" to "심부전",
            "고지혈증|이상지질혈증|콜레스테롤" to "고지혈증·콜레스테롤",
            "고혈압" to "고혈압",
            "당뇨|혈당" to "당뇨·혈당",
            "협심증|심근경색|관상동맥|심장혈관" to "심장·혈관",
            "뇌졸중|뇌혈관" to "뇌혈관",
            "골다공증" to "골다공증",
            "갑상선" to "갑상선",
            "전립선" to "전립선",
            "위염|위궤양|역류|위산|속쓰림" to "위·식도",
            "변비" to "변비",
            "설사" to "설사",
            "천식|기관지" to "천식·기관지",
            "알레르기|두드러기" to "알레르기",
            "우울" to "우울",
            "불면|수면" to "수면",
            "감염|항생" to "감염",
            "발열|해열" to "해열",
            "통증|동통" to "통증"
        )
        val found = mutableListOf<Pair<Int, String>>()
        for ((pattern, label) in table) {
            val index = Regex(pattern).find(text)?.range?.first ?: continue
            if (found.none { it.second == label }) found.add(index to label)
        }
        return found.sortedBy { it.first }.map { it.second }
    }
}
