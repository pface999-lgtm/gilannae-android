package com.gilannae.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 안내 멘트(TTS) → 삐 소리(ToneGenerator) → 사용자 발화(SpeechRecognizer) 를 한 곳에서 처리합니다.
 * "모든 답변은 삐 소리 이후에 사용자에게 받는다"는 규칙을 이 클래스가 지킵니다.
 *
 * 사용 예)
 *   voice.speak("부천역 가는 길을 찾았습니다. 대중교통으로 가실까요, 도보로 가실까요?") {
 *       voice.beepAndListen()   // 멘트가 끝나면 삐 → 듣기
 *   }
 */
class VoiceAssistantManager(
    context: Context,
    private val listener: Listener
) : TextToSpeech.OnInitListener, RecognitionListener {

    interface Listener {
        fun onListeningChanged(listening: Boolean)
        fun onSpeakingChanged(speaking: Boolean)
        fun onUserSpeech(text: String)
        fun onSpeechFailed(reason: String)
        fun onTtsStatus(message: String)
    }

    companion object {
        private const val TAG = "VoiceAssistant"
        private const val BEEP_MS = 220
        private const val LISTEN_DELAY_MS = 380L
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private var beep: ToneGenerator? = null

    private var utteranceCounter = 0
    private var pendingAfterSpeech: (() -> Unit)? = null
    private var listening = false
    private var released = false
    private var suppressNextError = false

    init {
        tts = TextToSpeech(appContext, this)
    }

    // ------------------------------------------------------------------ TTS

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ttsReady = false
            mainHandler.post { listener.onTtsStatus("음성 안내를 준비하지 못했어요. 화면 글자로 안내합니다.") }
            return
        }
        val engine = tts ?: return
        val result = engine.setLanguage(Locale.KOREA)
        ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        if (!ttsReady) {
            mainHandler.post { listener.onTtsStatus("한국어 음성 안내를 사용할 수 없어 화면 글자로 안내합니다.") }
        }
        engine.setSpeechRate(0.92f)
        engine.setPitch(1.0f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { listener.onSpeakingChanged(true) }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post { finishSpeaking() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { finishSpeaking() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post { finishSpeaking() }
            }
        })
    }

    /**
     * 멘트를 읽고, 다 읽으면 [thenAction] 을 실행합니다.
     * thenAction 을 null 로 두면 읽기만 합니다(답변을 받지 않는 안내).
     */
    fun speak(text: String, thenAction: (() -> Unit)? = null) {
        if (released) return
        stopListening()
        pendingAfterSpeech = thenAction

        val engine = tts
        if (!ttsReady || engine == null) {
            fallbackSpeak(text)
            return
        }
        val utteranceId = "gilannae-${++utteranceCounter}"
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result == TextToSpeech.ERROR) {
            fallbackSpeak(text)
        }
    }

    /**
     * 멘트를 읽은 뒤 [thenAction] 을 반드시 한 번 실행합니다.
     * - TTS 가 준비되지 않은 기기: fallbackSpeak 이 끝난 뒤 실행
     * - 이미 종료된 상태: 곧바로 실행
     * - TTS 엔진이 onDone 을 주지 않는 경우: 안전 시간이 지나면 실행
     * 지도 앱 자동 실행처럼 "멘트 뒤에 반드시 이어져야 하는 동작"에 씨니다.
     */
    fun speakThen(text: String, thenAction: () -> Unit) {
        val fired = AtomicBoolean(false)
        val run = { if (fired.compareAndSet(false, true)) thenAction() }
        if (released) {
            run()
            return
        }
        speak(text, run)
        mainHandler.postDelayed(run, text.length * 160L + 4000L)
    }

    /** 멘트 낭독이 끝난 직후 삐 소리를 내고 곧바로 사용자 발화를 받습니다. */
    fun beepAndListen() {
        if (released) return
        listener.onSpeakingChanged(false)
        playBeep()
        mainHandler.postDelayed({ startListening() }, LISTEN_DELAY_MS)
    }

    fun playBeep() {
        try {
            val tone = beep ?: ToneGenerator(AudioManager.STREAM_MUSIC, 90).also { beep = it }
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
        } catch (error: RuntimeException) {
            Log.w(TAG, "삐 소리를 재생하지 못했습니다.", error)
        }
    }

    // ------------------------------------------------------------- 음성인식

    fun startListening() {
        if (released || listening) return
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            listener.onListeningChanged(false)
            listener.onSpeechFailed("이 기기에서 음성인식을 사용할 수 없어요. 설정에서 음성인식 서비스를 확인해 주세요.")
            return
        }
        val engine = recognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
            it.setRecognitionListener(this)
            recognizer = it
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }
        listening = true
        listener.onListeningChanged(true)
        val started = runCatching { engine.startListening(intent) }.isSuccess
        if (!started) {
            listening = false
            listener.onListeningChanged(false)
            listener.onSpeechFailed("음성인식을 시작하지 못했어요. 잠시 후 다시 시도해 주세요.")
        }
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        suppressNextError = true
        runCatching { recognizer?.cancel() }
        listener.onListeningChanged(false)
        mainHandler.postDelayed({ suppressNextError = false }, 600L)
    }

    fun shutdown() {
        if (released) return
        released = true
        listening = false
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        beep?.release()
        beep = null
        pendingAfterSpeech = null
    }

    // ------------------------------------------------------------ 내부 처리

    private fun finishSpeaking() {
        listener.onSpeakingChanged(false)
        val next = pendingAfterSpeech
        pendingAfterSpeech = null
        next?.invoke()
    }

    /** TTS 를 쓸 수 없는 기기에서도 대화 흐름이 멈추지 않게 합니다. */
    private fun fallbackSpeak(text: String) {
        Log.i(TAG, "TTS 없이 안내: $text")
        listener.onSpeakingChanged(true)
        val delay = (text.length * 90L).coerceIn(800L, 6000L)
        mainHandler.postDelayed({
            listener.onSpeakingChanged(false)
            val next = pendingAfterSpeech
            pendingAfterSpeech = null
            next?.invoke()
        }, delay)
    }

    private fun describeError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "잘 듣지 못했어요."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "마이크 권한이 없어 목소리를 들을 수 없어요."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "인터넷 연결을 확인해 주세요."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "음성인식이 잠시 바빠요."
        SpeechRecognizer.ERROR_AUDIO -> "마이크를 열지 못했어요. 다른 앱이 마이크를 쓰고 있는지 확인해 주세요."
        SpeechRecognizer.ERROR_SERVER -> "음성인식 서버에 연결하지 못했어요."
        else -> "음성인식을 하지 못했어요."
    }

    // ------------------------------------------------------- RecognitionListener

    override fun onReadyForSpeech(params: Bundle?) {}

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {}

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {}

    override fun onPartialResults(partialResults: Bundle?) {}

    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onResults(results: Bundle?) {
        listening = false
        listener.onListeningChanged(false)
        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val heard = candidates.firstOrNull { it.isNotBlank() }
        if (heard != null) {
            listener.onUserSpeech(heard)
        } else {
            listener.onSpeechFailed("잘 듣지 못했어요.")
        }
    }

    override fun onError(error: Int) {
        listening = false
        listener.onListeningChanged(false)
        if (suppressNextError) {
            suppressNextError = false
            return
        }
        listener.onSpeechFailed(describeError(error))
    }
}
