package com.gilannae.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "택시 불러줘" · "평택대학교 택시 타고 갈래" 처럼 택시를 부르는 말을 알아듣는지 점검. (v0.8.0)
 * 기존 길찾기·메뉴 발화가 그대로 동작하는지도 함께 봅니다.
 */
class TaxiVoiceCommandTest {

    private fun taxi(raw: String): VoiceCommand.CallTaxi? =
        VoiceCommandParser.parse(raw) as? VoiceCommand.CallTaxi

    @Test
    fun `택시 불러줘는 목적지 없이 알아듣는다`() {
        assertEquals(VoiceCommand.CallTaxi(null), VoiceCommandParser.parse("택시 불러줘"))
    }

    @Test
    fun `택시 한 마디만 해도 알아듣는다`() {
        assertEquals(VoiceCommand.CallTaxi(null), VoiceCommandParser.parse("택시"))
    }

    @Test
    fun `목적지를 붙여 말하면 목적지까지 알아듣는다`() {
        assertEquals(
            VoiceCommand.CallTaxi("평택대학교"),
            VoiceCommandParser.parse("평택대학교 택시 타고 갈래")
        )
    }

    @Test
    fun `까지 붙인 목적지도 알아듣는다`() {
        assertEquals(
            VoiceCommand.CallTaxi("부천역"),
            VoiceCommandParser.parse("부천역까지 택시 불러줘")
        )
    }

    @Test
    fun `콜택시 발화도 알아듣는다`() {
        assertEquals(VoiceCommand.CallTaxi(null), VoiceCommandParser.parse("콜택시 좀 불러줘"))
    }

    @Test
    fun `병원까지 택시도 목적지를 살린다`() {
        assertEquals(VoiceCommand.CallTaxi("병원"), VoiceCommandParser.parse("병원까지 택시"))
    }

    @Test
    fun `택시가 아닌 길찾기는 그대로 길찾기다`() {
        assertEquals(
            VoiceCommand.FindRoute("부천역", TravelMode.BUS),
            VoiceCommandParser.parse("부천역까지 버스로 안내해줘")
        )
        assertEquals(
            VoiceCommand.FindRoute("평택대학교", TravelMode.WALK),
            VoiceCommandParser.parse("평택대학교 걸어갈께")
        )
    }

    @Test
    fun `택시 발화 판별`() {
        assertTrue(VoiceCommandParser.isTaxiRequest("택시 불러줘"))
        assertTrue(VoiceCommandParser.isTaxiRequest("카카오 T로 택시"))
        assertTrue(!VoiceCommandParser.isTaxiRequest("부천역까지 도보로"))
    }
}
