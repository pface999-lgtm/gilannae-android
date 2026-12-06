package com.gilannae.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 처방전·약 봉투 사진에서 읽은 글자를 약 목록으로 바꾸는 점검. (v0.8.0)
 *
 * 사진 인식(ML Kit)은 기기에서만 돌기 때문에 JVM 테스트에서는 확인할 수 없고,
 * 인식된 **글자**를 받아 약 이름·하루 횟수·식전식후·시간대·며칠치를 뽑는 부분을 확인합니다.
 */
class PrescriptionOcrTest {

    // ------------------------------------------------------------ 하루 복용 횟수

    @Test
    fun `1일 3회를 읽는다`() {
        assertEquals(3, DoseText.dailyDoses("1일 3회 식후 30분"))
    }

    @Test
    fun `붙여 쓴 1일2회도 읽는다`() {
        assertEquals(2, DoseText.dailyDoses("1일2회 아침·저녁"))
    }

    @Test
    fun `하루 두 번 같은 말도 읽는다`() {
        assertEquals(2, DoseText.dailyDoses("하루 두 번 드세요"))
    }

    @Test
    fun `1일 2~3회는 적은 쪽인 2회로 본다`() {
        assertEquals(2, DoseText.dailyDoses("증상에 따라 1일 2~3회 복용"))
    }

    @Test
    fun `매 식후는 세 번으로 본다`() {
        assertEquals(3, DoseText.dailyDoses("매 식후 복용"))
    }

    @Test
    fun `횟수가 없으면 null 이다`() {
        assertNull(DoseText.dailyDoses("의사의 지시에 따라 복용하세요"))
    }

    // ---------------------------------------------------------------- 식전·식후

    @Test
    fun `식후를 찾는다`() {
        assertEquals(Medication.MEAL_AFTER, DoseText.mealTiming("1일 3회 식후 30분"))
    }

    @Test
    fun `공복은 식전으로 본다`() {
        assertEquals(Medication.MEAL_BEFORE, DoseText.mealTiming("아침 공복에 복용"))
    }

    @Test
    fun `식전식후가 없으면 null 이다`() {
        assertNull(DoseText.mealTiming("1일 1회 저녁에 투여"))
    }

    // ------------------------------------------------------------- 아침·점심·저녁

    @Test
    fun `아침과 저녁을 찾는다`() {
        assertEquals(
            listOf(Medication.SLOT_MORNING, Medication.SLOT_EVENING),
            DoseText.timeSlots("1일 2회 아침·저녁 식후", 2)
        )
    }

    @Test
    fun `취침 전은 자기전으로 본다`() {
        assertEquals(
            listOf(Medication.SLOT_BED),
            DoseText.timeSlots("취침 전 1일 1회", 1)
        )
    }

    @Test
    fun `스타틴처럼 저녁에 먹는 약은 저녁으로 본다`() {
        assertEquals(
            listOf(Medication.SLOT_EVENING),
            DoseText.timeSlots("이 약 20 mg을 1일 1회 저녁에 투여", 1)
        )
    }

    @Test
    fun `시간대가 없으면 하루 횟수에 맞춰 채운다 - 하루 3번`() {
        assertEquals(
            listOf(Medication.SLOT_MORNING, Medication.SLOT_LUNCH, Medication.SLOT_EVENING),
            DoseText.timeSlots("1일 3회 식후", 3)
        )
    }

    @Test
    fun `시간대가 없으면 하루 횟수에 맞춰 채운다 - 하루 2번`() {
        assertEquals(
            listOf(Medication.SLOT_MORNING, Medication.SLOT_EVENING),
            DoseText.timeSlots("1일 2회", 2)
        )
    }

    @Test
    fun `저녁만 적혔고 하루 2번이면 아침을 채워 넣는다`() {
        assertEquals(
            listOf(Medication.SLOT_MORNING, Medication.SLOT_EVENING),
            DoseText.timeSlots("1일 2회 저녁 식후", 2)
        )
    }

    // --------------------------------------------------------------- 며칠치

    @Test
    fun `30일분을 읽는다`() {
        assertEquals(30, DoseText.daysSupply("1일 3회 식후 30일분"))
    }

    @Test
    fun `14일치를 읽는다`() {
        assertEquals(14, DoseText.daysSupply("14일치 처방"))
    }

    @Test
    fun `1일 3회의 1일은 며칠치가 아니다`() {
        assertNull(DoseText.daysSupply("1일 3회 식후 복용"))
    }

    // -------------------------------------------------- 처방전 글자 전체 나누기

    private val prescriptionText = """
        처방전
        아모잘탄정5/50밀리그램  1일 1회 아침 식후 30일분
        심바스테롤정20밀리그램  1일 1회 저녁 식후 30일분
        복용법: 매 식후 30분
    """.trimIndent()

    @Test
    fun `사진 글자에서 약 두 건을 찾는다`() {
        val found = PrescriptionOcr.parse(prescriptionText)
        assertEquals(2, found.size)
        assertEquals(listOf("아모잘탄", "심바스테롤"), found.map { it.name })
    }

    @Test
    fun `약마다 그 줄에 적힌 시간대를 따른다`() {
        val found = PrescriptionOcr.parse(prescriptionText).associateBy { it.name }
        assertEquals(listOf(Medication.SLOT_MORNING), found.getValue("아모잘탄").timeSlots)
        assertEquals(listOf(Medication.SLOT_EVENING), found.getValue("심바스테롤").timeSlots)
    }

    @Test
    fun `며칠치와 식후를 함께 읽는다`() {
        val found = PrescriptionOcr.parse(prescriptionText).first()
        assertEquals(30, found.daysSupply)
        assertEquals(Medication.MEAL_AFTER, found.mealTiming)
        assertEquals(1, found.dailyDoses)
    }

    @Test
    fun `사전에 있는 약은 효능까지 채운다`() {
        val found = PrescriptionOcr.parse(prescriptionText).associateBy { it.name }
        assertTrue(found.getValue("심바스테롤").purpose.contains("고지혈증"))
    }

    @Test
    fun `약 이름이 없으면 빈 목록이다`() {
        assertTrue(PrescriptionOcr.parse("처방전\n복용법 안내\n병원 전화번호").isEmpty())
    }

    @Test
    fun `숫자와 단위만 있는 낱말은 약 이름이 아니다`() {
        assertTrue(PrescriptionOcr.namesIn("50밀리그램 1정 30일분").isEmpty())
    }
}
