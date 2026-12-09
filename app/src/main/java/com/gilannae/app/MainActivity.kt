package com.gilannae.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.util.Locale

private val Green = Color(0xFF287A55)
private val Pale = Color(0xFFEAF4EE)
private val Ink = Color(0xFF202522)
private val Red = Color(0xFFB3261E)
private val AlertBg = Color(0xFFFFF3E0)

/** 화면 상태. Activity 가 값을 바꾸면 Compose 가 다시 그립니다. */
class GilannaeUiState {
    var page by mutableStateOf("home")

    /** 지금 열린 대분류 화면 안에서 고른 소분류 탭 (예: health → meds / ocr / vitals / checkup) */
    var pageTab by mutableStateOf("")

    // ---------------------------------------------- 회원가입·로그인 (v0.7.0)

    /** 지금 로그인한 사용자. 로그아웃 상태이면 null */
    var userProfile by mutableStateOf<UserProfile?>(null)

    /** 가입한 계정이 하나라도 있는지 (첫 화면 안내 문구용) */
    var hasAccount by mutableStateOf(false)

    /** 회원가입 화면 입력값 */
    var signupRole by mutableStateOf(UserProfile.ROLE_SENIOR)
    var signupName by mutableStateOf("")
    var signupBirthDate by mutableStateOf("")
    var signupPhone by mutableStateOf("")
    var signupUserId by mutableStateOf("")
    var signupPassword by mutableStateOf("")
    var signupPasswordConfirm by mutableStateOf("")
    var signupError by mutableStateOf("")

    /** 로그인 화면 입력값 */
    var loginUserId by mutableStateOf("")
    var loginPassword by mutableStateOf("")
    var loginError by mutableStateOf("")

    /** "다른 앱 위에 표시" 권한을 안내하는 창 */
    var overlayDialogOpen by mutableStateOf(false)

    var destination by mutableStateOf("")
    var mode by mutableStateOf(TravelMode.TRANSIT)
    var pendingDestination by mutableStateOf<String?>(null)
    var pendingMode by mutableStateOf(TravelMode.TRANSIT)

    /** 길안내에 쓸 지도 앱. 아직 고르지 않았으면 null */
    var preferredMapApp by mutableStateOf<PreferredMapApp?>(null)
    var mapAppDialogOpen by mutableStateOf(false)

    // ---------------------------------------------- 실시간 대중교통 (v0.6.0)

    /** 실시간 정보를 받아 오는 중인지 */
    var transitLoading by mutableStateOf(false)

    /** 지하철 이번 차·다음 차·막차 */
    var subwayInfo by mutableStateOf<SubwayTransitInfo?>(null)

    /** 지하철 시간표를 받아 온 시각(0시부터 몇 분). "몇 분 뒤"를 셀 때 씁니다. */
    var transitFetchedMinute by mutableStateOf(0)

    /** 버스 정류소 후보(이름으로 찾은 것) */
    var busCandidates by mutableStateOf<List<BusStop>>(emptyList())

    /** 지금 보고 있는 버스 정류소 */
    var selectedBusStop by mutableStateOf<BusStop?>(null)

    /** 그 정류소에 오는 버스 */
    var busArrivals by mutableStateOf<BusStopArrivals?>(null)

    /** 실시간 정보를 받지 못했을 때 보여 줄 안내 */
    var transitNotice by mutableStateOf("")

    /** 실시간 정보를 받아 온 시각 (예: 오후 8:48) */
    var transitUpdatedAt by mutableStateOf("")

    /** 인증키 입력 창을 열어 둘지 */
    var tagoKeyDialogOpen by mutableStateOf(false)

    /** 인증키 입력 창의 글자 */
    var tagoKeyDraft by mutableStateOf("")

    var listening by mutableStateOf(false)
    var speaking by mutableStateOf(false)
    var wakeEnabled by mutableStateOf(false)
    var notice by mutableStateOf("")
    var lastHeard by mutableStateOf("")

    var favoriteHospital by mutableStateOf<String?>(null)
    var medications by mutableStateOf<List<Medication>>(emptyList())
    var reminders by mutableStateOf<List<Medication>>(emptyList())

    /** 워치·스마트링 혈압·맥박 기록 (최근 것이 앞) */
    var vitals by mutableStateOf<List<VitalRecord>>(emptyList())
    var familyVitalsLinked by mutableStateOf(false)

    var birthYear by mutableStateOf(GilannaeStore.DEFAULT_BIRTH_YEAR)
    var age by mutableStateOf(0)
    var benefits by mutableStateOf<List<WelfareBenefit>>(emptyList())
    var notReceivedCount by mutableStateOf(0)
    var receivedCount by mutableStateOf(0)

    /** 올해 국가건강검진 대상이면 그 혜택 항목 (아니면 null) */
    var checkupBenefit by mutableStateOf<WelfareBenefit?>(null)

    /** 홈 화면 위 알림 배너에 띄울, 아직 안 받은 건강 지원 (검진·스케일링·예방접종 등) */
    var homeReminders by mutableStateOf<List<HomeReminder>>(emptyList())

    var guardianName by mutableStateOf("")
    var guardianPhone by mutableStateOf("")
    var guardianSaved by mutableStateOf(false)

    var familyRequests by mutableStateOf<List<FamilyRequest>>(emptyList())
    var guardianDialogBenefit by mutableStateOf<WelfareBenefit?>(null)
    var dialogGuardianName by mutableStateOf("")
    var dialogGuardianPhone by mutableStateOf("")

    // ------------------------------------------- 내 상세정보 (v0.7.2)

    /** 회원가입 직후 상세정보 입력으로 들어왔는지 (화면 맨 위 축하 안내) */
    var profileEditFromSignup by mutableStateOf(false)
    var editName by mutableStateOf("")
    var editBirthDate by mutableStateOf("")
    var editGender by mutableStateOf("")
    var editBloodType by mutableStateOf("")
    var editAddress by mutableStateOf("")
    var editPhone by mutableStateOf("")
    var editConditions by mutableStateOf("")
    var editGuardianName by mutableStateOf("")
    var editGuardianPhone by mutableStateOf("")
    var editError by mutableStateOf("")

    // ------------------------------------ 약 정보 확인·복용 알림 (v0.7.2)

    /** 등록 전 확인 카드. null 이면 닫혀 있습니다. */
    var medicationConfirm by mutableStateOf<MedicationConfirmUi?>(null)

    /** 직접 입력 등록 창. null 이면 닫혀 있습니다. */
    var medicationForm by mutableStateOf<MedicationFormUi?>(null)

    /** 저장된 약을 고치는 중이면 그 약의 원래 이름 (이름을 바꾸면 예전 항목을 지웁니다) */
    var medicationEditingName by mutableStateOf<String?>(null)

    /** 복용 알림을 눌러 앱이 열렸을 때 큰 글씨로 보여 줄 안내 */
    var medicationReminder by mutableStateOf<MedicationReminderUi?>(null)

    // ============================================== v0.8.0 새 기능

    /** 뒤로가기 버튼으로 돌아갈 화면 기록 (예: route → navigation → home) */
    var pageHistory by mutableStateOf<List<String>>(emptyList())

    /** 알림 요약 카드를 펼쳐 둔 상태 (홈 배너·혜택 카드) */
    var expandedReminders by mutableStateOf<Set<String>>(emptySet())

    /** 최근 다녀온 곳 (최근 것이 앞, 최대 10개) */
    var recentPlaces by mutableStateOf<List<String>>(emptyList())

    /** 자주 가는 곳 (즐겨찾기) */
    var favoritePlaces by mutableStateOf<List<String>>(emptyList())

    /** 길찾기 화면에서 자주 가는 곳을 직접 입력해 추가할 때 */
    var placeInput by mutableStateOf("")

    /** 가족 오픈체팅방 링크 (없으면 빈 값) */
    var familyChatUrl by mutableStateOf("")
    var familyChatDialogOpen by mutableStateOf(false)
    var familyChatDraft by mutableStateOf("")

    /** 위젯 추가·삼성 측면 버튼 설정 안내 창 */
    var widgetGuideOpen by mutableStateOf(false)

    /** 택시 부르기 창 */
    var taxiDialogOpen by mutableStateOf(false)
    var taxiDestination by mutableStateOf("")

    /** 기기에 깔려 있는 택시 앱 이름 (카카오 T / 우버) */
    var taxiApps by mutableStateOf<List<String>>(emptyList())

    /** 처방전 사진을 읽는 중인지 */
    var ocrReading by mutableStateOf(false)

    /** 처방전 사진 읽기 결과 확인 창. null 이면 닫혀 있습니다. */
    var ocrConfirm by mutableStateOf<PrescriptionOcrUi?>(null)

    /** 사용자가 직접 넣은 일정 */
    var schedules by mutableStateOf<List<SavedSchedule>>(emptyList())

    /** 반려동물 병원 일정 */
    var petAppointments by mutableStateOf<List<PetVetAppointment>>(emptyList())

    /** 가족 공금 내역·잔액 */
    var fundEntries by mutableStateOf<List<FundEntry>>(emptyList())
    var fundBalance by mutableStateOf(0L)

    /** 일정·반려동물·공금 입력 창 (null 이면 닫혀 있음) */
    var scheduleForm by mutableStateOf<ScheduleFormUi?>(null)
    var petForm by mutableStateOf<PetFormUi?>(null)
    var fundForm by mutableStateOf<FundFormUi?>(null)
}

/** 홈 화면 위 알림 배너 한 줄 (혜택 화면으로 누르면 이동) */
data class HomeReminder(
    val benefitId: String,
    val title: String,
    val detail: String = ""
)

/**
 * 등록 전 확인 카드의 내용.
 * heardAs: 음성인식이 받아 적은 그대로 (다르면 화면에 함께 보여 줍니다)
 * editing: "이름·내용 고치기" 를 눌러 고치는 중인지
 */
data class MedicationConfirmUi(
    val name: String,
    val purpose: String,
    val dailyDoses: Int = 1,
    val heardAs: String = "",
    val prescribedDate: LocalDate = LocalDate.now(),
    val daysSupply: Int = 30,
    val editing: Boolean = false,
    /** 식약처 허가정보에서 받은 업체명·전문/일반 구분 (확인 카드에 보여 줍니다) */
    val company: String = "",
    val otcType: String = "",
    /** 허가된 제품 이름 (내장 사전 이름과 다를 때만) */
    val licenseName: String = "",
    /** 내장 사전 효능과 별개로 함께 보여 줄 식약처 효능 요약 */
    val apiNote: String = "",
    /** v0.8.0: 식전 / 식후 / 식사 무관 */
    val mealTiming: String = Medication.MEAL_AFTER,
    /** v0.8.0: 복용 시간대 */
    val timeSlots: List<String> = emptyList(),
    /** v0.8.0: 자동으로 채웠다는 안내 (식약처 안내 기준) */
    val doseHint: String = ""
)

/** 직접 입력으로 약을 등록할 때 쓰는 입력값 */
data class MedicationFormUi(
    val name: String = "",
    val purpose: String = "",
    val dailyDoses: Int = 1,
    val prescribedDate: String = LocalDate.now().toString(),
    val daysSupply: String = "30",
    val alarmEnabled: Boolean = true,
    val error: String = "",
    /** 약 이름칸을 직접 고쳤는지 (고친 뒤에만 자동완성 목록을 띄웁니다) */
    val nameTouched: Boolean = false,
    /** 자동완성 후보 (내장 사전 + 식약처 실시간) */
    val suggestions: List<DrugSuggestion> = emptyList(),
    val suggestBusy: Boolean = false,
    /** 🔍 약 정보 조회 진행 중 */
    val lookupBusy: Boolean = false,
    /** 🔍 조회 결과 (업체·전문/일반·효능·복용 횟수) */
    val lookupNote: String = "",
    val company: String = "",
    val otcType: String = "",
    /** v0.8.0: 식전 / 식후 / 식사 무관 */
    val mealTiming: String = Medication.MEAL_AFTER,
    /** v0.8.0: 복용 시간대 (비어 있으면 하루 횟수에 맞춰 자동) */
    val timeSlots: List<String> = emptyList(),
    /** 사용자가 시간대를 직접 만졌는지 (자동 채우기를 멈춥니다) */
    val slotsTouched: Boolean = false,
    /** "✅ 식약처 안내 기준: 하루 2번 · 아침·저녁 · 식후로 자동 선택됨" 같은 안내 */
    val doseHint: String = "",
    /** 자동 선택 안내를 식약처 안내에서 받은 것인지 */
    val doseHintFromApi: Boolean = false
)

/** 복용 알림을 눌러 열렸을 때의 안내 */
data class MedicationReminderUi(
    val name: String,
    val purpose: String,
    val timeText: String
)

/** 처방전 사진 읽기 결과 확인 창의 내용 (v0.8.0) */
data class PrescriptionOcrUi(
    /** 사진에서 읽은 글자 그대로 (못 찾았을 때 직접 입력에 쓸 수 있게 보여 줍니다) */
    val rawText: String = "",
    val items: List<PrescriptionDrug> = emptyList(),
    /** 사진에서 하나도 못 찾았는지 */
    val nothingFound: Boolean = false,
    /** 안내 문구 */
    val notice: String = ""
)

/** 일정 추가 입력값 */
data class ScheduleFormUi(
    val title: String = "",
    val date: String = LocalDate.now().toString(),
    val time: String = "",
    val place: String = "",
    val error: String = ""
)

/** 반려동물 병원 일정 추가 입력값 */
data class PetFormUi(
    val petName: String = "",
    val clinicName: String = "",
    val date: String = LocalDate.now().toString(),
    val time: String = "",
    val memo: String = "",
    val error: String = ""
)

/** 가족 공금 내역 추가 입력값 */
data class FundFormUi(
    val title: String = "",
    /** 받은 돈이면 +, 쓴 돈이면 - */
    val deposit: Boolean = true,
    val amount: String = "",
    val date: String = LocalDate.now().toString(),
    val error: String = ""
)

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_WOKE_BY_VOICE = "com.gilannae.app.extra.WOKE_BY_VOICE"

        /** 바탕화면 위젯을 눌러 열렸을 때: 바로 음성 듣기를 시작합니다. (v0.8.0) */
        const val EXTRA_AUTO_VOICE = "com.gilannae.app.extra.AUTO_VOICE"

        /** 복용 알림을 눌러 열렸을 때 받는 값 ("이름|효능|시각") */
        const val EXTRA_MEDICATION_DOSE = MedicationAlarmReceiver.EXTRA_MEDICATION_DOSE

        /** 지도 앱을 아직 고르지 않았을 때 묻는 멘트 */
        private const val PREFERRED_MAP_QUESTION =
            "어떤 지도로 안내해 드릴까요? 네이버지도, 카카오맵, 티맵, 구글지도 중에서 말씀해 주세요. 삐 소리 이후에 말씀하세요."
    }

    val ui = GilannaeUiState()

    private lateinit var voice: VoiceAssistantManager
    private lateinit var store: GilannaeStore
    private lateinit var welfare: WelfareRepository
    private lateinit var family: FamilyNotificationHelper

    private var pendingVoiceAction: (() -> Unit)? = null

    /** "다른 앱 위에 표시" 설정 화면에 다녀온 뒤 상시 음성 호출을 이어서 켜기 위한 표시 */
    private var pendingWakeStart = false

    /** 실시간 대중교통 조회용 (화면 밖에서 받아 와 결과만 화면 상태에 옮깁니다) */
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var transitJob: Job? = null

    /** 약 이름 자동완성 조회 (입력이 멎으면 300ms 뒤 식약처에 묻습니다) */
    private var medicationSuggestJob: Job? = null

    /** 같은 목적지·이동수단에 대해 막차 안내를 이미 읽었는지 기억 */
    private var transitWarnedFor: String? = null

    /** 대화 단계: 목적지·이동수단 되묻기, 지도 앱 고르기, 병원·약 등록 슬롯 채우기, 약 확인 */
    private enum class Stage {
        IDLE, DESTINATION, TRAVEL_MODE, PREFERRED_MAP,
        HOSPITAL_NAME, MED_NAME, MED_CONFIRM, MED_DATE, MED_DAYS
    }

    private var stage = Stage.IDLE
    private var retryCount = 0
    private var medDraft = MedicationDraft()

    // ------------------------------------------------------- v0.8.0 사진·택시·뒤로가기

    /** 처방전을 찍으면 잠깐 저장할 사진 파일 */
    private var prescriptionPhotoFile: File? = null

    /** 뒤로가기를 두 번 눌러야 앱을 종료할 때, 마지막으로 누른 시각 */
    private var lastBackPressedAt = 0L

    /** 기기에 깔려 있는지 확인할 택시 앱 (이름 → 패키지) */
    private val taxiAppPackages = listOf("카카오 T" to "com.kakao.taxi", "우버" to "com.ubercab")

    /**
     * 약 등록 도중 모아 두는 값.
     * heardAs 는 음성인식이 받아 적은 그대로, fromDictionary 는 사전에서 찾았는지 여부입니다.
     */
    private data class MedicationDraft(
        val name: String? = null,
        val prescribedDate: LocalDate? = null,
        val daysSupply: Int? = null,
        val purpose: String = "",
        val dailyDoses: Int = 1,
        val alarmEnabled: Boolean = true,
        val heardAs: String = "",
        val fromDictionary: Boolean = false,
        /** 저장된 약을 고치는 중이면 원래 이름 (저장할 때 이름이 바뀌었으면 예전 항목을 지웁니다) */
        val originalName: String? = null,
        /** v0.8.0: 식전/식후와 복용 시간대 */
        val mealTiming: String = Medication.MEAL_AFTER,
        val timeSlots: List<String> = emptyList()
    )

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission()
            val action = pendingVoiceAction
            pendingVoiceAction = null
            if (granted) {
                action?.invoke()
            } else {
                ui.wakeEnabled = VoiceWakeService.isEnabled(this)
                ui.notice = "마이크 권한을 허용해야 음성 기능을 쓸 수 있어요. 설정 > 앱 > 길안내 > 권한에서 마이크를 허용해 주세요."
            }
        }

    /** Android 13 이상에서 약 복용 알림을 띄우려면 필요한 알림 권한 */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            ui.notice = if (granted) {
                "약 복용 알림을 보낼 수 있어요."
            } else {
                "알림 권한이 없어 약 드실 시간을 알려 드리지 못해요. 설정 > 앱 > 길안내 > 알림에서 허용해 주세요."
            }
        }

    /** 가족에게 택시 부탁 문자를 보내기 전에 현재 위치를 함께 적으려고 권한을 여쭙습니다. */
    private var pendingTaxiFamilyRequest = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            val pending = pendingTaxiFamilyRequest
            pendingTaxiFamilyRequest = false
            if (pending) openFamilyTaxiMessage()
        }

    /** 처방전·약 봉투 사진 찍기 (v0.8.0) */
    private val prescriptionCameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            val uri = prescriptionPhotoUri
            if (!saved || uri == null) {
                ui.notice = "사진을 찍지 않았어요."
                deletePrescriptionPhoto()
                return@registerForActivityResult
            }
            readPrescriptionPhoto(uri)
        }

    /** 앨범에서 처방전 사진 고르기 (v0.8.0) */
    private val prescriptionGalleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) return@registerForActivityResult
            readPrescriptionPhoto(uri)
        }

    /** 카메라로 찍은 사진의 임시 주소 */
    private var prescriptionPhotoUri: Uri? = null

    // ------------------------------------------------------------------ 생성

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        store = GilannaeStore(this)
        welfare = WelfareRepository(this)
        family = FamilyNotificationHelper(this)

        store.wipeLegacySampleDataIfNeeded()
        refreshSavedData()
        ui.wakeEnabled = VoiceWakeService.isEnabled(this)

        // 기기를 다시 켜거나 앱을 새로 설치해 반복 알람이 지워졌을 수 있어, 앱을 열 때마다 다시 예약합니다.
        runCatching { MedicationAlarmScheduler.scheduleAll(this) }

        voice = VoiceAssistantManager(this, object : VoiceAssistantManager.Listener {
            override fun onListeningChanged(listening: Boolean) {
                ui.listening = listening
            }

            override fun onSpeakingChanged(speaking: Boolean) {
                ui.speaking = speaking
            }

            override fun onUserSpeech(text: String) {
                ui.lastHeard = text
                ui.notice = "들은 말: $text"
                handleUtterance(text)
            }

            override fun onSpeechFailed(reason: String) {
                ui.notice = reason
                handleSpeechFailure(reason)
            }

            override fun onTtsStatus(message: String) {
                ui.notice = message
            }
        })

        setContent { GilannaeApp(ui = ui, activity = this@MainActivity) }

        if (ui.wakeEnabled && hasAudioPermission()) {
            VoiceWakeService.start(this)
        }
        if (savedInstanceState == null && isVoiceLaunch(intent)) {
            intent.removeExtra(EXTRA_WOKE_BY_VOICE)
            startVoiceSession(withReminder = true)
        }
        // 바탕화면 위젯을 눌러 열렸으면 바로 음성 듣기부터 시작합니다. (v0.8.0)
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_AUTO_VOICE, false)) {
            intent.removeExtra(EXTRA_AUTO_VOICE)
            startVoiceSession(withReminder = false)
        }
        if (savedInstanceState == null) {
            handleMedicationAlarmIntent(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isVoiceLaunch(intent)) {
            intent.removeExtra(EXTRA_WOKE_BY_VOICE)
            startVoiceSession(withReminder = true)
        }
        if (intent.getBooleanExtra(EXTRA_AUTO_VOICE, false)) {
            intent.removeExtra(EXTRA_AUTO_VOICE)
            startVoiceSession(withReminder = false)
        }
        handleMedicationAlarmIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        VoiceWakeService.appInForeground = true
    }

    override fun onStop() {
        VoiceWakeService.appInForeground = false
        if (ui.wakeEnabled) VoiceWakeService.resume(this)
        super.onStop()
    }

    override fun onDestroy() {
        voice.shutdown()
        transitJob?.cancel()
        uiScope.cancel()
        super.onDestroy()
    }

    private fun isVoiceLaunch(intent: Intent?): Boolean {
        if (intent == null) return false
        if (intent.getBooleanExtra(EXTRA_WOKE_BY_VOICE, false)) return true
        return intent.action == Intent.ACTION_ASSIST || intent.action == "android.intent.action.VOICE_COMMAND"
    }

    // -------------------------------------------------------- 저장 데이터 새로고침

    private fun refreshSavedData() {
        ui.favoriteHospital = store.favoriteHospital()
        ui.medications = store.medications()
        ui.reminders = store.reminderMedications()
        ui.vitals = store.vitals()
        ui.familyVitalsLinked = store.isFamilyLinked()
        ui.preferredMapApp = store.preferredMapApp()

        // v0.8.0: 최근/자주 가는 곳·가족 단톡방·일정·반려동물·공금
        ui.recentPlaces = store.recentPlaces()
        ui.favoritePlaces = store.favoritePlaces()
        ui.familyChatUrl = store.familyChatUrl().orEmpty()
        ui.schedules = store.schedules()
        ui.petAppointments = store.petAppointments()
        ui.fundEntries = store.fundEntries()
        ui.fundBalance = store.fundBalance()

        // 로그인한 사용자가 있으면 생년월일로 만 나이를 계산해 복지 혜택에 바로 반영합니다.
        val profile = store.currentUser()
        ui.userProfile = profile
        ui.hasAccount = store.hasAccount()
        if (profile != null) {
            ui.birthYear = profile.birthDate.year
            ui.age = welfare.ageOfBirthDate(profile.birthDate)
        } else {
            ui.birthYear = store.birthYear()
            ui.age = welfare.ageOf(ui.birthYear)
        }
        applyBenefits(ui.birthYear, ui.age)

        ui.guardianSaved = family.hasGuardian()
        ui.familyRequests = family.requests()
        if (ui.guardianName.isBlank()) ui.guardianName = family.guardianName().orEmpty()
        if (ui.guardianPhone.isBlank()) ui.guardianPhone = AccountInput.phoneDigits(family.guardianPhone().orEmpty())
    }

    /**
     * 복지 혜택 목록을 다시 고릅니다.
     * 출생연도·나이·성별에 맞춰 국가건강검진·치과 스케일링·암검진을 맨 위에 넣고,
     * 나이 기준의 고정 혜택을 뒤에 붙입니다. 아직 안 받은 항목은 홈 배너에도 올립니다.
     */
    private fun applyBenefits(birthYear: Int, age: Int) {
        val gender = store.currentUser()?.gender.orEmpty()
        val list = welfare.benefitsForProfile(birthYear, age, gender)

        ui.checkupBenefit = welfare.checkupBenefit(birthYear)
        ui.benefits = list
        ui.notReceivedCount = list.count { welfare.statusOf(it.id) == BenefitStatus.NOT_RECEIVED }
        ui.receivedCount = list.count { welfare.statusOf(it.id) == BenefitStatus.RECEIVED }

        // 홈 배너는 먼저 챙길 것부터: 검진 → 스케일링 → 독감·폐렴구균 → 암검진 → 나머지
        val priority = listOf(
            "national_checkup", "dental_scaling", "flu_vaccine", "pneumococcus_vaccine",
            "cancer_stomach", "cancer_breast", "cancer_colorectal", "dental_implant"
        )
        ui.homeReminders = list
            .filter { it.remind && welfare.statusOf(it.id) == BenefitStatus.NOT_RECEIVED }
            .sortedBy { benefit ->
                val base = benefit.id.substringBeforeLast('_')
                priority.indexOf(base).let { if (it < 0) priority.size else it }
            }
            .map { HomeReminder(it.id, it.remindTitle.ifBlank { it.title }, it.remindDetail) }
    }

    /**
     * 복지 혜택을 고를 기준 나이.
     * 로그인 전에는 생년월일이 없어 출생연도로, 로그인 후에는 생년월일로 정확히 계산합니다.
     */
    private fun benefitAge(): Int {
        val profile = store.currentUser()
        return if (profile != null) welfare.ageOfBirthDate(profile.birthDate) else welfare.ageOf(store.birthYear())
    }

    // --------------------------------------------------------------- 음성 대화

    fun startVoiceSession(withReminder: Boolean = false) {
        requestAudioThen {
            retryCount = 0
            stage = Stage.DESTINATION
            ui.pendingDestination = null
            ui.page = "home"
            ui.pageHistory = emptyList()
            ui.notice = ""
            ui.lastHeard = ""

            val preface = if (withReminder) reminderPreface() else null
            val prompt = if (preface != null) {
                "$preface 필요하신 부분을 말씀해 주세요. 삐 소리 이후에 말씀하세요."
            } else {
                "네, 길안내입니다. 어디로 가실까요? 삐 소리 이후에 말씀해 주세요."
            }
            speakAndListen(prompt)
        }
    }

    /** 약이 곧 떨어지는지, 받지 않은 혜택이 있는지 먼저 알려 줍니다. */
    private fun reminderPreface(): String? {
        val parts = mutableListOf<String>()

        store.reminderMedications().forEach { med ->
            val left = med.daysLeft()
            val sentence = if (left > 0) {
                "어르신, 드시는 ${med.name}${subjectParticle(med.name)} ${left}일 뒤에 떨어집니다. 병원에 들러 처방받으세요."
            } else {
                "어르신, 드시는 ${med.name}${subjectParticle(med.name)} 오늘 다 떨어집니다. 병원에 들러 처방받으세요."
            }
            parts.add(sentence)
        }

        val notReceived = ui.notReceivedCount
        if (notReceived > 0) {
            parts.add("받으실 수 있는 혜택 중 ${notReceived}건을 아직 받지 않으셨어요.")
        }
        return if (parts.isEmpty()) null else parts.joinToString(" ")
    }

    private fun speakAndListen(prompt: String) {
        voice.speak(prompt) { voice.beepAndListen() }
    }

    private fun speakOnly(text: String) {
        voice.speak(text, null)
    }

    private fun handleSpeechFailure(reason: String) {
        if (retryCount >= 1) {
            stage = Stage.IDLE
            return
        }
        retryCount += 1
        val prompt = when (stage) {
            Stage.TRAVEL_MODE -> "$reason 대중교통으로 가실까요, 도보로 가실까요? 삐 소리 이후에 말씀하세요."
            Stage.PREFERRED_MAP -> "$reason 어떤 지도로 안내할지 다시 말씀해 주세요. 네이버지도, 카카오맵, 티맵, 구글지도 중에서 말씀하시면 됩니다. 삐 소리 이후에 말씀하세요."
            Stage.DESTINATION -> "$reason 다시 한 번 말씀해 주세요. 부천역까지 도보로 안내해줘, 처럼 말씀하시면 됩니다. 삐 소리 이후에 말씀하세요."
            else -> return
        }
        speakAndListen(prompt)
    }

    private fun handleUtterance(raw: String) {
        if (VoiceCommandParser.isCancel(raw)) {
            cancelConversation()
            return
        }

        // 슬롯 채우기 단계는 발화를 그대로 값으로 받습니다.
        when (stage) {
            Stage.HOSPITAL_NAME -> {
                retryCount = 0
                saveHospitalName(raw)
                return
            }
            Stage.MED_NAME -> {
                retryCount = 0
                handleMedicationNameSpoken(raw)
                return
            }
            Stage.MED_CONFIRM -> {
                retryCount = 0
                handleMedicationConfirmAnswer(raw)
                return
            }
            Stage.MED_DATE -> {
                val date = VoiceCommandParser.parseDate(raw)
                if (date == null) {
                    retryOrGiveUp(
                        prompt = "날짜를 알아듣지 못했어요. 오늘이면 오늘이라고, 아니면 12월 1일처럼 말씀해 주세요. 삐 소리 이후에 말씀하세요.",
                        giveUp = "약 등록을 멈췄어요. 다시 하시려면 약 등록이라고 말씀해 주세요."
                    )
                    return
                }
                retryCount = 0
                medDraft = medDraft.copy(prescribedDate = date)
                askMedicationDays()
                return
            }
            Stage.MED_DAYS -> {
                val days = VoiceCommandParser.parseDaysSupply(raw)
                if (days == null || days <= 0) {
                    retryOrGiveUp(
                        prompt = "며칠치인지 알아듣지 못했어요. 30일치처럼 말씀해 주세요. 삐 소리 이후에 말씀하세요.",
                        giveUp = "약 등록을 멈췄어요. 다시 하시려면 약 등록이라고 말씀해 주세요."
                    )
                    return
                }
                retryCount = 0
                medDraft = medDraft.copy(daysSupply = days)
                finishMedicationRegistration()
                return
            }
            Stage.PREFERRED_MAP -> {
                val app = VoiceCommandParser.parseMapApp(raw)
                if (app == null) {
                    retryOrGiveUp(
                        prompt = "네이버지도, 카카오맵, 티맵, 구글지도 중에서 말씀해 주세요. 삐 소리 이후에 말씀하세요.",
                        giveUp = "지도는 화면의 지도 변경 버튼에서 고르실 수 있어요."
                    )
                    return
                }
                retryCount = 0
                selectPreferredMap(app)
                return
            }
            else -> Unit
        }

        when (val command = VoiceCommandParser.parse(raw)) {
            is VoiceCommand.OpenPage -> openPage(command.page, command.label)
            is VoiceCommand.FindRoute -> showRoute(command.destination, command.mode)
            is VoiceCommand.SelectMapApp -> selectPreferredMap(command.app)
            VoiceCommand.ChangeMapApp -> askMapApp()
            is VoiceCommand.DestinationOnly -> askTravelMode(command.destination)
            is VoiceCommand.ModeOnly -> {
                val pending = ui.pendingDestination
                if (stage == Stage.TRAVEL_MODE && pending != null) {
                    showRoute(pending, command.mode)
                } else {
                    stage = Stage.DESTINATION
                    speakAndListen("어디로 가실까요? 부천역까지 대중교통으로 안내해줘, 처럼 목적지와 이동수단을 함께 말씀하셔도 됩니다. 삐 소리 이후에 말씀하세요.")
                }
            }
            is VoiceCommand.HospitalRoute -> handleHospitalRoute(command.mode)
            is VoiceCommand.CallTaxi -> openTaxiDialog(command.destination)
            is VoiceCommand.RegisterHospital -> {
                val name = command.hospitalName
                if (name == null) askHospitalName() else saveHospitalName(name)
            }
            is VoiceCommand.RegisterMedication -> {
                medDraft = MedicationDraft(command.name, command.prescribedDate, command.daysSupply)
                continueMedicationRegistration()
            }
            VoiceCommand.Goodbye -> cancelConversation()
            is VoiceCommand.Unknown -> {
                if (retryCount >= 1) {
                    stage = Stage.IDLE
                    speakOnly("다시 말씀하시려면 화면의 음성 버튼을 눌러 주세요.")
                } else {
                    retryCount += 1
                    speakAndListen("죄송해요, 잘 알아듣지 못했어요. 부천역까지 도보로 안내해줘, 처럼 말씀해 주세요. 삐 소리 이후에 말씀하세요.")
                }
            }
        }
    }

    private fun retryOrGiveUp(prompt: String, giveUp: String) {
        if (retryCount >= 1) {
            stage = Stage.IDLE
            speakOnly(giveUp)
        } else {
            retryCount += 1
            speakAndListen(prompt)
        }
    }

    private fun cancelConversation() {
        stage = Stage.IDLE
        medDraft = MedicationDraft()
        retryCount = 0
        voice.stopListening()
        speakOnly("네, 알겠습니다. 필요하실 때 다시 길안내라고 불러 주세요.")
    }

    // ------------------------------------------------------------- 경로 안내

    private fun askTravelMode(destination: String) {
        stage = Stage.TRAVEL_MODE
        ui.pendingDestination = destination
        ui.destination = destination
        ui.page = "home"
        speakAndListen("$destination 가는 길을 찾았습니다. 대중교통으로 가실까요, 도보로 가실까요? 삐 소리 이후 말씀해 주세요.")
    }

    /**
     * 목적지와 이동수단이 정해졌을 때 부르는 곳.
     * - 선호 지도 앱을 아직 고르지 않았으면 먼저 어떤 지도로 안내할지 묻고(삐 → 음성인식),
     *   고르면 저장한 뒤 곧바로 그 앱으로 안내합니다.
     * - 이미 고른 앱이 있으면 묻지 않고 바로 안내를 시작합니다.
     */
    fun showRoute(destination: String, mode: TravelMode) {
        ui.destination = destination
        ui.mode = mode
        ui.pendingDestination = destination
        ui.pendingMode = mode
        showPage("route")

        // 길안내를 할 때마다 최근 다녀온 곳에 저장합니다. (최대 10개, v0.8.0)
        saveRecentPlace(destination)

        // 목적지가 바뀌면 실시간 정보도 새로 받습니다.
        ui.selectedBusStop = null
        ui.subwayInfo = null
        ui.busArrivals = null
        ui.busCandidates = emptyList()
        refreshTransit()

        val preferred = store.preferredMapApp()
        if (preferred == null) {
            stage = Stage.PREFERRED_MAP
            retryCount = 0
            speakAndListen(PREFERRED_MAP_QUESTION)
            return
        }

        stage = Stage.IDLE
        retryCount = 0
        // 안내 멘트는 소리로만 읽고, 다 읽기를 기다리지 않고 곧바로 지도 앱을 엽니다. (v0.7.1)
        speakOnly("${destination}까지 ${spokenModeLabel(mode)} 안내를 시작합니다.")
        openMap(destination, mode, preferred)
    }

    /**
     * 선호 지도 앱을 기억해 두고, 안내 중이던 길이 있으면 그 앱으로 바로 안내합니다.
     * 화면(지도 변경 버튼)·음성("티맵으로 바꿔줘") 모두 여기로 들어옵니다.
     */
    fun selectPreferredMap(app: PreferredMapApp) {
        store.setPreferredMapApp(app)
        ui.preferredMapApp = app
        ui.mapAppDialogOpen = false
        stage = Stage.IDLE
        retryCount = 0

        val destination = ui.pendingDestination ?: ui.destination
        val onRouteScreen = ui.page == "route" && destination.isNotBlank()
        if (!onRouteScreen) {
            speakOnly("이제부터는 ${mapAppWithParticle(app)} 안내해 드립니다.")
            return
        }
        speakOnly("다음부터는 ${mapAppWithParticle(app)} 안내해 드립니다.")
        openMap(destination, ui.pendingMode, app)
    }

    /** 화면의 지도 변경 버튼·"지도 변경" 발화 → 어떤 지도인지 묻습니다. */
    fun askMapApp() {
        requestAudioThen {
            stage = Stage.PREFERRED_MAP
            retryCount = 0
            if (ui.page == "route") {
                ui.pendingDestination = ui.destination
                ui.pendingMode = ui.mode
            }
            speakAndListen(PREFERRED_MAP_QUESTION)
        }
    }

    /** "네이버지도로" / "티맵으로" 처럼 받침에 맞는 조사를 붙입니다. */
    private fun mapAppWithParticle(app: PreferredMapApp): String = app.label + if (hasFinalConsonant(app.label)) "으로" else "로"

    fun openMapAppPicker() {
        ui.mapAppDialogOpen = true
    }

    fun changeMode(mode: TravelMode) {
        ui.mode = mode
        ui.pendingMode = mode
        if (mode == TravelMode.WALK) {
            transitJob?.cancel()
            ui.transitLoading = false
        } else {
            refreshTransit()
        }
        speakOnly("${ui.destination}까지 ${spokenModeLabel(mode)} 가는 길로 다시 안내합니다.")
    }

    // ------------------------------------------------- 실시간 대중교통 (v0.6.0)

    /**
     * 가는 길 화면에서 지하철 이번 차·다음 차·막차와 버스 도착정보를 받아 옵니다.
     * 인터넷이 없거나 인증키·서비스에 문제가 있어도 앱은 멈추지 않고 안내 문구만 보여 줍니다.
     */
    fun refreshTransit() {
        val destination = ui.destination.trim()
        val mode = ui.mode
        if (destination.isEmpty() || mode == TravelMode.WALK) {
            ui.transitLoading = false
            return
        }

        transitJob?.cancel()
        ui.transitLoading = true
        ui.transitNotice = ""

        val wantSubway = mode == TravelMode.SUBWAY || mode == TravelMode.TRANSIT
        val wantBus = mode == TravelMode.BUS || mode == TravelMode.TRANSIT
        val api = PublicTransitApi(store.tagoApiKey())
        val appContext = applicationContext
        val keepStop = ui.selectedBusStop
        val fetchedAt = LocalDateTime.now()
        val fetchedMinute = fetchedAt.hour * 60 + fetchedAt.minute

        transitJob = uiScope.launch {
            val subwayOutcome: TransitOutcome<SubwayTransitInfo>? = if (wantSubway) {
                withContext(Dispatchers.IO) { api.subwayInfo(destination, fetchedAt) }
            } else {
                null
            }
            if (!isActive) return@launch

            val candidates: List<BusStop> = if (wantBus) {
                withContext(Dispatchers.IO) {
                    PublicTransitApi.searchBusStops(appContext, destination, limit = 3)
                }
            } else {
                emptyList()
            }
            val stop = keepStop?.takeIf { kept -> candidates.any { it.id == kept.id } }
                ?: candidates.firstOrNull()

            val busOutcome: TransitOutcome<BusStopArrivals>? = if (wantBus && stop != null) {
                withContext(Dispatchers.IO) { api.busArrivals(appContext, stop) }
            } else {
                null
            }
            if (!isActive) return@launch

            ui.transitLoading = false
            ui.transitFetchedMinute = fetchedMinute
            ui.transitUpdatedAt = PublicTransitApi.clockText(fetchedMinute)
            ui.busCandidates = candidates
            ui.selectedBusStop = stop

            val notices = mutableListOf<String>()

            when (subwayOutcome) {
                is TransitOutcome.Ok -> ui.subwayInfo = subwayOutcome.data
                is TransitOutcome.Fail -> {
                    ui.subwayInfo = null
                    notices.add(subwayOutcome.message)
                }
                null -> Unit
            }

            if (wantBus) {
                when (busOutcome) {
                    is TransitOutcome.Ok -> ui.busArrivals = busOutcome.data
                    is TransitOutcome.Fail -> {
                        ui.busArrivals = null
                        notices.add(busOutcome.message)
                    }
                    null -> {
                        ui.busArrivals = null
                        if (candidates.isEmpty() && mode == TravelMode.BUS) {
                            notices.add("'$destination' 이름으로 부천시 버스 정류소를 찾지 못했어요. 정류소 이름을 조금 더 자세히 말씀해 주세요.")
                        }
                    }
                }
            } else {
                ui.busArrivals = null
            }

            ui.transitNotice = notices.distinct().joinToString("\n")
            announceLastTransitIfNeeded()
        }
    }

    /** 버스 정류소를 다른 곳으로 바꿉니다. */
    fun selectBusStop(stop: BusStop) {
        if (ui.selectedBusStop?.id == stop.id) return
        ui.selectedBusStop = stop
        ui.busArrivals = null
        ui.transitLoading = true
        val api = PublicTransitApi(store.tagoApiKey())
        val appContext = applicationContext
        transitJob?.cancel()
        transitJob = uiScope.launch {
            val outcome = withContext(Dispatchers.IO) { api.busArrivals(appContext, stop) }
            if (!isActive) return@launch
            ui.transitLoading = false
            when (outcome) {
                is TransitOutcome.Ok -> ui.busArrivals = outcome.data
                is TransitOutcome.Fail -> {
                    ui.busArrivals = null
                    ui.transitNotice = outcome.message
                }
            }
        }
    }

    /** 막차가 30분 안이면 소리로도 알려 줍니다. (같은 목적지에서는 한 번만) */
    private fun announceLastTransitIfNeeded() {
        var speech: String? = null
        val info = ui.subwayInfo
        val direction = info?.lastSoonDirection
        if (info != null && direction != null) {
            val tail = direction.minutesToLast?.takeIf { it > 0 }?.let { "막차까지 ${it}분 남았습니다." }
                ?: "오늘 마지막 차입니다."
            speech = "오늘 마지막 교통수단이 곧 도착합니다. ${info.station.displayName} ${direction.titleText} $tail"
        } else if (ui.mode == TravelMode.BUS && ui.busArrivals?.routes.isNullOrEmpty() && ui.busArrivals != null) {
            speech = "오늘 마지막 교통수단이 곧 도착합니다. 지금은 오는 버스가 없어요. 막차가 지났을 수 있습니다."
        }
        if (speech == null) return
        val key = "${ui.destination}|${ui.mode.name}|${LocalDate.now()}"
        if (transitWarnedFor == key) return
        transitWarnedFor = key
        speakOnly(speech)
    }

    fun openTagoKeyDialog() {
        ui.tagoKeyDraft = store.customTagoKey().orEmpty()
        ui.tagoKeyDialogOpen = true
    }

    /** 인증키를 기기에 저장하고 바로 다시 조회합니다. 빈 값이면 빌드에 넣은 키로 돌아갑니다. */
    fun saveTagoKey(key: String) {
        store.setCustomTagoKey(key)
        ui.tagoKeyDialogOpen = false
        ui.tagoKeyDraft = ""
        ui.notice = if (key.isBlank()) "인증키를 지우고 기본 키로 돌아갔어요." else "인증키를 이 기기에 저장했어요."
        refreshTransit()
    }

    fun goHome() {
        ui.page = "home"
        ui.pageTab = ""
        ui.pageHistory = emptyList()
        stage = Stage.IDLE
        voice.stopListening()
    }

    private fun handleHospitalRoute(mode: TravelMode?) {
        val hospital = store.favoriteHospital()
        if (hospital == null) {
            stage = Stage.DESTINATION
            speakAndListen("아직 자주 가는 병원이 등록되어 있지 않아요. 병원 이름을 말씀하시면 등록할 수 있어요. 예를 들어 순천향대 병원 자주 가는 병원으로 등록해줘, 라고 말씀해 주세요. 삐 소리 이후에 말씀하세요.")
            return
        }
        if (mode == null) askTravelMode(hospital) else showRoute(hospital, mode)
    }

    // ----------------------------------------------------------- 자주 가는 병원

    fun startHospitalRegistration() {
        requestAudioThen { askHospitalName() }
    }

    private fun askHospitalName() {
        stage = Stage.HOSPITAL_NAME
        retryCount = 0
        speakAndListen("등록할 병원 이름을 말씀해 주세요. 삐 소리 이후에 말씀하세요.")
    }

    private fun saveHospitalName(raw: String) {
        val name = raw.trim().trim('.', ',', '?', '!').trim()
        if (name.length < 2) {
            retryOrGiveUp(
                prompt = "병원 이름을 다시 말씀해 주세요. 예를 들어 순천향대 병원, 이라고 말씀하세요. 삐 소리 이후에 말씀하세요.",
                giveUp = "병원 등록을 멈췄어요. 다시 하시려면 병원 등록이라고 말씀해 주세요."
            )
            return
        }
        store.saveFavoriteHospital(name)
        refreshSavedData()
        stage = Stage.IDLE
        speakOnly("${name}${objectParticle(name)} 자주 가는 병원으로 등록했습니다. 병원에 가는 길이라고 말씀하시면 바로 안내해 드립니다.")
    }

    // -------------------------------------------------------------- 복용약 등록

    fun startMedicationRegistration() {
        requestAudioThen { askMedicationName() }
    }

    private fun askMedicationName() {
        medDraft = MedicationDraft()
        stage = Stage.MED_NAME
        retryCount = 0
        ui.medicationConfirm = null
        speakAndListen("등록할 약 이름을 말씀해 주세요. 삐 소리 이후에 말씀하세요.")
    }

    /**
     * 음성으로 약 이름을 말했을 때.
     * 바로 저장하지 않고 사전에서 찾아 확인 카드를 먼저 띄웁니다.
     * 사전에 없거나 발음이 비슷한 약이 있으면 [MedicationDictionary] 가 보정해 줍니다.
     */
    private fun handleMedicationNameSpoken(raw: String) {
        val heard = raw.trim().trim('.', ',', '?', '!').trim()
        if (heard.isEmpty()) {
            retryOrGiveUp(
                prompt = "약 이름을 다시 말씀해 주세요. 예를 들어 심바스테롤, 이라고 말씀하세요. 삐 소리 이후에 말씀하세요.",
                giveUp = "약 등록을 멈췄어요. 다시 하시려면 약 등록이라고 말씀해 주세요."
            )
            return
        }
        val match = MedicationDictionary.lookup(heard)
        medDraft = medDraft.copy(
            name = match?.drug?.name ?: heard,
            purpose = match?.drug?.purpose.orEmpty(),
            dailyDoses = 1,
            alarmEnabled = true,
            prescribedDate = null,
            daysSupply = null,
            heardAs = heard,
            fromDictionary = match != null
        )
        showMedicationConfirm()
    }

    /** 확인 카드에 "맞아" / "응" 이라고 답했는지, 다른 약을 말했는지 알아듣습니다. */
    private fun handleMedicationConfirmAnswer(raw: String) {
        val text = raw.replace(" ", "").trim('.', ',', '?', '!', '~')
        val yesWords = listOf("맞아", "맞아요", "맞습니다", "맞어", "응", "네", "예", "그래", "그래요", "등록", "좋아", "오케이")
        val noWords = listOf("아니", "아니요", "아뇨", "아냐", "틀려", "틀렸", "고쳐", "고칠", "수정", "다시")
        val yes = yesWords.any { word -> text == word || (word.length >= 2 && text.startsWith(word)) }
        val no = noWords.any { word -> text == word || (word.length >= 2 && text.startsWith(word)) }
        when {
            yes -> confirmMedicationDraft()
            no -> {
                ui.medicationConfirm = null
                medDraft = MedicationDraft()
                speakOnly("알겠습니다. 약 이름을 다시 말씀해 주세요.")
                askMedicationName()
            }
            else -> handleMedicationNameSpoken(raw)
        }
    }

    /** 확인 카드에 보여 주고 읽어 줄 문장 */
    private fun medicationConfirmSpeech(confirm: MedicationConfirmUi): String {
        val purposeText = confirm.purpose.trim().ifBlank { "잘 모르겠습니다. 직접 적어 주세요" }
        val head = if (confirm.heardAs.isNotBlank() && confirm.heardAs != confirm.name) {
            "혹시 ${confirm.heardAs}라고 하셨나요? ${confirm.name} 맞으신가요?"
        } else {
            "${confirm.name} 맞으신가요?"
        }
        val slots = confirm.timeSlots.ifEmpty { defaultTimeSlotsFor(confirm.dailyDoses) }.joinToString("·")
        return "$head 효능은 ${purposeText}입니다. 복용은 하루 ${confirm.dailyDoses}번, " +
            "$slots ${confirm.mealTiming}, ${MedicationAlarmScheduler.timesText(confirm.dailyDoses)} 알림입니다. " +
            "맞으면 맞아요, 라고 말씀해 주세요."
    }

    /** 등록 전 확인 카드를 띄우고 TTS 로 읽어 줍니다. (저장은 [confirmMedicationDraft] 에서) */
    private fun showMedicationConfirm(listenForAnswer: Boolean = true) {
        val name = medDraft.name?.trim().orEmpty()
        if (name.isEmpty()) {
            askMedicationName()
            return
        }
        val doses = medDraft.dailyDoses.coerceIn(1, 3)
        val slots = medDraft.timeSlots.ifEmpty { defaultTimeSlotsFor(doses) }
        val confirm = MedicationConfirmUi(
            name = name,
            purpose = medDraft.purpose.trim(),
            dailyDoses = doses,
            heardAs = medDraft.heardAs,
            prescribedDate = medDraft.prescribedDate ?: LocalDate.now(),
            daysSupply = medDraft.daysSupply?.takeIf { it > 0 } ?: 30,
            mealTiming = medDraft.mealTiming,
            timeSlots = slots
        )
        ui.medicationConfirm = confirm
        stage = Stage.MED_CONFIRM
        retryCount = 0
        val speech = medicationConfirmSpeech(confirm)
        // 음성으로 등록하던 중이면 삐 소리 뒤에 "맞아요" 라고 답할 수 있게 바로 듣습니다.
        if (listenForAnswer) speakAndListen(speech) else speakOnly(speech)
        // 내장 사전에 있든 없든, 식약처에서 업체·전문/일반·효능·복용 방법을 받아 확인 카드를 채웁니다.
        // (미승인·오프라인은 조용히 건너뛰고 내장 사전·직접 입력으로 이어 갑니다)
        lookupDrugInfoOnline(name)
    }

    /** 식약처에서 약 정보를 찾으면 열려 있는 확인 카드에 바로 채워 넣습니다. */
    private fun lookupDrugInfoOnline(name: String) {
        val key = store.tagoApiKey()
        if (key.isBlank()) return
        uiScope.launch {
            val result = withContext(Dispatchers.IO) { MedicationInfoApi.fetch(key, name) }
            val drug = result.drug ?: return@launch
            val confirm = ui.medicationConfirm ?: return@launch
            if (confirm.editing || confirm.name != name) return@launch

            // 내장 사전에 효능이 없을 때만 식약처 요약으로 채우고, 있으면 함께 보여 줍니다.
            val purpose = confirm.purpose.ifBlank { drug.purpose }
            val doses = if (confirm.purpose.isBlank()) {
                drug.dailyDoses?.coerceIn(1, 3) ?: confirm.dailyDoses
            } else {
                confirm.dailyDoses
            }
            ui.medicationConfirm = confirm.copy(
                purpose = purpose,
                dailyDoses = doses,
                mealTiming = drug.mealTiming ?: confirm.mealTiming,
                timeSlots = drug.timeSlots.ifEmpty { confirm.timeSlots },
                doseHint = doseHintText(drug.dailyDoses, drug.mealTiming, drug.timeSlots),
                company = drug.company,
                otcType = drug.otcType,
                licenseName = drug.name.takeIf {
                    MedicationDictionary.normalize(it) != MedicationDictionary.normalize(confirm.name)
                }.orEmpty(),
                apiNote = if (confirm.purpose.isNotBlank() && drug.purpose.isNotBlank() && drug.purpose != confirm.purpose) {
                    "식약처 효능: ${drug.purpose}"
                } else {
                    ""
                }
            )
            medDraft = medDraft.copy(
                purpose = purpose,
                dailyDoses = doses,
                mealTiming = drug.mealTiming ?: medDraft.mealTiming,
                timeSlots = drug.timeSlots.ifEmpty { medDraft.timeSlots }
            )
            ui.notice = result.message
        }
    }

    /** [맞아요, 등록] — 확인한 내용으로 등록을 이어 갑니다. */
    fun confirmMedicationDraft() {
        val confirm = ui.medicationConfirm ?: return
        ui.medicationConfirm = null
        // 버튼으로 "맞아요" 를 눌렀을 때 마이크가 같은 말을 다시 듣지 않게 멈춥니다.
        voice.stopListening()
        medDraft = medDraft.copy(
            name = confirm.name.trim(),
            purpose = confirm.purpose.trim(),
            dailyDoses = confirm.dailyDoses.coerceIn(1, 3),
            mealTiming = confirm.mealTiming,
            timeSlots = if (confirm.timeSlots.isEmpty()) defaultTimeSlotsFor(confirm.dailyDoses)
                else confirm.timeSlots
        )
        stage = Stage.IDLE
        if (medDraft.name.isNullOrBlank()) {
            speakOnly("약 이름을 입력해 주세요.")
            askMedicationName()
            return
        }
        if (medDraft.prescribedDate == null) {
            askMedicationDate()
            return
        }
        if ((medDraft.daysSupply ?: 0) <= 0) {
            askMedicationDays()
            return
        }
        finishMedicationRegistration()
    }

    /** [이름·내용 고치기] */
    fun startEditingMedicationConfirm() {
        ui.medicationConfirm = ui.medicationConfirm?.copy(editing = true)
    }

    fun updateMedicationConfirmName(value: String) {
        ui.medicationConfirm = ui.medicationConfirm?.copy(name = value)
    }

    fun updateMedicationConfirmPurpose(value: String) {
        ui.medicationConfirm = ui.medicationConfirm?.copy(purpose = value)
    }

    fun updateMedicationConfirmDoses(doses: Int) {
        val confirm = ui.medicationConfirm ?: return
        val safe = doses.coerceIn(1, 3)
        ui.medicationConfirm = confirm.copy(
            dailyDoses = safe,
            timeSlots = if (confirm.timeSlots.size == safe) confirm.timeSlots else defaultTimeSlotsFor(safe)
        )
    }

    /** 확인 카드에서 식전/식후를 바꿉니다. (v0.8.0) */
    fun updateMedicationConfirmMealTiming(value: String) {
        ui.medicationConfirm = ui.medicationConfirm?.copy(mealTiming = value)
    }

    /** 확인 카드에서 아침·점심·저녁·자기전을 켜고 끕니다. (v0.8.0) */
    fun toggleMedicationConfirmSlot(slot: String) {
        val confirm = ui.medicationConfirm ?: return
        val current = confirm.timeSlots.toMutableList()
        if (current.contains(slot)) current.remove(slot) else current.add(slot)
        val ordered = Medication.SLOT_ORDER.filter { it in current }
        ui.medicationConfirm = confirm.copy(timeSlots = ordered)
    }

    /** 고친 내용을 반영하고 다시 확인 카드로 돌아갑니다. (고친 이름도 사전에서 다시 찾아 봅니다) */
    fun applyMedicationConfirmEdit() {
        val confirm = ui.medicationConfirm ?: return
        val name = confirm.name.trim()
        if (name.isEmpty()) {
            announce("약 이름을 입력해 주세요.")
            return
        }
        val match = MedicationDictionary.lookup(name)
        val purpose = if (confirm.purpose.isBlank() && match != null) match.drug.purpose else confirm.purpose.trim()
        val updated = confirm.copy(
            name = match?.drug?.name ?: name,
            purpose = purpose,
            heardAs = "",
            editing = false
        )
        ui.medicationConfirm = updated
        medDraft = medDraft.copy(
            name = updated.name,
            purpose = updated.purpose,
            dailyDoses = updated.dailyDoses,
            heardAs = "",
            fromDictionary = match != null
        )
        // 고친 이름으로 식약처에서 업체·전문 구분을 다시 채웁니다.
        lookupDrugInfoOnline(updated.name)
        speakOnly(medicationConfirmSpeech(updated))
    }

    fun dismissMedicationConfirm() {
        ui.medicationConfirm = null
        if (stage == Stage.MED_CONFIRM) {
            stage = Stage.IDLE
            medDraft = MedicationDraft()
            speakOnly("약 등록을 멈췄어요. 다시 하시려면 약 등록이라고 말씀해 주세요.")
        }
    }

    // ------------------------------------------------- 약 직접 입력 등록 (v0.7.2)

    fun openMedicationForm() {
        voice.stopListening()
        stage = Stage.IDLE
        medDraft = MedicationDraft()
        ui.medicationConfirm = null
        ui.medicationEditingName = null
        ui.medicationForm = MedicationFormUi()
    }

    /** 저장된 약 카드의 [수정] — 지금 값을 그대로 넣어 열어 줍니다. */
    fun editMedication(name: String) {
        val med = store.medications().firstOrNull { it.name == name } ?: return
        voice.stopListening()
        stage = Stage.IDLE
        medDraft = MedicationDraft()
        ui.medicationConfirm = null
        ui.medicationEditingName = med.name
        ui.medicationForm = MedicationFormUi(
            name = med.name,
            purpose = med.purpose,
            dailyDoses = med.doses(),
            prescribedDate = med.prescribedDateText(),
            daysSupply = med.daysSupply.toString(),
            alarmEnabled = med.alarmEnabled,
            mealTiming = med.mealText(),
            timeSlots = med.slots(),
            slotsTouched = true
        )
    }

    fun dismissMedicationForm() {
        ui.medicationForm = null
        ui.medicationEditingName = null
    }

    fun updateMedicationForm(update: (MedicationFormUi) -> MedicationFormUi) {
        ui.medicationForm = ui.medicationForm?.let(update)
    }

    // ------------------------------------------------ 약 이름 자동완성 (v0.7.4)

    /**
     * 약 이름을 넣는 동안 부릅니다.
     * - 내장 사전 후보(최대 3개)는 바로 띄우고,
     * - 식약처 전문의약품 허가정보는 300ms 기다렸다가(디바운스) 최대 5개를 더 가져옵니다.
     */
    fun searchMedicationSuggestions(raw: String) {
        val form = ui.medicationForm ?: return
        val query = raw.trim()
        medicationSuggestJob?.cancel()

        if (query.length < 2) {
            if (form.suggestions.isNotEmpty() || form.suggestBusy) {
                ui.medicationForm = form.copy(suggestions = emptyList(), suggestBusy = false)
            }
            return
        }

        val local = MedicationDictionary.suggestions(query, 3).map { drug ->
            DrugSuggestion(
                name = drug.name,
                purpose = drug.purpose,
                otcType = drug.category,
                dailyDoses = drug.dailyDoses,
                mealTiming = drug.mealTiming,
                timeSlots = drug.timeSlots
            )
        }
        ui.medicationForm = form.copy(suggestions = local, suggestBusy = true)

        val key = store.tagoApiKey()
        if (key.isBlank()) {
            ui.medicationForm = ui.medicationForm?.copy(suggestBusy = false)
            return
        }
        medicationSuggestJob = uiScope.launch {
            delay(300)
            val remote = withContext(Dispatchers.IO) { MedicationInfoApi.suggest(key, query, 5) }
            val current = ui.medicationForm ?: return@launch
            if (current.name.trim() != query) return@launch
            // 내장 사전 후보를 먼저, 그 뒤에 식약처 제품 후보를 붙입니다.
            val byName = LinkedHashMap<String, DrugSuggestion>()
            (current.suggestions + remote).forEach { suggestion ->
                val keyName = MedicationDictionary.normalize(suggestion.name)
                byName.putIfAbsent(keyName.ifBlank { suggestion.name }, suggestion)
            }
            ui.medicationForm = current.copy(suggestions = byName.values.toList(), suggestBusy = false)
        }
    }

    /** 자동완성 후보를 눌렀을 때: 이름·효능·복용 횟수를 바로 채우고 목록을 닫습니다. */
    fun applyMedicationSuggestion(suggestion: DrugSuggestion) {
        val form = ui.medicationForm ?: return
        val fromApi = suggestion.company.isNotBlank() || suggestion.otcType == "전문의약품"
        val filledName = if (fromApi) shortProductName(suggestion.name) else suggestion.name
        // v0.8.0: 하루 횟수·식전식후·시간대를 찾은 대로 바로 체크합니다.
        val doses = suggestion.dailyDoses?.coerceIn(1, 3)
        val meal = suggestion.mealTiming
        val slots = if (suggestion.timeSlots.isNotEmpty()) suggestion.timeSlots
            else if (doses != null) defaultTimeSlotsFor(doses) else emptyList()
        val hint = doseHintText(doses, meal, slots, if (fromApi) "식약처 안내 기준" else "내장 사전 기준")
        ui.medicationForm = form.copy(
            name = filledName.ifBlank { suggestion.name },
            purpose = suggestion.purpose.ifBlank { form.purpose },
            dailyDoses = doses ?: form.dailyDoses,
            mealTiming = meal ?: form.mealTiming,
            timeSlots = slots.ifEmpty { form.timeSlots },
            slotsTouched = false,
            doseHint = hint,
            doseHintFromApi = hint.isNotBlank(),
            nameTouched = false,
            suggestions = emptyList(),
            suggestBusy = false,
            lookupBusy = false,
            company = suggestion.company,
            otcType = suggestion.otcType,
            lookupNote = if (fromApi) {
                buildLookupNote(
                    suggestion.name, suggestion.company, suggestion.otcType,
                    suggestion.purpose.takeIf { form.purpose.isBlank() }.orEmpty(),
                    suggestion.dailyDoses, "식약처 전문의약품 허가정보"
                )
            } else {
                ""
            },
            error = ""
        )
    }

    /**
     * "✅ 식약처 안내 기준: 하루 2번 · 아침·저녁 · 식후로 자동 선택됨"
     * 아무 것도 못 찾았으면 빈 문자열.
     */
    private fun doseHintText(
        doses: Int?,
        meal: String?,
        slots: List<String>,
        source: String = "식약처 안내 기준"
    ): String {
        val parts = mutableListOf<String>()
        if (doses != null) parts.add("하루 ${doses}번")
        if (slots.isNotEmpty()) parts.add(slots.joinToString("·"))
        if (!meal.isNullOrBlank() && meal != Medication.MEAL_ANY) parts.add(meal)
        if (parts.isEmpty()) return ""
        return "✅ $source: " + parts.joinToString(" · ") + "으로 자동 선택됨"
    }

    /** 🔍 약 정보 조회: 입력한 이름으로 식약처에서 효능·업체·복용 횟수를 받아 옵니다. */
    fun lookupMedicationForForm() {
        val form = ui.medicationForm ?: return
        val name = form.name.trim()
        if (name.isEmpty()) {
            ui.medicationForm = form.copy(error = "약 이름을 입력해 주세요.")
            return
        }
        if (form.lookupBusy) return
        ui.medicationForm = form.copy(lookupBusy = true, lookupNote = "", error = "")
        uiScope.launch {
            val key = store.tagoApiKey()
            val result = withContext(Dispatchers.IO) { MedicationInfoApi.fetch(key, name) }
            val current = ui.medicationForm ?: return@launch
            if (current.name.trim() != name) return@launch
            val drug = result.drug
            ui.medicationForm = if (drug == null) {
                current.copy(
                    lookupBusy = false,
                    lookupNote = result.message.ifBlank { "'$name' 를 식약처에서 찾지 못했어요" }
                )
            } else {
                val note = buildLookupNote(
                    drug.name, drug.company, drug.otcType, drug.purpose, drug.dailyDoses, drug.source
                ) + if (MedicationDictionary.normalize(drug.name) != MedicationDictionary.normalize(name)) {
                    "\n허가명: ${drug.name}"
                } else {
                    ""
                }
                val doses = drug.dailyDoses?.coerceIn(1, 3)
                val slots = if (drug.timeSlots.isNotEmpty()) drug.timeSlots
                    else if (doses != null) defaultTimeSlotsFor(doses) else emptyList()
                val hint = doseHintText(doses, drug.mealTiming, slots)
                current.copy(
                    lookupBusy = false,
                    purpose = drug.purpose.ifBlank { current.purpose },
                    dailyDoses = doses ?: current.dailyDoses,
                    mealTiming = drug.mealTiming ?: current.mealTiming,
                    timeSlots = slots.ifEmpty { current.timeSlots },
                    slotsTouched = false,
                    doseHint = hint,
                    doseHintFromApi = hint.isNotBlank(),
                    lookupNote = note,
                    nameTouched = false,
                    suggestions = emptyList(),
                    suggestBusy = false
                )
            }
        }
    }

    /** 조회 결과를 입력칸 아래에 보여 줄 한 덩어리 글로 만듭니다. */
    private fun buildLookupNote(
        licenseName: String,
        company: String,
        otcType: String,
        purpose: String,
        dailyDoses: Int?,
        source: String
    ): String {
        val lines = mutableListOf<String>()
        val who = listOf(company, otcType).filter { it.isNotBlank() }.joinToString(" · ")
        if (who.isNotBlank()) lines.add(who)
        if (purpose.isNotBlank()) lines.add("효능: $purpose")
        val doses = dailyDoses?.coerceIn(1, 3)
        if (doses != null) lines.add("하루 $doses" + "번 복용 (용법·용량에서 찾음)")
        if (lines.isNotEmpty() && source.isNotBlank()) lines.add(source)
        return lines.joinToString("\n")
    }

    /** "심바스테롤정20밀리그람(심바스타틴)" → "심바스테롤정20밀리그람" (카드에 읽기 좋게) */
    private fun shortProductName(fullName: String): String {
        val trimmed = fullName.substringBefore('(').trim()
        return trimmed.ifBlank { fullName.trim() }
    }

    /** 직접 입력한 내용도 바로 저장하지 않고 확인 카드를 거칩니다. */
    fun submitMedicationForm() {
        val form = ui.medicationForm ?: return
        val name = form.name.trim()
        if (name.isEmpty()) {
            ui.medicationForm = form.copy(error = "약 이름을 입력해 주세요.")
            return
        }
        val date = VoiceCommandParser.parseDate(form.prescribedDate) ?: LocalDate.now()
        val days = form.daysSupply.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 } ?: 30
        val match = MedicationDictionary.lookup(name)
        medDraft = MedicationDraft(
            name = match?.drug?.name ?: name,
            prescribedDate = date,
            daysSupply = days,
            purpose = if (form.purpose.isBlank()) match?.drug?.purpose.orEmpty() else form.purpose.trim(),
            dailyDoses = form.dailyDoses.coerceIn(1, 3),
            alarmEnabled = form.alarmEnabled,
            heardAs = if (match != null && match.drug.name != name) name else "",
            fromDictionary = match != null,
            originalName = ui.medicationEditingName,
            mealTiming = form.mealTiming,
            timeSlots = form.timeSlots.ifEmpty { defaultTimeSlotsFor(form.dailyDoses) }
        )
        ui.medicationForm = null
        ui.medicationEditingName = null
        // 화면에서 직접 입력했으므로 마이크를 켜지 않고 읽어 주기만 합니다.
        showMedicationConfirm(listenForAnswer = false)
    }

    /** 약 카드의 알림 스위치 */
    fun toggleMedicationAlarm(name: String, enabled: Boolean) {
        val med = store.medications().firstOrNull { it.name == name } ?: return
        store.setMedicationAlarm(name, enabled)
        MedicationAlarmScheduler.schedule(this, med.copy(alarmEnabled = enabled))
        if (enabled) ensureNotificationPermission(quiet = false)
        refreshSavedData()
        announce(
            if (enabled) "${name} 복용 알림을 켰습니다. ${MedicationAlarmScheduler.timesText(med)}에 알려 드려요."
            else "${name} 복용 알림을 껐습니다."
        )
    }

    /** 약 카드의 삭제 */
    fun deleteMedication(name: String) {
        store.removeMedication(name)
        MedicationAlarmScheduler.cancel(this, name)
        refreshSavedData()
        announce("${name}${objectParticle(name)} 복용약 목록에서 지웠습니다.")
    }

    private fun askMedicationDate() {
        stage = Stage.MED_DATE
        retryCount = 0
        speakAndListen("처방받은 날짜를 말씀해 주세요. 오늘이면 오늘이라고, 아니면 12월 1일처럼 말씀하세요. 삐 소리 이후에 말씀하세요.")
    }

    private fun askMedicationDays() {
        stage = Stage.MED_DAYS
        retryCount = 0
        speakAndListen("며칠치 약인가요? 30일치처럼 말씀해 주세요. 삐 소리 이후에 말씀하세요.")
    }

    private fun continueMedicationRegistration() {
        if (medDraft.name.isNullOrBlank()) {
            askMedicationName()
            return
        }
        // 발화에서 뽑은 약 이름도 사전에서 찾아 효능·발음 보정을 채웁니다.
        if (medDraft.purpose.isBlank() && !medDraft.fromDictionary) {
            val spoken = medDraft.name.orEmpty()
            MedicationDictionary.lookup(spoken)?.let { match ->
                medDraft = medDraft.copy(
                    name = match.drug.name,
                    purpose = match.drug.purpose,
                    heardAs = spoken,
                    fromDictionary = true
                )
            }
        }
        // 음성·한 번에 말한 등록 모두, 바로 저장하지 않고 사전 확인 카드를 먼저 보여 줍니다.
        showMedicationConfirm()
    }

    private fun finishMedicationRegistration() {
        val name = medDraft.name?.trim().orEmpty()
        val date = medDraft.prescribedDate
        val days = medDraft.daysSupply
        if (name.isEmpty() || date == null || days == null || days <= 0) {
            askMedicationName()
            return
        }
        val medication = Medication(
            name = name,
            prescribedDate = date,
            daysSupply = days,
            purpose = medDraft.purpose.trim(),
            dailyDoses = medDraft.dailyDoses.coerceIn(1, 3),
            alarmEnabled = medDraft.alarmEnabled,
            mealTiming = medDraft.mealTiming,
            timeSlots = medDraft.timeSlots.ifEmpty { defaultTimeSlotsFor(medDraft.dailyDoses) }
        )
        // 이름을 바꿔 저장하는 경우 예전 이름의 약과 알람을 지우고 새 이름으로 넣습니다.
        val original = medDraft.originalName
        if (!original.isNullOrBlank() && original != medication.name) {
            store.removeMedication(original)
            MedicationAlarmScheduler.cancel(this, original)
        }
        store.saveMedication(medication)
        MedicationAlarmScheduler.schedule(this, medication)
        if (medication.alarmEnabled) ensureNotificationPermission(quiet = true)
        refreshSavedData()
        stage = Stage.IDLE
        medDraft = MedicationDraft()

        val left = medication.daysLeft()
        val leftText = if (left > 0) "${left}일 뒤에 떨어집니다" else "오늘 다 떨어집니다"
        val alarmText = if (medication.alarmEnabled) {
            "하루 ${medication.doses()}번, ${medication.slotsText()} ${medication.mealText()}, " +
                "${MedicationAlarmScheduler.timesText(medication)}에 알려 드립니다"
        } else {
            "복용 알림은 꺼 두었습니다"
        }
        speakOnly(
            "$name${objectParticle(name)} 등록했습니다. ${medication.purposeText()} 때문에 드시는 약이고, " +
                "$alarmText. ${spokenDate(date)} 처방, ${days}일치라서 ${leftText}."
        )
    }

    /** Android 13 이상 알림 권한을 확인하고, 없으면 허용을 여쭙니다. */
    private fun ensureNotificationPermission(quiet: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (quiet) ui.notice = "약 복용 알림을 받으려면 알림 권한을 허용해 주세요."
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** 복용 알림을 눌러 앱이 열렸을 때: 큰 글씨 카드 + TTS 안내 */
    private fun handleMedicationAlarmIntent(intent: Intent?) {
        val payload = intent?.getStringExtra(EXTRA_MEDICATION_DOSE)?.trim().orEmpty()
        if (payload.isEmpty()) return
        intent?.removeExtra(EXTRA_MEDICATION_DOSE)
        val parts = payload.split("|")
        val name = parts.getOrNull(0).orEmpty().ifBlank { "약" }
        val purpose = parts.getOrNull(1).orEmpty()
        val timeText = parts.getOrNull(2).orEmpty()
        ui.medicationReminder = MedicationReminderUi(name, purpose, timeText)
        ui.page = if (store.currentUser() != null) "health" else "home"
        ui.pageTab = if (store.currentUser() != null) "meds" else ""
        val purposeText = if (purpose.isBlank()) "" else "($purpose)"
        speakOnly("어르신, $name$purposeText 드실 시간이에요!")
    }

    fun dismissMedicationReminder() {
        ui.medicationReminder = null
    }

    // ============================================================ v0.8.0 뒤로가기

    // ================================================== v0.8.1 대분류 → 소분류 탭

    /** 대분류 화면 하나에 속한 소분류 탭 */
    data class PageTab(val key: String, val label: String)

    private val pageTabs: Map<String, List<PageTab>> = mapOf(
        "navigation" to listOf(PageTab("route", "길찾기"), PageTab("taxi", "택시 부르기")),
        "health" to listOf(
            PageTab("meds", "복용약"),
            PageTab("ocr", "처방전 사진"),
            PageTab("vitals", "혈압·맥박"),
            PageTab("checkup", "검진·예방접종")
        ),
        "schedule" to listOf(PageTab("mine", "내 일정"), PageTab("pet", "반려동물 병원")),
        "benefits" to listOf(PageTab("list", "받을 수 있는 혜택"), PageTab("family", "가족에게 알림")),
        "family" to listOf(PageTab("chat", "가족 단톡방"), PageTab("fund", "가족 공금")),
        "profile" to listOf(PageTab("me", "회원정보"), PageTab("widget", "위젯·측면버튼 안내"))
    )

    fun tabsOf(page: String): List<PageTab> = pageTabs[page].orEmpty()

    fun defaultTabOf(page: String): String = pageTabs[page]?.firstOrNull()?.key.orEmpty()

    fun selectTab(key: String) {
        ui.pageTab = key
    }

    /**
     * 화면을 이동할 때 지나온 화면을 쌓아 둡니다.
     * 그래서 뒤로가기 버튼을 누르면 앱이 꺼지지 않고 전 단계로 돌아갑니다.
     * (예: route → navigation → home, profile_edit → profile → home)
     */
    fun showPage(page: String) {
        if (ui.page == page) return
        ui.pageHistory = ui.pageHistory + ui.page
        ui.page = page
        ui.pageTab = defaultTabOf(page)
    }

    /**
     * 안드로이드 뒤로가기(하단 버튼·제스처)를 받습니다. (v0.8.0)
     * 1) 열린 창이 있으면 닫기
     * 2) 지나온 화면이 있으면 그 화면으로
     * 3) 홈이 아니면 홈으로
     * 4) 홈이면 한 번 더 눌러야 종료 (2초 안에 두 번)
     */
    fun handleBackPressed() {
        if (closeTopWindow()) return

        // 대분류 화면 안에서 다른 소분류를 보고 있었다면 먼저 첫 소분류로 돌아갑니다.
        val defaultTab = defaultTabOf(ui.page)
        if (defaultTab.isNotEmpty() && ui.pageTab != defaultTab) {
            ui.pageTab = defaultTab
            stage = Stage.IDLE
            voice.stopListening()
            return
        }
        if (ui.pageHistory.isNotEmpty()) {
            val previous = ui.pageHistory.last()
            ui.pageHistory = ui.pageHistory.dropLast(1)
            ui.page = previous
            ui.pageTab = defaultTabOf(previous)
            stage = Stage.IDLE
            voice.stopListening()
            return
        }

        if (ui.page != "home") {
            ui.page = "home"
            stage = Stage.IDLE
            voice.stopListening()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastBackPressedAt <= 2000L) {
            finish()
            return
        }
        lastBackPressedAt = now
        Toast.makeText(this, "한 번 더 누르면 앱이 종료됩니다", Toast.LENGTH_SHORT).show()
    }

    /** 열려 있는 확인창·입력창을 하나 닫습니다. 닫을 것이 없으면 false. */
    private fun closeTopWindow(): Boolean {
        return when {
            ui.ocrConfirm != null -> { ui.ocrConfirm = null; true }
            ui.medicationForm != null -> { dismissMedicationForm(); true }
            ui.medicationConfirm != null -> { dismissMedicationConfirm(); true }
            ui.medicationReminder != null -> { ui.medicationReminder = null; true }
            ui.scheduleForm != null -> { ui.scheduleForm = null; true }
            ui.petForm != null -> { ui.petForm = null; true }
            ui.fundForm != null -> { ui.fundForm = null; true }
            ui.taxiDialogOpen -> { ui.taxiDialogOpen = false; true }
            ui.familyChatDialogOpen -> { ui.familyChatDialogOpen = false; true }
            ui.widgetGuideOpen -> { ui.widgetGuideOpen = false; true }
            ui.mapAppDialogOpen -> { ui.mapAppDialogOpen = false; true }
            ui.tagoKeyDialogOpen -> { ui.tagoKeyDialogOpen = false; true }
            ui.guardianDialogBenefit != null -> { ui.guardianDialogBenefit = null; true }
            ui.overlayDialogOpen -> { dismissOverlayDialog(); true }
            else -> false
        }
    }

    // =================================================== v0.8.0 최근·자주 가는 곳

    private fun saveRecentPlace(destination: String) {
        store.addRecentPlace(destination)
        ui.recentPlaces = store.recentPlaces()
    }

    /** 최근 다녀온 곳 목록의 [⭐ 등록] */
    fun addFavoritePlace(name: String) {
        store.addFavoritePlace(name)
        ui.favoritePlaces = store.favoritePlaces()
        announce("${name}${objectParticle(name)} 자주 가는 곳에 올렸어요.")
    }

    fun removeFavoritePlace(name: String) {
        store.removeFavoritePlace(name)
        ui.favoritePlaces = store.favoritePlaces()
        announce("${name}${objectParticle(name)} 자주 가는 곳에서 지웠어요.")
    }

    fun removeRecentPlace(name: String) {
        store.removeRecentPlace(name)
        ui.recentPlaces = store.recentPlaces()
        announce("최근 다녀온 곳에서 ${name}${objectParticle(name)} 지웠어요.")
    }

    fun updatePlaceInput(value: String) {
        ui.placeInput = value
    }

    /** 자주 가는 곳을 화면에서 직접 입력해 즐겨찾기에 올립니다. */
    fun addFavoriteFromInput() {
        val name = ui.placeInput.trim()
        if (name.isEmpty()) {
            announce("자주 가는 곳 이름을 입력해 주세요.")
            return
        }
        store.addFavoritePlace(name)
        ui.placeInput = ""
        refreshSavedData()
        announce("${name}${objectParticle(name)} 자주 가는 곳에 올렸어요.")
    }

    // =========================================================== v0.8.0 가족 단톡방

    /**
     * "💬 가족 카톡 열기" — 저장된 오픈채팅 링크가 있으면 그 방으로 바로 가고,
     * 링크가 없으면(일반 단톡방) 링크 입력창을 띄우지 않고 카카오톡 앱을 바로 엽니다.
     */
    fun openFamilyChat() {
        ui.familyChatDialogOpen = false
        val url = store.familyChatUrl()?.trim().orEmpty()
        if (url.isNotEmpty() && launchUri(url)) {
            ui.notice = "가족 단톡방을 열었어요."
            return
        }
        if (openKakaoTalk()) {
            ui.notice = if (url.isEmpty()) {
                "카카오톡을 열었어요. 가족방을 골라 주세요."
            } else {
                "저장된 링크를 열지 못해 카카오톡을 열었어요. 가족방을 골라 주세요."
            }
            return
        }
        val message = "카카오톡이 설치되어 있지 않아요. 오픈채팅 링크를 설정해 주세요."
        ui.notice = message
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        announce(message)
    }

    /** 카카오톡 앱을 실행합니다. (설치되어 있지 않으면 false) */
    private fun openKakaoTalk(): Boolean {
        if (!isAppInstalled("com.kakao.talk")) return false
        val launch = packageManager.getLaunchIntentForPackage("com.kakao.talk") ?: return false
        return runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    /** "오픈채팅 링크 설정(선택)" — 오픈채팅방 링크를 넣고 지우는 작은 설정 창을 엽니다. */
    fun openFamilyChatSettings() {
        ui.familyChatDraft = store.familyChatUrl().orEmpty()
        ui.familyChatDialogOpen = true
    }

    /** 알림 요약 카드를 눌렀을 때 펼치거나 접습니다. */
    fun toggleExpandedReminder(id: String) {
        ui.expandedReminders = if (ui.expandedReminders.contains(id)) {
            ui.expandedReminders - id
        } else {
            ui.expandedReminders + id
        }
    }

    fun updateFamilyChatDraft(value: String) {
        ui.familyChatDraft = value
    }

    fun saveFamilyChatUrl() {
        val url = ui.familyChatDraft.trim()
        store.saveFamilyChatUrl(url)
        ui.familyChatUrl = store.familyChatUrl().orEmpty()
        ui.familyChatDialogOpen = false
        announce(
            if (url.isEmpty()) "가족 단톡방 링크를 지웠어요."
            else "가족 단톡방 링크를 저장했어요."
        )
    }

    /** 오늘 안부·건강 상태를 한통에 담아 가족에게 보냅니다. */
    private fun familyNewsText(): String {
        val name = ui.userProfile?.name ?: "어르신"
        val lines = mutableListOf<String>()
        lines.add("안녕하세요, ${name}입니다.")
        lines.add("오늘도 잘 지내고 있어요.")
        if (ui.medications.isNotEmpty()) {
            lines.add("복용약: " + ui.medications.joinToString(", ") { "${it.name}(하루 ${it.doses()}번)" })
        }
        if (ui.reminders.isNotEmpty()) {
            lines.add("곳 떨어지는 약: " + ui.reminders.joinToString(", ") { "${it.name} ${it.daysLeftText()}" })
        }
        ui.vitals.firstOrNull()?.let { vital ->
            lines.add("최근 혈압: ${vital.bloodPressureText()} · 맥박 ${vital.pulse}회 (${VitalRules.verdictText(vital.isAbnormal)})")
        }
        if (ui.notReceivedCount > 0) {
            lines.add("아직 안 받은 혜택이 ${ui.notReceivedCount}건 있어요.")
        }
        ui.petAppointments.firstOrNull { it.date >= LocalDate.now() }?.let { appointment ->
            lines.add("반려동물 병원 일정: ${appointment.petName} ${appointment.whenText()} ${appointment.clinicName}")
        }
        ui.schedules.firstOrNull { it.date >= LocalDate.now() }?.let { schedule ->
            lines.add("다음 일정: ${schedule.title} ${schedule.whenText()}")
        }
        lines.add("")
        lines.add("— 길안내 앱에서 보냈어요")
        return lines.joinToString("\n")
    }

    /** 카카오톡으로 오늘 소식 보내기 (없으면 일반 공유창) */
    fun sendFamilyNews() {
        val text = familyNewsText()
        val kakao = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.kakao.talk")
        }
        if (isAppInstalled("com.kakao.talk") && runCatching { startActivity(kakao) }.isSuccess) {
            ui.familyChatDialogOpen = false
            ui.notice = "카카오톡에서 보낼 곳을 골라 주세요."
            return
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(share, "가족에게 오늘 소식 보내기")
        if (runCatching { startActivity(chooser) }.isSuccess) {
            ui.familyChatDialogOpen = false
            ui.notice = "보낼 앱을 골라 주세요."
        } else {
            announce("공유 창을 열지 못했어요.")
        }
    }

    // ============================================================= v0.8.0 택시 부르기

    private fun isAppInstalled(packageName: String): Boolean =
        runCatching { packageManager.getPackageInfo(packageName, 0) }.isSuccess

    /** "🚕 택시 부르기" · 음성 "택시 불러줘" */
    fun openTaxiDialog(destination: String? = null) {
        ui.taxiDestination = destination?.trim().orEmpty().ifBlank { ui.destination.trim() }
        ui.taxiApps = taxiAppPackages.filter { isAppInstalled(it.second) }.map { it.first }
        ui.taxiDialogOpen = true
        val installed = ui.taxiApps.joinToString(", ")
        speakOnly(
            if (installed.isBlank()) "택시를 부르실 수 있어요. 화면에서 콜택시 전화를 눌러 주세요."
            else "택시를 부르실 수 있어요. 화면에서 ${installed} 앱이나 콜택시 전화를 눌러 주세요."
        )
    }

    /** 고른 택시 앱을 실행합니다. 목적지를 함께 넘길 수 있는 앱은 넘겨 줍니다. */
    fun launchTaxiApp(appName: String) {
        val packageName = taxiAppPackages.firstOrNull { it.first == appName }?.second
            ?: return
        val destination = ui.taxiDestination.trim()
        // 우버는 목적지를 미리 넣어 열 수 있습니다.
        if (packageName == "com.ubercab" && destination.isNotBlank()) {
            val deepLink = "uber://?action=setPickup&dropoff[nickname]=" + Uri.encode(destination)
            if (launchUri(deepLink)) {
                ui.taxiDialogOpen = false
                return
            }
        }
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null && runCatching { startActivity(launch) }.isSuccess) {
            ui.taxiDialogOpen = false
            ui.notice = "${appName} 앱을 열었어요. 목적지를 넣고 불러 주세요."
            if (destination.isNotBlank()) ui.notice = "${appName} 앱에서 목적지에 '$destination' 을 넣어 주세요."
            return
        }
        announce("${appName} 앱을 열지 못했어요. 콜택시 전화를 눌러 주세요.")
    }

    /** 콜택시 전화 걸기 (전화 앱의 다이얼로 넘깁니다) */
    fun callTaxi(number: String) {
        ui.taxiDialogOpen = false
        dial(number)
    }

    /**
     * "👨‍👩‍👧 가족에게 택시 불러달라고 하기" (v0.8.1)
     * 등록된 가족 연락처로 문자를 열고, 연락처가 없으면 카카오톡·공유 창으로 넘깁니다.
     * 위치 권한이 있으면 지금 위치를 함께 적고, 없으면 목적지만 적습니다.
     */
    fun requestTaxiFromFamily() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            openFamilyTaxiMessage()
            return
        }
        pendingTaxiFamilyRequest = true
        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    /** 가족에게 보낼 택시 부탁 문구를 만들고 문자·카톡을 엽니다. */
    private fun openFamilyTaxiMessage() {
        val destination = ui.taxiDestination.trim().ifBlank { ui.destination.trim() }
        val where = destination.ifBlank { "현재 위치" }
        val name = store.currentUser()?.name ?: "어르신"
        val message = StringBuilder(
            "[길안내] ${name}님이 ${where} 쪽으로 택시가 필요합니다. 대신 호출해 주세요!"
        )
        lastKnownLocationText()?.let { location ->
            message.append("\n현재 위치: ").append(location)
        }

        val phone = AccountInput.phoneDigits(ui.guardianPhone.ifBlank { family.guardianPhone().orEmpty() })
        if (phone.isNotBlank()) {
            val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                putExtra("sms_body", message.toString())
            }
            if (runCatching { startActivity(sms) }.isSuccess) {
                ui.taxiDialogOpen = false
                ui.notice = "가족에게 보낼 문자를 열었어요. 보내기를 눌러 주세요."
                return
            }
        }

        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message.toString())
        }
        val opened = if (isAppInstalled("com.kakao.talk")) {
            runCatching { startActivity(Intent(share).setPackage("com.kakao.talk")) }.isSuccess
        } else {
            runCatching { startActivity(Intent.createChooser(share, "가족에게 택시 부탁 보내기")) }.isSuccess
        }
        if (opened) {
            ui.taxiDialogOpen = false
            ui.notice = "가족에게 보낼 곳을 골라 주세요."
        } else {
            announce("문자나 카톡을 열지 못했어요. 가족 연락처를 등록해 주세요.")
        }
    }

    /** 기기에 마지막으로 기록된 현재 위치 (권한이 없으면 null) */
    @SuppressLint("MissingPermission")
    private fun lastKnownLocationText(): String? = runCatching {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return@runCatching null
        }
        val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
            ?: return@runCatching null
        val lat = String.format(Locale.US, "%.5f", location.latitude)
        val lng = String.format(Locale.US, "%.5f", location.longitude)
        "위도 $lat, 경도 $lng · 지도 https://maps.google.com/?q=$lat,$lng"
    }.getOrNull()

    // ===================================================== v0.8.0 위젯·측면 버튼 안내

    fun openWidgetGuide() {
        ui.widgetGuideOpen = true
        speakOnly("바탕화면에 큰 길안내 버튼을 놓는 방법과 측면 버튼 설정을 화면에서 확인해 주세요.")
    }

    /** 폰 설정 화면을 엽니다. (위젯·측면 버튼 설정으로 직접 들어가실 수 있게) */
    fun openPhoneSettings() {
        val opened = runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }.isSuccess
        if (!opened) announce("설정 화면을 열지 못했어요. 홈 화면을 길게 눌러 위젯을 추가해 주세요.")
    }

    // ================================================ v0.8.0 처방전·약 봉투 사진

    private fun prescriptionPhotoDir(): File = File(cacheDir, "photos").apply { mkdirs() }

    /** 카메라로 찍기 */
    fun startPrescriptionCamera() {
        val file = File(prescriptionPhotoDir(), "prescription-${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull()
        if (uri == null) {
            announce("사진을 준비하지 못했어요. 앨범에서 사진을 골라 주세요.")
            return
        }
        prescriptionPhotoFile = file
        prescriptionPhotoUri = uri
        // 카메라 앱이 우리 임시 파일에 사진을 쓸 수 있도록 미리 허락합니다.
        grantCameraWritePermission(uri)
        val opened = runCatching { prescriptionCameraLauncher.launch(uri) }.isSuccess
        if (!opened) {
            deletePrescriptionPhoto()
            announce("카메라 앱을 열지 못했어요. 앨범에서 사진을 골라 주세요.")
        }
    }

    /** 앨범에서 고르기 */
    fun startPrescriptionGallery() {
        val opened = runCatching { prescriptionGalleryLauncher.launch("image/*") }.isSuccess
        if (!opened) announce("앨범을 열지 못했어요.")
    }

    /**
     * 기기에 있는 카메라 앱들이 우리 임시 사진 파일에 쓸 수 있게 권한을 미리 넘깁니다.
     * (ActivityResultContracts.TakePicture 는 권한 플래그를 붙여 주지 않습니다)
     */
    private fun grantCameraWritePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        runCatching {
            packageManager.queryIntentActivities(cameraIntent, 0).forEach { info ->
                runCatching { grantUriPermission(info.activityInfo.packageName, uri, flags) }
            }
        }
    }

    private fun deletePrescriptionPhoto() {
        val uri = prescriptionPhotoUri
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { revokeUriPermission(uri, flags) }
        }
        prescriptionPhotoUri = null
        runCatching { prescriptionPhotoFile?.delete() }
        prescriptionPhotoFile = null
    }

    /** 사진에서 글자를 읽어 확인 목록을 띄웁니다. */
    private fun readPrescriptionPhoto(uri: Uri) {
        ui.ocrReading = true
        ui.notice = "사진에서 약 이름을 찾고 있어요."
        speakOnly("사진에서 약 이름을 찾고 있어요. 잠시만 기다려 주세요.")
        PrescriptionReader.recognize(this, uri) { text, message ->
            ui.ocrReading = false
            deletePrescriptionPhoto()
            if (text == null) {
                ui.ocrConfirm = PrescriptionOcrUi(nothingFound = true, notice = message)
                speakOnly("$message 화면에 직접 적어 넣으실 수 있어요.")
                return@recognize
            }
            val parsed = PrescriptionOcr.parse(text)
            ui.ocrConfirm = PrescriptionOcrUi(
                rawText = text,
                items = parsed,
                nothingFound = parsed.isEmpty(),
                notice = if (parsed.isEmpty()) {
                    "사진에서 약 이름을 찾지 못했어요. 아래 인식한 글자를 보며 직접 적어 주세요."
                } else {
                    "${parsed.size}건을 찾았어요. 맞는 것만 골라 주세요."
                }
            )
            if (parsed.isNotEmpty()) {
                speakOnly(
                    "사진에서 ${parsed.size}건의 약을 찾았어요. 화면에서 확인하시고 선택한 약 모두 등록을 눌러 주세요."
                )
                enrichPrescriptionFromApi(parsed)
            } else {
                speakOnly("사진에서 약 이름을 찾지 못했어요. 화면에 나온 글자를 보며 직접 적어 주세요.")
            }
        }
    }

    /** 식약처에서 복용 방법(하루 몇 번·식전식후·시간대)을 받아 확인 목록을 채웁니다. */
    private fun enrichPrescriptionFromApi(items: List<PrescriptionDrug>) {
        if (items.isEmpty()) return
        val key = store.tagoApiKey()
        if (key.isBlank()) return
        uiScope.launch {
            for (item in items.take(6)) {
                val result = withContext(Dispatchers.IO) { MedicationInfoApi.fetch(key, item.name) }
                val drug = result.drug ?: continue
                val current = ui.ocrConfirm ?: return@launch
                val updated = current.items.map { found ->
                    if (found.name != item.name || found.edited) {
                        found
                    } else {
                        found.copy(
                            dailyDoses = drug.dailyDoses ?: found.dailyDoses,
                            mealTiming = drug.mealTiming ?: found.mealTiming,
                            timeSlots = drug.timeSlots.ifEmpty { found.timeSlots },
                            purpose = found.purpose.ifBlank { drug.purpose },
                            fromApi = drug.dailyDoses != null || drug.mealTiming != null
                        )
                    }
                }
                ui.ocrConfirm = current.copy(items = updated)
            }
        }
    }

    fun updateOcrItem(index: Int, transform: (PrescriptionDrug) -> PrescriptionDrug) {
        val confirm = ui.ocrConfirm ?: return
        val items = confirm.items.toMutableList()
        val item = items.getOrNull(index) ?: return
        items[index] = transform(item).copy(edited = true)
        ui.ocrConfirm = confirm.copy(items = items)
    }

    fun toggleOcrItem(index: Int) {
        updateOcrItem(index) { it.copy(selected = !it.selected) }
    }

    fun addOcrItem() {
        val confirm = ui.ocrConfirm ?: return
        ui.ocrConfirm = confirm.copy(items = confirm.items + PrescriptionDrug(name = "", selected = true))
    }

    fun removeOcrItem(index: Int) {
        val confirm = ui.ocrConfirm ?: return
        val items = confirm.items.toMutableList()
        if (index in items.indices) items.removeAt(index)
        ui.ocrConfirm = confirm.copy(items = items)
    }

    /** [선택한 약 모두 등록] — 저장 + 복용 알림까지 한 번에 */
    fun registerPrescriptionItems() {
        val confirm = ui.ocrConfirm ?: return
        val chosen = confirm.items.filter { it.selected && it.name.isNotBlank() }
        if (chosen.isEmpty()) {
            announce("등록할 약을 하나 이상 골라 주세요.")
            return
        }
        for (item in chosen) {
            val medication = Medication(
                name = item.name.trim(),
                prescribedDate = LocalDate.now(),
                daysSupply = item.daysSupply.coerceIn(1, 365),
                purpose = item.purpose.trim(),
                dailyDoses = item.dailyDoses.coerceIn(1, 3),
                alarmEnabled = true,
                mealTiming = item.mealTiming,
                timeSlots = item.timeSlots.ifEmpty { defaultTimeSlotsFor(item.dailyDoses) }
            )
            store.saveMedication(medication)
            MedicationAlarmScheduler.schedule(this, medication)
        }
        ensureNotificationPermission(quiet = false)
        refreshSavedData()
        ui.ocrConfirm = null
        ui.page = "health"
        ui.pageTab = "meds"
        val first = chosen.first()
        speakOnly(
            "${chosen.size}건의 약을 등록했어요. ${first.name}은 하루 ${first.dailyDoses}번, " +
                "${first.timeSlots.joinToString("·")} ${first.mealTiming}, ${first.daysSupply}일치로 알려 드릴게요."
        )
    }

    // ============================================================= v0.8.0 일정·반려동물·공금

    fun openScheduleForm() {
        ui.scheduleForm = ScheduleFormUi()
    }

    fun updateScheduleForm(update: (ScheduleFormUi) -> ScheduleFormUi) {
        ui.scheduleForm = ui.scheduleForm?.let(update)
    }

    fun saveScheduleFromForm() {
        val form = ui.scheduleForm ?: return
        val title = form.title.trim()
        if (title.isEmpty()) {
            ui.scheduleForm = form.copy(error = "일정 이름을 입력해 주세요.")
            return
        }
        val date = VoiceCommandParser.parseDate(form.date) ?: LocalDate.now()
        store.saveSchedule(
            SavedSchedule(
                id = "s-${System.currentTimeMillis()}",
                title = title,
                date = date,
                time = form.time.trim(),
                place = form.place.trim()
            )
        )
        ui.scheduleForm = null
        refreshSavedData()
        announce("${title} 일정을 저장했어요. ${spokenDate(date)}${" "}${form.time.trim()}입니다.")
    }

    fun deleteSchedule(id: String) {
        val title = store.schedules().firstOrNull { it.id == id }?.title.orEmpty()
        store.removeSchedule(id)
        refreshSavedData()
        announce(if (title.isBlank()) "일정을 지웠어요." else "${title} 일정을 지웠어요.")
    }

    fun openPetForm() {
        ui.petForm = PetFormUi()
    }

    fun updatePetForm(update: (PetFormUi) -> PetFormUi) {
        ui.petForm = ui.petForm?.let(update)
    }

    fun savePetAppointmentFromForm() {
        val form = ui.petForm ?: return
        val clinic = form.clinicName.trim()
        if (clinic.isEmpty()) {
            ui.petForm = form.copy(error = "동물병원 이름을 입력해 주세요.")
            return
        }
        val date = VoiceCommandParser.parseDate(form.date) ?: LocalDate.now()
        val pet = form.petName.trim().ifBlank { "반려동물" }
        store.savePetAppointment(
            PetVetAppointment(
                id = "p-${System.currentTimeMillis()}",
                petName = pet,
                clinicName = clinic,
                date = date,
                time = form.time.trim(),
                memo = form.memo.trim()
            )
        )
        ui.petForm = null
        refreshSavedData()
        announce("${pet}의 ${clinic} 병원 일정을 저장했어요.")
    }

    fun deletePetAppointment(id: String) {
        store.removePetAppointment(id)
        refreshSavedData()
        announce("반려동물 병원 일정을 지웠어요.")
    }

    /** [동물병원 길안내] — 바로 대중교통 길안내를 엽니다. */
    fun routeToPetClinic(appointment: PetVetAppointment) {
        showRoute(appointment.clinicName, TravelMode.TRANSIT)
    }

    fun openFundForm() {
        ui.fundForm = FundFormUi()
    }

    fun updateFundForm(update: (FundFormUi) -> FundFormUi) {
        ui.fundForm = ui.fundForm?.let(update)
    }

    fun saveFundFromForm() {
        val form = ui.fundForm ?: return
        val title = form.title.trim()
        val amount = form.amount.filter { it.isDigit() }.toLongOrNull() ?: 0L
        if (title.isEmpty()) {
            ui.fundForm = form.copy(error = "내역 이름을 입력해 주세요.")
            return
        }
        if (amount <= 0) {
            ui.fundForm = form.copy(error = "금액을 숫자로 입력해 주세요.")
            return
        }
        val date = VoiceCommandParser.parseDate(form.date) ?: LocalDate.now()
        store.saveFundEntry(
            FundEntry(
                id = "f-${System.currentTimeMillis()}",
                title = title,
                amount = if (form.deposit) amount else -amount,
                date = date
            )
        )
        ui.fundForm = null
        refreshSavedData()
        announce(if (form.deposit) "${wonText(amount)}원을 넣었어요." else "${wonText(amount)}원을 쓴 것으로 기록했어요.")
    }

    fun deleteFundEntry(id: String) {
        store.removeFundEntry(id)
        refreshSavedData()
        announce("공금 내역을 지웠어요.")
    }

    // ---------------------------------------------------------------- 메뉴/화면

    fun openPage(page: String, label: String) {
        stage = Stage.IDLE
        // 가족 공금은 v0.8.1 부터 "가족·생활" 대분류 안의 소분류로 들어갑니다.
        val target = if (page == "fund") "family" else page
        showPage(target)
        if (page == "fund") ui.pageTab = "fund"
        when (page) {
            "navigation" -> {
                stage = Stage.DESTINATION
                speakAndListen("길찾기를 열었습니다. 어디로 가실까요? 삐 소리 이후에 말씀하세요.")
            }
            "schedule" -> speakOnly("일정과 병원 화면을 열었습니다. 화면을 확인해 주세요.")
            "fund" -> speakOnly("가족 공금 화면을 열었습니다. 화면을 확인해 주세요.")
            "health" -> {
                val vitalText = ui.vitals.firstOrNull()?.let { vital ->
                    "${vital.device} 최근 측정은 혈압 ${vital.bloodPressureText()}, 맥박 ${vital.pulse}회로 " +
                        if (vital.isAbnormal) "이상입니다. " else "정상입니다. "
                } ?: ""
                val reminderText = if (ui.reminders.isEmpty()) {
                    ""
                } else {
                    "복용약 중 ${ui.reminders.size}건이 곧 떨어집니다. "
                }
                speakOnly("건강관리 화면을 열었습니다. ${vitalText}${reminderText}화면을 확인해 주세요.")
            }
            "benefits" -> {
                val welfareText = if (ui.notReceivedCount > 0) {
                    "받으실 수 있는 혜택 ${ui.benefits.size}건 중 ${ui.notReceivedCount}건을 아직 받지 않으셨어요."
                } else {
                    "받으실 수 있는 혜택은 모두 챙기셨어요."
                }
                speakOnly("복지 혜택 화면을 열었습니다. $welfareText")
            }
            "emergency" -> speakOnly("긴급 도움 화면을 열었습니다. 119 버튼이나 보호자 전화 버튼을 눌러 주세요.")
            "family" -> speakOnly("가족 화면을 열었습니다. 가족 단톡방과 가족 공금을 탭으로 골라 보세요.")
            "signup" -> speakOnly("회원가입 화면을 열었습니다. 이름, 생년월일, 연락처, 아이디, 비밀번호를 넣어 주세요.")
            "login" -> speakOnly("로그인 화면을 열었습니다. 아이디와 비밀번호를 넣어 주세요.")
            "profile" -> {
                val profile = ui.userProfile
                speakOnly(
                    if (profile != null) {
                        "${profile.name}님의 정보 화면입니다. 생년월일은 ${profile.birthSummary()}입니다."
                    } else {
                        "아직 로그인하지 않았어요. 로그인하거나 회원가입해 주세요."
                    }
                )
            }
            "profile_edit" -> openProfileEdit(speak = false)
            else -> speakOnly("$label 화면을 열었습니다.")
        }
    }

    fun announce(message: String) {
        ui.notice = message
        speakOnly(message)
    }

    // ---------------------------------------------------------------- 저장/설정

    fun changeBirthYear(delta: Int) {
        if (store.currentUser() != null) {
            announce("생년월일은 내 정보에 등록된 값으로 계산해요. 내 정보에서 확인해 주세요.")
            return
        }
        val next = (ui.birthYear + delta).coerceIn(1920, 2010)
        store.saveBirthYear(next)
        refreshSavedData()
    }

    // --------------------------------------------- 회원가입·로그인 (v0.7.0)

    fun openSignup() {
        ui.signupError = ""
        showPage("signup")
        speakOnly("회원가입 화면을 열었습니다. 이름, 생년월일, 연락처, 아이디, 비밀번호를 넣어 주세요.")
    }

    fun openLogin() {
        ui.loginError = ""
        showPage("login")
        speakOnly("로그인 화면을 열었습니다. 아이디와 비밀번호를 넣어 주세요.")
    }

    fun openProfile() {
        if (store.currentUser() == null) {
            openLogin()
            return
        }
        showPage("profile")
        speakOnly("내 정보 화면을 열었습니다.")
    }

    // ------------------------------------- 회원정보 입력·수정 (v0.7.2)

    /**
     * 회원정보 입력·수정 화면을 엽니다.
     * 회원가입을 막 끝낸 경우(fromSignup)에는 상세정보를 이어서 넣도록 안내합니다.
     */
    fun openProfileEdit(fromSignup: Boolean = false, speak: Boolean = true) {
        val profile = store.currentUser()
        if (profile == null) {
            openLogin()
            return
        }
        ui.profileEditFromSignup = fromSignup
        ui.editName = profile.name
        ui.editBirthDate = AccountInput.birthDateDigits(profile.birthDateText())
        ui.editGender = profile.gender
        ui.editBloodType = profile.bloodType
        ui.editAddress = profile.address
        ui.editPhone = AccountInput.phoneDigits(profile.phone)
        ui.editConditions = profile.conditions
        ui.editGuardianName = profile.guardianName.ifBlank { family.guardianName().orEmpty() }
        ui.editGuardianPhone = AccountInput.phoneDigits(
            profile.guardianPhone.ifBlank { family.guardianPhone().orEmpty() }
        )
        ui.editError = ""
        stage = Stage.IDLE
        showPage("profile_edit")
        if (speak) {
            speakOnly(
                if (fromSignup) {
                    "${profile.name}님, 가입을 축하합니다. 혈액형, 질환, 먹고 있는 약, 주소를 입력해 두면 더 잘 챙겨 드릴 수 있어요."
                } else {
                    "회원정보 수정 화면을 열었습니다."
                }
            )
        }
    }

    fun updateEditName(value: String) {
        ui.editName = value
        ui.editError = ""
    }

    /**
     * 생년월일은 숫자 8자리만 담아 둡니다. 화면에 하이픈을 보여 주는 일은
     * BirthDateVisualTransformation 이 하므로, 값 자체는 건드리지 않습니다. (v0.7.3)
     */
    fun updateEditBirthDate(value: String) {
        ui.editBirthDate = AccountInput.birthDateDigits(value)
        ui.editError = ""
    }

    /** 연락처도 숫자만 담아 둡니다. 보이는 모양은 PhoneVisualTransformation 이 만듭니다. */
    fun updateEditPhone(value: String) {
        ui.editPhone = AccountInput.phoneDigits(value)
        ui.editError = ""
    }

    fun updateEditGender(value: String) {
        ui.editGender = if (ui.editGender == value) "" else value
    }

    fun updateEditBloodType(value: String) {
        ui.editBloodType = if (ui.editBloodType == value) "" else value
    }

    fun updateEditAddress(value: String) {
        ui.editAddress = value
    }

    fun updateEditConditions(value: String) {
        ui.editConditions = value
    }

    /** 질환 빠른 입력: 이미 있으면 지우고, 없으면 “, ”로 붙입니다. */
    fun toggleEditCondition(condition: String) {
        val current = ui.editConditions.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (current.contains(condition)) current.remove(condition) else current.add(condition)
        ui.editConditions = current.joinToString(", ")
    }

    fun updateEditGuardianName(value: String) {
        ui.editGuardianName = value
    }

    fun updateEditGuardianPhone(value: String) {
        ui.editGuardianPhone = AccountInput.phoneDigits(value)
    }

    /** 회원정보와 상세정보를 저장합니다. 가족 연락처는 가족 알림에도 같이 씁니다. */
    fun saveProfileEdit() {
        val profile = ui.userProfile ?: store.currentUser()
        if (profile == null) {
            openLogin()
            return
        }
        when (
            val result = store.updateProfile(
                userId = profile.userId,
                name = ui.editName,
                birthDateText = AccountInput.formatBirthDate(ui.editBirthDate),
                phone = AccountInput.formatPhone(ui.editPhone),
                gender = ui.editGender,
                bloodType = ui.editBloodType,
                address = ui.editAddress,
                conditions = ui.editConditions,
                guardianName = ui.editGuardianName,
                guardianPhone = AccountInput.formatPhone(ui.editGuardianPhone)
            )
        ) {
            is AuthResult.Failure -> {
                ui.editError = result.message
                announce(result.message)
            }
            is AuthResult.Success -> {
                val updated = result.profile
                if (updated.guardianPhone.isNotBlank()) {
                    family.saveGuardian(updated.guardianName.ifBlank { "자녀" }, updated.guardianPhone)
                }
                store.saveBirthYear(updated.birthDate.year)
                ui.editError = ""
                refreshSavedData()
                ui.guardianName = updated.guardianName
                ui.guardianPhone = AccountInput.phoneDigits(updated.guardianPhone)
                ui.profileEditFromSignup = false
                ui.page = "profile"
                ui.pageTab = "me"
                ui.notice = "회원정보를 저장했습니다."
                val detailText = buildString {
                    if (updated.bloodType.isNotBlank()) append("혈액형 ${updated.bloodType}, ")
                    if (updated.conditions.isNotBlank()) append("${updated.conditions}, ")
                    if (ui.medications.isNotEmpty()) append("복용약 ${ui.medications.size}건, ")
                    if (updated.address.isNotBlank()) append("주소까지, ")
                }.trimEnd(',', ' ')
                speakOnly(
                    if (detailText.isBlank()) "회원정보를 저장했습니다."
                    else "회원정보를 저장했습니다. ${detailText}를 챙겨 둘게요."
                )
            }
        }
    }

    fun updateSignupName(value: String) {
        ui.signupName = value
        ui.signupError = ""
    }

    /** 생년월일은 숫자만 담고, 화면의 하이픈은 BirthDateVisualTransformation 이 보여 줍니다. */
    fun updateSignupBirthDate(value: String) {
        ui.signupBirthDate = AccountInput.birthDateDigits(value)
        ui.signupError = ""
    }

    fun updateSignupPhone(value: String) {
        ui.signupPhone = AccountInput.phoneDigits(value)
        ui.signupError = ""
    }

    fun updateSignupUserId(value: String) {
        ui.signupUserId = value.trim()
        ui.signupError = ""
    }

    fun updateSignupPassword(value: String) {
        ui.signupPassword = value
        ui.signupError = ""
    }

    fun updateSignupPasswordConfirm(value: String) {
        ui.signupPasswordConfirm = value
        ui.signupError = ""
    }

    fun updateSignupRole(role: String) {
        ui.signupRole = role
        ui.signupError = ""
    }

    fun updateLoginUserId(value: String) {
        ui.loginUserId = value.trim()
        ui.loginError = ""
    }

    fun updateLoginPassword(value: String) {
        ui.loginPassword = value
        ui.loginError = ""
    }

    /** 회원가입 완료 → 바로 로그인되어 홈으로 돌아가고 이름으로 인사합니다. */
    fun submitSignup() {
        when (
            val result = store.signUp(
                name = ui.signupName,
                birthDateText = AccountInput.formatBirthDate(ui.signupBirthDate),
                phone = AccountInput.formatPhone(ui.signupPhone),
                userId = ui.signupUserId,
                password = ui.signupPassword,
                passwordConfirm = ui.signupPasswordConfirm,
                role = ui.signupRole
            )
        ) {
            is AuthResult.Failure -> {
                ui.signupError = result.message
                announce(result.message)
            }
            is AuthResult.Success -> {
                val profile = result.profile
                store.saveBirthYear(profile.birthDate.year)
                ui.signupPassword = ""
                ui.signupPasswordConfirm = ""
                ui.signupError = ""
                refreshSavedData()
                ui.notice = "${profile.name}님, 가입을 환영합니다. 만 ${profile.age()}세 기준으로 혜택을 골라 드릴게요."
                speakOnly(
                    "${profile.name}님, 가입을 축하합니다. 만 ${profile.age()}세예요. " +
                        "이제 혈액형, 질환, 먹고 있는 약, 주소를 입력해 주세요."
                )
                // 회원가입 직후에는 상세정보 입력으로 자연스럽게 이어집니다. (v0.7.2)
                openProfileEdit(fromSignup = true, speak = false)
            }
        }
    }

    fun submitLogin() {
        when (val result = store.login(ui.loginUserId, ui.loginPassword)) {
            is AuthResult.Failure -> {
                ui.loginError = result.message
                announce(result.message)
            }
            is AuthResult.Success -> {
                val profile = result.profile
                ui.loginPassword = ""
                ui.loginError = ""
                refreshSavedData()
                ui.page = "home"
                ui.pageHistory = emptyList()
                ui.notice = "${profile.name}님, 안녕하세요."
                speakOnly("${profile.name}님, 안녕하세요. 반갑습니다.")
            }
        }
    }

    fun logout() {
        val name = ui.userProfile?.name.orEmpty()
        store.logout()
        refreshSavedData()
        ui.page = "home"
        ui.pageHistory = emptyList()
        ui.notice = "로그아웃했습니다."
        speakOnly(if (name.isBlank()) "로그아웃했습니다." else "${name}님, 로그아웃했습니다. 다음에 또 뵙겠습니다.")
    }

    fun updateGuardianName(value: String) {
        ui.guardianName = value
    }

    fun updateGuardianPhone(value: String) {
        ui.guardianPhone = AccountInput.phoneDigits(value)
    }

    fun saveGuardian() {
        if (ui.guardianPhone.isBlank()) {
            announce("자녀 연락처를 입력해 주세요.")
            return
        }
        family.saveGuardian(
            ui.guardianName.ifBlank { "자녀" },
            AccountInput.formatPhone(ui.guardianPhone)
        )
        refreshSavedData()
        announce("자녀 연락처를 저장했습니다.")
    }

    fun benefitStatusOf(benefitId: String): BenefitStatus = welfare.statusOf(benefitId)

    fun toggleBenefitStatus(benefit: WelfareBenefit) {
        val next = if (welfare.statusOf(benefit.id) == BenefitStatus.RECEIVED) {
            BenefitStatus.NOT_RECEIVED
        } else {
            BenefitStatus.RECEIVED
        }
        welfare.setStatus(benefit.id, next)
        refreshSavedData()
        if (next == BenefitStatus.RECEIVED) {
            speakOnly("${benefit.title}${objectParticle(benefit.title)} 수령 완료로 표시했습니다.")
        } else {
            speakOnly("${benefit.title}${objectParticle(benefit.title)} 미수령으로 되돌렸습니다.")
        }
    }

    fun requestFamilyNotification(benefit: WelfareBenefit) {
        if (!family.hasGuardian()) {
            ui.dialogGuardianName = ui.guardianName
            ui.dialogGuardianPhone = ui.guardianPhone
            ui.guardianDialogBenefit = benefit
            return
        }
        val result = family.requestApplication(benefit)
        refreshSavedData()
        announce(result.message)
    }

    fun saveGuardianAndNotify() {
        val name = ui.dialogGuardianName.ifBlank { "자녀" }
        val phone = AccountInput.phoneDigits(ui.dialogGuardianPhone)
        if (phone.isEmpty()) {
            announce("자녀 전화번호를 입력해 주세요.")
            return
        }
        family.saveGuardian(name, AccountInput.formatPhone(phone))
        ui.guardianName = name
        ui.guardianPhone = phone
        val benefit = ui.guardianDialogBenefit
        ui.guardianDialogBenefit = null
        refreshSavedData()
        if (benefit != null) requestFamilyNotification(benefit) else announce("자녀 연락처를 저장했습니다.")
    }

    fun dismissGuardianDialog() {
        ui.guardianDialogBenefit = null
    }

    // ------------------------------------------- 워치·스마트링 혈압·맥박

    /** 가족(보호자)에게 이상 수치를 알릴지 켜고 끕니다. */
    fun toggleFamilyVitalsLink(enabled: Boolean) {
        if (!enabled) {
            store.setFamilyLinked(false)
            ui.familyVitalsLinked = false
            announce("가족 알림을 껐습니다. 이상 수치가 생겨도 가족에게 알리지 않습니다.")
            return
        }
        if (!family.hasGuardian()) {
            store.setFamilyLinked(false)
            ui.familyVitalsLinked = false
            announce("가족 연락처를 먼저 등록해 주세요. 건강관리 화면의 가족 연락처 등록에서 할 수 있어요.")
            return
        }
        store.setFamilyLinked(true)
        ui.familyVitalsLinked = true
        val name = family.guardianName() ?: "가족"
        announce("이제 혈압·맥박이 기준을 벗어나면 ${name}님에게 문자로 알립니다.")
    }

    /**
     * 테스트 버튼: 정상 또는 이상 수치를 한 건 기록합니다.
     * 이상 수치이고 가족 연동이 켜져 있으면 가족 알림을 보냅니다.
     */
    fun testVital(abnormal: Boolean) {
        val record = if (abnormal) {
            VitalRecord(
                id = "test-${System.currentTimeMillis()}",
                timeLabel = vitalTimeText(),
                device = "워치",
                systolic = 152,
                diastolic = 96,
                pulse = 104
            )
        } else {
            VitalRecord(
                id = "test-${System.currentTimeMillis()}",
                timeLabel = vitalTimeText(),
                device = "스마트링",
                systolic = 122,
                diastolic = 78,
                pulse = 74
            )
        }
        store.saveVital(record)
        refreshSavedData()

        if (!record.isAbnormal) {
            announce("정상 측정을 기록했어요. 혈압 ${record.bloodPressureText()}, 맥박 ${record.pulse}회입니다.")
            return
        }

        val reason = VitalRules.abnormalReason(record.systolic, record.diastolic, record.pulse)
        if (!store.isFamilyLinked() || !family.hasGuardian()) {
            announce("이상 수치예요. $reason. 가족 연동이 꺼져 있어 알림을 보내지 않았어요.")
            return
        }
        val result = family.notifyAbnormalVitals(record, familyLinked = true)
        refreshSavedData()
        announce("이상 수치예요. $reason. ${result.message}")
    }

    /** 기록된 이상 수치를 가족에게 다시 알립니다. */
    fun notifyFamilyOfVital(record: VitalRecord) {
        if (!store.isFamilyLinked() || !family.hasGuardian()) {
            announce("가족 연동이 꺼져 있거나 연락처가 없어 알리지 못했어요. 가족 연동을 먼저 켜 주세요.")
            return
        }
        val result = family.notifyAbnormalVitals(record, familyLinked = true)
        refreshSavedData()
        announce(result.message)
    }

    // ---------------------------------------------------------------- 외부 앱

    /** 찾은 목적지 좌표. */
    private data class DestinationPoint(val lat: Double, val lng: Double)

    /** 좌표를 찾는 데 기다리는 시간. 넘으면 좌표 없이 지도 앱을 엽니다. */
    private val coordinateTimeoutMs = 1500L

    /** 지도 열기 작업. 새 요청이 들어오면 이전 좌표 조회는 취소합니다. */
    private var mapOpenJob: Job? = null

    /**
     * 고른 지도 앱으로 길안내를 엽니다.
     * 목적지 좌표를 먼저 찾아(최대 1.5초) 지도 앱의 길찾기 화면으로 바로 들어갑니다.
     * 좌표를 못 찾으면 이름만 넘기는 기존 주소로 넘어갑니다.
     */
    fun openMap(destination: String, mode: TravelMode, preferred: PreferredMapApp? = store.preferredMapApp()) {
        val target = preferred ?: PreferredMapApp.GOOGLE
        mapOpenJob?.cancel()
        mapOpenJob = uiScope.launch {
            val point = findDestinationPoint(destination)
            openMapNow(target, destination, mode, point)
        }
    }

    /**
     * 지도 앱을 실제로 실행합니다.
     * - NAVER: nmap://route/walk·public (dlat·dlng 포함) → 이름만 넘기는 길찾기 → nmap://search
     * - KAKAO: kakaomap://route?ep=lat,lng&by=FOOT·PUBLICTRANSIT → kakaomap://search
     * - TMAP: tmap://route?goalname·goalx·goaly → tmap://search
     * - GOOGLE: google.navigation → geo:
     * 고른 앱이 기기에 없으면 토스트로 알리고 기본 지도(geo:)로 넘어갑니다.
     */
    private fun openMapNow(
        target: PreferredMapApp,
        destination: String,
        mode: TravelMode,
        point: DestinationPoint?
    ) {
        for (raw in mapAppUris(target, destination, mode, point)) {
            if (launchUri(raw)) return
        }

        // 고른 앱을 찾지 못한 경우: 설치 안내 후 기본 지도로 안전하게 넘어갑니다.
        if (target != PreferredMapApp.GOOGLE) {
            val message = "${target.label}${subjectParticle(target.label)} 설치되어 있지 않아 기본 지도로 엽니다."
            ui.notice = message
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            for (raw in mapAppUris(PreferredMapApp.GOOGLE, destination, mode, point)) {
                if (launchUri(raw)) return
            }
            if (launchUri("geo:0,0?q=${Uri.encode(destination)}")) return
        }
        announce("지도 앱을 찾지 못했어요. 화면의 경로 안내를 확인해 주세요.")
    }

    /**
     * 목적지의 위·경도. 기기 Geocoder 를 먼저 쓰고, 실패하면 OpenStreetMap Nominatim 을 씁니다.
     * 좌표 조회가 1.5초를 넘기면 기다리지 않고 null 을 돌려줍니다(지도 앱을 먼저 엽니다).
     */
    private suspend fun findDestinationPoint(destination: String): DestinationPoint? {
        val query = destination.trim()
        if (query.isEmpty()) return null
        // Geocoder·네트워크는 응답을 기다리는 동안 취소가 잘 먹지 않으므로,
        // 따로 띄운 작업에 맡기고 정해진 시간만 기다립니다.
        val deferred = CompletableDeferred<DestinationPoint?>()
        val job = uiScope.launch(Dispatchers.IO) {
            deferred.complete(
                runCatching { geocodeWithDevice(query) ?: geocodeWithNominatim(query) }.getOrNull()
            )
        }
        val point = withTimeoutOrNull(coordinateTimeoutMs) { deferred.await() }
        job.cancel()
        return point
    }

    @Suppress("DEPRECATION")
    private fun geocodeWithDevice(query: String): DestinationPoint? = runCatching {
        if (!Geocoder.isPresent()) return@runCatching null
        Geocoder(this, Locale.KOREAN).getFromLocationName(query, 1)
            ?.firstOrNull()
            ?.let { DestinationPoint(it.latitude, it.longitude) }
    }.getOrNull()

    /** OpenStreetMap Nominatim 공개 검색 (인증키 없이, 대한민국만). */
    private fun geocodeWithNominatim(query: String): DestinationPoint? = runCatching {
        val address = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=kr&q=" +
            URLEncoder.encode(query, "UTF-8")
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 600
        connection.readTimeout = 700
        connection.setRequestProperty("User-Agent", "GilannaeAndroid/${BuildConfig.VERSION_NAME} (com.gilannae.app)")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val results = JSONArray(body)
            if (results.length() == 0) return@runCatching null
            val first = results.getJSONObject(0)
            DestinationPoint(first.getString("lat").toDouble(), first.getString("lon").toDouble())
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** 지도 앱별로 시도할 주소 목록. 설치 여부는 [launchUri] 에서 확인합니다. */
    private fun mapAppUris(
        app: PreferredMapApp,
        destination: String,
        mode: TravelMode,
        point: DestinationPoint? = null
    ): List<String> {
        val query = Uri.encode(destination)
        val appName = Uri.encode(packageName)
        val walk = mode == TravelMode.WALK
        val lat = point?.lat
        val lng = point?.lng
        val withPoint = lat != null && lng != null
        return when (app) {
            PreferredMapApp.NAVER -> buildList {
                // dlat·dlng 를 함께 넘겨야 네이버 지도가 목적지를 다시 고르게 하지 않고
                // 현위치 → 목적지 길찾기 화면으로 바로 들어갑니다.
                if (withPoint) {
                    val routeType = if (walk) "walk" else "public"
                    add("nmap://route/$routeType?dlat=$lat&dlng=$lng&dname=$query&appname=$appName")
                }
                add(
                    if (walk) "nmap://route/walk?dname=$query&appname=$appName"
                    else "nmap://route/public?dname=$query&appname=$appName"
                )
                add("nmap://search?query=$query&appname=$appName")
            }
            PreferredMapApp.KAKAO -> buildList {
                if (withPoint) {
                    add("kakaomap://route?ep=$lat,$lng&by=${if (walk) "FOOT" else "PUBLICTRANSIT"}")
                }
                add("kakaomap://search?q=$query")
            }
            PreferredMapApp.TMAP -> buildList {
                if (withPoint) {
                    add("tmap://route?goalname=$query&goalx=$lng&goaly=$lat")
                }
                add("tmap://search?name=$query")
            }
            PreferredMapApp.GOOGLE -> buildList {
                if (withPoint) {
                    add(if (walk) "google.navigation:q=$lat,$lng&mode=w" else "google.navigation:q=$lat,$lng")
                    add("geo:$lat,$lng?q=$query")
                }
                add("google.navigation:q=$query")
                add("geo:0,0?q=$query")
            }
        }
    }

    /** 주소를 열어 보아 성공하면 true. 그 스킴을 받을 앱이 없으면 false. */
    private fun launchUri(raw: String): Boolean {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(packageManager) == null) return false
        return runCatching { startActivity(intent) }.isSuccess
    }

    fun dial(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        val opened = runCatching { startActivity(intent) }.isSuccess
        if (!opened) announce("전화 앱을 열지 못했어요.")
    }

    // -------------------------------------------------------------- 권한/서비스

    fun toggleWake(enabled: Boolean) {
        if (!enabled) {
            VoiceWakeService.stop(this)
            ui.wakeEnabled = false
            ui.notice = "상시 음성 호출을 껐습니다."
            return
        }
        requestAudioThen {
            // Android 10 이상에서는 "다른 앱 위에 표시" 권한이 있어야 호출어로 앱 화면을 바로 열 수 있습니다.
            if (!Settings.canDrawOverlays(this)) {
                pendingWakeStart = true
                ui.overlayDialogOpen = true
                ui.notice = "\"길안내\"로 앱을 바로 열려면 '다른 앱 위에 표시' 권한이 필요해요."
                speakOnly("길안내라고 부르면 앱이 바로 열리도록 하려면 다른 앱 위에 표시 권한을 허용해 주세요. 화면의 안내를 확인해 주세요.")
                return@requestAudioThen
            }
            startWakeService()
        }
    }

    /** 권한 확인이 끝난 뒤 상시 음성 호출을 켭니다. */
    private fun startWakeService() {
        val started = VoiceWakeService.start(this)
        ui.wakeEnabled = started
        ui.notice = if (started) {
            "\"길안내\"라고 부르면 앱이 바로 열립니다. 앱을 닫아도 계속 듣습니다."
        } else {
            "상시 음성 호출을 켜지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    /** "다른 앱 위에 표시" 설정 화면을 엽니다. 돌아오면 자동으로 권한을 확인합니다. */
    fun openOverlaySettings() {
        ui.overlayDialogOpen = false
        pendingWakeStart = true
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        val opened = runCatching { startActivity(intent) }.isSuccess
        if (!opened) {
            val fallback = runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }.isSuccess
            if (!fallback) {
                pendingWakeStart = false
                ui.notice = "설정 화면을 열지 못했어요. 설정 > 앱 > 길안내 > 다른 앱 위에 표시에서 직접 허용해 주세요."
            }
        }
    }

    fun dismissOverlayDialog() {
        ui.overlayDialogOpen = false
        pendingWakeStart = false
        ui.notice = "권한을 허용하지 않으면 \"길안내\"라고 불렀을 때 알림으로 안내합니다."
    }

    override fun onResume() {
        super.onResume()
        if (!pendingWakeStart) return
        if (Settings.canDrawOverlays(this)) {
            pendingWakeStart = false
            startWakeService()
        } else {
            pendingWakeStart = false
            ui.wakeEnabled = VoiceWakeService.isEnabled(this)
            ui.notice = "'다른 앱 위에 표시' 권한이 허용되지 않았어요. 지금은 \"길안내\"라고 부르면 알림으로 안내합니다."
        }
    }

    private fun requestAudioThen(action: () -> Unit) {
        if (hasAudioPermission()) {
            action()
            return
        }
        pendingVoiceAction = action
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun hasAudioPermission(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
}

// ===================================================================== UI

@Composable
fun GilannaeApp(ui: GilannaeUiState, activity: MainActivity) {
    // 안드로이드 뒤로가기 버튼: 앱을 끄지 않고 전 단계로 돌아갑니다. (v0.8.0)
    BackHandler { activity.handleBackPressed() }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green,
            secondary = Green,
            background = Color(0xFFF7FAF8),
            surface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (ui.page) {
                "route" -> RouteScreen(
                    ui = ui,
                    onModeChange = activity::changeMode,
                    onSpeakAgain = { activity.startVoiceSession() },
                    onOpenMap = { activity.openMap(ui.destination, ui.mode) },
                    onChangeMapApp = activity::openMapAppPicker,
                    onRefreshTransit = activity::refreshTransit,
                    onSelectBusStop = activity::selectBusStop,
                    onOpenTagoKey = activity::openTagoKeyDialog,
                    onBack = activity::goHome
                )
                "navigation" -> NavigationScreen(
                    ui = ui,
                    onPick = { destination, mode -> activity.showRoute(destination, mode) },
                    onVoice = { activity.startVoiceSession() },
                    onHospitalRoute = { activity.showRoute(ui.favoriteHospital ?: "병원", TravelMode.TRANSIT) },
                    onRegisterHospital = activity::startHospitalRegistration,
                    onAddFavorite = activity::addFavoritePlace,
                    onRemoveFavorite = activity::removeFavoritePlace,
                    onRemoveRecent = activity::removeRecentPlace,
                    onPlaceInputChange = activity::updatePlaceInput,
                    onAddFavoriteFromInput = activity::addFavoriteFromInput,
                    onTaxi = { activity.openTaxiDialog(ui.destination.takeIf { it.isNotBlank() }) },
                    onRequestTaxiFromFamily = { activity.requestTaxiFromFamily() },
                    tab = ui.pageTab,
                    onTab = activity::selectTab,
                    onBack = activity::goHome
                )
                "schedule" -> ScheduleScreen(
                    ui = ui,
                    onHospitalRoute = { activity.showRoute(ui.favoriteHospital ?: "순천향대 부천병원", TravelMode.TRANSIT) },
                    onRegisterHospital = activity::startHospitalRegistration,
                    onAnnounce = activity::announce,
                    onAddSchedule = activity::openScheduleForm,
                    onDeleteSchedule = activity::deleteSchedule,
                    onAddPet = activity::openPetForm,
                    onDeletePet = activity::deletePetAppointment,
                    onPetRoute = activity::routeToPetClinic,
                    tab = ui.pageTab,
                    onTab = activity::selectTab,
                    onBack = activity::goHome
                )
                "fund", "family" -> FamilyScreen(
                    ui = ui,
                    tab = if (ui.page == "fund") "fund" else ui.pageTab,
                    onTab = activity::selectTab,
                    onOpenChat = activity::openFamilyChat,
                    onSendNews = activity::sendFamilyNews,
                    onOpenChatSettings = activity::openFamilyChatSettings,
                    onAddEntry = activity::openFundForm,
                    onDeleteEntry = activity::deleteFundEntry,
                    onAnnounce = activity::announce,
                    onBack = activity::goHome
                )
                "health" -> HealthScreen(
                    ui = ui,
                    onRegisterMedication = activity::startMedicationRegistration,
                    onAddMedication = activity::openMedicationForm,
                    onEditMedication = activity::editMedication,
                    onToggleMedicationAlarm = activity::toggleMedicationAlarm,
                    onDeleteMedication = activity::deleteMedication,
                    onAnnounce = activity::announce,
                    onToggleFamilyLink = activity::toggleFamilyVitalsLink,
                    onTestVital = activity::testVital,
                    onNotifyFamily = activity::notifyFamilyOfVital,
                    onOpenGuardian = { ui.page = "signup" },
                    onPrescriptionCamera = activity::startPrescriptionCamera,
                    onPrescriptionGallery = activity::startPrescriptionGallery,
                    onOcrReading = { ui.ocrReading },
                    statusOf = activity::benefitStatusOf,
                    onRequestFamily = activity::requestFamilyNotification,
                    onToggleExpanded = activity::toggleExpandedReminder,
                    tab = ui.pageTab,
                    onTab = activity::selectTab,
                    onBack = activity::goHome
                )
                "benefits" -> BenefitsScreen(
                    ui = ui,
                    statusOf = activity::benefitStatusOf,
                    onBirthYearChange = activity::changeBirthYear,
                    onToggleStatus = activity::toggleBenefitStatus,
                    onRequestFamily = activity::requestFamilyNotification,
                    onOpenHeader = { activity.announce("자녀 연락처는 회원가입 화면에서도 등록할 수 있습니다.") },
                    onToggleExpanded = activity::toggleExpandedReminder,
                    tab = ui.pageTab,
                    onTab = activity::selectTab,
                    onBack = activity::goHome
                )
                "emergency" -> EmergencyScreen(
                    ui = ui,
                    onDial = activity::dial,
                    onAnnounce = activity::announce,
                    onBack = activity::goHome
                )
                "signup" -> SignupScreen(
                    ui = ui,
                    onRoleChange = activity::updateSignupRole,
                    onNameChange = activity::updateSignupName,
                    onBirthDateChange = activity::updateSignupBirthDate,
                    onPhoneChange = activity::updateSignupPhone,
                    onUserIdChange = activity::updateSignupUserId,
                    onPasswordChange = activity::updateSignupPassword,
                    onPasswordConfirmChange = activity::updateSignupPasswordConfirm,
                    onGuardianName = activity::updateGuardianName,
                    onGuardianPhone = activity::updateGuardianPhone,
                    onSaveGuardian = activity::saveGuardian,
                    onSubmit = activity::submitSignup,
                    onOpenLogin = activity::openLogin,
                    onBack = activity::goHome
                )
                "login" -> LoginScreen(
                    ui = ui,
                    onUserIdChange = activity::updateLoginUserId,
                    onPasswordChange = activity::updateLoginPassword,
                    onSubmit = activity::submitLogin,
                    onOpenSignup = activity::openSignup,
                    onBack = activity::goHome
                )
                "profile" -> ProfileScreen(
                    ui = ui,
                    onEditProfile = { activity.openProfileEdit() },
                    onOpenSignup = activity::openSignup,
                    onOpenLogin = activity::openLogin,
                    onLogout = activity::logout,
                    onOpenWidgetGuide = activity::openWidgetGuide,
                    onWakeToggle = activity::toggleWake,
                    onChangeMapApp = activity::openMapAppPicker,
                    tab = ui.pageTab,
                    onTab = activity::selectTab,
                    onBack = activity::goHome
                )
                "profile_edit" -> ProfileEditScreen(
                    ui = ui,
                    onNameChange = activity::updateEditName,
                    onBirthDateChange = activity::updateEditBirthDate,
                    onPhoneChange = activity::updateEditPhone,
                    onGenderChange = activity::updateEditGender,
                    onBloodTypeChange = activity::updateEditBloodType,
                    onAddressChange = activity::updateEditAddress,
                    onConditionsChange = activity::updateEditConditions,
                    onToggleCondition = activity::toggleEditCondition,
                    onGuardianNameChange = activity::updateEditGuardianName,
                    onGuardianPhoneChange = activity::updateEditGuardianPhone,
                    onAddMedication = activity::openMedicationForm,
                    onEditMedication = activity::editMedication,
                    onDeleteMedication = activity::deleteMedication,
                    onToggleMedicationAlarm = activity::toggleMedicationAlarm,
                    onPrescriptionCamera = activity::startPrescriptionCamera,
                    onPrescriptionGallery = activity::startPrescriptionGallery,
                    onSave = activity::saveProfileEdit,
                    onBack = activity::goHome
                )
                else -> HomeScreen(
                    ui = ui,
                    onVoiceStart = { activity.startVoiceSession() },
                    onFeature = { key -> activity.openPage(key, key) },
                    onOpenCheckup = {
                        activity.openPage("health", "건강관리")
                        activity.selectTab("checkup")
                    },
                    onDial = activity::dial,
                    onAnnounce = activity::announce,
                    onLogin = activity::openLogin,
                    onSignup = activity::openSignup
                )
            }

            if (ui.mapAppDialogOpen) {
                MapAppPickerDialog(
                    current = ui.preferredMapApp,
                    onPick = activity::selectPreferredMap,
                    onDismiss = { ui.mapAppDialogOpen = false }
                )
            }

            if (ui.tagoKeyDialogOpen) {
                TagoKeyDialog(
                    draft = ui.tagoKeyDraft,
                    onDraftChange = { ui.tagoKeyDraft = it },
                    onSave = { activity.saveTagoKey(ui.tagoKeyDraft) },
                    onDismiss = { ui.tagoKeyDialogOpen = false }
                )
            }

            ui.guardianDialogBenefit?.let { benefit ->
                GuardianDialog(
                    ui = ui,
                    benefit = benefit,
                    onNameChange = { ui.dialogGuardianName = it },
                    onPhoneChange = { ui.dialogGuardianPhone = it },
                    onConfirm = activity::saveGuardianAndNotify,
                    onDismiss = activity::dismissGuardianDialog
                )
            }

            if (ui.overlayDialogOpen) {
                OverlayPermissionDialog(
                    onOpenSettings = activity::openOverlaySettings,
                    onDismiss = activity::dismissOverlayDialog
                )
            }

            ui.medicationConfirm?.let { confirm ->
                MedicationConfirmDialog(
                    confirm = confirm,
                    onNameChange = activity::updateMedicationConfirmName,
                    onPurposeChange = activity::updateMedicationConfirmPurpose,
                    onDailyDosesChange = activity::updateMedicationConfirmDoses,
                    onMealTimingChange = activity::updateMedicationConfirmMealTiming,
                    onSlotToggle = activity::toggleMedicationConfirmSlot,
                    onStartEdit = activity::startEditingMedicationConfirm,
                    onApplyEdit = activity::applyMedicationConfirmEdit,
                    onConfirm = activity::confirmMedicationDraft,
                    onDismiss = activity::dismissMedicationConfirm
                )
            }

            ui.medicationForm?.let { form ->
                MedicationFormDialog(
                    form = form,
                    onChange = activity::updateMedicationForm,
                    onSearchSuggestions = activity::searchMedicationSuggestions,
                    onPickSuggestion = activity::applyMedicationSuggestion,
                    onLookup = activity::lookupMedicationForForm,
                    onSubmit = activity::submitMedicationForm,
                    onDismiss = activity::dismissMedicationForm
                )
            }

            ui.medicationReminder?.let { reminder ->
                MedicationReminderDialog(
                    reminder = reminder,
                    onDismiss = activity::dismissMedicationReminder
                )
            }

            // ============================================ v0.8.0 새 확인창들
            ui.ocrConfirm?.let { confirm ->
                PrescriptionOcrDialog(
                    confirm = confirm,
                    onToggleItem = activity::toggleOcrItem,
                    onUpdateItem = activity::updateOcrItem,
                    onAddItem = activity::addOcrItem,
                    onRemoveItem = activity::removeOcrItem,
                    onRegister = activity::registerPrescriptionItems,
                    onDismiss = { ui.ocrConfirm = null }
                )
            }

            ui.scheduleForm?.let { form ->
                ScheduleFormDialog(
                    form = form,
                    onChange = activity::updateScheduleForm,
                    onSave = activity::saveScheduleFromForm,
                    onDismiss = { ui.scheduleForm = null }
                )
            }

            ui.petForm?.let { form ->
                PetFormDialog(
                    form = form,
                    onChange = activity::updatePetForm,
                    onSave = activity::savePetAppointmentFromForm,
                    onDismiss = { ui.petForm = null }
                )
            }

            ui.fundForm?.let { form ->
                FundFormDialog(
                    form = form,
                    onChange = activity::updateFundForm,
                    onSave = activity::saveFundFromForm,
                    onDismiss = { ui.fundForm = null }
                )
            }

            if (ui.familyChatDialogOpen) {
                FamilyChatDialog(
                    draft = ui.familyChatDraft,
                    savedUrl = ui.familyChatUrl,
                    onDraftChange = activity::updateFamilyChatDraft,
                    onSave = activity::saveFamilyChatUrl,
                    onSendNews = activity::sendFamilyNews,
                    onOpenLink = activity::openFamilyChat,
                    onDismiss = { ui.familyChatDialogOpen = false }
                )
            }

            if (ui.taxiDialogOpen) {
                TaxiDialog(
                    destination = ui.taxiDestination,
                    installedApps = ui.taxiApps,
                    onLaunchApp = activity::launchTaxiApp,
                    onCall = activity::callTaxi,
                    onRequestFamily = { activity.requestTaxiFromFamily() },
                    onDismiss = { ui.taxiDialogOpen = false }
                )
            }

            if (ui.widgetGuideOpen) {
                WidgetGuideDialog(
                    onOpenSettings = activity::openPhoneSettings,
                    onDismiss = { ui.widgetGuideOpen = false }
                )
            }
        }
    }
}

@Composable
private fun MapAppPickerDialog(
    current: PreferredMapApp?,
    onPick: (PreferredMapApp) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("어떤 지도로 안내할까요?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column {
                PreferredMapApp.values().forEach { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable { onPick(app) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = current == app, onClick = null)
                        Text(app.label, fontSize = 20.sp, color = Ink)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("닫기", fontSize = 17.sp) }
        }
    )
}

@Composable
private fun ScreenColumn(
    title: String,
    onBack: () -> Unit,
    tabs: List<MainActivity.PageTab> = emptyList(),
    selectedTab: String = "",
    onSelectTab: (String) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        TextButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("처음으로", fontSize = 16.sp)
        }
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
        if (tabs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            CategoryTabs(tabs = tabs, selected = selectedTab, onSelect = onSelectTab)
        }
        Spacer(Modifier.height(14.dp))
        content()
        Spacer(Modifier.height(28.dp))
    }
}

/** 대분류 화면 안의 소분류 탭 — 어르신이 누르기 쉽게 큰 버튼으로 보여 줍니다. */
@Composable
private fun CategoryTabs(
    tabs: List<MainActivity.PageTab>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            val active = tab.key == selected
            if (active) {
                Button(
                    onClick = { onSelect(tab.key) },
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(tab.label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { onSelect(tab.key) },
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(tab.label, fontSize = 16.sp, color = Ink)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    ui: GilannaeUiState,
    onVoiceStart: () -> Unit,
    onFeature: (String) -> Unit,
    onOpenCheckup: () -> Unit,
    onDial: (String) -> Unit,
    onAnnounce: (String) -> Unit,
    onLogin: () -> Unit,
    onSignup: () -> Unit
) {
    var reminderOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("길안내", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Green)
        Spacer(Modifier.height(8.dp))

        val profile = ui.userProfile
        Text(
            if (profile != null) "${profile.name}님, 안녕하세요" else "안녕하세요!",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text(
            if (profile != null) "만 ${profile.age()}세 · ${profile.role}" else "무엇을 도와드릴까요?",
            fontSize = 15.sp,
            color = Color.DarkGray
        )
        Spacer(Modifier.height(12.dp))

        // ------------------------------------------------ 1단: 초대형 음성 버튼
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = Green, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        ui.listening -> "듣고 있어요..."
                        ui.speaking -> "안내 중이에요..."
                        else -> "어디 가시나요?"
                    },
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ui.listening) Green else Ink
                )
                Text("눌러서 말씀하세요", fontSize = 15.sp, color = Color.DarkGray)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onVoiceStart,
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("🎤 말로 시키기", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                if (ui.lastHeard.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("들은 말: ${ui.lastHeard}", fontSize = 14.sp, color = Green)
                }
                if (ui.notice.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(ui.notice, fontSize = 13.sp, color = Color.Gray)
                }
                if (profile == null) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onLogin, modifier = Modifier.weight(1f).height(52.dp)) {
                            Text("로그인", fontSize = 17.sp)
                        }
                        OutlinedButton(onClick = onSignup, modifier = Modifier.weight(1f).height(52.dp)) {
                            Text("회원가입", fontSize = 17.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // ------------------------------------- 오늘 챙길 알림 (접힌 요약 → 눌러서 펼치기)
        if (ui.homeReminders.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { reminderOpen = !reminderOpen },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AlertBg)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "🔔 오늘 챙길 것 ${ui.homeReminders.size}건",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Red,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (reminderOpen) "접기 ▴" else "눌러서 자세히 보기 ▾",
                            fontSize = 13.sp,
                            color = Green
                        )
                    }
                    Text(
                        ui.homeReminders.first().title,
                        fontSize = 15.sp,
                        color = Ink,
                        maxLines = 1
                    )
                    if (reminderOpen) {
                        Spacer(Modifier.height(6.dp))
                        ui.homeReminders.take(5).forEach { reminder ->
                            Text("· ${reminder.title}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                            if (reminder.detail.isNotBlank()) {
                                Text("   ${reminder.detail}", fontSize = 13.sp, color = Color.DarkGray)
                            }
                        }
                        if (ui.homeReminders.size > 5) {
                            Text("외 ${ui.homeReminders.size - 5}건 더 있어요", fontSize = 13.sp, color = Color.DarkGray)
                        }
                        TextButton(
                            onClick = onOpenCheckup,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                        ) {
                            Text("검진·예방접종에서 자세히 보기 →", fontSize = 14.sp, color = Green)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // ------------------------------------------- 2단: 대분류 6개 (2열 큰 타일)
        val tiles = listOf(
            HomeTile("🗺️", "이동·길안내", "길찾기 · 택시", "navigation"),
            HomeTile("💊", "건강관리", "복용약 · 검진", "health"),
            HomeTile("📅", "일정관리", "내 일정 · 반려동물", "schedule"),
            HomeTile("🎁", "나라 혜택", "받을 수 있는 혜택", "benefits"),
            HomeTile("👨‍👩‍👧", "가족·생활", "단톡방 · 공금", "family"),
            HomeTile("👤", "내 정보·설정", "회원정보 · 위젯", "profile")
        )
        tiles.chunked(2).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { tile ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(104.dp)
                            .clickable { onFeature(tile.page) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Pale)
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(tile.emoji, fontSize = 30.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(tile.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Text(tile.sub, fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // ------------------------------------------------ 3단: 긴급 연락 한 줄
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = AlertBg)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("🚨 긴급 연락", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Red)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDial("112") },
                        modifier = Modifier.weight(1f).height(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Red),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("112", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onDial("119") },
                        modifier = Modifier.weight(1f).height(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Red),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("119", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val phone = AccountInput.phoneDigits(ui.guardianPhone)
                            if (phone.isNotBlank()) onDial(phone)
                            else onAnnounce("등록된 가족 연락처가 없어요. 내 정보·설정에서 등록해 주세요.")
                        },
                        modifier = Modifier.weight(1f).height(60.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("가족", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(
                    onClick = { onFeature("emergency") },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                ) {
                    Text("긴급할 때 이렇게 하세요 →", fontSize = 13.sp, color = Color.DarkGray)
                }
            }
        }

    }
}

/** 홈 화면 대분류 타일 한 개 */
private data class HomeTile(
    val emoji: String,
    val title: String,
    val sub: String,
    val page: String
)

@Composable
private fun NavigationScreen(
    ui: GilannaeUiState,
    onPick: (String, TravelMode) -> Unit,
    onVoice: () -> Unit,
    onHospitalRoute: () -> Unit,
    onRegisterHospital: () -> Unit,
    onAddFavorite: (String) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onPlaceInputChange: (String) -> Unit,
    onAddFavoriteFromInput: () -> Unit,
    onTaxi: () -> Unit,
    onRequestTaxiFromFamily: () -> Unit,
    tab: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit
) {
    var destinationInput by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(TravelMode.TRANSIT) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    ScreenColumn(
        title = "이동·길안내",
        onBack = onBack,
        tabs = listOf(MainActivity.PageTab("route", "길찾기"), MainActivity.PageTab("taxi", "택시 부르기")),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        if (tab == "taxi") {
            // ------------------------------------------------ 택시 부르기 (v0.8.1)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("🚕 택시 부르기", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        "카카오 T·우버가 깔려 있으면 바로 열고, 없으면 콜택시 전화로 연결해 드려요.",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onTaxi, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                        Icon(Icons.Default.LocalTaxi, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("택시 앱 열기 · 콜택시 전화", fontSize = 18.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("혼자 부르기 어려우시면", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Green)
                    Text(
                        "가족에게 \"대신 택시를 불러 달라\"고 문자나 카톡을 바로 보낼 수 있어요.",
                        fontSize = 14.sp,
                        color = Ink
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRequestTaxiFromFamily,
                        modifier = Modifier.fillMaxWidth().height(60.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("👨‍👩‍👧 가족에게 택시 불러달라고 하기", fontSize = 16.sp)
                    }
                    Text(
                        "문자 앱이 열리면 보내기만 누르시면 됩니다. 위치를 알려 주면 함께 적어 드려요.",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }
            return@ScreenColumn
        }

        // ---------------------------------------- 목적지 직접 입력 (v0.7.4)
        OutlinedTextField(
            value = destinationInput,
            onValueChange = { destinationInput = it },
            label = { Text("어디로 가실까요?") },
            placeholder = { Text("예: 평택대학교, 부천역") },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("어떻게 가실까요?", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf(TravelMode.WALK, TravelMode.TRANSIT, TravelMode.BUS, TravelMode.SUBWAY).forEach { mode ->
                ChoiceChip(
                    selected = searchMode == mode,
                    label = searchModeLabel(mode),
                    onClick = { searchMode = mode }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                val destination = destinationInput.trim()
                if (destination.isNotEmpty()) {
                    focus.clearFocus()
                    keyboard?.hide()
                    onPick(destination, searchMode)
                }
            },
            enabled = destinationInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            Icon(Icons.Default.Map, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("길안내 시작", fontSize = 19.sp)
        }
        Spacer(Modifier.height(12.dp))

        Button(onClick = onVoice, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Icon(Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("음성으로 목적지 말하기", fontSize = 18.sp)
        }
        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("자주 가는 병원", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(ui.favoriteHospital ?: "아직 등록된 병원이 없어요", fontSize = 18.sp, color = Ink)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ui.favoriteHospital != null) {
                        Button(onClick = onHospitalRoute, modifier = Modifier.weight(1f)) {
                            Text("병원 가는 길", fontSize = 16.sp)
                        }
                    }
                    OutlinedButton(onClick = onRegisterHospital, modifier = Modifier.weight(1f)) {
                        Text("병원 등록", fontSize = 16.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // ------------------------------------- v0.8.0 자주 가는 곳(즐겨찾기)
        Text("⭐ 자주 가는 곳", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        if (ui.favoritePlaces.isEmpty()) {
            Text(
                "아직 등록한 곳이 없어요. 최근 다녀온 곳 옆의 ⭐ 등록을 누르면 여기에 모여요.",
                fontSize = 14.sp,
                color = Color.Gray
            )
        } else {
            ui.favoritePlaces.forEach { place ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { onPick(place, TravelMode.TRANSIT) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("$place · 대중교통", fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = { onRemoveFavorite(place) }) {
                        Text("삭제", fontSize = 14.sp, color = Red)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = ui.placeInput,
            onValueChange = onPlaceInputChange,
            label = { Text("자주 가는 곳 이름 직접 입력") },
            placeholder = { Text("예: 부천역, 순천향대 부천병원") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onAddFavoriteFromInput,
            enabled = ui.placeInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("⭐ 자주 가는 곳에 올리기", fontSize = 16.sp)
        }

        Spacer(Modifier.height(18.dp))
        // ------------------------------------- v0.8.0 최근 다녀온 곳
        Text("🕘 최근 다녀온 곳", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(
            if (ui.recentPlaces.isEmpty()) "길안내를 하면 여기에 자동으로 쌓입니다"
            else "최근에 간 곳이 위에 있어요 (최대 10곳)",
            fontSize = 13.sp,
            color = Color.Gray
        )
        Spacer(Modifier.height(6.dp))
        ui.recentPlaces.forEach { place ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onPick(place, TravelMode.TRANSIT) },
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(place, fontSize = 17.sp)
                }
                Spacer(Modifier.width(6.dp))
                val alreadyFavorite = ui.favoritePlaces.any { it == place }
                OutlinedButton(
                    onClick = { onAddFavorite(place) },
                    enabled = !alreadyFavorite,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text(if (alreadyFavorite) "⭐ 등록됨" else "⭐ 등록", fontSize = 14.sp)
                }
                TextButton(onClick = { onRemoveRecent(place) }) {
                    Icon(Icons.Default.Delete, contentDescription = "지우기", modifier = Modifier.size(18.dp), tint = Color.Gray)
                }
            }
            Spacer(Modifier.height(6.dp))
        }

    }
}

@Composable
private fun RouteScreen(
    ui: GilannaeUiState,
    onModeChange: (TravelMode) -> Unit,
    onSpeakAgain: () -> Unit,
    onOpenMap: () -> Unit,
    onChangeMapApp: () -> Unit,
    onRefreshTransit: () -> Unit,
    onSelectBusStop: (BusStop) -> Unit,
    onOpenTagoKey: () -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(title = "가는 길 안내", onBack = onBack) {
        Text(ui.destination, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Green)
        Spacer(Modifier.height(4.dp))
        Text(routeSummary(ui.mode), fontSize = 18.sp, color = Ink)
        if (!ui.favoriteHospital.isNullOrBlank() && ui.favoriteHospital == ui.destination) {
            Spacer(Modifier.height(4.dp))
            Text("자주 가는 병원으로 등록된 곳이에요", fontSize = 14.sp, color = Green)
        }
        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TravelMode.values().forEach { mode ->
                val selected = ui.mode == mode
                if (selected) {
                    Button(
                        onClick = { onModeChange(mode) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(mode.label, fontSize = 15.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onModeChange(mode) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(mode.label, fontSize = 15.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // 대중교통·버스·지하철을 고르면 실시간 이번 차·막차 정보를 먼저 보여 줍니다.
        if (ui.mode != TravelMode.WALK) {
            TransitCards(
                ui = ui,
                onRefresh = onRefreshTransit,
                onSelectBusStop = onSelectBusStop,
                onOpenTagoKey = onOpenTagoKey
            )
            Spacer(Modifier.height(16.dp))
        }

        routeSteps(ui.destination, ui.mode).forEachIndexed { index, step ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${index + 1}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Green,
                        modifier = Modifier.width(28.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(step.first, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(step.second, fontSize = 15.sp, color = Color.DarkGray)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // 지금 쓰는 지도 앱을 한눈에 보여 주고, 여기서 바로 바꿀 수 있게 합니다.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("지도 앱", fontSize = 14.sp, color = Color.Gray)
                    Text(
                        ui.preferredMapApp?.label ?: "아직 고르지 않았어요",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                }
                OutlinedButton(
                    onClick = onChangeMapApp,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text("지도 변경", fontSize = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Button(onClick = onOpenMap, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Icon(Icons.Default.Map, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("지도 앱에서 열기", fontSize = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onSpeakAgain, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("음성으로 다시 말하기", fontSize = 17.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "표시된 경로는 예시입니다. 실제 길은 지도 앱에서 확인해 주세요.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

// ===================================================== 실시간 대중교통 카드

@Composable
private fun TransitCards(
    ui: GilannaeUiState,
    onRefresh: () -> Unit,
    onSelectBusStop: (BusStop) -> Unit,
    onOpenTagoKey: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("실시간 안내", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            if (ui.transitUpdatedAt.isNotEmpty()) {
                Text(
                    "${ui.transitUpdatedAt} 기준 · 오늘은 ${PublicTransitApi.dailyTypeLabel()} 시간표예요",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            }
        }
        OutlinedButton(
            onClick = onRefresh,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("새로고침", fontSize = 14.sp)
        }
    }
    Spacer(Modifier.height(8.dp))

    if (ui.transitLoading) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Green)
            Spacer(Modifier.width(10.dp))
            Text("실시간 정보를 받아 오는 중이에요…", fontSize = 16.sp, color = Ink)
        }
        Spacer(Modifier.height(6.dp))
    }

    ui.subwayInfo?.let { info ->
        SubwayInfoCard(info = info, nowMinute = ui.transitFetchedMinute)
        Spacer(Modifier.height(10.dp))
    }

    if (ui.mode == TravelMode.BUS || ui.selectedBusStop != null || ui.busCandidates.isNotEmpty()) {
        BusInfoCard(ui = ui, onSelectBusStop = onSelectBusStop)
        Spacer(Modifier.height(10.dp))
    }

    if (ui.transitNotice.isNotBlank()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AlertBg)
        ) {
            Text(
                ui.transitNotice,
                fontSize = 15.sp,
                color = Color(0xFF7A4B00),
                modifier = Modifier.padding(14.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    TextButton(onClick = onOpenTagoKey, contentPadding = PaddingValues(0.dp)) {
        Text("실시간 정보 인증키 설정", fontSize = 13.sp, color = Color.Gray)
    }
}

@Composable
private fun SubwayInfoCard(info: SubwayTransitInfo, nowMinute: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Pale)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Train, contentDescription = null, tint = Green, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("지하철 · ${info.dailyTypeLabel} 시간표", fontSize = 15.sp, color = Green)
            }
            Spacer(Modifier.height(4.dp))
            Text(info.station.titleText, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(info.headlineText(nowMinute), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)

            val warning = info.lastSoonDirection
            if (warning != null) {
                Spacer(Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AlertBg)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(
                            "이 교통수단이 오늘 마지막 차입니다!",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Red
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${warning.titleText} · ${warning.lastSoonText}",
                            fontSize = 16.sp,
                            color = Red
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            info.directions.forEachIndexed { index, direction ->
                if (index > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text("────────────", fontSize = 12.sp, color = Color(0xFFBBD2C5))
                    Spacer(Modifier.height(6.dp))
                }
                SubwayDirectionBlock(direction = direction, nowMinute = nowMinute)
            }
        }
    }
}

@Composable
private fun SubwayDirectionBlock(direction: SubwayDirection, nowMinute: Int) {
    val nextRelative = direction.nextMinutes?.minus(nowMinute)
    val afterNextRelative = direction.afterNextMinutes?.minus(nowMinute)

    Text(
        direction.titleText,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = Green
    )
    Spacer(Modifier.height(2.dp))

    TransitTimeRow(
        label = "이번 열차",
        value = when {
            direction.nextMinutes == null -> "없어요"
            nextRelative != null && nextRelative <= 0 -> "${PublicTransitApi.clockText(direction.nextMinutes)} · 곧 출발"
            else -> "${PublicTransitApi.clockText(direction.nextMinutes)} · ${nextRelative}분 후"
        },
        emphasize = true,
        valueColor = if (direction.isLastSoon) Red else Ink
    )
    TransitTimeRow(
        label = "다음 열차",
        value = direction.afterNextMinutes?.let { PublicTransitApi.clockText(it) + " · ${afterNextRelative}분 후" } ?: "없어요"
    )
    TransitTimeRow(
        label = "오늘 막차",
        value = direction.lastMinutes?.let { PublicTransitApi.clockText(it) } ?: "없어요",
        valueColor = if (direction.isLastSoon) Red else Ink
    )
}

@Composable
private fun TransitTimeRow(
    label: String,
    value: String,
    emphasize: Boolean = false,
    valueColor: Color = Ink
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 15.sp, color = Color.Gray, modifier = Modifier.width(80.dp))
        Text(
            value,
            fontSize = if (emphasize) 24.sp else 18.sp,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
private fun BusInfoCard(ui: GilannaeUiState, onSelectBusStop: (BusStop) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = Green, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("버스 · 부천시 정류소", fontSize = 15.sp, color = Green)
            }
            Spacer(Modifier.height(4.dp))

            val stop = ui.selectedBusStop
            if (stop == null) {
                Text("정류소를 찾지 못했어요", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            } else {
                Text(stop.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                if (stop.arsNo.isNotBlank()) {
                    Text("정류소 번호 ${stop.arsNo}", fontSize = 13.sp, color = Color.Gray)
                }
                Spacer(Modifier.height(6.dp))

                val arrivals = ui.busArrivals
                if (arrivals == null) {
                    if (!ui.transitLoading) {
                        Text("버스 도착 정보를 받지 못했어요", fontSize = 16.sp, color = Ink)
                    }
                } else if (arrivals.routes.isEmpty()) {
                    Text("지금은 오는 버스가 없어요", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Red)
                    Text("오늘 막차가 지났을 수 있어요", fontSize = 15.sp, color = Color.Gray)
                } else {
                    arrivals.routes.forEach { route ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${route.routeNo}번",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = Green,
                                modifier = Modifier.width(86.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(route.first.minutesText(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                                val detail = buildString {
                                    if (route.first.remainingStops > 0) append("${route.first.remainingStops}정류장 전")
                                    route.second?.let {
                                        if (isNotEmpty()) append(" · ")
                                        append("다음 ${it.minutesText()}")
                                    }
                                }
                                if (detail.isNotEmpty()) {
                                    Text(detail, fontSize = 13.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }

            if (ui.busCandidates.size > 1) {
                Spacer(Modifier.height(6.dp))
                Text("다른 정류장으로 보기", fontSize = 13.sp, color = Color.Gray)
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ui.busCandidates.forEach { candidate ->
                        val selected = candidate.id == ui.selectedBusStop?.id
                        OutlinedButton(
                            onClick = { onSelectBusStop(candidate) },
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            border = null
                        ) {
                            Text(
                                (if (selected) "✓ " else "") + candidate.name,
                                fontSize = 13.sp,
                                color = if (selected) Green else Ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagoKeyDialog(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("공공데이터 인증키", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column {
                Text(
                    "공공데이터포털에서 받은 인증키를 넣으면 실시간 이번 차·막차를 볼 수 있어요.\n입력한 키는 이 기기에만 저장됩니다.",
                    fontSize = 14.sp,
                    color = Ink
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    singleLine = true,
                    label = { Text("인증키") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("비워 두고 저장하면 기본 키로 돌아갑니다.", fontSize = 12.sp, color = Color.Gray)
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) { Text("저장", fontSize = 17.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", fontSize = 17.sp) }
        }
    )
}

@Composable
private fun ScheduleScreen(
    ui: GilannaeUiState,
    onHospitalRoute: () -> Unit,
    onRegisterHospital: () -> Unit,
    onAnnounce: (String) -> Unit,
    onAddSchedule: () -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onAddPet: () -> Unit,
    onDeletePet: (String) -> Unit,
    onPetRoute: (PetVetAppointment) -> Unit,
    tab: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(
        title = "일정관리",
        onBack = onBack,
        tabs = listOf(MainActivity.PageTab("mine", "내 일정"), MainActivity.PageTab("pet", "반려동물 병원")),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        if (tab == "pet") {
            PetScheduleSection(
                ui = ui,
                onAddPet = onAddPet,
                onDeletePet = onDeletePet,
                onPetRoute = onPetRoute
            )
            return@ScreenColumn
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("자주 가는 병원", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(ui.favoriteHospital ?: "아직 등록된 병원이 없어요", fontSize = 18.sp, color = Ink)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ui.favoriteHospital != null) {
                        Button(onClick = onHospitalRoute, modifier = Modifier.weight(1f)) {
                            Text("병원 가는 길", fontSize = 16.sp)
                        }
                    }
                    OutlinedButton(onClick = onRegisterHospital, modifier = Modifier.weight(1f)) {
                        Text("병원 등록", fontSize = 16.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        Text("📅 다가오는 일정", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("직접 넣고 지울 수 있어요", fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(6.dp))
        if (ui.schedules.isEmpty()) {
            Text("아직 넣은 일정이 없어요.", fontSize = 16.sp, color = Color.Gray)
        } else {
            ui.schedules.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
                            Text(item.dDayText(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Green)
                        }
                        if (item.place.isNotBlank()) Text(item.place, fontSize = 15.sp, color = Color.DarkGray)
                        Text(item.whenText(), fontSize = 15.sp, color = Green)
                        TextButton(onClick = { onDeleteSchedule(item.id) }, contentPadding = PaddingValues(0.dp)) {
                            Text("삭제", fontSize = 14.sp, color = Red)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = onAddSchedule, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("일정 추가하기", fontSize = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { onAnnounce("반려동물 병원 일정은 위의 '반려동물 병원' 탭에서 볼 수 있어요.") },
            contentPadding = PaddingValues(horizontal = 0.dp)
        ) {
            Text("🐾 반려동물 병원 일정도 함께 챙겨 드려요 →", fontSize = 13.sp, color = Color.Gray)
        }
    }
}

/** 일정관리 → 반려동물 병원 소분류 */
@Composable
private fun PetScheduleSection(
    ui: GilannaeUiState,
    onAddPet: () -> Unit,
    onDeletePet: (String) -> Unit,
    onPetRoute: (PetVetAppointment) -> Unit
) {
    Text("🐾 반려동물 병원 일정", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
    Text("아이 이름·동물병원·진료 날짜를 넣어 두면 잊지 않게 볼 수 있어요", fontSize = 13.sp, color = Color.Gray)
    Spacer(Modifier.height(6.dp))
    if (ui.petAppointments.isEmpty()) {
        Text("아직 넣은 반려동물 일정이 없어요.", fontSize = 16.sp, color = Color.Gray)
    } else {
        ui.petAppointments.forEach { appointment ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Pets, contentDescription = null, tint = Green, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${appointment.petName} · ${appointment.clinicName}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            modifier = Modifier.weight(1f)
                        )
                        Text(appointment.dDayText(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Green)
                    }
                    Text(appointment.whenText(), fontSize = 15.sp, color = Green)
                    if (appointment.memo.isNotBlank()) {
                        Text(appointment.memo, fontSize = 14.sp, color = Color.DarkGray)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onPetRoute(appointment) },
                            modifier = Modifier.weight(1f).height(50.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("동물병원 길안내", fontSize = 15.sp)
                        }
                        OutlinedButton(
                            onClick = { onDeletePet(appointment.id) },
                            modifier = Modifier.height(50.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text("삭제", fontSize = 14.sp, color = Red)
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Button(onClick = onAddPet, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(Icons.Default.Pets, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("🐾 반려동물 병원 일정 추가", fontSize = 17.sp)
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "동물병원 길안내를 누르면 대중교통으로 가는 길을 바로 열어 드려요.",
        fontSize = 13.sp,
        color = Color.Gray
    )
}

@Composable
private fun FamilyScreen(
    ui: GilannaeUiState,
    tab: String,
    onTab: (String) -> Unit,
    onOpenChat: () -> Unit,
    onSendNews: () -> Unit,
    onOpenChatSettings: () -> Unit,
    onAddEntry: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAnnounce: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(
        title = "가족·생활",
        onBack = onBack,
        tabs = listOf(MainActivity.PageTab("chat", "가족 단톡방"), MainActivity.PageTab("fund", "가족 공금")),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        if (tab == "fund") {
            FundSection(
                ui = ui,
                onAddEntry = onAddEntry,
                onDeleteEntry = onDeleteEntry,
                onAnnounce = onAnnounce
            )
            return@ScreenColumn
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("💬 가족 단톡방", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "누르면 카카오톡이 바로 열립니다. 가족방을 골라 들어가세요.",
                    fontSize = 14.sp,
                    color = Color.DarkGray
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onOpenChat, modifier = Modifier.fillMaxWidth().height(62.dp)) {
                    Icon(Icons.Default.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("💬 가족 카톡 열기", fontSize = 19.sp)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSendNews, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                    Icon(Icons.Default.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("📣 카톡으로 오늘 소식 보내기", fontSize = 17.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "복용약·혈압·미수령 혜택·다음 일정을 한 통에 담아 보냅니다.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(2.dp))
                TextButton(onClick = onOpenChatSettings, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Text("오픈채팅 링크 설정(선택)", fontSize = 14.sp, color = Color.Gray)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("가족에게 알림", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(
                    if (ui.familyVitalsLinked) "이상 수치가 생기면 가족에게 문자로 알려 드려요."
                    else "가족 알림이 꺼져 있어요. 건강관리 → 혈압·맥박에서 켤 수 있어요.",
                    fontSize = 14.sp,
                    color = Ink
                )
            }
        }
    }
}

/** 가족·생활 → 가족 공금 소분류 */
@Composable
private fun FundSection(
    ui: GilannaeUiState,
    onAddEntry: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAnnounce: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Pale)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("가족 공금 잔액", fontSize = 17.sp, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text("${wonText(ui.fundBalance)}원", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(
                if (ui.fundEntries.isEmpty()) "내역을 넣으면 잔액이 자동으로 계산돼요"
                else "넣은 돈과 쓴 돈을 더한 금액이에요",
                fontSize = 14.sp,
                color = Color.Gray
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("최근 내역", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
    Spacer(Modifier.height(8.dp))
    if (ui.fundEntries.isEmpty()) {
        Text("아직 내역이 없어요. 아래 버튼으로 넣어 주세요.", fontSize = 15.sp, color = Color.Gray)
    } else {
        ui.fundEntries.forEach { entry ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(entry.dateText(), fontSize = 14.sp, color = Color.DarkGray)
                    }
                    Text(
                        entry.amountText(),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.amount >= 0) Green else Red
                    )
                    TextButton(onClick = { onDeleteEntry(entry.id) }) {
                        Text("삭제", fontSize = 13.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Button(onClick = onAddEntry, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("공금 내역 추가하기", fontSize = 17.sp)
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = { onAnnounce("자녀에게 공금을 요청하는 기능은 다음 단계에서 연결됩니다.") },
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        Text("자녀에게 요청하기", fontSize = 17.sp)
    }
}

@Composable
private fun HealthScreen(
    ui: GilannaeUiState,
    onRegisterMedication: () -> Unit,
    onAddMedication: () -> Unit,
    onEditMedication: (String) -> Unit,
    onToggleMedicationAlarm: (String, Boolean) -> Unit,
    onDeleteMedication: (String) -> Unit,
    onAnnounce: (String) -> Unit,
    onToggleFamilyLink: (Boolean) -> Unit,
    onTestVital: (Boolean) -> Unit,
    onNotifyFamily: (VitalRecord) -> Unit,
    onOpenGuardian: () -> Unit,
    onPrescriptionCamera: () -> Unit,
    onPrescriptionGallery: () -> Unit,
    onOcrReading: () -> Boolean,
    statusOf: (String) -> BenefitStatus,
    onRequestFamily: (WelfareBenefit) -> Unit,
    onToggleExpanded: (String) -> Unit,
    tab: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit
) {
    val latest = ui.vitals.firstOrNull()
    val watchVital = ui.vitals.firstOrNull { it.device == "워치" }
    val ringVital = ui.vitals.firstOrNull { it.device == "스마트링" }

    ScreenColumn(
        title = "건강관리",
        onBack = onBack,
        tabs = listOf(
            MainActivity.PageTab("meds", "복용약"),
            MainActivity.PageTab("ocr", "처방전 사진"),
            MainActivity.PageTab("vitals", "혈압·맥박"),
            MainActivity.PageTab("checkup", "검진·예방접종")
        ),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        when (tab) {
            "ocr" -> {
                PrescriptionPhotoSection(
                    ui = ui,
                    onPrescriptionCamera = onPrescriptionCamera,
                    onPrescriptionGallery = onPrescriptionGallery,
                    onOcrReading = onOcrReading
                )
                return@ScreenColumn
            }
            "vitals" -> {
                VitalSection(
                    ui = ui,
                    latest = latest,
                    watchVital = watchVital,
                    ringVital = ringVital,
                    onToggleFamilyLink = onToggleFamilyLink,
                    onTestVital = onTestVital,
                    onNotifyFamily = onNotifyFamily,
                    onOpenGuardian = onOpenGuardian
                )
                return@ScreenColumn
            }
            "checkup" -> {
                CheckupSection(
                    ui = ui,
                    statusOf = statusOf,
                    onRequestFamily = onRequestFamily,
                    onToggleExpanded = onToggleExpanded
                )
                return@ScreenColumn
            }
        }

        // ------------------------------------------------ 복용약 소분류
        if (ui.reminders.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AlertBg)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("약이 곧 떨어져요", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Red)
                    Spacer(Modifier.height(4.dp))
                    ui.reminders.forEach { med ->
                        Text("${med.name} · ${med.daysLeftText()}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                    Text("병원에 들러 처방받으세요.", fontSize = 15.sp, color = Ink)
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        Text("복용 중인 약", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("하루 몇 번, 무엇 때문에 먹는 약인지 큰 글씨로 보여 드려요", fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(6.dp))
        if (ui.medications.isEmpty()) {
            Text("등록된 복용약이 없어요.", fontSize = 16.sp, color = Color.Gray)
        } else {
            ui.medications.forEach { med ->
                MedicationManageCard(
                    med = med,
                    onToggleAlarm = { enabled -> onToggleMedicationAlarm(med.name, enabled) },
                    onEdit = { onEditMedication(med.name) },
                    onDelete = { onDeleteMedication(med.name) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onRegisterMedication, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Icon(Icons.Default.Medication, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("복용약 등록하기 (말로)", fontSize = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = onAddMedication, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("직접 입력해서 등록", fontSize = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { onAnnounce("처방전·약 봉투 사진으로 등록하려면 위의 '처방전 사진' 탭을 눌러 주세요.") },
            contentPadding = PaddingValues(horizontal = 0.dp)
        ) {
            Text("📷 처방전 사진으로 한 번에 등록하기 →", fontSize = 13.sp, color = Color.Gray)
        }
        Spacer(Modifier.height(16.dp))

        Text("오늘 약 복용", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        var morning by remember { mutableStateOf(true) }
        var lunch by remember { mutableStateOf(true) }
        var evening by remember { mutableStateOf(false) }
        listOf(
            Triple("아침", morning, { value: Boolean -> morning = value }),
            Triple("점심", lunch, { value: Boolean -> lunch = value }),
            Triple("저녁", evening, { value: Boolean -> evening = value })
        ).forEach { (label, checked, onChange) ->
            Row(
                Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = { onChange(it) })
                Text("$label 약 먹었어요", fontSize = 17.sp, color = Ink)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { onAnnounce("걸음 수와 혈압은 건강기기 연동 후 자동으로 채워집니다.") },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("건강기기 연결 안내", fontSize = 16.sp)
        }
    }
}

/** 건강관리 → 처방전 사진 소분류 */
@Composable
private fun PrescriptionPhotoSection(
    ui: GilannaeUiState,
    onPrescriptionCamera: () -> Unit,
    onPrescriptionGallery: () -> Unit,
    onOcrReading: () -> Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Pale)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("📷 처방전·약 봉투 사진 등록", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Green)
            Text(
                "사진을 찍으면 약 이름과 하루 몇 번·식전식후를 찾아 알려 드려요.",
                fontSize = 14.sp,
                color = Ink
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrescriptionCamera,
                    enabled = !onOcrReading(),
                    modifier = Modifier.weight(1f).height(60.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("사진 찍기", fontSize = 17.sp)
                }
                OutlinedButton(
                    onClick = onPrescriptionGallery,
                    enabled = !onOcrReading(),
                    modifier = Modifier.weight(1f).height(60.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("앨범에서 고르기", fontSize = 16.sp)
                }
            }
            if (onOcrReading()) {
                Spacer(Modifier.height(8.dp))
                Text("사진에서 약 이름을 읽고 있어요...", fontSize = 14.sp, color = Green)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text("이렇게 쓰세요", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
    Text("1. 약 봉투나 처방전을 밝은 곳에 놓고 찍으세요.", fontSize = 15.sp, color = Ink)
    Text("2. 읽어 준 약 이름과 복용 방법을 확인해 주세요.", fontSize = 15.sp, color = Ink)
    Text("3. [선택한 약 모두 등록] 을 누르면 복용 알림까지 한 번에 맞춰 드려요.", fontSize = 15.sp, color = Ink)
    Spacer(Modifier.height(10.dp))
    Text(
        "사진은 기기 안에서만 읽고 밖으로 보내지 않습니다.",
        fontSize = 13.sp,
        color = Color.Gray
    )
    Spacer(Modifier.height(12.dp))
    Text(
        "등록된 약 ${ui.medications.size}개 · 복용약 탭에서 확인할 수 있어요",
        fontSize = 14.sp,
        color = Color.Gray
    )
}

/** 건강관리 → 혈압·맥박 소분류 */
@Composable
private fun VitalSection(
    ui: GilannaeUiState,
    latest: VitalRecord?,
    watchVital: VitalRecord?,
    ringVital: VitalRecord?,
    onToggleFamilyLink: (Boolean) -> Unit,
    onTestVital: (Boolean) -> Unit,
    onNotifyFamily: (VitalRecord) -> Unit,
    onOpenGuardian: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard(Modifier.weight(1f), "최근 혈압", latest?.bloodPressureText() ?: "-", Icons.Default.HealthAndSafety)
        StatCard(Modifier.weight(1f), "최근 맥박", latest?.pulseText() ?: "-", Icons.Default.Favorite)
    }
    Spacer(Modifier.height(16.dp))

    if (latest != null && latest.isAbnormal) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = AlertBg)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("이상 수치가 감지됐어요", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Red)
                Spacer(Modifier.height(4.dp))
                Text("${latest.device} · ${latest.timeLabel} · ${latest.summaryText()}", fontSize = 16.sp, color = Ink)
                Text(
                    VitalRules.abnormalReason(latest.systolic, latest.diastolic, latest.pulse),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Red
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (ui.familyVitalsLinked) "가족에게 이상 수치 알림을 보냈어요."
                    else "가족 알림이 꺼져 있어 아무에게도 알리지 않았어요.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onNotifyFamily(latest) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("가족에게 알리기", fontSize = 17.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    Text("워치·스마트링 최근 측정", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
    Spacer(Modifier.height(6.dp))
    val deviceVitals = listOfNotNull(watchVital, ringVital)
    if (deviceVitals.isEmpty()) {
        Text("아직 측정 기록이 없어요.", fontSize = 16.sp, color = Color.Gray)
    } else {
        deviceVitals.forEach { record -> VitalCard(record) }
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "기준: 수축기 140 이상 또는 90 이하, 이완기 90 이상, 맥박 100 이상 또는 50 이하",
        fontSize = 13.sp,
        color = Color.Gray
    )
    Spacer(Modifier.height(16.dp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Pale)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("가족에게 알림", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        if (ui.familyVitalsLinked) "이상 수치가 생기면 가족에게 문자로 알림"
                        else "이상 수치가 생겨도 가족에게 알리지 않음",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                }
                Switch(checked = ui.familyVitalsLinked, onCheckedChange = onToggleFamilyLink)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenGuardian, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("가족 연락처 등록 · 변경", fontSize = 16.sp)
            }
        }
    }
    Spacer(Modifier.height(16.dp))

    Text("측정 수치 테스트", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { onTestVital(false) }, modifier = Modifier.weight(1f).height(54.dp)) {
            Text("정상 수치", fontSize = 16.sp)
        }
        OutlinedButton(onClick = { onTestVital(true) }, modifier = Modifier.weight(1f).height(54.dp)) {
            Text("이상 수치", fontSize = 16.sp, color = Red)
        }
    }
}

/** 건강검진·예방접종으로 보여 줄 혜택인지 */
private fun isCheckupLike(id: String): Boolean =
    id.startsWith("national_checkup") || id.startsWith("dental_scaling") ||
        id.startsWith("flu_vaccine") || id.startsWith("pneumococcus_vaccine") ||
        id.startsWith("cancer_")

/** 건강관리 → 검진·예방접종 소분류 (접힌 요약 → 눌러서 자세히) */
@Composable
private fun CheckupSection(
    ui: GilannaeUiState,
    statusOf: (String) -> BenefitStatus,
    onRequestFamily: (WelfareBenefit) -> Unit,
    onToggleExpanded: (String) -> Unit
) {
    val items = ui.benefits.filter { isCheckupLike(it.id) }
    Text("🩺 국가건강검진 · 예방접종", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
    Text("카드를 누르면 대상·기간·신청 방법을 펼쳐 볼 수 있어요", fontSize = 13.sp, color = Color.Gray)
    Spacer(Modifier.height(8.dp))

    if (items.isEmpty()) {
        Text("지금 나이에 해당하는 검진·예방접종이 없어요.", fontSize = 16.sp, color = Color.Gray)
    }
    items.forEach { benefit ->
        CollapsibleAlertCard(
            emoji = if (benefit.id.startsWith("national_checkup")) "🏥" else "💉",
            title = benefit.remindTitle.ifBlank { benefit.title },
            summary = benefit.remindDetail.ifBlank { benefit.summary },
            expanded = ui.expandedReminders.contains(benefit.id),
            onToggle = { onToggleExpanded(benefit.id) },
            detail = {
                InfoRow("지원 대상", "만 ${benefit.minAge}세 이상")
                InfoRow("담당 기관", benefit.agency)
                InfoRow("기간", if (benefit.id.startsWith("national_checkup")) "매년 12월 31일까지" else "연중 (기관 일정에 따라)")
                Spacer(Modifier.height(4.dp))
                Text("신청·이용 방법", fontSize = 14.sp, color = Color.Gray)
                Text(benefit.howTo, fontSize = 15.sp, color = Ink)
                if (statusOf(benefit.id) == BenefitStatus.NOT_RECEIVED) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onRequestFamily(benefit) },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("가족에게 대신 신청 알림 보내기", fontSize = 15.sp)
                    }
                }
            }
        )
        Spacer(Modifier.height(8.dp))
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "혜택 내용은 정책에 따라 달라질 수 있어요. 신청 전에 주민센터나 복지로에서 확인해 주세요.",
        fontSize = 12.sp,
        color = Color.Gray
    )
}

/** 알림 요약 카드 — 처음엔 제목·한 줄 요약만, 누르면 자세히 펼쳐집니다. */
@Composable
private fun CollapsibleAlertCard(
    emoji: String,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    detail: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (expanded) Color(0xFFFFFBF2) else Color.White
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$emoji ", fontSize = 20.sp)
                Text(
                    title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (expanded) "접기 ▴" else "눌러서 자세히 보기 ▾",
                    fontSize = 13.sp,
                    color = Green
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                summary,
                fontSize = 15.sp,
                color = Color.DarkGray,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (expanded) {
                Spacer(Modifier.height(10.dp))
                detail()
            }
        }
    }
}

@Composable
private fun VitalCard(record: VitalRecord) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (record.isAbnormal) AlertBg else Color.White
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(record.device, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(record.timeLabel, fontSize = 14.sp, color = Color.Gray)
                }
                Text(
                    VitalRules.verdictText(record.isAbnormal),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (record.isAbnormal) Red else Green
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(record.summaryText(), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            if (record.isAbnormal) {
                Text(
                    VitalRules.abnormalReason(record.systolic, record.diastolic, record.pulse),
                    fontSize = 15.sp,
                    color = Red
                )
            }
        }
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, icon: ImageVector) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Pale)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = Green, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, fontSize = 14.sp, color = Color.DarkGray)
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
    }
}

@Composable
private fun BenefitsScreen(
    ui: GilannaeUiState,
    statusOf: (String) -> BenefitStatus,
    onBirthYearChange: (Int) -> Unit,
    onToggleStatus: (WelfareBenefit) -> Unit,
    onRequestFamily: (WelfareBenefit) -> Unit,
    onOpenHeader: () -> Unit,
    onToggleExpanded: (String) -> Unit,
    tab: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(
        title = "나라 혜택",
        onBack = onBack,
        tabs = listOf(
            MainActivity.PageTab("list", "받을 수 있는 혜택"),
            MainActivity.PageTab("family", "가족에게 알림")
        ),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        if (tab == "family") {
            BenefitsFamilySection(
                ui = ui,
                onOpenHeader = onOpenHeader
            )
            return@ScreenColumn
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                val profile = ui.userProfile
                Text(
                    if (profile != null) "${profile.birthSummary()}" else "${ui.birthYear}년생 · 만 ${ui.age}세",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Green
                )
                Text(
                    "받을 수 있는 혜택 ${ui.benefits.size}건 · 수령 완료 ${ui.receivedCount}건",
                    fontSize = 15.sp,
                    color = Ink
                )
                Text(
                    "정책 기준일 ${WelfareRepository.POLICY_BASIS_DATE} · 업데이트 ${WelfareRepository.POLICY_UPDATED_AT}",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(10.dp))
                if (profile != null) {
                    Text(
                        "${profile.name}님의 생년월일로 만 나이를 계산했어요. 바꾸려면 내 정보를 확인해 주세요.",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("출생연도", fontSize = 15.sp, color = Ink)
                        OutlinedButton(
                            onClick = { onBirthYearChange(-1) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)
                        ) { Text("−", fontSize = 18.sp) }
                        Text("${ui.birthYear}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        OutlinedButton(
                            onClick = { onBirthYearChange(1) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)
                        ) { Text("+", fontSize = 18.sp) }
                    }
                    Text(
                        "회원가입하면 생년월일로 만 나이를 정확히 계산해 드려요",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("카드를 누르면 대상·기간·신청 방법이 펼쳐집니다", fontSize = 13.sp, color = Color.Gray)
        Spacer(Modifier.height(8.dp))

        ui.benefits.forEach { benefit ->
            val status = statusOf(benefit.id)
            val expanded = ui.expandedReminders.contains(benefit.id)
            val lastRequest = ui.familyRequests.firstOrNull { it.benefitId == benefit.id }
            CollapsibleAlertCard(
                emoji = benefitEmoji(benefit.id),
                title = benefit.title,
                summary = benefit.summary,
                expanded = expanded,
                onToggle = { onToggleExpanded(benefit.id) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        status.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (status == BenefitStatus.RECEIVED) Green else Red
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${benefit.agency} · 만 ${benefit.minAge}세 이상", fontSize = 13.sp, color = Color.Gray)
                }
                Spacer(Modifier.height(6.dp))
                Text("신청·이용 방법", fontSize = 14.sp, color = Color.Gray)
                Text(benefit.howTo, fontSize = 15.sp, color = Ink)
                Text("정책 기준일 ${benefit.basisDate}", fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(10.dp))
                if (status == BenefitStatus.NOT_RECEIVED) {
                    Button(onClick = { onRequestFamily(benefit) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("자녀에게 대신 신청 알림 보내기", fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                OutlinedButton(onClick = { onToggleStatus(benefit) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(
                        if (status == BenefitStatus.RECEIVED) "미수령으로 되돌리기" else "수령 완료로 표시",
                        fontSize = 15.sp
                    )
                }
                if (lastRequest != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "보호자에게 알림 보냄 · ${lastRequest.requestedAt} (${lastRequest.channel})",
                        fontSize = 12.sp,
                        color = Green
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "혜택 내용과 신청 방법은 정책 변경에 따라 달라질 수 있습니다. 신청 전에 주민센터나 복지로에서 확인해 주세요.",
            fontSize = 12.sp,
            color = Color.Gray
        )
    }
}

/** 혜택 종류를 한눈에 알아보기 위한 표시 */
private fun benefitEmoji(id: String): String = when {
    id.startsWith("national_checkup") -> "🏥"
    id.startsWith("dental") -> "🦷"
    id.startsWith("flu_vaccine") || id.startsWith("pneumococcus") -> "💉"
    id.startsWith("cancer") -> "🩺"
    id.startsWith("basic_pension") -> "💰"
    id.startsWith("senior_transit") -> "🚇"
    id.startsWith("dental_implant") -> "🦷"
    else -> "🎁"
}

/** 나라 혜택 → 가족에게 알림 소분류 */
@Composable
private fun BenefitsFamilySection(
    ui: GilannaeUiState,
    onOpenHeader: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onOpenHeader() }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Person, contentDescription = null, tint = Green)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (ui.guardianSaved) "자녀 ${ui.guardianName.ifBlank { "보호자" }} · ${AccountInput.formatPhone(ui.guardianPhone)}"
                    else "자녀 연락처가 아직 없어요",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Text("회원가입 화면에서 등록할 수 있어요", fontSize = 13.sp, color = Color.Gray)
            }
        }
    }
    Spacer(Modifier.height(16.dp))

    Text("가족에게 보낸 알림", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
    Spacer(Modifier.height(6.dp))
    if (ui.familyRequests.isEmpty()) {
        Text(
            "아직 보낸 알림이 없어요. '받을 수 있는 혜택' 탭에서 카드를 펼쳐 [자녀에게 대신 신청 알림 보내기] 를 누르면 여기에 쌓입니다.",
            fontSize = 14.sp,
            color = Color.Gray
        )
    } else {
        ui.familyRequests.forEach { request ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    val title = ui.benefits.firstOrNull { it.id == request.benefitId }?.title ?: request.benefitId
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text("${request.requestedAt} · ${request.channel}", fontSize = 13.sp, color = Green)
                }
            }
        }
    }
}

@Composable
private fun BenefitCard(
    benefit: WelfareBenefit,
    status: BenefitStatus,
    lastRequest: FamilyRequest?,
    onToggleStatus: () -> Unit,
    onRequestFamily: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (status == BenefitStatus.RECEIVED) Color.White else Color(0xFFFFFBF2)
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(benefit.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
                Text(
                    status.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (status == BenefitStatus.RECEIVED) Green else Red
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(benefit.summary, fontSize = 15.sp, color = Color.DarkGray)
            Spacer(Modifier.height(6.dp))
            Text("${benefit.agency} · 만 ${benefit.minAge}세 이상", fontSize = 13.sp, color = Color.Gray)
            Text("정책 기준일 ${benefit.basisDate}", fontSize = 12.sp, color = Color.Gray)
            Spacer(Modifier.height(10.dp))

            if (status == BenefitStatus.NOT_RECEIVED) {
                Button(onClick = onRequestFamily, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("자녀에게 대신 신청 알림 보내기", fontSize = 16.sp)
                }
                Spacer(Modifier.height(6.dp))
            }
            OutlinedButton(onClick = onToggleStatus, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(
                    if (status == BenefitStatus.RECEIVED) "미수령으로 되돌리기" else "수령 완료로 표시",
                    fontSize = 15.sp
                )
            }
            if (lastRequest != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "보호자에게 알림 보냄 · ${lastRequest.requestedAt} (${lastRequest.channel})",
                    fontSize = 12.sp,
                    color = Green
                )
            }
        }
    }
}

@Composable
private fun EmergencyScreen(
    ui: GilannaeUiState,
    onDial: (String) -> Unit,
    onAnnounce: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenColumn(title = "긴급 도움", onBack = onBack) {
        Text("급하면 큰 빨간 버튼을 누르세요.", fontSize = 17.sp, color = Ink)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onDial("119") },
            modifier = Modifier.fillMaxWidth().height(96.dp),
            shape = RoundedCornerShape(20.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Red)
        ) {
            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Text("119 구급차 부르기", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val phone = AccountInput.phoneDigits(ui.guardianPhone)
                if (phone.isNotBlank()) onDial(phone)
                else onAnnounce("등록된 자녀 연락처가 없어요. 회원가입 화면에서 자녀 연락처를 등록해 주세요.")
            },
            modifier = Modifier.fillMaxWidth().height(88.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (ui.guardianSaved) "자녀에게 전화" else "자녀 연락처 등록하기",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("긴급할 때 이렇게 하세요", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Green)
                Text("1. 119에 전화해 주소와 상태를 말하세요.", fontSize = 15.sp, color = Ink)
                Text("2. 문을 열어 두고 도움을 기다리세요.", fontSize = 15.sp, color = Ink)
                Text("3. 자녀에게도 바로 알려 주세요.", fontSize = 15.sp, color = Ink)
            }
        }
    }
}

@Composable
private fun SignupScreen(
    ui: GilannaeUiState,
    onRoleChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onBirthDateChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onUserIdChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordConfirmChange: (String) -> Unit,
    onGuardianName: (String) -> Unit,
    onGuardianPhone: (String) -> Unit,
    onSaveGuardian: () -> Unit,
    onSubmit: () -> Unit,
    onOpenLogin: () -> Unit,
    onBack: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }

    ScreenColumn(title = "회원가입", onBack = onBack) {
        Text("누가 가입하시나요?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        UserProfile.ROLES.forEach { role ->
            Row(
                Modifier.fillMaxWidth().clickable { onRoleChange(role) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = ui.signupRole == role, onClick = { onRoleChange(role) })
                Text(
                    if (role == UserProfile.ROLE_SENIOR) "어르신 본인이 가입합니다" else "자녀(보호자)가 가입합니다",
                    fontSize = 18.sp,
                    color = Ink
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("이름", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.signupName,
            onValueChange = onNameChange,
            label = { Text("이름 (예: 김영수)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Text("생년월일", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("나이에 맞는 복지 혜택을 골라 드려요", fontSize = 14.sp, color = Color.Gray)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.signupBirthDate,
            onValueChange = onBirthDateChange,
            label = { Text("생년월일 (예: 1955-03-15)") },
            placeholder = { Text("19550315") },
            singleLine = true,
            visualTransformation = BirthDateVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Text("숫자 8자리만 넣어도 하이픈을 자동으로 넣어 드려요", fontSize = 13.sp, color = Color.Gray)

        Spacer(Modifier.height(14.dp))
        Text("연락처", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.signupPhone,
            onValueChange = onPhoneChange,
            label = { Text("휴대폰 번호 (예: 010-1234-5678)") },
            singleLine = true,
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Text("아이디", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.signupUserId,
            onValueChange = onUserIdChange,
            label = { Text("아이디 (영문·숫자 4자 이상)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Text("비밀번호", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.signupPassword,
            onValueChange = onPasswordChange,
            label = { Text("비밀번호 (4자 이상)") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.signupPasswordConfirm,
            onValueChange = onPasswordConfirmChange,
            label = { Text("비밀번호 확인") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { showPassword = !showPassword }, contentPadding = PaddingValues(0.dp)) {
            Text(if (showPassword) "비밀번호 숨기기" else "비밀번호 보기", fontSize = 14.sp, color = Green)
        }

        if (ui.signupError.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AlertBg)
            ) {
                Text(
                    ui.signupError,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Red,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(6.dp))
        Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text("가입하고 시작하기", fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenLogin, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("이미 가입했어요 · 로그인", fontSize = 17.sp)
        }

        Spacer(Modifier.height(20.dp))
        Text("자녀(보호자) 연락처 (선택)", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("미수령 혜택을 자녀에게 대신 신청해 달라고 알릴 때 써요", fontSize = 14.sp, color = Color.Gray)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.guardianName,
            onValueChange = onGuardianName,
            label = { Text("자녀 이름") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.guardianPhone,
            onValueChange = onGuardianPhone,
            label = { Text("자녀 전화번호 (예: 010-1234-5678)") },
            singleLine = true,
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onSaveGuardian, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("자녀 연락처 저장", fontSize = 16.sp)
        }

        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Pale)) {
            Column(Modifier.padding(16.dp)) {
                Text("개인정보 보호", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Green)
                Spacer(Modifier.height(6.dp))
                Text(
                    "비밀번호는 원문 대신 암호화한 값(SHA-256)으로만 이 기기에 저장하고, 밖으로 보내지 않습니다.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "부모님 계정은 부모님 본인 소유입니다. 가족 일정과 건강정보는 부모님 동의 후 공유합니다.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "휴대폰 본인인증(문자 인증)은 다음 업데이트에서 연결할 예정이에요. 지금은 이 기기에만 계정이 저장됩니다.",
                    fontSize = 14.sp,
                    color = Color.DarkGray
                )
            }
        }
    }
}

@Composable
private fun LoginScreen(
    ui: GilannaeUiState,
    onUserIdChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenSignup: () -> Unit,
    onBack: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }

    ScreenColumn(title = "로그인", onBack = onBack) {
        Text("가입한 아이디와 비밀번호를 넣어 주세요", fontSize = 18.sp, color = Ink)
        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = ui.loginUserId,
            onValueChange = onUserIdChange,
            label = { Text("아이디") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = ui.loginPassword,
            onValueChange = onPasswordChange,
            label = { Text("비밀번호") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { showPassword = !showPassword }, contentPadding = PaddingValues(0.dp)) {
            Text(if (showPassword) "비밀번호 숨기기" else "비밀번호 보기", fontSize = 14.sp, color = Green)
        }

        if (ui.loginError.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AlertBg)
            ) {
                Text(
                    ui.loginError,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Red,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(6.dp))
        Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text("로그인", fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSignup, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("처음이신가요? 회원가입", fontSize = 17.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (ui.hasAccount) "이 기기에 가입한 계정으로 로그인합니다." else "아직 가입한 계정이 없어요. 회원가입을 먼저 해 주세요.",
            fontSize = 14.sp,
            color = Color.Gray
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "휴대폰 본인인증은 다음 업데이트에서 연결됩니다.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

@Composable
private fun ProfileScreen(
    ui: GilannaeUiState,
    onEditProfile: () -> Unit,
    onOpenSignup: () -> Unit,
    onOpenLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenWidgetGuide: () -> Unit,
    onWakeToggle: (Boolean) -> Unit,
    onChangeMapApp: () -> Unit,
    tab: String,
    onTab: (String) -> Unit,
    onBack: () -> Unit
) {
    val profile = ui.userProfile
    ScreenColumn(
        title = "내 정보·설정",
        onBack = onBack,
        tabs = listOf(
            MainActivity.PageTab("me", "회원정보"),
            MainActivity.PageTab("widget", "위젯·측면버튼 안내")
        ),
        selectedTab = tab,
        onSelectTab = onTab
    ) {
        if (tab == "widget") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("상시 음성 호출", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("\"길안내\"라고 부르면 앱이 열립니다", fontSize = 14.sp, color = Color.Gray)
                    }
                    Switch(checked = ui.wakeEnabled, onCheckedChange = onWakeToggle)
                }
            }
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("📱 위젯 추가 & 측면 버튼 설정", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Green)
                    Text(
                        "홈 화면에 큰 길안내 버튼을 놓고, 전원(측면) 버튼을 두 번 누르면 바로 음성 안내가 시작되게 할 수 있어요.",
                        fontSize = 14.sp,
                        color = Ink
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenWidgetGuide, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("설정 방법 보기", fontSize = 16.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onChangeMapApp,
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("지도 앱: ${ui.preferredMapApp?.label ?: "아직 고르지 않았어요"}", fontSize = 16.sp)
            }
            return@ScreenColumn
        }

        if (profile == null) {
            Text("아직 로그인하지 않았어요.", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenLogin, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("로그인", fontSize = 19.sp)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSignup, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("회원가입", fontSize = 18.sp)
            }
            return@ScreenColumn
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Pale)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("${profile.name}님", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(profile.role, fontSize = 16.sp, color = Ink)
                Spacer(Modifier.height(10.dp))
                InfoRow("생년월일", "${profile.birthDateText()} (만 ${profile.age()}세)")
                InfoRow("연락처", profile.phone)
                InfoRow("아이디", profile.userId)
                if (profile.gender.isNotBlank()) InfoRow("성별", profile.gender)
                if (profile.bloodType.isNotBlank()) InfoRow("혈액형", profile.bloodType)
                if (profile.address.isNotBlank()) InfoRow("주소", profile.address)
                if (profile.conditions.isNotBlank()) InfoRow("질환", profile.conditions)
                if (profile.guardianPhone.isNotBlank()) {
                    InfoRow("가족 연락처", "${profile.guardianName} ${profile.guardianPhone}".trim())
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Button(onClick = onEditProfile, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(if (profile.hasDetails) "회원정보 수정" else "내 상세정보 입력하기", fontSize = 18.sp)
        }
        if (!profile.hasDetails) {
            Text(
                "혈액형·질환·먹고 있는 약·주소를 넣으면 약 드실 시간을 챙겨 드려요",
                fontSize = 13.sp,
                color = Color.Gray
            )
        }
        Spacer(Modifier.height(14.dp))

        Text("카드 요약", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "복용약 · 건강검진 · 가족 연락처는 각 메뉴에서 확인하실 수 있어요",
            fontSize = 14.sp,
            color = Color.Gray
        )
        Spacer(Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("혜택 기준 나이", fontSize = 15.sp, color = Color.Gray)
                Text("만 ${profile.age()}세", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "생년월일로 계산한 나이예요. 나라 혜택 화면에서 이 나이 기준으로 받을 수 있는 혜택을 보여 드립니다.",
                    fontSize = 14.sp,
                    color = Color.DarkGray
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        Text(
            "비밀번호는 암호화한 값(SHA-256)으로 이 기기에만 저장되며 화면에 보여 주지 않습니다.",
            fontSize = 14.sp,
            color = Color.Gray
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "휴대폰 본인인증 연동은 다음 업데이트에서 연결할 예정이에요.",
            fontSize = 14.sp,
            color = Color.Gray
        )
        Spacer(Modifier.height(16.dp))

        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("로그아웃", fontSize = 17.sp)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(label, fontSize = 15.sp, color = Color.Gray, modifier = Modifier.width(78.dp))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

@Composable
private fun OverlayPermissionDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("앱을 바로 열려면 권한이 필요해요", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column {
                Text(
                    "\"길안내\"라고 부르면 잠금 화면이나 다른 앱 위에서도 길안내 앱이 바로 열리게 하려면 " +
                        "'다른 앱 위에 표시' 권한이 필요해요.",
                    fontSize = 16.sp,
                    color = Ink
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "허용하지 않으면 알림으로 알려 드립니다. 알림을 눌러도 앱이 열립니다.",
                    fontSize = 15.sp,
                    color = Color.DarkGray
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "설정 화면에서 '길안내'를 찾아 '허용'으로 바꿔 주세요.",
                    fontSize = 15.sp,
                    color = Color.DarkGray
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text("권한 설정하러 가기", fontSize = 17.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("나중에", fontSize = 16.sp) }
        }
    )
}

@Composable
private fun GuardianDialog(
    ui: GilannaeUiState,
    benefit: WelfareBenefit,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("자녀 연락처 등록", fontSize = 20.sp) },
        text = {
            Column {
                Text(
                    "'${benefit.title}' 혜택을 자녀에게 대신 신청해 달라고 알리려면 연락처가 필요해요.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.dialogGuardianName,
                    onValueChange = onNameChange,
                    label = { Text("자녀 이름") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ui.dialogGuardianPhone,
                    onValueChange = onPhoneChange,
                    label = { Text("전화번호") },
                    singleLine = true,
                    visualTransformation = PhoneVisualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("저장하고 알림 보내기", fontSize = 15.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", fontSize = 15.sp) }
        }
    )
}

// ============================================ v0.7.3 생년월일·전화번호 입력칸
/**
 * 숫자는 값 그대로 두고, 화면에 보여 줄 때만 하이픈을 끼우는 입력칸의 커서 계산기.
 *
 * 예전에는 onValueChange 에서 문자열에 '-' 를 집어넣어 값을 바꿨기 때문에,
 * 안드로이드 IME 가 기억하는 글자 수와 실제 값의 글자 수가 어긋나 커서가 맨 앞(0)으로
 * 튀거나 숫자가 엉뚱한 순서로 들어갔습니다. 이제 값은 숫자만 담고 모양만 바꿉니다.
 *
 * 원본: 19800911 (숫자만)  →  화면: 1980-09-11 (하이픈 포함)
 * 하이픈은 원본 기준 [4, 6] 자리에 끼어듭니다.
 */
private class DigitGroupOffsetMapping(
    private val originalLength: Int,
    groupEnds: List<Int>
) : OffsetMapping {

    /** 실제로 화면에 찍히는 하이픈의 원본 위치 (마지막 글자 뒤에는 넣지 않습니다) */
    private val hyphenPositions: List<Int> =
        groupEnds.filter { it in 1 until originalLength }.distinct().sorted()

    /** 화면에 찍히는 전체 글자 수 (숫자 + 하이픈) */
    private val transformedLength: Int = originalLength + hyphenPositions.size

    /** 화면에서 각 하이픈이 놓이는 자리 */
    private val hyphenScreenPositions: List<Int> =
        hyphenPositions.mapIndexed { index, position -> position + index }

    override fun originalToTransformed(offset: Int): Int {
        val safe = offset.coerceIn(0, originalLength)
        return (safe + hyphenPositions.count { it <= safe }).coerceIn(0, transformedLength)
    }

    override fun transformedToOriginal(offset: Int): Int {
        val safe = offset.coerceIn(0, transformedLength)
        return (safe - hyphenScreenPositions.count { it < safe }).coerceIn(0, originalLength)
    }
}

/** 생년월일 입력칸: 값은 숫자 8자리, 화면은 1955-03-15 */
object BirthDateVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = AccountInput.birthDateDigits(text.text)
        return TransformedText(
            AnnotatedString(AccountInput.joinWithHyphen(digits, AccountInput.birthDateGroupEnds(digits))),
            DigitGroupOffsetMapping(digits.length, AccountInput.birthDateGroupEnds(digits))
        )
    }
}

/** 연락처 입력칸: 값은 숫자 11자리, 화면은 010-1234-5678 */
object PhoneVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = AccountInput.phoneDigits(text.text)
        return TransformedText(
            AnnotatedString(AccountInput.joinWithHyphen(digits, AccountInput.phoneGroupEnds(digits))),
            DigitGroupOffsetMapping(digits.length, AccountInput.phoneGroupEnds(digits))
        )
    }
}

// ============================================================ v0.7.2 약·회원정보 UI

/** 선택하면 초록으로 바뀌는 작은 버튼 (성별·혈액형·복용 횟수 고르기) */
@Composable
private fun ChoiceChip(selected: Boolean, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Green else Color.White,
        border = BorderStroke(1.dp, if (selected) Green else Color(0xFFBFC9C2)),
        modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else Ink,
            modifier = Modifier
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

/**
 * 등록 전 확인 카드.
 * 음성·직접입력 모두 이 카드를 거쳐야 저장됩니다. [이름·내용 고치기] 로 바로 고칠 수 있습니다.
 */
@Composable
private fun MedicationConfirmDialog(
    confirm: MedicationConfirmUi,
    onNameChange: (String) -> Unit,
    onPurposeChange: (String) -> Unit,
    onDailyDosesChange: (Int) -> Unit,
    onMealTimingChange: (String) -> Unit,
    onSlotToggle: (String) -> Unit,
    onStartEdit: () -> Unit,
    onApplyEdit: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (confirm.editing) "약 정보를 고쳐 주세요" else "💊 ${confirm.name} 맞으신가요?",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (confirm.editing) {
                    OutlinedTextField(
                        value = confirm.name,
                        onValueChange = onNameChange,
                        label = { Text("약 이름") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirm.purpose,
                        onValueChange = onPurposeChange,
                        label = { Text("무엇 때문에 먹는 약인가요") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("하루 몇 번 드시나요?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(1, 2, 3).forEach { n ->
                            ChoiceChip(
                                selected = confirm.dailyDoses == n,
                                label = "${n}번",
                                onClick = { onDailyDosesChange(n) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("식전인가요, 식후인가요?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        Medication.MEAL_TIMINGS.forEach { timing ->
                            ChoiceChip(
                                selected = confirm.mealTiming == timing,
                                label = timing,
                                onClick = { onMealTimingChange(timing) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("언제 드시나요?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        Medication.SLOT_ORDER.forEach { slot ->
                            ChoiceChip(
                                selected = confirm.timeSlots.contains(slot),
                                label = slot,
                                onClick = { onSlotToggle(slot) }
                            )
                        }
                    }
                    Text(
                        "복용 알림: ${confirm.timeSlots.ifEmpty { defaultTimeSlotsFor(confirm.dailyDoses) }.joinToString(", ") { slot -> MedicationAlarmScheduler.timeText(MedicationAlarmScheduler.minutesForSlot(slot)) }}",
                        fontSize = 15.sp,
                        color = Green
                    )
                } else {
                    if (confirm.heardAs.isNotBlank() && confirm.heardAs != confirm.name) {
                        Text(
                            "들은 말: \"${confirm.heardAs}\" → ${confirm.name}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Green
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        "· 효능: ${confirm.purpose.ifBlank { "잘 모르겠어요. 직접 적어 주세요." }}",
                        fontSize = 19.sp,
                        color = Ink
                    )
                    if (confirm.company.isNotBlank() || confirm.otcType.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "· " + listOf(confirm.company, confirm.otcType)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Green
                        )
                    }
                    if (confirm.licenseName.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("· 허가명: ${confirm.licenseName}", fontSize = 14.sp, color = Color.DarkGray)
                    }
                    if (confirm.apiNote.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("· ${confirm.apiNote}", fontSize = 15.sp, color = Color.DarkGray)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "· 복용: 하루 ${confirm.dailyDoses}번 · ${confirm.timeSlots.ifEmpty { defaultTimeSlotsFor(confirm.dailyDoses) }.joinToString("·")} · ${confirm.mealTiming}",
                        fontSize = 19.sp,
                        color = Ink
                    )
                    Text(
                        "· 알림: " + confirm.timeSlots.ifEmpty { defaultTimeSlotsFor(confirm.dailyDoses) }
                            .joinToString(", ") { slot -> MedicationAlarmScheduler.timeText(MedicationAlarmScheduler.minutesForSlot(slot)) },
                        fontSize = 17.sp,
                        color = Green
                    )
                    if (confirm.doseHint.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(confirm.doseHint, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "이대로 등록할까요? 다르면 아래 '이름·내용 고치기' 를 눌러 주세요.",
                        fontSize = 15.sp,
                        color = Color.DarkGray
                    )
                }
            }
        },
        confirmButton = {
            if (confirm.editing) {
                Button(onClick = onApplyEdit) { Text("확인", fontSize = 18.sp) }
            } else {
                Button(onClick = onConfirm) { Text("맞아요, 등록", fontSize = 18.sp) }
            }
        },
        dismissButton = {
            if (confirm.editing) {
                TextButton(onClick = onDismiss) { Text("취소", fontSize = 16.sp) }
            } else {
                TextButton(onClick = onStartEdit) { Text("이름·내용 고치기", fontSize = 16.sp) }
            }
        }
    )
}

/** 직접 입력으로 약을 등록하는 창 (이름 자동완성 · 🔍 식약처 조회 포함) */
@Composable
private fun MedicationFormDialog(
    form: MedicationFormUi,
    onChange: ((MedicationFormUi) -> MedicationFormUi) -> Unit,
    onSearchSuggestions: (String) -> Unit,
    onPickSuggestion: (DrugSuggestion) -> Unit,
    onLookup: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    // 2글자 이상 넣고 300ms 멎으면 자동완성을 부릅니다. (내장 사전은 바로, 식약처는 디바운스)
    LaunchedEffect(form.name, form.nameTouched) {
        if (form.nameTouched) onSearchSuggestions(form.name) else onSearchSuggestions("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("약 직접 입력해서 등록", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = form.name,
                        onValueChange = { value ->
                            onChange { it.copy(name = value, error = "", nameTouched = true) }
                        },
                        label = { Text("약 이름 (예: 심바스테롤)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            focus.clearFocus()
                            keyboard?.hide()
                            onLookup()
                        },
                        enabled = !form.lookupBusy,
                        modifier = Modifier.height(56.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(if (form.lookupBusy) "조회 중" else "🔍 조회", fontSize = 15.sp)
                    }
                }

                // -------- 이름을 넣는 동안 뜨는 자동완성 (내장 사전 3 + 식약처 5)
                if (form.nameTouched && form.name.trim().length >= 2 &&
                    (form.suggestions.isNotEmpty() || form.suggestBusy)
                ) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("이 중에 있나요? 누르면 바로 채워져요", fontSize = 13.sp, color = Color.Gray)
                        if (form.suggestBusy) {
                            Spacer(Modifier.width(6.dp))
                            CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp, color = Green)
                        }
                    }
                    form.suggestions.forEach { suggestion ->
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFD7E2DA)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .clickable {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                    onPickSuggestion(suggestion)
                                }
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Text(suggestion.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                                val sub = listOf(suggestion.company, suggestion.otcType)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(sub, fontSize = 13.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // -------- 🔍 조회 결과
                if (form.lookupNote.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Pale)
                    ) {
                        Text(
                            form.lookupNote,
                            fontSize = 14.sp,
                            color = Ink,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.purpose,
                    onValueChange = { value -> onChange { it.copy(purpose = value) } },
                    label = { Text("무엇 때문에 먹는 약인가요") },
                    placeholder = { Text("예: 고지혈증·콜레스테롤 관리") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("하루 복용 횟수", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(1, 2, 3).forEach { n ->
                        ChoiceChip(
                            selected = form.dailyDoses == n,
                            label = "하루 ${n}번",
                            onClick = {
                                onChange {
                                    it.copy(
                                        dailyDoses = n,
                                        timeSlots = if (it.slotsTouched) it.timeSlots else defaultTimeSlotsFor(n),
                                        doseHint = ""
                                    )
                                }
                            }
                        )
                    }
                }

                // ------------------- v0.8.0 식전/식후 · 아침/점심/저녁/자기전 자동 체크
                Spacer(Modifier.height(6.dp))
                Text("식전인가요, 식후인가요?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Medication.MEAL_TIMINGS.forEach { timing ->
                        ChoiceChip(
                            selected = form.mealTiming == timing,
                            label = timing,
                            onClick = { onChange { it.copy(mealTiming = timing) } }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("언제 드시나요?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Medication.SLOT_ORDER.forEach { slot ->
                        val selected = form.timeSlots.contains(slot)
                        ChoiceChip(
                            selected = selected,
                            label = slot,
                            onClick = {
                                onChange { current ->
                                    val slots = current.timeSlots.toMutableList()
                                    if (slots.contains(slot)) slots.remove(slot) else slots.add(slot)
                                    current.copy(
                                        timeSlots = Medication.SLOT_ORDER.filter { it in slots },
                                        slotsTouched = true
                                    )
                                }
                            }
                        )
                    }
                }
                val effectiveSlots = form.timeSlots.ifEmpty { defaultTimeSlotsFor(form.dailyDoses) }
                Text(
                    "알림 시각: " + effectiveSlots.joinToString(", ") { slot ->
                        MedicationAlarmScheduler.timeText(MedicationAlarmScheduler.minutesForSlot(slot))
                    },
                    fontSize = 15.sp,
                    color = Green
                )
                if (form.doseHint.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        form.doseHint,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Green
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = form.prescribedDate,
                    onValueChange = { value -> onChange { it.copy(prescribedDate = value) } },
                    label = { Text("처방받은 날 (오늘, 2026-12-07)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.daysSupply,
                    onValueChange = { value -> onChange { it.copy(daysSupply = value.filter { ch -> ch.isDigit() }.take(3)) } },
                    label = { Text("며칠치인가요") },
                    placeholder = { Text("30") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("복용 시간 알림", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("매일 같은 시각에 알려 드립니다", fontSize = 13.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = form.alarmEnabled,
                        onCheckedChange = { enabled -> onChange { it.copy(alarmEnabled = enabled) } }
                    )
                }
                if (form.error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(form.error, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Red)
                }
            }
        },
        confirmButton = {
            Button(onClick = onSubmit) { Text("다음 (확인)", fontSize = 18.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", fontSize = 16.sp) }
        }
    )
}

/** 복용 알림을 눌러 열렸을 때 큰 글씨로 보여 주는 카드 */
@Composable
private fun MedicationReminderDialog(reminder: MedicationReminderUi, onDismiss: () -> Unit) {
    val purposeText = if (reminder.purpose.isBlank()) "" else "(${reminder.purpose})"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💊 약 드실 시간이에요", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Red) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "어르신, ${reminder.name}$purposeText 드실 시간이에요!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                if (reminder.timeText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("알림 시각: ${reminder.timeText}", fontSize = 16.sp, color = Color.DarkGray)
                }
                Spacer(Modifier.height(8.dp))
                Text("잔을 준비하고 드셔 주세요.", fontSize = 17.sp, color = Ink)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("먹었어요", fontSize = 19.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("나중에", fontSize = 16.sp) }
        }
    )
}

/** 내 정보 화면·회원정보 수정 화면에서 쓰는 약 카드 */
@Composable
private fun MedicationManageCard(
    med: Medication,
    onToggleAlarm: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val urgent = med.daysLeft() <= GilannaeStore.REMIND_BEFORE_DAYS
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (urgent) AlertBg else Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(med.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(2.dp))
            Text(med.doseSummaryText(), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Green)
            Text("복용 알림: ${med.alarmTimesText()}", fontSize = 15.sp, color = Color.DarkGray)
            Text(
                "${spokenDate(med.prescribedDate)} 처방 · ${med.daysSupply}일치 · ${med.daysLeftText()}",
                fontSize = 14.sp,
                color = if (urgent) Red else Color.DarkGray
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("복용 알림", fontSize = 16.sp, color = Ink)
                Switch(checked = med.alarmEnabled, onCheckedChange = onToggleAlarm)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onEdit) {
                    Text("수정", fontSize = 16.sp, color = Green)
                }
                TextButton(onClick = onDelete) {
                    Text("삭제", fontSize = 16.sp, color = Red)
                }
            }
        }
    }
}

/**
 * 회원정보 입력·수정 화면 (v0.7.2).
 * 회원가입 직후에는 이 화면으로 이어져 상세정보를 입력하고,
 * 내 정보 화면에서도 언제든 다시 열어 고칠 수 있습니다.
 * 먹고 있는 약은 건강관리 화면과 같은 저장소를 쓰므로 어느 쪽에서 고쳐도 함께 바뀝니다.
 */
@Composable
private fun ProfileEditScreen(
    ui: GilannaeUiState,
    onNameChange: (String) -> Unit,
    onBirthDateChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onGenderChange: (String) -> Unit,
    onBloodTypeChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onConditionsChange: (String) -> Unit,
    onToggleCondition: (String) -> Unit,
    onGuardianNameChange: (String) -> Unit,
    onGuardianPhoneChange: (String) -> Unit,
    onAddMedication: () -> Unit,
    onEditMedication: (String) -> Unit,
    onDeleteMedication: (String) -> Unit,
    onToggleMedicationAlarm: (String, Boolean) -> Unit,
    onPrescriptionCamera: () -> Unit,
    onPrescriptionGallery: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    val profile = ui.userProfile
    if (profile == null) {
        ScreenColumn(title = "회원정보", onBack = onBack) {
            Text("로그인하면 회원정보를 입력할 수 있어요.", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        return
    }

    val birth = AccountInput.parseBirthDate(ui.editBirthDate)
    val ageText = birth?.let { "만 ${Period.between(it, LocalDate.now()).years}세" }.orEmpty()

    ScreenColumn(title = "회원정보 입력·수정", onBack = onBack) {
        if (ui.profileEditFromSignup) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Pale)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("가입을 축하합니다", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Green)
                    Text(
                        "내 상세정보(혈액형·질환·복용약·주소)를 입력하면 약 드실 시간도 챙겨 드려요. 지금 넣지 않아도 내 정보에서 언제든 입력할 수 있어요.",
                        fontSize = 16.sp,
                        color = Ink
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        Text("기본 정보", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = ui.editName,
            onValueChange = onNameChange,
            label = { Text("이름") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.editBirthDate,
            onValueChange = onBirthDateChange,
            label = { Text("생년월일 (예: 1955-03-15)") },
            placeholder = { Text("19550315") },
            singleLine = true,
            visualTransformation = BirthDateVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            if (ageText.isNotBlank()) "$ageText (생일이 지나야 한 살 더 먹어요)" else "숫자 8자리만 넣어도 하이픈을 넣어 드려요",
            fontSize = 14.sp,
            fontWeight = if (ageText.isNotBlank()) FontWeight.Bold else FontWeight.Normal,
            color = if (ageText.isNotBlank()) Green else Color.Gray
        )

        Spacer(Modifier.height(12.dp))
        Text("성별", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            UserProfile.GENDERS.forEach { gender ->
                ChoiceChip(
                    selected = ui.editGender == gender,
                    label = gender,
                    onClick = { onGenderChange(gender) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("혈액형", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            UserProfile.BLOOD_TYPES.forEach { type ->
                ChoiceChip(
                    selected = ui.editBloodType == type,
                    label = type,
                    onClick = { onBloodTypeChange(type) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.editAddress,
            onValueChange = onAddressChange,
            label = { Text("주소") },
            placeholder = { Text("예: 부천시 원미구 중동") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.editPhone,
            onValueChange = onPhoneChange,
            label = { Text("전화번호") },
            singleLine = true,
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))
        Text("질환 정보", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("갖고 계신 병을 골라 주세요. 여러 개를 고를 수 있어요.", fontSize = 14.sp, color = Color.Gray)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            UserProfile.COMMON_CONDITIONS.forEach { condition ->
                val selected = ui.editConditions.split(",").map { it.trim() }.contains(condition)
                ChoiceChip(
                    selected = selected,
                    label = condition,
                    onClick = { onToggleCondition(condition) }
                )
            }
        }
        OutlinedTextField(
            value = ui.editConditions,
            onValueChange = onConditionsChange,
            label = { Text("질환 정보 (예: 고혈압, 고지혈증)") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))
        Text("가족 연락처 (선택)", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("이상 수치·미수령 혜택을 알릴 때 씁니다", fontSize = 14.sp, color = Color.Gray)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = ui.editGuardianName,
            onValueChange = onGuardianNameChange,
            label = { Text("자녀·가족 이름") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.editGuardianPhone,
            onValueChange = onGuardianPhoneChange,
            label = { Text("자녀·가족 전화번호") },
            singleLine = true,
            visualTransformation = PhoneVisualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("먹고 있는 약", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("건강관리 화면의 복용약과 같은 목록이에요", fontSize = 14.sp, color = Color.Gray)
            }
            Text("${ui.medications.size}건", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Green)
        }
        Spacer(Modifier.height(8.dp))
        if (ui.medications.isEmpty()) {
            Text("등록된 약이 없어요. 아래 버튼으로 추가해 주세요.", fontSize = 16.sp, color = Color.Gray)
        } else {
            ui.medications.forEach { med ->
                MedicationManageCard(
                    med = med,
                    onToggleAlarm = { enabled -> onToggleMedicationAlarm(med.name, enabled) },
                    onEdit = { onEditMedication(med.name) },
                    onDelete = { onDeleteMedication(med.name) }
                )
            }
        }
        OutlinedButton(onClick = onAddMedication, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(Icons.Default.Medication, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("약 추가하기", fontSize = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        // v0.8.0: 처방전·약 봉투 사진으로 한 번에 등록
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onPrescriptionCamera,
                modifier = Modifier.weight(1f).height(52.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("📷 처방전 사진 찍기", fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = onPrescriptionGallery,
                modifier = Modifier.weight(1f).height(52.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("앨범에서 고르기", fontSize = 15.sp)
            }
        }

        if (ui.editError.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AlertBg)
            ) {
                Text(
                    ui.editError,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Red,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text("저장하기", fontSize = 20.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "회원정보는 이 기기에만 저장되고 밖으로 보내지 않습니다.",
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

// ================================================================ 화면 데이터
// v0.8.0: 고정 예시 목록(quickPlaces·scheduleItems·fundItems)은 모두 지웠습니다.
//       빈 상태에서 시작해 사용자가 직접 넣은 곳·일정·내역만 보여 줍니다.

/** 길찾기 화면 이동수단 고르기 버튼 문구 */
private fun searchModeLabel(mode: TravelMode): String = when (mode) {
    TravelMode.WALK -> "🚶 도보"
    TravelMode.TRANSIT -> "🚌 대중교통"
    TravelMode.BUS -> "🚌 버스"
    TravelMode.SUBWAY -> "🚇 지하철"
}

private fun routeSummary(mode: TravelMode): String = when (mode) {
    TravelMode.WALK -> "걸어서 약 12분 · 900m"
    TravelMode.BUS -> "버스 약 18분 · 1,250원"
    TravelMode.SUBWAY -> "지하철 약 15분 · 1,400원"
    TravelMode.TRANSIT -> "대중교통 약 22분 · 1,250원"
}

private fun routeSteps(destination: String, mode: TravelMode): List<Pair<String, String>> = when (mode) {
    TravelMode.WALK -> listOf(
        "출발" to "집 앞 큰길로 나와 ${destination} 방향으로 걷습니다",
        "직진" to "약 350m 직진한 뒤 횡단보도를 건넙니다",
        "골목길" to "오른쪽 골목으로 120m",
        "도착" to "${destination} 정문"
    )
    TravelMode.BUS -> listOf(
        "정류장" to "부천시청 정류장까지 도보 3분",
        "승차" to "88번 버스 탑승",
        "이동" to "5개 정류장 이동 (약 12분)",
        "하차" to "${destination} 정류장 하차 후 도보 3분"
    )
    TravelMode.SUBWAY -> listOf(
        "역" to "7호선 부천시청역까지 도보 4분",
        "승차" to "7호선 탑승 (석남 방면)",
        "이동" to "3개 역 이동 (약 6분)",
        "하차" to "${destination}역 하차, 2번 출구로 도보 2분"
    )
    TravelMode.TRANSIT -> listOf(
        "출발" to "가까운 정류장까지 도보 4분",
        "이동" to "88번 버스 또는 7호선 이용 (약 12분)",
        "환승" to "${destination} 방향으로 환승",
        "도착" to "${destination}까지 도보 3분"
    )
}

// ==================================================== v0.8.0 새 확인창·입력창

/**
 * 처방전·약 봉투 사진에서 찾은 약을 확인하는 창.
 * 찾은 약마다 하루 횟수·식전식후·시간대·며칠치를 고칠 수 있고,
 * 못 찾았을 때는 인식한 글자를 보며 직접 이름을 적어 넣을 수 있습니다.
 */
@Composable
private fun PrescriptionOcrDialog(
    confirm: PrescriptionOcrUi,
    onToggleItem: (Int) -> Unit,
    onUpdateItem: (Int, (PrescriptionDrug) -> PrescriptionDrug) -> Unit,
    onAddItem: () -> Unit,
    onRemoveItem: (Int) -> Unit,
    onRegister: () -> Unit,
    onDismiss: () -> Unit
) {
    var showRaw by remember { mutableStateOf(false) }
    val selectable = confirm.items.count { it.selected && it.name.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📷 처방전·약 봉투에서 찾은 약", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (confirm.notice.isNotBlank()) {
                    Text(confirm.notice, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(8.dp))
                }

                confirm.items.forEachIndexed { index, item ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Pale)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.selected,
                                    onCheckedChange = { onToggleItem(index) }
                                )
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = { value -> onUpdateItem(index) { it.copy(name = value) } },
                                    label = { Text("약 이름") },
                                    singleLine = true,
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (item.correctedFrom.isNotBlank()) {
                                Text(
                                    "사진에 적힌 글자: ${item.correctedFrom}",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }

                            Text("하루 몇 번", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(1, 2, 3).forEach { n ->
                                    ChoiceChip(
                                        selected = item.dailyDoses == n,
                                        label = "${n}번",
                                        onClick = {
                                            onUpdateItem(index) {
                                                it.copy(
                                                    dailyDoses = n,
                                                    timeSlots = if (it.timeSlots.size == n) it.timeSlots
                                                    else defaultTimeSlotsFor(n)
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            Text("식전 / 식후", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                Medication.MEAL_TIMINGS.forEach { timing ->
                                    ChoiceChip(
                                        selected = item.mealTiming == timing,
                                        label = timing,
                                        onClick = { onUpdateItem(index) { it.copy(mealTiming = timing) } }
                                    )
                                }
                            }

                            Text("언제", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                Medication.SLOT_ORDER.forEach { slot ->
                                    ChoiceChip(
                                        selected = item.timeSlots.contains(slot),
                                        label = slot,
                                        onClick = {
                                            onUpdateItem(index) { current ->
                                                val slots = current.timeSlots.toMutableList()
                                                if (slots.contains(slot)) slots.remove(slot) else slots.add(slot)
                                                current.copy(timeSlots = Medication.SLOT_ORDER.filter { it in slots })
                                            }
                                        }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = item.daysSupply.toString(),
                                    onValueChange = { value ->
                                        val days = value.filter { it.isDigit() }.take(3).toIntOrNull() ?: 1
                                        onUpdateItem(index) { it.copy(daysSupply = days.coerceIn(1, 365)) }
                                    },
                                    label = { Text("며칠치") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(120.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "알림: " + item.timeSlots.ifEmpty { defaultTimeSlotsFor(item.dailyDoses) }
                                        .joinToString(", ") { slot ->
                                            MedicationAlarmScheduler.timeText(MedicationAlarmScheduler.minutesForSlot(slot))
                                        },
                                    fontSize = 12.sp,
                                    color = Green
                                )
                            }
                            if (item.fromApi) {
                                Text("✅ 식약처 안내로 하루 횟수·시간대를 채웠어요", fontSize = 12.sp, color = Green)
                            }
                            TextButton(onClick = { onRemoveItem(index) }, contentPadding = PaddingValues(0.dp)) {
                                Text("이 약 빼기", fontSize = 13.sp, color = Red)
                            }
                        }
                    }
                }

                OutlinedButton(onClick = onAddItem, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("약 직접 추가", fontSize = 15.sp)
                }

                if (confirm.rawText.isNotBlank()) {
                    TextButton(onClick = { showRaw = !showRaw }, contentPadding = PaddingValues(0.dp)) {
                        Text(
                            if (showRaw) "인식한 글자 숨기기" else "인식한 글자 보기",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                    if (showRaw) {
                        Text(confirm.rawText, fontSize = 12.sp, color = Color.DarkGray)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onRegister, enabled = selectable > 0) {
                Text("선택한 약 모두 등록 ($selectable)", fontSize = 16.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기", fontSize = 16.sp) }
        }
    )
}

/** 일정 추가 */
@Composable
private fun ScheduleFormDialog(
    form: ScheduleFormUi,
    onChange: ((ScheduleFormUi) -> ScheduleFormUi) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📅 일정 추가", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { value -> onChange { it.copy(title = value, error = "") } },
                    label = { Text("일정 이름 (예: 내과 진료)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.date,
                    onValueChange = { value -> onChange { it.copy(date = value, error = "") } },
                    label = { Text("날짜 (2026-12-09 또는 12월 9일)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.time,
                    onValueChange = { value -> onChange { it.copy(time = value) } },
                    label = { Text("시간 (예: 오전 10:30)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.place,
                    onValueChange = { value -> onChange { it.copy(place = value) } },
                    label = { Text("장소 (선택)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (form.error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(form.error, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Red)
                }
            }
        },
        confirmButton = { Button(onClick = onSave) { Text("저장", fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", fontSize = 16.sp) } }
    )
}

/** 반려동물 병원 일정 추가 */
@Composable
private fun PetFormDialog(
    form: PetFormUi,
    onChange: ((PetFormUi) -> PetFormUi) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🐾 반려동물 병원 일정", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = form.petName,
                    onValueChange = { value -> onChange { it.copy(petName = value) } },
                    label = { Text("반려동물 이름 (예: 콩이)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.clinicName,
                    onValueChange = { value -> onChange { it.copy(clinicName = value, error = "") } },
                    label = { Text("동물병원 이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.date,
                    onValueChange = { value -> onChange { it.copy(date = value, error = "") } },
                    label = { Text("진료 날짜 (2026-12-09 또는 12월 9일)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.time,
                    onValueChange = { value -> onChange { it.copy(time = value) } },
                    label = { Text("진료 시간 (예: 오후 3:00)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.memo,
                    onValueChange = { value -> onChange { it.copy(memo = value) } },
                    label = { Text("메모 (예: 예방접종)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (form.error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(form.error, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Red)
                }
            }
        },
        confirmButton = { Button(onClick = onSave) { Text("저장", fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", fontSize = 16.sp) } }
    )
}

/** 가족 공금 내역 추가 */
@Composable
private fun FundFormDialog(
    form: FundFormUi,
    onChange: ((FundFormUi) -> FundFormUi) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("가족 공금 내역 추가", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = form.deposit, onClick = { onChange { it.copy(deposit = true) } })
                    Text("받은 돈", fontSize = 16.sp, color = Ink)
                    Spacer(Modifier.width(12.dp))
                    RadioButton(selected = !form.deposit, onClick = { onChange { it.copy(deposit = false) } })
                    Text("쓴 돈", fontSize = 16.sp, color = Ink)
                }
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { value -> onChange { it.copy(title = value, error = "") } },
                    label = { Text("내역 (예: 병원비, 자녀 입금)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.amount,
                    onValueChange = { value ->
                        onChange { it.copy(amount = value.filter { ch -> ch.isDigit() }.take(9), error = "") }
                    },
                    label = { Text("금액 (원)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.date,
                    onValueChange = { value -> onChange { it.copy(date = value, error = "") } },
                    label = { Text("날짜 (오늘, 2026-12-09)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (form.error.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(form.error, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Red)
                }
            }
        },
        confirmButton = { Button(onClick = onSave) { Text("저장", fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", fontSize = 16.sp) } }
    )
}

/** 가족 단톡방 연결 */
@Composable
private fun FamilyChatDialog(
    draft: String,
    savedUrl: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onSendNews: () -> Unit,
    onOpenLink: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💬 가족 카톡 설정", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "일반 단톡방은 링크가 없으니 카톡을 바로 열어 가족방을 선택하세요. 오픈채팅방 링크가 있을 때만 입력하세요.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenLink, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Icon(Icons.Default.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("카카오톡 바로 열기", fontSize = 16.sp)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    label = { Text("오픈채팅방 링크 (선택)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("예: https://open.kakao.com/o/abcd1234 · 비워 두고 저장하면 링크를 지웁니다.", fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(10.dp))
                if (savedUrl.isNotBlank()) {
                    OutlinedButton(onClick = onOpenLink, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("저장된 오픈채팅방 열기", fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = onSendNews, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Icon(Icons.Default.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("카톡으로 오늘 소식 보내기", fontSize = 16.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "복용약·혈압·미수령 혜택·다음 일정을 한 통에 담아 보냅니다.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        },
        confirmButton = { Button(onClick = onSave) { Text("저장", fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기", fontSize = 16.sp) } }
    )
}

/** 택시 부르기 */
@Composable
private fun TaxiDialog(
    destination: String,
    installedApps: List<String>,
    onLaunchApp: (String) -> Unit,
    onCall: (String) -> Unit,
    onRequestFamily: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🚕 택시 부르기", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (destination.isNotBlank()) {
                    Text("가실 곳: $destination", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Green)
                    Spacer(Modifier.height(8.dp))
                }
                if (installedApps.isEmpty()) {
                    Text(
                        "카카오 T·우버 앱이 깔려 있지 않아요. 아래 콜택시 전화로 바로 부르실 수 있어요.",
                        fontSize = 15.sp,
                        color = Ink
                    )
                } else {
                    installedApps.forEach { app ->
                        Button(
                            onClick = { onLaunchApp(app) },
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Default.LocalTaxi, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("$app 열기", fontSize = 17.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("전화로 부르기", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "어르신이 직접 통화하시면 기사님이 위치를 물어볼 수 있어요.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { onCall("1644-2255") },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("콜택시 전화 1644-2255", fontSize = 17.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text("가족에게 부탁하기", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(
                    "가족에게 \"대신 택시를 불러 달라\"고 문자나 카톡을 보냅니다.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onRequestFamily,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("👨‍👩‍👧 가족에게 택시 불러달라고 하기", fontSize = 16.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", fontSize = 16.sp) } }
    )
}

/** 위젯 추가 & 삼성 전원(측면) 버튼 두 번 누르기 설정 안내 */
@Composable
private fun WidgetGuideDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "📱 위젯 추가 & 측면 버튼 설정",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("1) 바탕화면에 큰 버튼 놓기", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(
                    "① 홈 화면의 빈 곳을 손가락으로 길게 누릅니다.\n" +
                        "② 아래쪽의 '위젯'을 누릅니다.\n" +
                        "③ 목록에서 '길안내'를 찾아 누릅니다.\n" +
                        "④ '🎙️ 길안내 말하기' 를 홈 화면으로 끌어다 놓습니다.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(12.dp))
                Text("2) 전원(측면) 버튼 두 번 눌러 길안내 열기", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Green)
                Text(
                    "삼성 폰 기준입니다.\n" +
                        "① 설정 → 유용한 기능 → 측면 버튼을 누릅니다.\n" +
                        "② '두 번 누르기' 를 누릅니다.\n" +
                        "③ 목록에서 '길안내' 를 고릅니다.\n" +
                        "④ 이제 측면 버튼을 두 번 누르면 길안내 음성이 바로 시작됩니다.",
                    fontSize = 15.sp,
                    color = Ink
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "위젯을 누르면 삐 소리 뒤에 바로 말씀하실 수 있어요. (\"부천역까지 도보로 안내해줘\")",
                    fontSize = 14.sp,
                    color = Color.DarkGray
                )
            }
        },
        confirmButton = {
            Button(onClick = onOpenSettings) { Text("폰 설정 열기", fontSize = 16.sp) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("닫기", fontSize = 16.sp) } }
    )
}
