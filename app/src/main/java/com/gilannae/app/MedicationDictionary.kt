package com.gilannae.app

/**
 * 약 한 건의 정보.
 * name: 사전에 적힌 표준 이름 (예: 심바스테롤)
 * purpose: 무엇 때문에 먹는 약인지 (예: 고지혈증·콜레스테롤 관리)
 * aliases: 같은 약을 부르는 다른 이름·제품명
 */
data class DrugInfo(
    val name: String,
    val purpose: String,
    val aliases: List<String> = emptyList(),
    val category: String = "기타",
    /**
     * v0.8.0: 흔히 처방되는 복용 방법 힌트.
     * 확실한 약만 적어 두고, 나머지는 식약처 안내에서 받아 채웁니다. (없으면 null)
     */
    val dailyDoses: Int? = null,
    val mealTiming: String? = null,
    val timeSlots: List<String> = emptyList()
)

/**
 * 발음 보정 결과.
 * heard: 사용자가 말한(또는 입력한) 그대로
 * corrected: 사전 이름과 달랐는지 (true 이면 "혹시 OO라고 하셨나요?" 하고 확인을 권합니다)
 */
data class DrugMatch(
    val drug: DrugInfo,
    val score: Double,
    val heard: String,
    val corrected: Boolean
)

/**
 * 어르신이 자주 드시는 약 이름 사전 + 음성인식 오인식 보정.
 *
 * 음성인식(STT)은 낯선 약 이름을 엉뚱하게 받아 적기 쉽습니다.
 *   "심바스테롤" → "신발스테롤", "아모잘탄" → "아모잘단"
 * 그래서 글자 그대로 비교하지 않고, 한글을 자모(ㅅㅣㅁㅂㅏ…)로 풀어서
 * 글자 편집거리와 두 글자 묶음 유사도를 함께 봅니다. (자모 단위라 받침이 하나 달라도 잘 찾습니다.)
 *
 * Android 에 기대지 않는 순수 Kotlin 이라 JVM 단위 테스트로 그대로 확인할 수 있습니다.
 */
object MedicationDictionary {

    /** 어르신이 자주 드시는 약 40여 종. (요청 목록 + 흔한 고혈압·당뇨·고지혈증 약) */
    val drugs: List<DrugInfo> = listOf(
        // ---------------- 고혈압
        DrugInfo("아모잘탄", "고혈압 관리", listOf("아모잘탄정", "아모잘탄플러스"), "고혈압약"),
        DrugInfo("노바스크", "고혈압·협심증 관리", listOf("노바스크정"), "고혈압약"),
        DrugInfo("트윈스타", "고혈압 관리", listOf("트윈스타정"), "고혈압약"),
        DrugInfo("코자", "고혈압 관리", listOf("코자정"), "고혈압약"),
        DrugInfo("디오반", "고혈압 관리", listOf("디오반정"), "고혈압약"),
        DrugInfo("올메텍", "고혈압 관리", listOf("올메텍정"), "고혈압약"),
        DrugInfo("아타칸", "고혈압 관리", listOf("아타칸정"), "고혈압약"),
        DrugInfo("미카디스", "고혈압 관리", listOf("미카디스정"), "고혈압약"),
        DrugInfo("엑스포지", "고혈압 관리", listOf("엑스포지정"), "고혈압약"),
        DrugInfo("혈압약", "고혈압 관리", emptyList(), "고혈압약"),

        // ---------------- 고지혈증·콜레스테롤
        DrugInfo(
            "심바스테롤", "고지혈증·콜레스테롤 관리", listOf("심바스테롤정"), "고지혈증약",
            1, Medication.MEAL_AFTER, listOf(Medication.SLOT_EVENING)
        ),
        DrugInfo(
            "심바스타틴", "고지혈증·콜레스테롤 관리", listOf("심바스타틴정", "조코", "조코정"), "고지혈증약",
            1, Medication.MEAL_AFTER, listOf(Medication.SLOT_EVENING)
        ),
        DrugInfo("로수바스타틴", "고지혈증·콜레스테롤 관리", listOf("로수바스타틴정"), "고지혈증약"),
        DrugInfo("크레스토", "고지혈증·콜레스테롤 관리", listOf("크레스토정"), "고지혈증약"),
        DrugInfo("리피토", "고지혈증·콜레스테롤 관리", listOf("리피토정"), "고지혈증약"),
        DrugInfo("아토르바스타틴", "고지혈증·콜레스테롤 관리", listOf("아토르바스타틴정"), "고지혈증약"),
        DrugInfo("리바로", "고지혈증·콜레스테롤 관리", listOf("리바로정", "피타바스타틴"), "고지혈증약"),
        DrugInfo("고지혈증약", "고지혈증·콜레스테롤 관리", listOf("콜레스테롤약"), "고지혈증약"),
        DrugInfo("오메가3", "혈중 지질 관리", listOf("오메가쓰리"), "건강기능식품"),

        // ---------------- 당뇨
        DrugInfo("메트포르민", "당뇨·혈당 관리", listOf("메트포르민정"), "당뇨약"),
        DrugInfo("글루코파지", "당뇨·혈당 관리", listOf("글루코파지정"), "당뇨약"),
        DrugInfo("자누비아", "당뇨·혈당 관리", listOf("자누비아정", "시타글립틴"), "당뇨약"),
        DrugInfo("아마릴", "당뇨·혈당 관리", listOf("아마릴정", "글리메피리드"), "당뇨약"),
        DrugInfo("다이아미크론", "당뇨·혈당 관리", listOf("다이아미크론정"), "당뇨약"),
        DrugInfo("당뇨약", "당뇨·혈당 관리", listOf("혈당약"), "당뇨약"),

        // ---------------- 심장·혈전
        DrugInfo("아스피린", "혈전 예방·심혈관 보호", listOf("아스피린정", "아스피린프로텍트"), "심혈관약"),
        DrugInfo("플라빅스", "혈전 예방", listOf("플라빅스정", "클로피도그렐"), "심혈관약"),
        DrugInfo("심장약", "심장·혈압 관리", emptyList(), "심혈관약"),
        DrugInfo("이뇨제", "부종·혈압 관리", listOf("라식스"), "심혈관약"),

        // ---------------- 진통·해열
        DrugInfo("타이레놀", "해열·통증 완화", listOf("타이레놀정", "아세트아미노펜"), "진통제"),
        DrugInfo("이부프로펜", "통증·염증 완화", listOf("부루펜"), "진통제"),
        DrugInfo("파스", "근육·관절 통증 완화", emptyList(), "외용제"),

        // ---------------- 위장
        DrugInfo("위장약", "속쓰림·위장 보호", listOf("속쓰림약"), "위장약"),
        DrugInfo("넥시움", "속쓰림·위산 과다 관리", listOf("넥시움정", "에소메프라졸"), "위장약"),
        DrugInfo("판토록", "속쓰림·위산 과다 관리", listOf("판토록정", "판토프라졸"), "위장약"),
        DrugInfo("소화제", "소화 불량 관리", emptyList(), "위장약"),
        DrugInfo("변비약", "변비 관리", listOf("듀파락"), "위장약"),

        // ---------------- 뼈·관절
        DrugInfo("골다공증약", "뼈 건강·골다공증 관리", listOf("뼈약"), "골다공증약"),
        DrugInfo("포사맥스", "골다공증 관리", listOf("포사맥스정", "알렌드로네이트"), "골다공증약"),
        DrugInfo("칼슘제", "뼈 건강·칼슘 보충", listOf("칼슘약"), "영양제"),
        DrugInfo("비타민D", "뼈 건강·비타민 보충", listOf("비타민디"), "영양제"),
        DrugInfo("관절약", "관절·통증 관리", emptyList(), "관절약"),
        DrugInfo("통풍약", "요산·통풍 관리", emptyList(), "통풍약"),

        // ---------------- 그 밖에 자주 드시는 약
        DrugInfo("씬지로이드", "갑상선 기능 관리", listOf("씬지로이드정"), "갑상선약"),
        DrugInfo("갑상선약", "갑상선 기능 관리", emptyList(), "갑상선약"),
        DrugInfo("전립선약", "전립선 관리", emptyList(), "전립선약"),
        DrugInfo("수면제", "잠·불면 관리", emptyList(), "수면제"),
        DrugInfo("우울증약", "기분·우울 관리", emptyList(), "우울증약"),
        DrugInfo("항생제", "염증·감염 치료", emptyList(), "항생제"),
        DrugInfo("안약", "눈 건강", emptyList(), "안약")
    )

    /** 이 점수보다 비슷해야 "같은 약일 수 있어요" 로 제안합니다. */
    const val MATCH_THRESHOLD = 0.62

    private val choseong = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
    private val jungseong = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"
    private val jongseong = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"

    /** 한글을 자모로 풉니다. (심 → ㅅㅣㅁ) 한글이 아닌 글자·숫자는 비교에서 뺍니다. */
    fun toJamo(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            when {
                ch in '가'..'힣' -> {
                    val code = ch.code - 0xAC00
                    out.append(choseong[code / 588])
                    out.append(jungseong[(code % 588) / 28])
                    val jong = code % 28
                    if (jong != 0) out.append(jongseong[jong])
                }
                ch in 'a'..'z' -> out.append(ch)
                ch in 'A'..'Z' -> out.append(ch.lowercaseChar())
            }
        }
        return out.toString()
    }

    /** 공백·문장부호·숫자를 지운 비교용 문자열 */
    fun normalize(raw: String): String = raw.filter { it in '가'..'힣' || it.isLetter() && it.code < 128 }

    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val swap = prev
            prev = cur
            cur = swap
        }
        return prev[b.length]
    }

    /** 자모 두 글자 묶음이 얼마나 겹치는지 (0~1) */
    private fun diceCoefficient(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return 0.0
        val pairs = mutableMapOf<String, Int>()
        for (i in 0 until a.length - 1) {
            val pair = a.substring(i, i + 2)
            pairs[pair] = (pairs[pair] ?: 0) + 1
        }
        var hit = 0
        for (i in 0 until b.length - 1) {
            val pair = b.substring(i, i + 2)
            val count = pairs[pair] ?: 0
            if (count > 0) {
                hit++
                pairs[pair] = count - 1
            }
        }
        return 2.0 * hit / ((a.length - 1) + (b.length - 1))
    }

    /** 두 이름이 얼마나 비슷한지 (0~1). 자모 편집거리와 두 글자 묶음 유사도 중 큰 값. */
    fun similarity(a: String, b: String): Double {
        val x = toJamo(normalize(a))
        val y = toJamo(normalize(b))
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val editDistance = 1.0 - levenshtein(x, y).toDouble() / maxOf(x.length, y.length)
        val dice = diceCoefficient(x, y)
        val prefix = if (x.startsWith(y) || y.startsWith(x)) 0.85 else 0.0
        return maxOf(editDistance, dice, prefix)
    }

    /**
     * 말한(또는 입력한) 약 이름으로 사전을 찾습니다.
     * 1) 이름·다른 이름이 똑같으면 그대로
     * 2) 이름이 발화 안에 들어 있으면 ("아모잘탄정500" → 아모잘탄)
     * 3) 자모 유사도가 가장 높은 약이 기준(0.62)을 넘으면 발음 보정 제안
     * 못 찾으면 null (직접 입력한 이름을 그대로 씁니다).
     */
    fun lookup(raw: String): DrugMatch? {
        val heard = raw.trim()
        val compact = normalize(heard)
        if (compact.length < 2) return null

        // 1) 똑같은 이름
        for (drug in drugs) {
            val sameName = normalize(drug.name) == compact
            val sameAlias = drug.aliases.any { normalize(it) == compact }
            if (sameName || sameAlias) {
                return DrugMatch(drug, 1.0, heard, corrected = !sameName)
            }
        }

        // 2) 발화 안에 사전 이름이 들어 있는 경우 (긴 이름을 먼저)
        val contained = drugs
            .mapNotNull { drug ->
                val names = listOf(drug.name) + drug.aliases
                val longest = names
                    .map { normalize(it) }
                    .filter { it.length >= 2 && compact.contains(it) }
                    .maxByOrNull { it.length }
                if (longest == null) null else drug to longest
            }
            .maxByOrNull { it.second.length }
        if (contained != null) {
            return DrugMatch(contained.first, 0.92, heard, corrected = true)
        }

        // 3) 발음이 비슷한 약 찾기 (음성인식 오인식 보정)
        var best: DrugInfo? = null
        var bestScore = 0.0
        for (drug in drugs) {
            for (name in listOf(drug.name) + drug.aliases) {
                val score = similarity(compact, name)
                if (score > bestScore) {
                    bestScore = score
                    best = drug
                }
            }
        }
        val found = best ?: return null
        if (bestScore < MATCH_THRESHOLD) return null
        return DrugMatch(found, bestScore, heard, corrected = true)
    }

    /** 화면에서 골라 넣을 수 있는 후보 (이름 일부로 찾기) */
    fun suggestions(query: String, limit: Int = 6): List<DrugInfo> {
        val compact = normalize(query)
        if (compact.isEmpty()) return emptyList()
        return drugs
            .map { drug -> drug to similarity(compact, drug.name) }
            .filter { it.second >= 0.5 || normalize(it.first.name).contains(compact) }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /** 이름으로 사전 항목 하나 (없으면 null) */
    fun find(raw: String): DrugInfo? = lookup(raw)?.drug
}
