package com.gilannae.app

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions

/**
 * 처방전·약 봉투 사진에서 한국어 글자를 읽습니다. (v0.8.0)
 *
 * Google ML Kit 의 한국어 문자 인식(text-recognition-korean)은 모델이 앱 안에 들어 있어
 * 인터넷 없이 기기 안에서만 동작하고, 사진을 밖으로 보내지 않습니다.
 *
 * 읽은 글자는 [PrescriptionOcr] 이 약 이름·복용 횟수·복용 일수로 나눕니다.
 * 결과는 항상 메인(UI) 스레드로 돌려줍니다.
 */
object PrescriptionReader {

    /**
     * 사진 한 장을 읽습니다.
     * text 가 null 이면 읽지 못한 것이고, message 에 이유가 담깁니다.
     */
    fun recognize(context: Context, uri: Uri, onResult: (text: String?, message: String) -> Unit) {
        val image = try {
            InputImage.fromFilePath(context, uri)
        } catch (error: Exception) {
            onResult(null, "사진을 열지 못했어요. 다른 사진으로 다시 해 보세요.")
            return
        }

        val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val text = result.text.trim()
                if (text.isEmpty()) {
                    onResult(null, "사진에서 글자를 찾지 못했어요. 약 봉투를 밝은 곳에서 다시 찍어 주세요.")
                } else {
                    onResult(text, "")
                }
            }
            .addOnFailureListener {
                onResult(null, "사진에서 글자를 읽지 못했어요. 약 봉투를 밝은 곳에서 다시 찍어 주세요.")
            }
            .addOnCompleteListener { recognizer.close() }
    }
}
