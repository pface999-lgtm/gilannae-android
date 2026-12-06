// VoiceCommandParser.kt 를 그대로 컴파일해 확인하는 JVM 점검 스크립트입니다.
// 실행: parsertest/run.sh  (Gradle 빌드에는 포함되지 않습니다)
import com.gilannae.app.TravelMode
import com.gilannae.app.VoiceCommand
import com.gilannae.app.VoiceCommandParser
import java.time.LocalDate

private var passed = 0
private var failed = 0

private fun expect(raw: String, expected: VoiceCommand) {
    val actual = VoiceCommandParser.parse(raw)
    if (actual == expected) {
        passed++
        println("PASS  \"$raw\"  ->  $actual")
    } else {
        failed++
        println("FAIL  \"$raw\"")
        println("      기대: $expected")
        println("      실제: $actual")
    }
}

fun main() {
    val today = LocalDate.now()

    // ------------------------------------------------ 문제가 되었던 구어체 발화
    expect("평택대학교 걸어갈께", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("내가 평택대학교 걸어갈께", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("평택대학교걸어갈께", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("평택대 걸어서 갈게", VoiceCommand.FindRoute("평택대", TravelMode.WALK))
    expect("평택대학교 걸어가", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("평택대학교 걸어가려고", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("평택대학교 걸어가야돼", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("평택대학교 도보로 갈래", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))

    // ------------------------------------------------ 버스·지하철·대중교통
    expect("부천역 버스타고 갈께", VoiceCommand.FindRoute("부천역", TravelMode.BUS))
    expect("부천역 버스 타고 갈래", VoiceCommand.FindRoute("부천역", TravelMode.BUS))
    expect("부천역버스타고갈게", VoiceCommand.FindRoute("부천역", TravelMode.BUS))
    expect("역곡역까지 버스타고 갈게", VoiceCommand.FindRoute("역곡역", TravelMode.BUS))
    expect("서울역 지하철 타고 가자", VoiceCommand.FindRoute("서울역", TravelMode.SUBWAY))
    expect("서울역 지하철타고 갈께", VoiceCommand.FindRoute("서울역", TravelMode.SUBWAY))
    expect("서울역 전철타고 가려고", VoiceCommand.FindRoute("서울역", TravelMode.SUBWAY))
    expect("인천공항 대중교통으로 데려다줘", VoiceCommand.FindRoute("인천공항", TravelMode.TRANSIT))
    expect("인천공항 대중교통타고 갈게", VoiceCommand.FindRoute("인천공항", TravelMode.TRANSIT))
    expect("부천역까지 버스로 안내해줘", VoiceCommand.FindRoute("부천역", TravelMode.BUS))
    expect("부천역까지 지하철로 안내해줘", VoiceCommand.FindRoute("부천역", TravelMode.SUBWAY))
    expect("부천역까지 도보로 안내해줘", VoiceCommand.FindRoute("부천역", TravelMode.WALK))

    // ------------------------------------------------ 기존 목적지 인식 유지
    expect("부천 중앙공원 가는 길", VoiceCommand.DestinationOnly("부천 중앙공원"))
    expect("부천버스터미널까지 도보로", VoiceCommand.FindRoute("부천버스터미널", TravelMode.WALK))
    expect("부천시청 가야돼", VoiceCommand.DestinationOnly("부천시청"))
    expect("부천시청 가야해", VoiceCommand.DestinationOnly("부천시청"))
    expect("부천역", VoiceCommand.DestinationOnly("부천역"))
    expect("집에 걸어갈게", VoiceCommand.FindRoute("집", TravelMode.WALK))

    // ------------------------------------------------ 이동수단만 말한 경우
    expect("대중교통", VoiceCommand.ModeOnly(TravelMode.TRANSIT))
    expect("걸어갈께", VoiceCommand.ModeOnly(TravelMode.WALK))
    expect("지하철타고 갈게", VoiceCommand.ModeOnly(TravelMode.SUBWAY))
    expect("버스타고 가자", VoiceCommand.ModeOnly(TravelMode.BUS))

    // ------------------------------------------------ 병원·메뉴·등록
    expect("순천향대 병원 어떻게 가요", VoiceCommand.HospitalRoute(null))
    expect("순천향대 병원 어떻게 가", VoiceCommand.HospitalRoute(null))
    expect("병원 가는 길", VoiceCommand.HospitalRoute(null))
    expect("내 정보 보여줘", VoiceCommand.OpenPage("profile", "내 정보"))
    expect("건강관리", VoiceCommand.OpenPage("health", "건강관리"))
    expect("혈압 보여줘", VoiceCommand.OpenPage("health", "건강관리"))
    expect("가족 공금 보여줘", VoiceCommand.OpenPage("fund", "가족 공금"))
    expect("일정 열어줘", VoiceCommand.OpenPage("schedule", "일정·병원"))
    expect("자주 가는 병원 등록", VoiceCommand.RegisterHospital(null))
    expect("순천향대 병원 자주 가는 병원으로 등록해줘", VoiceCommand.RegisterHospital("순천향대 병원"))
    expect(
        "혈압약 30일치 오늘 처방 등록할게",
        VoiceCommand.RegisterMedication("혈압약", today, 30)
    )
    expect(
        "혈압약 30일치 오늘 처방 등록",
        VoiceCommand.RegisterMedication("혈압약", today, 30)
    )


    // ------------------------------------------------ 메뉴 균형·기타
    expect("복지 혜택 보여줘", VoiceCommand.OpenPage("benefits", "복지 혜택"))
    expect("긴급 도움", VoiceCommand.OpenPage("emergency", "긴급 도움"))
    expect("로그인", VoiceCommand.OpenPage("login", "로그인"))
    expect("부천역 버스", VoiceCommand.FindRoute("부천역", TravelMode.BUS))
    expect("평택대학교 도보", VoiceCommand.FindRoute("평택대학교", TravelMode.WALK))
    expect("부천역까지", VoiceCommand.DestinationOnly("부천역"))

    // ------------------------------------------------ 택시 부르기 (v0.8.0)
    expect("택시 불러줘", VoiceCommand.CallTaxi(null))
    expect("택시", VoiceCommand.CallTaxi(null))
    expect("콜택시 좀 불러줘", VoiceCommand.CallTaxi(null))
    expect("평택대학교 택시 타고 갈래", VoiceCommand.CallTaxi("평택대학교"))
    expect("부천역까지 택시 불러줘", VoiceCommand.CallTaxi("부천역"))
    expect("병원까지 택시", VoiceCommand.CallTaxi("병원"))
    expect("카카오 T로 택시 불러줘", VoiceCommand.CallTaxi(null))

    // ------------------------------------------------ 지도 앱·종료
    expect("네이버 지도", VoiceCommand.SelectMapApp(com.gilannae.app.PreferredMapApp.NAVER))
    expect("티맵으로 바꿔줘", VoiceCommand.SelectMapApp(com.gilannae.app.PreferredMapApp.TMAP))
    expect("지도 변경", VoiceCommand.ChangeMapApp)
    expect("그만", VoiceCommand.Goodbye)

    println()
    println("통과 $passed / 실패 $failed / 전체 ${passed + failed}")
    if (failed > 0) kotlin.system.exitProcess(1)
}
