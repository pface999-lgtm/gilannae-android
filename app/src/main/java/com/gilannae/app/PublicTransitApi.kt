package com.gilannae.app

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * 지하철역 한 곳. (예: 부천, 1호선 / subwayStationId = MTRKR1148)
 */
data class SubwayStation(
    val id: String,
    val name: String,
    val line: String
) {
    /** 화면에 쓰는 이름. API 는 "부천" 처럼 역 이름에서 "역"을 뺀 값을 줍니다. */
    val displayName: String get() = if (name.endsWith("역")) name else "${name}역"

    val titleText: String get() = "${displayName} · ${line}"
}

/**
 * 한 방향(상행/하행)의 이번 열차·다음 열차·오늘 막차.
 * minuteOfDay 는 0시부터 몇 분인지(자정 이후 표기는 1440을 넘을 수 있음).
 */
data class SubwayDirection(
    val upDown: String,
    val label: String,
    val endStation: String,
    val nextMinutes: Int?,
    val nextEndStation: String,
    val afterNextMinutes: Int?,
    val afterNextEndStation: String,
    val lastMinutes: Int?,
    val minutesToLast: Long?
) {
    /** 이번 열차가 없거나, 막차까지 30분 이내면 "막차 임박". */
    val isLastSoon: Boolean
        get() = nextMinutes == null || (minutesToLast != null && minutesToLast <= PublicTransitApi.LAST_SOON_MINUTES)

    /** "인천역 방면 (하행)" 처럼 보여 줄 제목. 종점을 모르면 "하행"만 씁니다. */
    val titleText: String
        get() = if (endStation.isNotEmpty()) "${endStation} 방면 (${label})" else label

    val lastSoonText: String
        get() = when {
            nextMinutes == null && lastMinutes == null -> "오늘 운행이 모두 끝났어요"
            nextMinutes == null -> "오늘 남은 열차가 없어요. 막차는 지났어요"
            minutesToLast == null -> "오늘 마지막 차입니다"
            minutesToLast <= 0 -> "오늘 마지막 차입니다"
            else -> "막차까지 ${minutesToLast}분 남았어요"
        }
}

/**
 * 목적지에서 가까운 지하철역의 오늘 시간표 요약.
 */
data class SubwayTransitInfo(
    val station: SubwayStation,
    val dailyTypeLabel: String,
    val directions: List<SubwayDirection>
) {
    val isLastSoon: Boolean get() = lastSoonDirection != null

    val lastSoonDirection: SubwayDirection? get() = directions.firstOrNull { it.isLastSoon }

    /** 두 방향 중 가장 먼저 오는 열차까지 남은 분. 없으면 null. */
    val nextInMinutes: Int?
        get() = directions.mapNotNull { it.nextMinutes }.minOrNull()

    /** nowMinute: 정보를 받아 온 시각(0시부터 몇 분). */
    fun headlineText(nowMinute: Int): String {
        val minutes = directions.mapNotNull { it.nextMinutes?.minus(nowMinute) }.minOrNull()
            ?: return "오늘 남은 열차가 없어요"
        return if (minutes <= 0) "곧 열차가 와요" else "${minutes}분 뒤에 열차가 와요"
    }
}

/**
 * 버스 정류소 한 곳. (예: 부천역.국민은행 / GGB210000339)
 */
data class BusStop(
    val id: String,
    val name: String,
    val arsNo: String,
    val lat: Double,
    val lng: Double
)

/**
 * 한 정류소에 곧 도착하는 버스 한 대.
 */
data class BusArrival(
    val routeNo: String,
    val routeType: String,
    val remainingStops: Int,
    val seconds: Int,
    val endStation: String
) {
    val minutes: Int get() = if (seconds <= 30) 0 else (seconds + 59) / 60

    fun minutesText(): String = when {
        seconds <= 30 -> "곧 도착"
        minutes <= 1 -> "1분 후"
        else -> "${minutes}분 후"
    }
}

/** 같은 노선의 곧 오는 버스 1~2대를 묶은 것. */
data class BusRouteArrival(
    val routeNo: String,
    val routeType: String,
    val first: BusArrival,
    val second: BusArrival?
)

/** 정류소와 그 정류소에 오는 버스들. */
data class BusStopArrivals(
    val stop: BusStop,
    val routes: List<BusRouteArrival>
) {
    /** 첫 버스가 30분 안에 오면 "곧 온다"로 봅니다. */
    val earliestMinutes: Int? get() = routes.mapNotNull { it.first.minutes }.minOrNull()

    val lastSoonText: String
        get() {
            val earliest = earliestMinutes
            return when {
                routes.isEmpty() -> "지금은 오는 버스가 없어요. 막차가 지났을 수 있어요"
                earliest != null && earliest <= PublicTransitApi.LAST_SOON_MINUTES -> "오늘 마지막 버스일 수 있어요"
                else -> ""
            }
        }
}

/** 실시간 정보 조회 결과. 실패해도 앱이 멈추지 않도록 문구로 돌려줍니다. */
sealed class TransitOutcome<out T> {
    data class Ok<T>(val data: T) : TransitOutcome<T>()
    data class Fail(val message: String) : TransitOutcome<Nothing>()
}

/**
 * 공공데이터포털(TAGO) 실시간 대중교통 조회.
 *
 * - 지하철: 키워드로 역 찾기 → 오늘 요일 시간표에서 이번 차·다음 차·막차 계산
 * - 버스  : 앱에 넣어 둔 부천시 정류소 목록에서 정류소를 찾고 → 도착정보 조회
 *
 * 외부 라이브러리 없이 HttpURLConnection + org.json 만 씁니다.
 * 네트워크 오류·미승인 서비스도 예외로 던지지 않고 TransitOutcome.Fail 로 돌려줍니다.
 */
class PublicTransitApi(private val apiKey: String) {

    companion object {
        const val BASE_URL = "https://apis.data.go.kr/1613000"

        /** 부천시 도시코드 (TAGO getCtyCodeList 로 확인) */
        const val BUCHEON_CITY_CODE = "31050"

        /** 막차까지 이 시간(분) 안이면 "막차 임박"으로 봅니다. */
        const val LAST_SOON_MINUTES = 30L

        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val PAGE_SIZE = 1000

        private const val MSG_NO_KEY = "공공데이터 인증키가 없어 실시간 정보를 볼 수 없어요."
        private const val MSG_NETWORK = "인터넷에 연결되지 않아 실시간 정보를 받지 못했어요."
        private const val MSG_UNKNOWN = "실시간 정보를 받지 못했어요. 잠시 뒤 다시 시도해 주세요."

        /**
         * 목적지 이름 → 가까운 지하철역 이름.
         * 역이 없는 곳(병원 등)은 가장 가까운 역으로 안내합니다.
         */
        private val stationAliases = listOf(
            "순천향대" to "부천시청",
            "순천향" to "부천시청",
            "부천병원" to "부천시청",
            "부천시청" to "부천시청",
            "부천역" to "부천",
            "부천대" to "부천",
            "부천대학교" to "부천",
            "부천종합운동장" to "부천종합운동장",
            "송내" to "송내",
            "소사" to "소사",
            "역곡" to "역곡",
            "상동" to "상동",
            "중동" to "중동",
            "신중동" to "신중동",
            "춘의" to "춘의",
            "도당" to "부천종합운동장",
            "까치울" to "까치울",
            "김포공항" to "김포공항",
            "서울" to "서울역",
            "인천" to "인천",
            "강남" to "강남",
            "여의도" to "여의도"
        )

        /** 앱에 넣어 둔 부천시 정류소 목록(한 번만 읽습니다). */
        @Volatile
        private var busStopCache: List<BusStop>? = null

        private fun busStops(context: Context): List<BusStop> {
            busStopCache?.let { return it }
            val loaded = runCatching {
                context.assets.open("bus_stops_bucheon.csv").bufferedReader().useLines { lines ->
                    lines.drop(1).mapNotNull { line ->
                        val parts = line.split(',')
                        if (parts.size < 5) return@mapNotNull null
                        val id = parts[0].trim()
                        val name = parts[1].trim()
                        if (id.isEmpty() || name.isEmpty()) return@mapNotNull null
                        BusStop(
                            id = id,
                            name = name,
                            arsNo = parts[2].trim(),
                            lat = parts[3].trim().toDoubleOrNull() ?: 0.0,
                            lng = parts[4].trim().toDoubleOrNull() ?: 0.0
                        )
                    }.toList()
                }
            }.getOrDefault(emptyList())
            busStopCache = loaded
            return loaded
        }

        /**
         * 목적지 이름 → 버스 정류소 이름에 실제로 쓰이는 말.
         * (예: 정류소 이름은 "순천향대학병원.부명고" 인데 사람은 "순천향대 병원"이라고 말합니다)
         */
        private val busKeywordAliases = listOf(
            "순천향대부천병원" to "순천향대학병원",
            "순천향대병원" to "순천향대학병원",
            "순천향" to "순천향대학병원",
            "부천병원" to "순천향대학병원",
            "부천성모" to "부천성모병원"
        )

        /** 목적지 이름을 정류소 검색어로 바꿉니다. */
        fun busKeyword(destination: String): String {
            val normalized = destination.replace(" ", "").trim()
            if (normalized.isEmpty()) return normalized
            return busKeywordAliases.firstOrNull { normalized.contains(it.first) }?.second ?: normalized
        }

        /**
         * 부천시 정류소 이름으로 찾기.
         * 이름이 같음 → "부천역.국민은행"처럼 이름 뒤에 구분자가 붙음 → 이름으로 시작 → 이름에 포함 순서.
         * 같은 조건이면 이름이 짧은 정류소를 먼저 보여 줍니다.
         */
        fun searchBusStops(context: Context, keyword: String, limit: Int = 3): List<BusStop> {
            val key = busKeyword(keyword)
            if (key.isEmpty()) return emptyList()
            val all = busStops(context)
            data class Scored(val stop: BusStop, val rank: Int)

            val scored = all.mapNotNull { stop ->
                val name = stop.name.replace(" ", "")
                val rank = when {
                    name == key -> 0
                    name.startsWith("$key.") || name.startsWith("$key·") ||
                        name.startsWith("$key(") || name.startsWith("$key-") -> 1
                    name.startsWith(key) -> 2
                    name.contains(key) -> 3
                    else -> return@mapNotNull null
                }
                Scored(stop, rank)
            }
            return scored
                .sortedWith(compareBy<Scored> { it.rank }.thenBy { it.stop.name.length }.thenBy { it.stop.name })
                .take(limit)
                .map { it.stop }
        }

        /** 오늘 요일에 맞는 시간표 구분 코드 (01 평일, 02 토요일, 03 일요일). */
        fun dailyTypeCode(date: LocalDate = LocalDate.now()): String = when (date.dayOfWeek.value) {
            6 -> "02"
            7 -> "03"
            else -> "01"
        }

        fun dailyTypeLabel(date: LocalDate = LocalDate.now()): String = when (date.dayOfWeek.value) {
            6 -> "토요일"
            7 -> "일요일"
            else -> "평일"
        }

        /** 0시부터 몇 분인지 → "오후 8:52" 처럼 읽기 쉬운 시각. */
        fun clockText(minuteOfDay: Int?): String {
            if (minuteOfDay == null) return "-"
            val nextDay = minuteOfDay >= 24 * 60
            val minutes = minuteOfDay % (24 * 60)
            val hour24 = minutes / 60
            val minute = minutes % 60
            val amPm = if (hour24 < 12) "오전" else "오후"
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val prefix = if (nextDay) "다음 날 " else ""
            return "$prefix$amPm ${hour12}:${minute.toString().padStart(2, '0')}"
        }
    }

    private fun hasKey(): Boolean = apiKey.trim().isNotEmpty()

    // ------------------------------------------------------------------ HTTP

    private fun buildUrl(path: String, params: List<Pair<String, String>>): String {
        val query = params.joinToString("&") { (name, value) ->
            "$name=${URLEncoder.encode(value, "UTF-8")}"
        }
        return "$BASE_URL/$path?serviceKey=${apiKey.trim()}&$query"
    }

    /** 공공데이터 응답을 JSONObject 로 읽습니다. 인증·서비스 오류는 사람이 읽을 문구로 바꿉니다. */
    private fun getJson(path: String, params: List<Pair<String, String>>): JSONObject {
        val url = URL(buildUrl(path, params))
        val connection = runCatching { url.openConnection() as HttpURLConnection }
            .getOrElse { throw TransitApiException(MSG_NETWORK) }
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/json")

            val code = runCatching { connection.responseCode }.getOrElse {
                throw TransitApiException(MSG_NETWORK)
            }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (body.isBlank()) throw TransitApiException(MSG_UNKNOWN)

            val json = runCatching { JSONObject(body) }.getOrElse {
                if (code !in 200..299) throw TransitApiException(MSG_UNKNOWN)
                throw TransitApiException(MSG_UNKNOWN)
            }

            // 인증키·서비스 오류는 response 대신 OpenAPI_ServiceResponse 로 옵니다.
            json.optJSONObject("OpenAPI_ServiceResponse")?.let { error ->
                val header = error.optJSONObject("cmmMsgHeader")
                val reason = header?.optString("returnAuthMsg").orEmpty()
                val reasonCode = header?.optString("returnReasonCode").orEmpty()
                throw TransitApiException(messageForAuthError(reasonCode, reason))
            }

            val response = json.optJSONObject("response")
                ?: throw TransitApiException(MSG_UNKNOWN)
            val header = response.optJSONObject("header")
            val resultCode = header?.optString("resultCode").orEmpty()
            if (resultCode.isNotEmpty() && resultCode != "00") {
                throw TransitApiException(messageForResultCode(resultCode))
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun messageForAuthError(reasonCode: String, reason: String): String = when (reasonCode) {
        "30" -> "이 인증키로는 실시간 정보 서비스를 쓸 수 없어요. 공공데이터포털에서 활용신청을 확인해 주세요."
        "22" -> "오늘 조회할 수 있는 횟수를 넘었어요. 내일 다시 시도해 주세요."
        "12" -> "실시간 정보 서비스를 찾지 못했어요."
        else -> if (reason.isBlank()) MSG_UNKNOWN else "실시간 정보를 받지 못했어요. ($reason)"
    }

    private fun messageForResultCode(code: String): String = when (code) {
        "03" -> "오늘 조회할 수 있는 횟수를 넘었어요."
        "10", "11" -> "실시간 정보를 요청하는 값이 올바르지 않아요."
        else -> MSG_UNKNOWN
    }

    /** body.items 의 item 목록 (없으면 빈 목록). item 이 하나면 객체로 옵니다. */
    private fun items(response: JSONObject): List<JSONObject> {
        val items = response.optJSONObject("body")?.opt("items") ?: return emptyList()
        if (items is JSONObject) {
            val item = items.opt("item") ?: return emptyList()
            return when (item) {
                is JSONObject -> listOf(item)
                else -> emptyList()
            }
        }
        return emptyList()
    }

    // --------------------------------------------------------------- 지하철

    /** 키워드로 지하철역 찾기. 실패해도 예외 대신 빈 목록을 돌려줍니다. */
    fun searchSubwayStations(keyword: String): List<SubwayStation> {
        if (!hasKey()) return emptyList()
        return runCatching {
            val response = getJson(
                "SubwayInfo/GetKwrdFndSubwaySttnList",
                listOf(
                    "_type" to "json",
                    "subwayStationName" to keyword,
                    "numOfRows" to "20",
                    "pageNo" to "1"
                )
            )
            items(response).mapNotNull { item ->
                val id = item.optString("subwayStationId").trim()
                val name = item.optString("subwayStationName").trim()
                if (id.isEmpty() || name.isEmpty()) return@mapNotNull null
                SubwayStation(id = id, name = name, line = item.optString("subwayRouteName").trim())
            }
        }.getOrDefault(emptyList())
    }

    /** 목적지 이름에서 가장 알맞은 지하철역 한 곳을 고릅니다. */
    fun resolveStation(destination: String): SubwayStation? {
        val normalized = destination.replace(" ", "").trim()
        if (normalized.isEmpty()) return null

        val alias = stationAliases.firstOrNull { normalized.contains(it.first) }?.second
        val keyword = alias ?: normalized.removeSuffix("역")
        if (keyword.isEmpty()) return null

        val stations = searchSubwayStations(keyword)
        if (stations.isEmpty()) return null
        return stations.firstOrNull { it.name == keyword || it.name == "${keyword}역" }
            ?: stations.firstOrNull { it.name.startsWith(keyword) }
            ?: stations.first()
    }

    /** 역 하나의 오늘 시간표(상·하행)를 읽어 이번 차·다음 차·막차를 계산합니다. */
    fun subwayInfo(destination: String, now: LocalDateTime = LocalDateTime.now()): TransitOutcome<SubwayTransitInfo> {
        if (!hasKey()) return TransitOutcome.Fail(MSG_NO_KEY)
        return try {
            val station = resolveStation(destination)
                ?: return TransitOutcome.Fail("'$destination' 근처 지하철역을 찾지 못했어요.")

            val dailyType = dailyTypeCode(now.toLocalDate())
            val directions = listOf("U" to "상행", "D" to "하행").mapNotNull { (code, label) ->
                val schedule = fetchSchedule(station.id, dailyType, code)
                if (schedule.departures.isEmpty()) return@mapNotNull null
                buildDirection(station, code, label, schedule, now)
            }

            if (directions.isEmpty()) {
                TransitOutcome.Fail("${station.displayName}의 오늘 시간표가 아직 없어요.")
            } else {
                TransitOutcome.Ok(
                    SubwayTransitInfo(
                        station = station,
                        dailyTypeLabel = dailyTypeLabel(now.toLocalDate()),
                        directions = directions
                    )
                )
            }
        } catch (e: TransitApiException) {
            TransitOutcome.Fail(e.message ?: MSG_UNKNOWN)
        } catch (e: Exception) {
            TransitOutcome.Fail(MSG_NETWORK)
        }
    }

    private data class Departure(val minutes: Int, val endStation: String)

    private data class Schedule(val routeId: String, val departures: List<Departure>)

    private fun fetchSchedule(stationId: String, dailyType: String, upDown: String): Schedule {
        val result = mutableListOf<Departure>()
        var routeId = ""
        var page = 1
        while (page <= 5) {
            val response = getJson(
                "SubwayInfo/GetSubwaySttnAcctoSchdulList",
                listOf(
                    "_type" to "json",
                    "subwayStationId" to stationId,
                    "dailyTypeCode" to dailyType,
                    "upDownTypeCode" to upDown,
                    "numOfRows" to "$PAGE_SIZE",
                    "pageNo" to "$page"
                )
            )
            val items = items(response)
            if (items.isEmpty()) break
            if (routeId.isEmpty()) routeId = items.first().optString("subwayRouteId").trim()
            items.forEach { item ->
                val dep = item.optString("depTime").trim()
                if (dep.length >= 4) {
                    val parsed = parseDeparture(dep)
                    if (parsed != null) {
                        result.add(Departure(parsed, item.optString("endSubwayStationNm").trim()))
                    }
                }
            }
            val total = response.optJSONObject("body")?.optInt("totalCount", 0) ?: 0
            if (result.size >= total || items.size < PAGE_SIZE) break
            page += 1
        }
        return Schedule(routeId, result.sortedBy { it.minutes })
    }

    /**
     * 종점 이름을 주지 않는 노선(예: 7호선)을 위해 노선별 상·하행 종점을 적어 둡니다.
     */
    private fun terminusHint(routeId: String, upDown: String): String = when {
        routeId.startsWith("MTRIC7") -> if (upDown == "U") "장암" else "석남"
        routeId.startsWith("MTRKRWSS") -> if (upDown == "U") "일산" else "원시"
        else -> ""
    }

    /** "051630" → 5시 16분. 자정을 넘긴 표기(240000 이상)도 받아 둡니다. */
    private fun parseDeparture(raw: String): Int? {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 4) return null
        val hour = digits.substring(0, 2).toIntOrNull() ?: return null
        val minute = digits.substring(2, 4).toIntOrNull() ?: return null
        if (minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun buildDirection(
        station: SubwayStation,
        code: String,
        label: String,
        schedule: Schedule,
        now: LocalDateTime
    ): SubwayDirection {
        val departures = schedule.departures
        val nowMinutes = now.hour * 60 + now.minute
        val remaining = departures.filter { it.minutes >= nowMinutes }
        val next = remaining.getOrNull(0)
        val afterNext = remaining.getOrNull(1)
        val last = departures.lastOrNull()
        val endStation = next?.endStation?.takeIf { it.isNotEmpty() }
            ?: afterNext?.endStation?.takeIf { it.isNotEmpty() }
            ?: last?.endStation?.takeIf { it.isNotEmpty() }
            ?: terminusHint(schedule.routeId, code)

        return SubwayDirection(
            upDown = code,
            label = label,
            endStation = if (endStation.endsWith("역")) endStation else "${endStation}역".takeIf { endStation.isNotEmpty() } ?: "",
            nextMinutes = next?.minutes,
            nextEndStation = next?.endStation.orEmpty(),
            afterNextMinutes = afterNext?.minutes,
            afterNextEndStation = afterNext?.endStation.orEmpty(),
            lastMinutes = last?.minutes,
            minutesToLast = last?.let { (it.minutes - nowMinutes).toLong() }
        )
    }

    // ----------------------------------------------------------------- 버스

    /**
     * 부천시 정류소의 실시간 도착정보.
     * 정류소는 앱에 넣어 둔 목록에서 이름으로 찾습니다(공공데이터 정류소 조회 서비스는 별도 신청 필요).
     */
    fun busArrivals(context: Context, stop: BusStop, limit: Int = 5): TransitOutcome<BusStopArrivals> {
        if (!hasKey()) return TransitOutcome.Fail(MSG_NO_KEY)
        return try {
            val response = getJson(
                "ArvlInfoInqireService/getSttnAcctoArvlPrearngeInfoList",
                listOf(
                    "_type" to "json",
                    "cityCode" to BUCHEON_CITY_CODE,
                    "nodeId" to stop.id,
                    "numOfRows" to "60",
                    "pageNo" to "1"
                )
            )
            val arrivals = items(response).mapNotNull { item ->
                val routeNo = item.optString("routeno").trim()
                if (routeNo.isEmpty()) return@mapNotNull null
                BusArrival(
                    routeNo = routeNo,
                    routeType = item.optString("routetp").trim(),
                    remainingStops = item.optInt("arrprevstationcnt", 0),
                    seconds = item.optInt("arrtime", Int.MAX_VALUE),
                    endStation = ""
                )
            }.sortedBy { it.seconds }

            val byRoute = arrivals.groupBy { it.routeNo }.map { (routeNo, buses) ->
                BusRouteArrival(
                    routeNo = routeNo,
                    routeType = buses.first().routeType,
                    first = buses[0],
                    second = buses.getOrNull(1)
                )
            }.sortedBy { it.first.seconds }.take(limit)

            TransitOutcome.Ok(BusStopArrivals(stop = stop, routes = byRoute))
        } catch (e: TransitApiException) {
            TransitOutcome.Fail(e.message ?: MSG_UNKNOWN)
        } catch (e: Exception) {
            TransitOutcome.Fail(MSG_NETWORK)
        }
    }

    /** 화면에 보여 줄 "몇 분 뒤" 계산에 쓰는 현재 시각 (테스트에서 바꿔 끼울 수 있게 열어 둡니다). */
    fun now(): LocalDateTime = LocalDateTime.now()

    /** 두 시각 사이 남은 분 (음수면 이미 지난 시각). */
    fun minutesUntil(target: LocalTime, now: LocalDateTime = LocalDateTime.now()): Long =
        ChronoUnit.MINUTES.between(now.toLocalTime(), target)
}

/** 공공데이터 조회 중 생긴, 사용자에게 그대로 보여 줄 수 있는 오류. */
class TransitApiException(message: String) : Exception(message)
