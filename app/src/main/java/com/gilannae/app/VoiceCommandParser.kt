package com.gilannae.app

import java.time.LocalDate

/**
 * 이동수단. 화면 버튼과 음성 명령이 같은 값을 씁니다.
 */
enum class TravelMode(val label: String) {
    TRANSIT("대중교통"),
    BUS("버스"),
    SUBWAY("지하철"),
    WALK("도보")
}

/**
 * 음성 발화를 해석한 결과.
 * Activity 는 이 결과만 보고 화면 전환·안내를 결정합니다.
 */
sealed interface VoiceCommand {
    /** 목적지 + 이동수단을 한 번에 말한 경우 (원샷) */
    data class FindRoute(val destination: String, val mode: TravelMode) : VoiceCommand

    /** 목적지만 말한 경우 → 이동수단을 되묻는다 */
    data class DestinationOnly(val destination: String) : VoiceCommand

    /** 이동수단만 말한 경우 (이동수단을 되묻는 중의 답변) */
    data class ModeOnly(val mode: TravelMode) : VoiceCommand

    /** "병원 가는 길" → 등록된 자주 가는 병원으로 안내 */
    data class HospitalRoute(val mode: TravelMode?) : VoiceCommand

    /** 메뉴 화면 열기 */
    data class OpenPage(val page: String, val label: String) : VoiceCommand

    /** "티맵으로 바꿔줘" 처럼 쓸 지도 앱을 말한 경우 */
    data class SelectMapApp(val app: PreferredMapApp) : VoiceCommand

    /** "지도 변경" 처럼 앱은 말하지 않고 바꾸겠다고만 한 경우 → 어떤 지도인지 되묻는다 */
    object ChangeMapApp : VoiceCommand

    /** 자주 가는 병원 등록 (이름을 못 알아들었으면 null) */
    data class RegisterHospital(val hospitalName: String?) : VoiceCommand

    /** 복용약 등록. 슬롯(이름·처방일·일수) 중 못 들은 값은 null 로 돌려준다. */
    data class RegisterMedication(
        val name: String?,
        val prescribedDate: LocalDate?,
        val daysSupply: Int?
    ) : VoiceCommand

    /** "택시 불러줘", "평택대학교 택시 타고 갈래" → 택시 부르기 (목적지를 못 들었으면 null) */
    data class CallTaxi(val destination: String?) : VoiceCommand

    object Goodbye : VoiceCommand

    data class Unknown(val raw: String) : VoiceCommand
}

/**
 * 자연어 명령 파서.
 *
 * - 원샷:  "부천역까지 도보로 안내해줘" → FindRoute("부천역", WALK)
 * - 원샷(임의 목적지): "역곡역까지 버스로 안내해줘", "부천 중앙공원 가는 길" → 어떤 목적지든 목적지로 추출
 * - 목적지만: "부천역" → DestinationOnly("부천역")
 * - 이동수단만: "대중교통" → ModeOnly(TRANSIT)
 * - 지도 앱: "네이버 지도" / "티맵으로 바꿔줘" / "지도 변경"
 * - 병원 등록: "자주 가는 병원 등록" / "순천향대 병원 자주 가는 병원으로 등록해줘"
 * - 약 등록: "약 등록" / "혈압약 30일치 오늘 처방 등록"
 *
 * 실제 서비스에서는 이 파서를 서버 NLU 로 바꾸면 되고,
 * 화면·음성 흐름은 그대로 재사용할 수 있습니다.
 */
object VoiceCommandParser {

    private data class MenuEntry(val keywords: List<String>, val page: String, val label: String)

    private val menus = listOf(
        MenuEntry(listOf("길찾기", "길 찾기", "경로", "네비", "내비", "지도"), "navigation", "길찾기"),
        MenuEntry(listOf("일정", "병원", "약속", "예약", "진료"), "schedule", "일정·병원"),
        MenuEntry(listOf("가족 공금", "가족공금", "공금", "용돈", "생활비"), "fund", "가족 공금"),
        MenuEntry(listOf("건강", "혈압", "맥박", "워치", "스마트링", "심박", "걸음", "운동"), "health", "건강관리"),
        MenuEntry(listOf("복지", "혜택", "지원금", "수당", "바우처"), "benefits", "복지 혜택"),
        MenuEntry(listOf("긴급", "응급", "119", "구급", "도움", "도와"), "emergency", "긴급 도움"),
        MenuEntry(listOf("로그인", "로그 온", "로그온"), "login", "로그인"),
        MenuEntry(listOf("내 정보", "내정보", "마이페이지", "내 계정", "내계정"), "profile", "내 정보"),
        MenuEntry(listOf("회원가입", "가입", "등록"), "signup", "회원가입")
    )

    /** 긴 단어를 앞에 둬서 "대중교통"이 "버스"보다 먼저 잡히게 합니다. */
    private val modes = listOf(
        "대중교통" to TravelMode.TRANSIT,
        "버스나지하철" to TravelMode.TRANSIT,
        "버스랑지하철" to TravelMode.TRANSIT,
        "버스와지하철" to TravelMode.TRANSIT,
        "지하철" to TravelMode.SUBWAY,
        "전철" to TravelMode.SUBWAY,
        "버스" to TravelMode.BUS,
        "도보" to TravelMode.WALK,
        "걸어서" to TravelMode.WALK,
        "걸어" to TravelMode.WALK
    )

    /**
     * 이동수단 어간. 뒤에 조사("버스로"), "타고", 구어체 어미("걸어갈께")가 붙어도 알아듣습니다.
     */
    private val modeStems = listOf(
        "대중교통" to TravelMode.TRANSIT,
        "버스나지하철" to TravelMode.TRANSIT,
        "버스랑지하철" to TravelMode.TRANSIT,
        "버스와지하철" to TravelMode.TRANSIT,
        "지하철" to TravelMode.SUBWAY,
        "전철" to TravelMode.SUBWAY,
        "버스" to TravelMode.BUS,
        "도보" to TravelMode.WALK,
        "걸어" to TravelMode.WALK
    )

    /** 어간에 붙는 조사·"타고"·"서". 긴 것부터 지웁니다. */
    private val modeJoins = listOf("으로", "로", "이나", "나", "랑", "와", "과", "타서", "서", "타고", "타", "")

    /** "갈께", "가자" 처럼 길찾기 의도를 나타내는 구어체 어미. */
    private val routeVerbEndings = listOf(
        "갈께요", "갈께", "갈게요", "갈게", "갈래요", "갈래", "갈까요", "갈까", "갈거야", "갈거예요",
        "갈거", "가자", "가려고", "가려면", "가고싶어", "가고싶은데", "가고싶다", "가야돼", "가야해",
        "가야지", "가줘", "가주세요", "가", "감", "갈", "올께", "올게", "타고가", "타고갈게", "타고갈께",
        "타고", "데려다줘", "모셔다줘"
    )

    /**
     * "걸어갈께", "버스타고 갈게", "지하철타고가자" 처럼 이동수단과 동사가 붙은 표현.
     * 목적지에 붙여 말한 경우(예: "평택대학교걸어갈께")에도 떼어 낼 수 있도록
     * 낱말 끝에서 이 표현을 찾아 지웁니다.
     */
    private data class ModeExpression(val text: String, val mode: TravelMode)

    private val modeExpressions: List<ModeExpression> = buildList {
        for ((stem, mode) in modeStems) {
            for (join in modeJoins) {
                val base = stem + join
                add(ModeExpression(base, mode))
                for (verb in routeVerbEndings) {
                    add(ModeExpression(base + verb, mode))
                }
            }
        }
    }.distinctBy { it.text }.sortedByDescending { it.text.length }

    private val goodbyeWords = listOf("그만", "취소", "종료", "꺼줘", "됐어", "됐습니다", "안할래", "안 할래")

    /**
     * 지도 앱 이름. 긴 이름을 앞에 두어 "네이버지도"가 "네이버"보다 먼저 잡히게 합니다.
     * 마지막 두 개(네이버·카카오)는 "네이버"처럼 짧게 말해도 알아듣도록 둔 것입니다.
     */
    private val mapAppWords = listOf(
        "네이버지도" to PreferredMapApp.NAVER,
        "네이버맵" to PreferredMapApp.NAVER,
        "네이버" to PreferredMapApp.NAVER,
        "카카오맵" to PreferredMapApp.KAKAO,
        "카카오지도" to PreferredMapApp.KAKAO,
        "카카오" to PreferredMapApp.KAKAO,
        "티맵" to PreferredMapApp.TMAP,
        "tmap" to PreferredMapApp.TMAP,
        "구글지도" to PreferredMapApp.GOOGLE,
        "구글맵" to PreferredMapApp.GOOGLE,
        "구글" to PreferredMapApp.GOOGLE
    )

    /** 앱 이름 없이 "지도 변경" 처럼만 말한 경우 */
    private val mapChangePhrases = listOf(
        "지도변경", "지도를변경", "지도바꿔", "지도를바꿔", "지도설정", "지도를설정",
        "지도선택", "지도를선택", "맵변경", "맵바꿔", "지도앱변경", "지도앱바꿔"
    )

    /** 건강관리 화면으로 바로 가는 낱말. "링"은 짧게 말했을 때만 인정합니다. */
    private val vitalShortWords = setOf("링", "링이", "링아", "링좀", "반지")

    private val vitalPhrases = listOf("스마트링", "스마트 링", "워치", "맥박", "혈압", "심박")

    private val destinationMarkers = listOf(
        "까지", "가는", "갈", "가려", "가고", "가실", "행", "으로가",
        // 구어체(v0.7.1): "평택대학교 걸어갈께", "부천역 버스타고 갈게", "부천시청 가야돼"
        "갈께", "갈게", "갈래", "갈거", "가자", "가야", "걸어", "타고",
        // "순천향대 병원 어떻게 가요" 처럼 목적지를 말하고 가는 법을 물을 때
        "어떻게가", "어케가"
    )

    private val requestPhrases = listOf(
        "안내해주세요", "안내해줘", "안내해", "안내좀", "안내",
        "알려주세요", "알려줘", "알려",
        "찾아주세요", "찾아줘", "찾아",
        "가주세요", "가줘", "가 주세요", "가실까요", "가실래요", "갈까요", "갈래요", "갈래",
        "가려고", "가려면", "가고싶어", "가고 싶어", "가고", "가자",
        // 구어체(v0.7.1): "평택대학교 걸어갈께", "버스타고 갈게", "인천공항 데려다줘"
        "갈께요", "갈께", "갈게요", "갈게", "갈거야", "갈거예요", "갈거", "갈라고", "갈라고요",
        "가야돼", "가야해", "가야지", "가고싶은데", "가고 싶은데", "가고 싶어요",
        "타고갈게", "타고갈께", "타고가", "타고", "데려다줘", "데려다 주세요", "모셔다줘", "모셔다 주세요",
        "어떻게 가", "어떻게 가요", "어케 가", "보여줘", "보여 주세요", "열어줘", "켜줘",
        "볼게", "볼래",
        "부탁해요", "부탁해", "부탁", "해주세요", "해줘", "주세요", "줘",
        "가는길", "가는 길", "가는", "어떻게", "방법", "경로"
    )

    private val fillerTokens = setOf(
        "좀", "제발", "지금", "여기서", "거기서", "나는", "내가", "저는", "제가", "우리",
        "가", "나", "가는", "갈", "가고", "길", "방법", "경로", "안내", "방향", "쪽",
        "까지", "으로", "로", "에", "에서", "부터", "하고", "해줘", "주세요", "부탁",
        "갈까요", "가실까요", "갈래", "좀요", "네", "예", "응",
        // "안내해 주세요"처럼 띄어 말해졌을 때 남는 꼬리
        "해", "줘", "주", "줄", "줄래", "해줄래", "해주라", "주라", "줌", "할래", "해봐",
        // 구어체(v0.7.1)
        "갈께", "갈게", "갈거야", "갈라고", "가야돼", "가야해", "가야지", "가고싶은데",
        "타고", "타고가", "타고갈게", "타고갈께", "데려다줘", "모셔다줘",
        "보여줘", "열어줘", "켜줘", "볼게", "볼래", "어케", "할게", "할께", "할래", "할래요"
    )

    /** 목적지가 아니라 이동수단을 말한 토큰. "버스나", "지하철로" 같은 형태를 걸러 냅니다. */
    private val modeTokenPattern = Regex(
        "^(대중교통|버스|지하철|전철|도보|걸어서|걸어)(이나|나|랑|와|과|으로|로)?$"
    )

    private val particles = listOf(
        "까지는", "까지도", "으로부터", "로부터", "으로", "에서", "에게", "한테",
        "께서", "방향", "까지", "에", "로", "행"
    )

    private val hospitalRequestPhrases = listOf(
        "자주 가는 병원으로 등록해줘", "자주 가는 병원으로 등록해 주세요",
        "자주가는 병원으로 등록해줘", "자주가는병원으로등록해줘",
        "자주 가는 병원 등록해줘", "자주 가는 병원 등록", "자주가는병원등록",
        "자주 가는 병원", "자주가는병원", "단골 병원",
        "병원으로 등록해줘", "병원으로 등록", "병원 등록해줘", "병원 등록해 주세요", "병원 등록",
        "등록할게", "등록할께", "등록할래", "등록할래요", "등록하자", "등록할거야", "저장할게", "추가할게",
        "등록해줘", "등록해 주세요", "등록", "저장해줘", "저장", "추가해줘", "추가"
    )

    private val medRequestPhrases = listOf(
        "등록할게", "등록할께", "등록할래", "등록할래요", "등록하자", "등록할거야", "저장할게", "추가할게",
        "복용약 등록해줘", "복용약 등록", "복용 중인 약 등록", "복용중인약등록",
        "먹는 약 등록", "약 등록해줘", "약 등록해 주세요", "약 등록",
        "처방 등록해줘", "처방 등록", "등록해줘", "등록해 주세요", "등록",
        "추가해줘", "추가", "저장해줘", "저장"
    )

    private val medFillers = setOf(
        "좀", "제발", "처방", "처방받은", "처방받았어", "받았어", "복용", "복용중인", "먹는",
        "오늘", "어제", "그저께", "그제", "금일", "으로", "로", "에", "의", "약", "치", "분", "어치", "짜리",
        "할게", "할께", "할래", "할래요", "할거야", "하자", "등록할게", "등록할께"
    )

    /** 택시를 부르겠다고 말할 때 쓰는 낱말 */
    private val taxiWords = listOf("택시", "카카오t", "카카오티", "우버", "콜택시")

    /** 택시를 부르는 말에서 떼어 낼 표현 (긴 것부터 지움) */
    private val taxiRequestPhrases = listOf(
        "택시좀불러주세요", "택시좀불러줘", "택시불러주세요", "택시불러줘", "택시불러",
        "택시타고갈래요", "택시타고갈래", "택시타고갈게요", "택시타고갈게", "택시타고가자",
        "택시타고갈까", "택시타고가려고", "택시타고가", "택시로갈래요", "택시로갈래",
        "택시로갈게", "택시로가줘", "택시로가주세요", "택시갈래", "택시갈게",
        "콜택시불러줘", "콜택시불러", "콜택시", "택시", "불러줘", "불러주세요", "불러",
        "카카오t", "카카오티", "카카오", "우버"
    )

    private val datePatterns = listOf(
        Regex("\\d{4}\\s*년\\s*\\d{1,2}\\s*월\\s*\\d{1,2}\\s*일"),
        Regex("\\d{4}-\\d{1,2}-\\d{1,2}"),
        Regex("\\d{1,2}\\s*월\\s*\\d{1,2}\\s*일"),
        Regex("\\d{1,2}/\\d{1,2}")
    )

    private val relativeDateWords = listOf("오늘", "금일", "어제", "그저께", "그제")

    private val daysSupplyPattern = Regex("\\d{1,3}\\s*일\\s*(?:치|분|어치|짜리)?")

    // ---------------------------------------------------------------- parse

    fun parse(raw: String): VoiceCommand {
        val text = normalize(raw)
        if (text.isEmpty()) return VoiceCommand.Unknown(raw)

        if (isCancel(text)) return VoiceCommand.Goodbye

        // 0) 택시 불러주기 ("택시 불러줘", "평택대학교 택시 타고 갈래", "택시")
        if (isTaxiRequest(text)) return VoiceCommand.CallTaxi(extractTaxiDestination(text))

        // 1) 자주 가는 병원 등록
        if (text.contains("병원") && (text.contains("등록") || text.contains("저장"))) {
            return VoiceCommand.RegisterHospital(extractHospitalName(text))
        }

        // 2) 복용약 등록
        if (isMedicationRegistration(text)) {
            return VoiceCommand.RegisterMedication(
                name = extractMedicationName(text),
                prescribedDate = parseDate(text),
                daysSupply = parseDaysSupply(text)
            )
        }

        val mode = detectMode(text)
        val compact = text.replace(" ", "")
        // "까지", "가는", "갈" 같은 목적지 표지가 있으면 목적지 발화로 봅니다.
        // (메뉴 발화에 "안내해줘"가 섞인 경우와 구분하려고 표지 유무를 따로 둡니다.)
        val hasDestinationMarker = destinationMarkers.any { compact.contains(it) } ||
            text.contains("가줘") || text.contains("찾아")
        val routeIntent = hasDestinationMarker || text.contains("안내")

        // 3) 지도 앱 선택/변경 ("네이버 지도", "티맵으로 바꿔줘", "지도 변경")
        //    목적지 표지가 함께 있으면("티맵으로 부천역까지") 길찾기로 봅니다.
        if (!hasDestinationMarker) {
            parseMapApp(text)?.let { return VoiceCommand.SelectMapApp(it) }
            if (mapChangePhrases.any { compact.contains(it) }) return VoiceCommand.ChangeMapApp
        }

        // 4) "병원 가는 길" → 등록된 병원 우선
        if (text.contains("병원") && routeIntent) {
            return VoiceCommand.HospitalRoute(mode)
        }

        // 5) 메뉴 명령 (목적지 표지·이동수단이 함께 있으면 경로 명령으로 본다)
        if (mode == null && !hasDestinationMarker) {
            // 워치·스마트링 혈압·맥박 확인 → 건강관리 화면
            if (isHealthCheck(text, compact)) {
                return VoiceCommand.OpenPage("health", "건강관리")
            }
            for (menu in menus) {
                if (menu.keywords.any { compact.contains(it.replace(" ", "")) }) {
                    return VoiceCommand.OpenPage(menu.page, menu.label)
                }
            }
        }

        // 6) 길찾기
        val destination = extractDestination(text)
        return when {
            destination.isNotEmpty() && mode != null -> VoiceCommand.FindRoute(destination, mode)
            destination.isNotEmpty() -> VoiceCommand.DestinationOnly(destination)
            mode != null -> VoiceCommand.ModeOnly(mode)
            else -> VoiceCommand.Unknown(raw)
        }
    }

    /** 발화에서 지도 앱 이름을 찾습니다. 못 찾으면 null. */
    fun parseMapApp(raw: String): PreferredMapApp? {
        val compact = normalize(raw).replace(" ", "")
        if (compact.isEmpty()) return null
        return mapAppWords.firstOrNull { compact.contains(it.first) }?.second
    }

    /** 발화가 택시를 부르는 말인지 */
    fun isTaxiRequest(raw: String): Boolean {
        val compact = normalize(raw).replace(" ", "")
        if (compact.isEmpty()) return false
        return taxiWords.any { compact.contains(it) }
    }

    /** 목적지가 아니라 택시 앱·군더더기를 가리키는 낱말 */
    private val taxiNoiseTokens = setOf(
        "t", "티", "로", "으로", "좀", "지금", "빨리", "한번", "일단", "제발", "카카오", "우버"
    )

    /** 택시 발화에서 목적지를 뽑습니다. 목적지를 말하지 않았으면 null. */
    fun extractTaxiDestination(raw: String): String? {
        var work = normalize(raw)
        for (phrase in taxiRequestPhrases.sortedByDescending { it.length }) {
            work = work.replace(phrase, " ")
        }
        val destination = extractDestination(work)
            .split(" ")
            .map { it.trim() }
            .filter {
                it.isNotEmpty() && it !in taxiNoiseTokens &&
                    !Regex("^[a-z]?(로|으로)$").matches(it)
            }
            .joinToString(" ")
            .trim()
        return destination.ifBlank { null }
    }

    fun isCancel(raw: String): Boolean {
        val text = raw.replace(" ", "")
        return goodbyeWords.any { text.contains(it.replace(" ", "")) }
    }

    // ------------------------------------------------------------ 날짜/일수

    fun parseDate(raw: String, today: LocalDate = LocalDate.now()): LocalDate? {
        val text = raw.replace(" ", "")
        if (text.contains("오늘") || text.contains("금일")) return today
        if (text.contains("어제")) return today.minusDays(1)
        if (text.contains("그저께") || text.contains("그제")) return today.minusDays(2)

        Regex("(\\d{4})년(\\d{1,2})월(\\d{1,2})일").find(text)?.let { match ->
            return safeDate(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }
        Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(text)?.let { match ->
            return safeDate(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }
        Regex("(\\d{1,2})월(\\d{1,2})일").find(text)?.let { match ->
            return safeDate(today.year, match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }
        Regex("(\\d{1,2})/(\\d{1,2})").find(text)?.let { match ->
            return safeDate(today.year, match.groupValues[1].toInt(), match.groupValues[2].toInt())
        }
        // "15일"처럼 달을 말하지 않은 경우: 이번 달로 본다. ("30일치"는 일수가 아니므로 제외)
        val looksLikeSupply = Regex("\\d{1,3}일\\s*(?:치|분|어치|짜리)").containsMatchIn(raw)
        if (!looksLikeSupply) {
            Regex("(\\d{1,2})일").find(text)?.let { match ->
                return safeDate(today.year, today.monthValue, match.groupValues[1].toInt())
            }
        }
        return null
    }

    fun parseDaysSupply(raw: String): Int? {
        val text = raw.replace(" ", "")
        val wordDays = listOf(
            "한달" to 30, "보름" to 15, "일주일" to 7, "이주일" to 14, "한주" to 7, "이틀" to 2, "사흘" to 3
        )
        wordDays.forEach { (word, days) ->
            if (text.contains(word)) return days
        }
        Regex("(\\d{1,3})일").find(text)?.let { match ->
            return match.groupValues[1].toIntOrNull()
        }
        Regex("(\\d{1,2})주").find(text)?.let { match ->
            return (match.groupValues[1].toIntOrNull() ?: 0) * 7
        }
        Regex("(\\d{1,3})").find(text)?.let { match ->
            return match.groupValues[1].toIntOrNull()
        }
        return null
    }

    // ------------------------------------------------------------- 내부 동작

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate.of(year, month, day) }.getOrNull()

    private fun isMedicationRegistration(text: String): Boolean {
        val compact = text.replace(" ", "")
        val mentionsMedication = compact.contains("약") || compact.contains("복용")
        val mentionsRegister = compact.contains("등록") || compact.contains("추가") || compact.contains("저장")
        return mentionsMedication && mentionsRegister
    }

    private fun detectMode(text: String): TravelMode? {
        val compact = text.replace(" ", "")
        // "대중교통", "버스나 지하철" 처럼 여러 수단을 함께 말한 경우를 먼저 봅니다.
        modes.firstOrNull { it.first.length >= 4 && compact.contains(it.first) }?.let { return it.second }
        // 띄어 말한 경우에는 낱말 단위로 찾습니다.
        // ("부천버스터미널까지 도보로" 처럼 목적지 안에 "버스"가 들어 있어도 도보로 인식)
        for (token in text.split(" ")) {
            val word = stripParticles(token).replace(" ", "")
            if (word.isEmpty()) continue
            modes.firstOrNull { it.first == word || it.first + "로" == word || it.first + "으로" == word }
                ?.let { return it.second }
            // "걸어갈께", "버스타고", "지하철타고가자" 처럼 붙여 말한 결합형
            modeFromExpression(word)?.let { return it }
        }
        return modes.firstOrNull { compact.contains(it.first) }?.second
    }

    /** 낱말({"걸어갈께"})이 이동수단 표현으로 끝나면 그 이동수단을 돌려줍니다. */
    private fun modeFromExpression(word: String): TravelMode? =
        modeExpressions.firstOrNull { matchesModeExpression(word, it) }?.mode

    private fun matchesModeExpression(word: String, expression: ModeExpression): Boolean =
        word.endsWith(expression.text)

    /** 목적지 낱말 끝에 붙은 이동수단·동사 표현을 떼어 냅니다. ("평택대학교걸어갈께" → "평택대학교") */
    private fun stripModeExpressions(token: String): String {
        var work = token
        var guard = 0
        while (guard < 4) {
            val found = modeExpressions.firstOrNull { matchesModeExpression(work, it) } ?: break
            work = work.removeSuffix(found.text)
            guard++
        }
        return work
    }

    /** "혈압", "맥박", "워치", "링" 처럼 건강 수치를 확인하려는 발화인지 */
    private fun isHealthCheck(text: String, compact: String): Boolean {
        if (vitalPhrases.any { compact.contains(it.replace(" ", "")) }) return true
        // "링" 한 글자는 다른 낱말에 섞일 수 있어 짧은 발화일 때만 본다.
        return compact.length <= 8 && vitalShortWords.any { compact.contains(it) }
    }

    private fun extractDestination(text: String): String {
        var work = text
        // 긴 표현부터 지워야 "가는 길"이 " 길 "으로 남지 않습니다.
        for (phrase in requestPhrases.sortedByDescending { it.length }) work = work.replace(phrase, " ")

        val tokens = work.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
        val cleaned = tokens.mapNotNull { token ->
            // "부천역까지도보로"처럼 붙여 말해 한 토큰에 목적지와 표지가 섞인 경우 목적지까지만 쓴다.
            val cut = token.indexOf("까지")
            val base = if (cut > 0 && cut + 2 < token.length) token.substring(0, cut) else token
            // "평택대학교걸어갈께"처럼 목적지에 이동수단·동사를 붙여 말한 경우 떼어 낸다.
            val stripped = stripParticles(stripModeExpressions(stripParticles(base)))
            if (stripped.isBlank()) return@mapNotNull null
            if (stripped in fillerTokens) return@mapNotNull null
            if (modeTokenPattern.matches(stripped.replace(" ", ""))) return@mapNotNull null
            stripped
        }
        return cleaned.joinToString(" ").trim()
    }

    private fun extractHospitalName(text: String): String? {
        var work = text
        for (phrase in hospitalRequestPhrases) work = work.replace(phrase, " ")
        work = work.replace(Regex("\\s+"), " ").trim()
        val cleaned = work.split(" ").filter { it.isNotBlank() && it !in medFillers && it !in fillerTokens }
        return cleaned.joinToString(" ").trim().ifBlank { null }
    }

    private fun extractMedicationName(text: String): String? {
        var work = text
        for (phrase in medRequestPhrases) work = work.replace(phrase, " ")
        for (pattern in datePatterns) work = work.replace(pattern, " ")
        for (word in relativeDateWords) work = work.replace(word, " ")
        work = work.replace(daysSupplyPattern, " ")
        work = work.replace(Regex("(\\d{1,2})\\s*주"), " ")
        for (word in listOf("한 달", "한달", "보름", "일주일", "이주일", "한 주", "한주")) {
            work = work.replace(word, " ")
        }
        work = work.replace(Regex("\\s+"), " ").trim()
        val cleaned = work.split(" ").filter { it.isNotBlank() && it !in medFillers }
        return cleaned.joinToString(" ").trim().ifBlank { null }
    }

    private fun stripParticles(token: String): String {
        var result = token
        var guard = 0
        while (guard < 3) {
            val before = result
            for (particle in particles) {
                if (!result.endsWith(particle) || result.length <= particle.length) continue
                if (particle == "로" && result.length < 4) continue
                if (particle == "행" && result.length < 4) continue
                result = result.removeSuffix(particle)
                break
            }
            if (result == before) break
            guard++
        }
        return result
    }

    private fun normalize(raw: String): String =
        raw.lowercase()
            .replace(Regex("[\\p{Punct}·。、]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}

/** 받침 유무로 조사를 고릅니다. (예: 혈압약 → 이, 도보 → 가) */
fun hasFinalConsonant(word: String): Boolean {
    if (word.isEmpty()) return false
    val last = word.last()
    if (last !in '가'..'힣') return false
    return (last.code - 0xAC00) % 28 != 0
}

fun subjectParticle(word: String): String = if (hasFinalConsonant(word)) "이" else "가"

fun objectParticle(word: String): String = if (hasFinalConsonant(word)) "을" else "를"

fun topicParticle(word: String): String = if (hasFinalConsonant(word)) "은" else "는"

/** "도보로", "대중교통으로" 처럼 이동수단을 문장에 넣을 때 씁니다. */
fun spokenModeLabel(mode: TravelMode): String =
    mode.label + if (hasFinalConsonant(mode.label)) "으로" else "로"

/** TTS 가 읽기 좋은 날짜 문자열 (예: 12월 6일) */
fun spokenDate(date: LocalDate): String = "${date.monthValue}월 ${date.dayOfMonth}일"
