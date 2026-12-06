package com.gilannae.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * "길안내" 호출어로 앱을 깨우는 상시 대기 서비스.
 *
 * 구조:
 *  - 포그라운드 서비스(microphone 타입)로 마이크를 계속 듣습니다.
 *  - Android SpeechRecognizer 를 짧게 반복 실행하며 결과 문장에 "길안내"가 있는지 확인합니다.
 *  - 호출어가 들리면 MainActivity 를 FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_SINGLE_TOP 으로 열고
 *    EXTRA_WOKE_BY_VOICE = true 를 넘깁니다.
 *
 * ※ 상용 서비스 교체 지점:
 *   SpeechRecognizer 반복 방식은 배터리·정확도 한계가 있습니다.
 *   Picovoice Porcupine 같은 온디바이스 웨이크워드 SDK 로 바꿀 때는
 *   [beginListening] 대신 Porcupine 의 onWakeWordDetected 콜백에서 [launchApp] 만 호출하면 됩니다.
 *   (서비스·알림·권한·앱 실행 흐름은 그대로 재사용)
 *
 * ※ Android 10 이상은 백그라운드 앱의 화면 실행이 제한됩니다.
 *   "다른 앱 위에 표시"(SYSTEM_ALERT_WINDOW) 권한이 있으면 호출어를 들었을 때 앱 화면을 바로 열고,
 *   권한이 없을 때만 "길안내 호출을 들었습니다" 알림(전체 화면 인텐트)으로 알려 줍니다.
 *   가장 확실한 호출 방법은 이 앱을 기본 어시스턴트로 등록하는 것입니다.
 */
class VoiceWakeService : Service(), RecognitionListener {

    companion object {
        private const val TAG = "VoiceWakeService"

        const val WAKE_WORD = "길안내"

        const val ACTION_START = "com.gilannae.app.action.START_WAKE"
        const val ACTION_STOP = "com.gilannae.app.action.STOP_WAKE"
        const val ACTION_RESUME = "com.gilannae.app.action.RESUME_WAKE"

        private const val CHANNEL_ID = "gilannae_voice_wake"
        private const val WAKE_CHANNEL_ID = "gilannae_voice_wake_alert"
        private const val NOTIFICATION_ID = 1001
        private const val WAKE_NOTIFICATION_ID = 1002

        private const val PREFS = "gilannae_voice"
        private const val KEY_ENABLED = "wake_enabled"

        private const val RESTART_DELAY_MS = 700L
        private const val WAKE_COOLDOWN_MS = 6000L

        /** 앱 화면이 떠 있는 동안에는 서비스가 마이크를 잡지 않도록 Activity 가 알려 줍니다. */
        @Volatile
        var appInForeground: Boolean = false

        fun start(context: Context): Boolean {
            setEnabled(context, true)
            val intent = Intent(context, VoiceWakeService::class.java).setAction(ACTION_START)
            val started = runCatching { context.startForegroundService(intent) }.isSuccess
            if (!started) {
                setEnabled(context, false)
                Log.w(TAG, "상시 대기 서비스를 시작하지 못했습니다.")
            }
            return started
        }

        fun stop(context: Context) {
            setEnabled(context, false)
            runCatching { context.stopService(Intent(context, VoiceWakeService::class.java)) }
        }

        /** 앱이 앞으로 나왔다가 사라질 때 다시 듣게 합니다. */
        fun resume(context: Context) {
            if (!isEnabled(context)) return
            val intent = Intent(context, VoiceWakeService::class.java).setAction(ACTION_RESUME)
            runCatching { context.startService(intent) }
        }

        fun isEnabled(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)

        private fun setEnabled(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }
    }

    private lateinit var recognizer: SpeechRecognizer
    private val handler = Handler(Looper.getMainLooper())

    private var listening = false
    private var destroyed = false
    private var pausedUntil = 0L
    private var foregroundStarted = false

    private val listenRunnable = Runnable { beginListening() }

    override fun onCreate() {
        super.onCreate()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "이 기기에서 음성인식을 사용할 수 없습니다.")
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isEnabled(this) && intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                pausedUntil = 0L
                scheduleListen(200L)
            }
            else -> {
                startForegroundSafely()
                scheduleListen(300L)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer.cancel() }
        runCatching { recognizer.destroy() }
        super.onDestroy()
    }

    // ------------------------------------------------------------- 알림/포그라운드

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "음성 호출 대기",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "\"길안내\" 호출어를 듣는 동안 표시됩니다."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(WAKE_CHANNEL_ID) == null) {
            val alert = NotificationChannel(
                WAKE_CHANNEL_ID,
                "음성 호출 알림",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "화면을 바로 열지 못했을 때 누르면 앱이 열립니다."
            }
            manager.createNotificationChannel(alert)
        }
    }

    private fun startForegroundSafely() {
        if (foregroundStarted) return
        createChannels()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopService = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceWakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("길안내 음성 호출 대기 중")
            .setContentText("\"길안내\"라고 부르면 앱이 열립니다.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    "끄기",
                    stopService
                ).build()
            )

        val notification = builder.build()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse { error ->
            Log.w(TAG, "포그라운드 서비스를 시작하지 못했습니다.", error)
            false
        }
        foregroundStarted = started
        if (!started) {
            setEnabled(this, false)
            stopSelf()
        }
    }

    // ------------------------------------------------------------- 듣기 루프

    private fun scheduleListen(delayMs: Long) {
        if (destroyed) return
        handler.removeCallbacks(listenRunnable)
        handler.postDelayed(listenRunnable, delayMs)
    }

    private fun beginListening() {
        if (destroyed || listening) return
        if (!isEnabled(this)) {
            stopSelf()
            return
        }
        if (appInForeground) {
            scheduleListen(1500L)
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now < pausedUntil) {
            scheduleListen(pausedUntil - now + 200L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            scheduleListen(5000L)
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        listening = true
        val started = runCatching { recognizer.startListening(intent) }.isSuccess
        if (!started) {
            listening = false
            scheduleListen(RESTART_DELAY_MS * 2)
        }
    }

    private fun launchApp() {
        runCatching { recognizer.cancel() }
        listening = false

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_WOKE_BY_VOICE, true)
        }

        pausedUntil = SystemClock.elapsedRealtime() + WAKE_COOLDOWN_MS

        // "다른 앱 위에 표시" 권한이 있으면 Android 10 이상에서도 백그라운드에서 화면을 바로 열 수 있습니다.
        if (Settings.canDrawOverlays(this)) {
            val opened = runCatching { startActivity(intent) }
                .onFailure { Log.w(TAG, "호출어로 앱을 열지 못했습니다.", it) }
                .isSuccess
            if (opened) return
        }

        // 권한이 없거나 화면 실행이 막힌 기기에서는 알림으로 열 수 있게 합니다.
        handler.postDelayed({
            if (!appInForeground) postWakeNotification()
        }, 1200L)
    }

    private fun postWakeNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        createChannels()
        val open = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_WOKE_BY_VOICE, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(this, WAKE_CHANNEL_ID)
            .setContentTitle("\"길안내\" 호출을 들었습니다")
            .setContentText("눌러서 길안내를 시작하세요.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setAutoCancel(true)
            .setContentIntent(open)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (manager.canUseFullScreenIntent()) builder.setFullScreenIntent(open, true)
        } else {
            builder.setFullScreenIntent(open, true)
        }
        runCatching { manager.notify(WAKE_NOTIFICATION_ID, builder.build()) }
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
        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val heardWakeWord = candidates.any { it.replace(" ", "").contains(WAKE_WORD) }
        if (heardWakeWord && !appInForeground) {
            launchApp()
        }
        scheduleListen(RESTART_DELAY_MS)
    }

    override fun onError(error: Int) {
        listening = false
        val delay = when (error) {
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> 5000L
            SpeechRecognizer.ERROR_CLIENT -> 200L
            else -> RESTART_DELAY_MS
        }
        scheduleListen(delay)
    }
}
