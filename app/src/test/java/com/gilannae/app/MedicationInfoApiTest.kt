package com.gilannae.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 식약처 전문의약품(처방약) 허가정보 파싱 점검.
 *
 * 실제 응답에서 온 XML(CDATA) 모양 그대로 넣어,
 * 효능 요약·하루 복용 횟수·업체/전문 구분·자동완성 후보가 제대로 나오는지 확인합니다.
 */
class MedicationInfoApiTest {

    // ---------------------------------------------------------------- 도우미

    private fun item(
        name: String,
        company: String,
        otc: String,
        ee: String,
        ud: String
    ): JSONObject = JSONObject()
        .put("ITEM_NAME", name)
        .put("ENTP_NAME", company)
        .put("ETC_OTC_CODE", otc)
        .put("EE_DOC_DATA", ee)
        .put("UD_DOC_DATA", ud)

    private fun body(vararg items: JSONObject): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return JSONObject()
            .put("header", JSONObject().put("resultCode", "00").put("resultMsg", "NORMAL SERVICE."))
            .put(
                "body",
                JSONObject().put("pageNo", 1).put("totalCount", items.size).put("items", array)
            )
            .toString()
    }

    // 실제 심바스테롤정 응답과 같은 모양의 효능 문서
    private val simvastatinEffect = """
        <DOC title="효능효과" type="EE">
          <SECTION title="">
            <ARTICLE title="1. 다음의 심장혈관 질환에 대한 위험성감소">
              <PARAGRAPH tagName="p" textIndent="" marginLeft=""><![CDATA[관상동맥 심장 질환, 당뇨, 말초혈관질환 병력으로 인해 관상동맥 사고의 위험성이 높은 성인 환자]]></PARAGRAPH>
            </ARTICLE>
            <ARTICLE title="2. 고지혈증">
              <PARAGRAPH tagName="p"><![CDATA[원발성 고콜레스테롤혈증 환자의 상승된 총 콜레스테롤을 감소시킵니다.]]></PARAGRAPH>
            </ARTICLE>
          </SECTION>
        </DOC>
    """.trimIndent()

    private val simvastatinUsage = """
        <DOC title="용법용량" type="UD">
          <SECTION title="">
            <ARTICLE title="">
              <PARAGRAPH><![CDATA[일반적인 초회 개시용량으로 이 약 20 mg을 1일 1회 저녁에 투여하는 것이 권장된다.]]></PARAGRAPH>
            </ARTICLE>
          </SECTION>
        </DOC>
    """.trimIndent()

    // ---------------------------------------------------------------- 효능 요약

    @Test
    fun `전문의약품 허가정보에서 효능 요약과 업체 전문 구분을 뽑는다`() {
        val json = body(
            item(
                "심바스테롤정20밀리그람(심바스타틴)",
                "대우제약(주)",
                "전문의약품",
                simvastatinEffect,
                simvastatinUsage
            )
        )

        val result = MedicationInfoApi.parsePrescription("심바스테롤", json)
        val drug = result.drug
        assertNotNull("전문의약품 허가정보에서 약을 찾아야 합니다", drug)
        assertEquals("심바스테롤정20밀리그람(심바스타틴)", drug!!.name)
        assertEquals("대우제약(주)", drug.company)
        assertEquals("전문의약품", drug.otcType)
        assertTrue("효능 요약에 고지혈증이 들어가야 합니다: ${drug.purpose}", drug.purpose.contains("고지혈증"))
        assertEquals("1일 1회를 찾아야 합니다", 1, drug.dailyDoses)
        assertEquals("식약처 전문의약품 허가정보", drug.source)
    }

    @Test
    fun `효능 요약에는 XML 태그와 CDATA 가 남지 않는다`() {
        val summary = MedicationInfoApi.summaryFromEffectDoc(simvastatinEffect)
        assertTrue(summary.isNotBlank())
        assertTrue("태그가 남으면 안 됩니다: $summary", !summary.contains("<") && !summary.contains("CDATA"))
        assertTrue("두 줄을 넘지 않게 짧아야 합니다: ${summary.length}", summary.length <= 70)
    }

    @Test
    fun `소제목 번호를 떼고 읽기 좋게 요약한다`() {
        val xml = """
            <DOC><ARTICLE title="1. 통풍"><PARAGRAPH><![CDATA[요산 수치를 낮춥니다.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertEquals("통풍", MedicationInfoApi.summaryFromEffectDoc(xml))
    }

    @Test
    fun `본문에 병 이름이 없으면 소제목을 그대로 쓴다`() {
        val xml = """
            <DOC><ARTICLE title="1. 특정 질환의 치료"><PARAGRAPH><![CDATA[자세한 내용은 첨부 문서를 보세요.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertEquals("특정 질환의 치료", MedicationInfoApi.summaryFromEffectDoc(xml))
    }

    // ---------------------------------------------------------- 하루 복용 횟수

    @Test
    fun `용법에서 1일 2회를 찾는다`() {
        val xml = """
            <DOC><ARTICLE title=""><PARAGRAPH><![CDATA[이 약은 1일 2회 아침·저녁에 복용합니다.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertEquals(2, MedicationInfoApi.dailyDosesFromUsageDoc(xml))
    }

    @Test
    fun `용법에서 1일 3회를 찾는다`() {
        val xml = """
            <DOC><ARTICLE title=""><PARAGRAPH><![CDATA[식후 30분에 1일 3회 투여한다.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertEquals(3, MedicationInfoApi.dailyDosesFromUsageDoc(xml))
    }

    @Test
    fun `1일 2~3회처럼 범위면 적은 쪽을 쓴다`() {
        val xml = """
            <DOC><ARTICLE title=""><PARAGRAPH><![CDATA[증상에 따라 1일 2～3회 복용한다.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertEquals(2, MedicationInfoApi.dailyDosesFromUsageDoc(xml))
    }

    @Test
    fun `복용 횟수가 없으면 null 이다`() {
        val xml = """
            <DOC><ARTICLE title=""><PARAGRAPH><![CDATA[의사의 지시에 따라 복용하세요.]]></PARAGRAPH></ARTICLE></DOC>
        """.trimIndent()
        assertNull(MedicationInfoApi.dailyDosesFromUsageDoc(xml))
    }

    // -------------------------------------------------------------- 여러 건 고르기

    @Test
    fun `여러 건이 오면 조회어와 가장 비슷한 약을 고른다`() {
        val json = body(
            item(
                "노바스크정5밀리그램(암로디핀베실레이트)",
                "한국화이자제약(주)",
                "전문의약품",
                simvastatinEffect,
                simvastatinUsage
            ),
            item(
                "아모잘탄정5/50밀리그램(암로디핀,로사르탄칼륨)",
                "한미약품(주)",
                "전문의약품",
                simvastatinEffect,
                simvastatinUsage
            )
        )

        val result = MedicationInfoApi.parsePrescription("아모잘탄", json)
        assertEquals("아모잘탄정5/50밀리그램(암로디핀,로사르탄칼륨)", result.drug?.name)
        assertEquals("한미약품(주)", result.drug?.company)
    }

    @Test
    fun `허가정보에 없으면 안내 문구를 돌려준다`() {
        val empty = JSONObject()
            .put("header", JSONObject().put("resultCode", "00"))
            .put("body", JSONObject().put("items", ""))
            .toString()
        val result = MedicationInfoApi.parsePrescription("없는약", empty)
        assertNull(result.drug)
        assertTrue(result.message.contains("찾지 못했"))
    }

    @Test
    fun `인증키 오류 30 을 알아본다`() {
        val error = JSONObject()
            .put(
                "OpenAPI_ServiceResponse",
                JSONObject().put(
                    "cmmMsgHeader",
                    JSONObject().put("returnReasonCode", "30").put("returnAuthMsg", "SERVICE_KEY_IS_NOT_REGISTERED_ERROR")
                )
            )
            .toString()
        val result = MedicationInfoApi.parsePrescription("심바스테롤", error)
        assertNull(result.drug)
        assertTrue("오류 30 안내여야 합니다: ${result.message}", result.message.contains("30"))
    }

    // ------------------------------------------------------------- 자동완성 목록

    @Test
    fun `자동완성은 약 이름과 제약사를 주고 닮은 순서로 준다`() {
        val json = body(
            item(
                "콜레스논정20밀리그램(심바스타틴)",
                "동아에스티(주)",
                "전문의약품",
                simvastatinEffect,
                simvastatinUsage
            ),
            item(
                "심바로드정20밀리그램(심바스타틴)",
                "(주)종근당",
                "전문의약품",
                simvastatinEffect,
                simvastatinUsage
            )
        )

        val suggestions = MedicationInfoApi.parseSuggestions("심바", json, limit = 5)
        assertEquals(2, suggestions.size)
        assertEquals("심바로드정20밀리그램(심바스타틴)", suggestions.first().name)
        assertEquals("(주)종근당", suggestions.first().company)
        assertEquals("전문의약품", suggestions.first().otcType)
        assertEquals(1, suggestions.first().dailyDoses)
        assertTrue(suggestions.first().purpose.contains("고지혈증"))
    }

    @Test
    fun `자동완성은 limit 개까지만 준다`() {
        val json = body(
            item("심바정1", "A제약", "전문의약품", simvastatinEffect, simvastatinUsage),
            item("심바정2", "B제약", "전문의약품", simvastatinEffect, simvastatinUsage),
            item("심바정3", "C제약", "전문의약품", simvastatinEffect, simvastatinUsage)
        )
        assertEquals(2, MedicationInfoApi.parseSuggestions("심바", json, limit = 2).size)
    }

    // ------------------------------------------------------------------ e약은요

    @Test
    fun `전문의약품에 없으면 e약은요 결과도 읽는다`() {
        val json = JSONObject()
            .put("header", JSONObject().put("resultCode", "00"))
            .put(
                "body",
                JSONObject().put(
                    "items",
                    JSONArray().put(
                        JSONObject()
                            .put("itemName", "어린이타이레놀산160밀리그램(아세트아미노펜)")
                            .put("entpName", "켄뷰코리아판매유한회사")
                            .put("efcyQesitm", "이 약은 감기로 인한 발열 및 동통(통증), 두통에 사용합니다.\n")
                    )
                )
            )
            .toString()

        val result = MedicationInfoApi.parseEasyDrug("타이레놀", json)
        val drug = result.drug
        assertNotNull(drug)
        assertEquals("어린이타이레놀산160밀리그램(아세트아미노펜)", drug!!.name)
        assertEquals("켄뷰코리아판매유한회사", drug.company)
        assertTrue("괄호 설명은 덜어 냅니다: ${drug.purpose}", !drug.purpose.contains("(통증)"))
        assertTrue(drug.purpose.contains("발열"))
    }
}
