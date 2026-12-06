package com.gilannae.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 국가건강검진 대상 판정 점검.
 * 짝수년생은 짝수 해, 홀수년생은 홀수 해에 2년마다 검진을 받습니다.
 */
class CheckupRulesTest {

    private val today = LocalDate.of(2026, 12, 7)

    @Test
    fun `1980년생은 2026년 짝수 해 검진 대상이다`() {
        assertTrue(CheckupRules.isEligible(1980, today))
    }

    @Test
    fun `1981년생은 2026년 검진 대상이 아니다`() {
        assertFalse(CheckupRules.isEligible(1981, today))
    }

    @Test
    fun `만 20세가 안 되면 출생연도가 맞아도 대상이 아니다`() {
        // 2008년생은 2026년에 만 18세 (짝수/짝수지만 나이 미달)
        assertFalse(CheckupRules.isEligible(2008, today))
        // 2006년생은 만 20세
        assertTrue(CheckupRules.isEligible(2006, today))
    }

    @Test
    fun `검진 마감일은 12월 31일이고 남은 날을 센다`() {
        assertEquals(LocalDate.of(2026, 12, 31), CheckupRules.deadline(today))
        assertEquals(24L, CheckupRules.daysLeft(today))
    }

    @Test
    fun `짝수 해에는 홀수년생이 대상이 된다`() {
        val nextYear = LocalDate.of(2027, 3, 2)
        assertTrue(CheckupRules.isEligible(1981, nextYear))
        assertFalse(CheckupRules.isEligible(1980, nextYear))
    }
}
