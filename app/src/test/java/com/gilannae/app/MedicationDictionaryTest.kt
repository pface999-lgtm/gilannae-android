package com.gilannae.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 약 이름 발음 보정 점검.
 * 음성인식이 약 이름을 엉뚱하게 받아 적어도 사전에서 제대로 찾아내는지 확인합니다.
 */
class MedicationDictionaryTest {

    @Test
    fun `신발스테롤 이라고 알아들어도 심바스테롤을 찾는다`() {
        val match = MedicationDictionary.lookup("신발스테롤")
        assertNotNull("발음이 비슷한 약을 찾아야 합니다", match)
        assertEquals("심바스테롤", match!!.drug.name)
        assertEquals("고지혈증·콜레스테롤 관리", match.drug.purpose)
        assertTrue("오인식으로 보정했음을 알려야 합니다", match.corrected)
        assertTrue("유사도가 기준(0.62) 이상이어야 합니다: ${match.score}", match.score >= MedicationDictionary.MATCH_THRESHOLD)
    }

    @Test
    fun `발음이 비슷한 다른 약보다 심바스테롤이 더 가깝다`() {
        val toSimvastatin = MedicationDictionary.similarity("신발스테롤", "심바스타틴")
        val toSimvastarol = MedicationDictionary.similarity("신발스테롤", "심바스테롤")
        assertTrue(
            "심바스테롤($toSimvastarol) 이 심바스타틴($toSimvastatin) 보다 가까워야 합니다",
            toSimvastarol > toSimvastatin
        )
    }

    @Test
    fun `제대로 말하면 그대로 찾고 보정 표시를 하지 않는다`() {
        val match = MedicationDictionary.lookup("심바스테롤")
        assertNotNull(match)
        assertEquals("심바스테롤", match!!.drug.name)
        assertEquals(1.0, match.score, 0.0001)
        assertTrue("그대로 알아들은 경우 보정 표시를 하지 않습니다", !match.corrected)
    }

    @Test
    fun `받침 하나가 달라도 찾는다`() {
        val match = MedicationDictionary.lookup("아모잘단")
        assertNotNull(match)
        assertEquals("아모잘탄", match!!.drug.name)
        assertEquals("고혈압 관리", match.drug.purpose)
    }

    @Test
    fun `요청한 주요 약들이 사전에 있다`() {
        val required = listOf(
            "심바스테롤", "심바스타틴", "아모잘탄", "노바스크", "트윈스타", "로수바스타틴",
            "크레스토", "리피토", "메트포르민", "글루코파지", "자누비아", "아스피린",
            "타이레놀", "혈압약", "당뇨약", "고지혈증약", "위장약", "골다공증약"
        )
        val names = MedicationDictionary.drugs.map { it.name }
        required.forEach { name ->
            assertTrue("사전에 '$name' 이(가) 있어야 합니다", names.contains(name))
        }
        assertTrue("사전은 30종 이상이어야 합니다: ${names.size}", names.size >= 30)
    }

    @Test
    fun `제품 이름이 붙어 있어도 사전 이름으로 찾는다`() {
        val match = MedicationDictionary.lookup("타이레놀정500mg")
        assertNotNull(match)
        assertEquals("타이레놀", match!!.drug.name)
        assertEquals("해열·통증 완화", match.drug.purpose)
    }

    @Test
    fun `일반 이름도 알아듣는다`() {
        assertEquals("혈압약", MedicationDictionary.lookup("혈압약")?.drug?.name)
        assertEquals("혈압약", MedicationDictionary.lookup("고혈압약")?.drug?.name)
        assertEquals("당뇨약", MedicationDictionary.lookup("혈당약")?.drug?.name)
        assertEquals("고지혈증약", MedicationDictionary.lookup("콜레스테롤약")?.drug?.name)
    }

    @Test
    fun `사전에 없는 이름은 억지로 맞추지 않는다`() {
        assertNull(MedicationDictionary.lookup("우주별사탕"))
        assertNull(MedicationDictionary.lookup("가"))
    }

    @Test
    fun `한글을 자모로 푼다`() {
        assertEquals("ㅅㅣㅁ", MedicationDictionary.toJamo("심"))
        assertEquals("ㅂㅏㄹ", MedicationDictionary.toJamo("발"))
    }
}
