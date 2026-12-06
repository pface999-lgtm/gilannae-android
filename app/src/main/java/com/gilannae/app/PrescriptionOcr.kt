package com.gilannae.app

/**
 * 처방전·약 봉투 사진에서 찾은 약 한 건.
 *
 * name: 약 이름 (사전에서 찾으면 사전 이름으로 다듬습니다)
 * dailyDoses: 하루 복용 횟수 (1~3)
 * daysSupply: 며칠분인지 (몇 일치)
 * mealTiming: "식전" / "식후" / "식사 무관"
 * timeSlots: "아침" / "점심" / "저녁" / "자기전"
 * rawLine: 사진에서 이 약을 찾은 줄 (확인 화면에 함께 보여 줍니다)
 */
data class PrescriptionDrug(
    val name: String,
    val dailyDoses: Int = 1,
    val daysSupply: Int = 30,
    val mealTiming: String = Medication.MEAL_AFTER,
    val timeSlots: List<String> = defaultTimeSlotsFor(1),
    val purpose: String = "",
    val rawLine: String = "",
    /** 사전에서 이름을 다듬었는지 (확인 화면의 "들은 대로" 표시에 씁니다) */
    val correctedFrom: String = "",
    /** 식약처 조회로 채운 값인지 */
    val fromApi: Boolean = false,
    /** 사용자가 확인 화면에서 직접 고쳤는지 (고친 값은 자동 조회로 덮지 않습니다) */
    val edited: Boolean = false,
    /** 확인 화면에서 선택했는지 */
    val selected: Boolean = true
)

/**
 * "1일 3회", "하루 두 번", "아침·저녁 식후 30분", "30일분" 처럼
 * 약 봉투·처방전·식약처 용법에 적힌 복용 방법을 읽는 도우미.
 *
 * Android 에 기대지 않는 순수 Kotlin 이라 JVM 단위 테스트로 그대로 확인합니다.
 */
object DoseText {

    /** 아침 → 점심 → 저녁 → 자기전 차례 (화면·알림 순서) */
    val SLOT_ORDER = listOf(Medication.SLOT_MORNING, Medication.SLOT_LUNCH, Medication.SLOT_EVENING, Medication.SLOT_BED)

    private val koreanNumbers = mapOf(
        "한" to 1, "두" to 2, "세" to 3, "네" to 3,
        "한번" to 1, "두번" to 2, "세번" to 3
    )

    /** 띄어쓰기를 지운 비교용 글자 */
    private fun compact(raw: String): String = raw.replace(Regex("\\s+"), "")

    /**
     * 하루 복용 횟수. "1일 2~3회"처럼 범위면 적은 쪽(2)을 씁니다.
     * 못 찾으면 null.
     */
    fun dailyDoses(raw: String): Int? {
        if (raw.isBlank()) return null
        val text = compact(raw)

        // 1) 숫자로 적힌 횟수 (범위를 먼저 봅니다: 1일 2~3회 → 2)
        val patterns = listOf(
            Regex("1일([1-3])[~～\\-–]([1-3])회"),
            Regex("1일([1-3])회"),
            Regex("1일([1-3])번"),
            Regex("하루([1-3])회"),
            Regex("하루([1-3])번"),
            Regex("([1-3])회/일"),
            Regex("일([1-3])회")
        )
        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val dose = match.groupValues[1].toIntOrNull() ?: continue
            if (dose in 1..3) return dose
        }

        // 2) 한글 수로 적힌 횟수 (하루 두 번)
        for ((word, dose) in koreanNumbers) {
            if (Regex("하루$word|1일$word|매일$word").containsMatchIn(text)) return dose
        }

        // 3) "매 식후" 는 세 끼 뒤에 먹는 것으로 봅니다.
        if (Regex("매식후|매식사후|식후3회|세끼").containsMatchIn(text)) return 3

        // 4) 시간대를 모두 적어 둔 경우 (아침·점심·저녁)
        val slots = explicitSlots(text)
        if (slots.size >= 2) return slots.size.coerceAtMost(3)

        return null
    }

    /**
     * 식전 / 식후. 둘 다 없으면 null (부르는 쪽에서 기본값을 정합니다).
     * "식전"과 "식후"가 함께 나오면 먼저 나온 쪽을 씁니다.
     */
    fun mealTiming(raw: String): String? {
        if (raw.isBlank()) return null
        val text = compact(raw)
        val before = listOf("식전", "공복", "식사전", "밥먹기전", "아침공복", "식후30분전")
            .mapNotNull { word -> text.indexOf(word).takeIf { it >= 0 }?.let { it to word } }
            .minByOrNull { it.first }
        val after = listOf("식후", "식사후", "밥먹은후", "매식후", "식사직후", "식후즉시")
            .mapNotNull { word -> text.indexOf(word).takeIf { it >= 0 }?.let { it to word } }
            .minByOrNull { it.first }
        return when {
            before != null && after != null ->
                if (before.first <= after.first) Medication.MEAL_BEFORE else Medication.MEAL_AFTER
            before != null -> Medication.MEAL_BEFORE
            after != null -> Medication.MEAL_AFTER
            else -> null
        }
    }

    /**
     * 복용 시간대. 글에 적힌 시간대를 먼저 쓰고, 모자라면 하루 횟수에 맞춰 채웁니다.
     *  1회 → 아침 / 2회 → 아침·저녁 / 3회 → 아침·점심·저녁
     * "취침 전"·"자기 전" 이 있으면 자기전으로 봅니다.
     */
    fun timeSlots(raw: String, dailyDoses: Int): List<String> {
        val doses = dailyDoses.coerceIn(1, 3)
        val found = explicitSlots(compact(raw))
        if (found.isEmpty()) return defaultTimeSlotsFor(doses)

        val result = found.toMutableList()
        // 자기전 하나만 있으면 그대로 (하루 1회 잠들기 전 복용)
        if (result.size == 1 && result[0] == Medication.SLOT_BED) return result

        val fallback = defaultTimeSlotsFor(doses)
        for (slot in fallback) {
            if (result.size >= doses) break
            if (slot !in result) result.add(slot)
        }
        return SLOT_ORDER.filter { it in result }.take(doses)
    }

    /** 글에 적힌 시간대만 (채우지 않음) */
    fun explicitSlots(compactText: String): List<String> {
        val slots = mutableListOf<String>()
        if (Regex("취침전|자기전|잠자기전|잠들기전|취침시|잠들때|자려고").containsMatchIn(compactText)) {
            slots.add(Medication.SLOT_BED)
        }
        if (Regex("아침|조식|오전|아침식후|아침약").containsMatchIn(compactText)) slots.add(Medication.SLOT_MORNING)
        if (Regex("점심|중식|낮약|점심식후").containsMatchIn(compactText)) slots.add(Medication.SLOT_LUNCH)
        if (Regex("저녁|석식|밤약|저녁식후|저녁에").containsMatchIn(compactText)) slots.add(Medication.SLOT_EVENING)
        return SLOT_ORDER.filter { it in slots }
    }

    /**
     * 며칠분인지. "30일분", "30일치", "30일 어치", "30일" 을 읽습니다.
     * ("1일 3회" 의 "1일" 은 일수가 아니므로 건너뜁니다)
     */
    fun daysSupply(raw: String): Int? {
        if (raw.isBlank()) return null
        val text = compact(raw)
        val precise = listOf(
            Regex("([0-9]{1,3})일분량"),
            Regex("([0-9]{1,3})일분"),
            Regex("([0-9]{1,3})일치"),
            Regex("([0-9]{1,3})일어치"),
            Regex("([0-9]{1,3})일짜리"),
            Regex("([0-9]{1,3})일간")
        )
        for (pattern in precise) {
            val value = pattern.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
            if (value in 1..365) return value
        }
        // "30일" 처럼 숫자만 적힌 경우. 뒤에 횟수가 붙은 "1일3회" 는 제외합니다.
        val plain = Regex("([0-9]{1,3})일(?![0-9]|[1-3]회|[1-3]번)")
        for (match in plain.findAll(text)) {
            val value = match.groupValues[1].toIntOrNull() ?: continue
            if (value >= 3 && value <= 365) return value
        }
        return null
    }
}

/**
 * 처방전·약 봉투 사진에서 읽은 글자에서 약 목록을 뽑습니다.
 *
 * - 줄 단위로 약 이름 후보를 찾습니다. ("정", "캡슐", "산", "시럽", "밀리그람", "mg" 등이 붙은 낱말,
 *   또는 내장 사전에 있는 약 이름)
 * - 줄에 적힌 "1일 2회 / 아침·저녁 / 식후 30분 / 30일분" 을 함께 읽습니다.
 *   줄에 없으면 문서 전체에서 찾습니다.
 *
 * 글자를 잘못 읽었을 때를 대비해, 찾은 것이 없으면 빈 목록을 돌려주고
 * 화면에서는 인식한 원문을 그대로 보여 주며 직접 입력할 수 있게 합니다.
 */
object PrescriptionOcr {

    /** 약 이름 끝에 붙는 글자 */
    private val drugSuffixes = listOf(
        "정", "정제", "서방정", "캡슐", "연질캡슐", "경질캡슐", "시럽", "산", "과립", "액", "현탁액",
        "크림", "연고", "패치", "주", "점안액", "밀리그람", "밀리그램", "mg", "ml"
    )

    /** 약 이름이 아닌 낱말 (처방전·봉투에 늘 함께 적히는 말) */
    private val stopwords = setOf(
        "처방", "처방전", "처방의", "조제", "조제일", "복용", "복용법", "복용량", "용법", "용량",
        "약국", "병원", "의원", "의료원", "환자", "성명", "이름", "주소", "전화", "번호",
        "식전", "식후", "아침", "점심", "저녁", "자기전", "취침전", "매식후", "매식전",
        "일분", "일치", "일어치", "분량", "투여", "성인", "소아", "주의", "보관", "냉장",
        "정", "캡슐", "산", "시럽", "과립", "액", "주", "mg", "밀리그램"
    )

    /** 약 이름 앞뒤에 붙는 기호·숫자 덩어리를 떼어 낼 때 */
    private val noisePatterns = listOf(
        Regex("[0-9]{1,3}\\s*일\\s*(분|치|어치|짜리|분량|간)"),
        Regex("1\\s*일\\s*[1-3]\\s*(회|번)"),
        Regex("하루\\s*[1-3]\\s*(회|번)"),
        Regex("[0-9]+\\s*(mg|밀리그람|밀리그램|g|ml|mL|정|캡슐|T|tab)", RegexOption.IGNORE_CASE)
    )

    /**
     * 사진에서 읽은 글자 전체 → 약 목록.
     * 같은 약이 여러 번 나오면 한 번만 남깁니다.
     */
    fun parse(text: String, today: java.time.LocalDate = java.time.LocalDate.now()): List<PrescriptionDrug> {
        if (text.isBlank()) return emptyList()
        val documentDoses = DoseText.dailyDoses(text)
        val documentDays = DoseText.daysSupply(text)
        val documentMeal = DoseText.mealTiming(text)

        val found = LinkedHashMap<String, PrescriptionDrug>()
        for (line in text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }) {
            val names = namesIn(line)
            if (names.isEmpty()) continue

            val doses = DoseText.dailyDoses(line) ?: documentDoses ?: 3
            val days = DoseText.daysSupply(line) ?: documentDays ?: 30
            val meal = DoseText.mealTiming(line) ?: documentMeal ?: Medication.MEAL_AFTER
            val slots = DoseText.timeSlots(line, doses)

            for (raw in names) {
                val match = MedicationDictionary.lookup(raw)
                val name = match?.drug?.name ?: raw
                val key = MedicationDictionary.normalize(name).ifBlank { name }
                if (found.containsKey(key)) continue
                found[key] = PrescriptionDrug(
                    name = name,
                    dailyDoses = doses.coerceIn(1, 3),
                    daysSupply = days.coerceIn(1, 365),
                    mealTiming = meal,
                    timeSlots = slots,
                    purpose = match?.drug?.purpose.orEmpty(),
                    rawLine = line,
                    correctedFrom = if (match != null && match.drug.name != raw) raw else ""
                )
            }
        }
        return found.values.toList()
    }

    /** 한 줄에서 약 이름 후보를 뽑습니다. (최대 4개) */
    fun namesIn(line: String): List<String> {
        var work = line
        for (pattern in noisePatterns) work = work.replace(pattern, " ")

        val tokens = work
            .split(Regex("[\\s,、·/|;:()\\[\\]{}<>\"'*~]+"))
            .map { it.trim().trim('.', '-', '+', '_') }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<String>()
        for (token in tokens) {
            val name = cleanName(token) ?: continue
            if (result.any { MedicationDictionary.normalize(it) == MedicationDictionary.normalize(name) }) continue
            result.add(name)
            if (result.size >= 4) break
        }
        return result
    }

    /** 약 이름으로 볼 수 있는 낱말이면 다듬어서, 아니면 null */
    private fun cleanName(token: String): String? {
        var name = token
        // 앞에 붙은 번호·기호 (1. ① - )
        name = name.replace(Regex("^[0-9]{1,2}[.)]"), "").trim()
        name = name.trim('-', '·', '.', '①', '②', '③', '④', '⑤')
        if (name.length < 2) return null
        if (name.all { it.isDigit() }) return null

        val compact = name.replace(Regex("\\s+"), "")
        if (compact in stopwords) return null
        if (compact.length < 2) return null
        // 한글·영문·숫자만 남은 낱말인지 (기호가 섞이면 약 이름이 아닐 가능성이 큽니다)
        if (!compact.all { it in '가'..'힣' || it.isLetterOrDigit() }) return null

        // 숫자·단위만 남는 낱말은 약 이름이 아닙니다. ("50밀리그램", "1정")
        val base = compact
            .replace(Regex("[0-9.]"), "")
            .removeSuffix("밀리그램")
            .removeSuffix("밀리그람")
            .removeSuffix("mg")
            .removeSuffix("ml")
        if (base.length < 2) return null
        if (base in stopwords) return null

        // 사전에 있는 약 이름은 그대로 인정합니다. ("혈압약" 처럼 접미사가 없어도)
        if (MedicationDictionary.lookup(compact) != null) return compact

        // 접미사(정·캡슐·산·시럽·mg…)로 끝나야 약 이름으로 봅니다.
        val lower = compact.lowercase()
        val hasSuffix = drugSuffixes.any { lower.endsWith(it) } ||
            Regex("[0-9]+(mg|밀리그람|밀리그램)$").containsMatchIn(lower)
        if (!hasSuffix) return null
        return compact
    }
}

/** 하루 복용 횟수에 맞춘 기본 시간대 */
fun defaultTimeSlotsFor(dailyDoses: Int): List<String> = when (dailyDoses.coerceIn(1, 3)) {
    1 -> listOf(Medication.SLOT_MORNING)
    2 -> listOf(Medication.SLOT_MORNING, Medication.SLOT_EVENING)
    else -> listOf(Medication.SLOT_MORNING, Medication.SLOT_LUNCH, Medication.SLOT_EVENING)
}
