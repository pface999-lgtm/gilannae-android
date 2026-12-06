package com.gilannae.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * 바탕화면 초대형 "길안내 말하기" 위젯. (v0.8.0)
 *
 * 어르신이 홈 화면에서 한눈에 보고 누를 수 있도록 초록색 큰 버튼으로 만듭니다.
 * 위젯을 누르면 MainActivity 가 EXTRA_AUTO_VOICE = true 로 열리면서
 * 삐 소리 뒤에 바로 음성 듣기([MainActivity.startVoiceSession]) 가 시작됩니다.
 *
 * 위젯을 추가하는 방법과 삼성 폰의 측면 버튼 두 번 누르기 설정은
 * 앱의 홈 화면·내 정보에 있는 "위젯 추가 & 측면 버튼 설정 안내" 카드에서 볼 수 있습니다.
 */
class GilannaeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, buildViews(context, appWidgetId))
        }
    }

    companion object {

        /** 위젯을 눌렀을 때 MainActivity 로 보내는 액션 */
        const val ACTION_WIDGET_VOICE = "com.gilannae.app.action.WIDGET_VOICE"

        /**
         * 위젯 화면을 만듭니다.
         * 위젯을 누르면 앱이 열리자마자 음성 듣기부터 시작하도록 [MainActivity.EXTRA_AUTO_VOICE] 를 넣습니다.
         */
        fun buildViews(context: Context, appWidgetId: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_gilannae)
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_WIDGET_VOICE
                putExtra(MainActivity.EXTRA_AUTO_VOICE, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pending = PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            return views
        }
    }
}
