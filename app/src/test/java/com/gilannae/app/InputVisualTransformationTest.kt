package com.gilannae.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 생년월일·연락처 입력칸의 하이픈 표시와 커서 위치 계산을 모든 글자 수·모든 커서 위치에서 확인합니다.
 *
 * v0.7.2 까지는 onValueChange 에서 문자열에 '-' 를 넣어 값을 바꿨기 때문에 IME 커서가
 * 맨 앞으로 튀거나 숫자가 뒤섞였습니다. 이 테스트는 그 버그가 다시 생기지 않도록
 * originalToTransformed / transformedToOriginal 이 범위를 벗어나거나 커서를 뒤로 보내지 않는지 봅니다.
 */
class InputVisualTransformationTest {

    private fun shown(transformation: VisualTransformation, value: String): TransformedText =
        transformation.filter(AnnotatedString(value))

    /** 값의 모든 커서 위치에서 범위·역전·왕복을 확인하고, 숫자 순서가 그대로인지도 봅니다. */
    private fun assertCursorMappingIsSound(
        transformation: VisualTransformation,
        value: String,
        expectedShown: String
    ) {
        val transformed = shown(transformation, value)
        val text = transformed.text.text
        val mapping = transformed.offsetMapping

        assertEquals("화면 표시가 다릅니다: 값 \"$value\"", expectedShown, text)

        // 값에 넣은 숫자가 순서 그대로 화면에 나와야 합니다. (숫자가 뒤섞이던 버그 방지)
        assertEquals(
            "화면에 숫자가 순서대로 나오지 않습니다: 값 \"$value\" → \"$text\"",
            value,
            text.filter { it.isDigit() }
        )

        // 원본 → 화면: 0..length 모든 위치에서 범위 안이고, 뒤로 가지 않고, 왕복이 맞아야 합니다.
        var previous = -1
        for (offset in 0..value.length) {
            val transformedOffset = mapping.originalToTransformed(offset)
            assertTrue(
                "originalToTransformed($offset) = $transformedOffset (화면 ${text.length}자)",
                transformedOffset in 0..text.length
            )
            assertTrue(
                "커서가 뒤로 갔습니다: 값 \"$value\"의 $offset → $transformedOffset (앞 자리 $previous)",
                transformedOffset >= previous
            )
            previous = transformedOffset
            assertEquals(
                "왕복이 맞지 않습니다: 값 \"$value\"의 $offset → $transformedOffset",
                offset,
                mapping.transformedToOriginal(transformedOffset)
            )
        }

        // 화면 → 원본: 0..length 모든 위치에서 범위 안이고 뒤로 가지 않아야 합니다.
        previous = -1
        for (offset in 0..text.length) {
            val originalOffset = mapping.transformedToOriginal(offset)
            assertTrue(
                "transformedToOriginal($offset) = $originalOffset (값 ${value.length}자)",
                originalOffset in 0..value.length
            )
            assertTrue(
                "커서가 뒤로 갔습니다: 화면 \"$text\"의 $offset → $originalOffset (앞 자리 $previous)",
                originalOffset >= previous
            )
            previous = originalOffset
        }
    }

    // ------------------------------------------------------------- 생년월일

    @Test
    fun birthDate_showsHyphensWhileTyping() {
        val cases = listOf(
            "" to "",
            "1" to "1",
            "198" to "198",
            "1980" to "1980",
            "19800" to "1980-0",
            "198009" to "1980-09",
            "1980091" to "1980-09-1",
            "19800911" to "1980-09-11"
        )
        for ((value, expected) in cases) {
            assertCursorMappingIsSound(BirthDateVisualTransformation, value, expected)
        }
    }

    @Test
    fun birthDate_everyDigitLengthKeepsCursorSound() {
        val all = "19800911"
        for (length in 0..all.length) {
            val value = all.take(length)
            val transformed = shown(BirthDateVisualTransformation, value)
            assertEquals(
                "숫자가 순서대로 나오지 않습니다: \"$value\"",
                value,
                transformed.text.text.filter { it.isDigit() }
            )
            for (offset in 0..value.length) {
                val out = transformed.offsetMapping.originalToTransformed(offset)
                assertTrue("범위를 벗어났습니다: \"$value\" $offset → $out", out in 0..transformed.text.text.length)
                assertEquals(
                    "왕복이 맞지 않습니다: \"$value\" $offset",
                    offset,
                    transformed.offsetMapping.transformedToOriginal(out)
                )
            }
        }
    }

    @Test
    fun birthDate_extraDigitsAreDropped() {
        // 8자리를 넘는 입력은 저장하지 않으므로, 화면에도 8자리까지만 나옵니다.
        val transformed = shown(BirthDateVisualTransformation, "198009119")
        assertEquals("1980-09-11", transformed.text.text)
    }

    @Test
    fun birthDate_alreadyHyphenatedValueDoesNotCrash() {
        // 예전 버전이 저장해 둔 "1980-09-11" 같은 값이 들어와도 커서 계산이 터지지 않아야 합니다.
        val transformed = shown(BirthDateVisualTransformation, "1980-09-11")
        assertEquals("1980-09-11", transformed.text.text)
        val mapping = transformed.offsetMapping
        for (offset in 0..transformed.text.text.length) {
            val back = mapping.transformedToOriginal(offset)
            assertTrue("범위를 벗어났습니다: $offset → $back", back in 0..8)
        }
        assertEquals(10, mapping.originalToTransformed(10))
    }

    // -------------------------------------------------------------- 연락처

    @Test
    fun phone_showsHyphensWhileTyping() {
        val cases = listOf(
            "" to "",
            "0" to "0",
            "01" to "01",
            "010" to "010",
            "0101" to "010-1",
            "010123" to "010-123",
            "0101234" to "010-1234",
            "01012345" to "010-1234-5",
            "0101234567" to "010-123-4567",
            "01012345678" to "010-1234-5678"
        )
        for ((value, expected) in cases) {
            assertCursorMappingIsSound(PhoneVisualTransformation, value, expected)
        }
    }

    @Test
    fun phone_seoulNumberUsesTwoDigitPrefix() {
        val cases = listOf(
            "02" to "02",
            "021" to "02-1",
            "0212" to "02-12",
            "02123" to "02-123",
            "021234" to "02-1234",
            "0212345" to "02-1234-5",
            "021234567" to "02-1234-567",
            "0212345678" to "02-1234-5678"
        )
        for ((value, expected) in cases) {
            assertCursorMappingIsSound(PhoneVisualTransformation, value, expected)
        }
    }

    @Test
    fun phone_everyDigitLengthKeepsCursorSound() {
        for (number in listOf("01012345678", "0212345678", "0311234567", "0111234567")) {
            for (length in 0..number.length) {
                val value = number.take(length)
                val transformed = shown(PhoneVisualTransformation, value)
                assertEquals(
                    "숫자가 순서대로 나오지 않습니다: \"$value\"",
                    value,
                    transformed.text.text.filter { it.isDigit() }
                )
                var previous = -1
                for (offset in 0..value.length) {
                    val out = transformed.offsetMapping.originalToTransformed(offset)
                    assertTrue("범위를 벗어났습니다: \"$value\" $offset → $out", out in 0..transformed.text.text.length)
                    assertTrue("커서가 뒤로 갔습니다: \"$value\" $offset → $out", out >= previous)
                    previous = out
                    assertEquals(
                        "왕복이 맞지 않습니다: \"$value\" $offset",
                        offset,
                        transformed.offsetMapping.transformedToOriginal(out)
                    )
                }
            }
        }
    }

    @Test
    fun phone_extraDigitsAreDropped() {
        val transformed = shown(PhoneVisualTransformation, "010123456789")
        assertEquals("010-1234-5678", transformed.text.text)
    }

    @Test
    fun phone_insertingInTheMiddleKeepsDigitOrder() {
        // 가운데에 숫자를 끼워 넣어도 화면 숫자 순서가 값과 같아야 합니다. (커서 튐 버그의 핵심 증상)
        val before = "0101234567"
        val after = before.substring(0, 3) + "9" + before.substring(3)
        assertEquals(
            "010-9123-4567",
            shown(PhoneVisualTransformation, after).text.text
        )
        // 화면 3번 자리(‘010’ 뒤)에서 한 글자 더 넣으면 원본 3번 자리에 들어갑니다.
        val transformed = shown(PhoneVisualTransformation, before)
        assertEquals(3, transformed.offsetMapping.transformedToOriginal(3))
        assertEquals(4, transformed.offsetMapping.originalToTransformed(3))
    }
}

/** 저장·검사에 쓰는 숫자/하이픈 변환이 기존 길안내 저장소와 호환되는지 확인합니다. */
class AccountInputFormatTest {

    @Test
    fun birthDate_isStoredAsIsoDate() {
        assertEquals("1980-09-11", AccountInput.formatBirthDate("19800911"))
        assertEquals("1980-09-11", AccountInput.formatBirthDate("1980-09-11"))
        assertEquals(LocalDate.of(1980, 9, 11), AccountInput.parseBirthDate("19800911"))
        assertEquals(LocalDate.of(1980, 9, 11), AccountInput.parseBirthDate(AccountInput.formatBirthDate("19800911")))
        assertEquals(8, AccountInput.birthDateDigits("198009111").length)
    }

    @Test
    fun phone_isStoredWithHyphens() {
        assertEquals("010-1234-5678", AccountInput.formatPhone("01012345678"))
        assertEquals("010-1234-5678", AccountInput.formatPhone("010-1234-5678"))
        assertEquals("02-1234-5678", AccountInput.formatPhone("0212345678"))
        assertEquals("031-123-4567", AccountInput.formatPhone("0311234567"))
        assertEquals("01012345678", AccountInput.phoneDigits(AccountInput.formatPhone("01012345678")))
    }

    @Test
    fun phone_keepsOnlyElevenDigits() {
        assertEquals("01012345678", AccountInput.phoneDigits("010-1234-5678"))
        assertEquals(11, AccountInput.phoneDigits("010123456789").length)
        assertEquals("", AccountInput.phoneDigits(""))
    }
}
