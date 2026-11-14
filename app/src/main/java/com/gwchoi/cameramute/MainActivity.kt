package com.gwchoi.cameramute

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { MainScreen(vm) } }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshLocal()
    }
}

// ---------------------------------------------------------------------- 테마

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme: ColorScheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private val Good = Color(0xFF2E9D5B)
private val Warn = Color(0xFFE08A00)

// ---------------------------------------------------------------------- 화면

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val pairing by PairingService.state.collectAsState()
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    // 아래쪽 버튼(엔진 설치·루틴 등)을 눌렀을 때도 셔터음 카드 아래의 안내 문구가 보이도록 위로 올린다
    LaunchedEffect(ui.message) {
        if (ui.message != null) scroll.animateScrollTo(0)
    }

    LaunchedEffect(pairing) {
        when (val p = pairing) {
            is PairingService.State.Success -> vm.onPaired()
            is PairingService.State.Failed -> vm.show(p.message, error = true)
            else -> Unit
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startPairing(context) else vm.show(
            "알림 권한이 없으면 알림에서 코드를 넣을 수 없습니다. 아래 '코드 직접 입력'을 쓰세요.", error = true,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("카메라 무음딸깍이") },
                actions = { TextButton(onClick = { showAbout = true }) { Text("정보") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCard(ui)

            SectionCard("셔터음") {
                Text(
                    if (ui.engineInstalled) "딸깍이 엔진이 설치되어 있어 무선 디버깅 없이 바로 바뀝니다. 바꾼 뒤에는 카메라 앱을 껐다 켜세요."
                    else "무선 디버깅이 켜져 있어야 동작합니다. 아래 '딸깍이 엔진'을 설치하면 디버깅 없이 쓸 수 있습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = vm::mute,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("무음 적용") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::unmute, modifier = Modifier.weight(1f)) {
                        Text("원래대로")
                    }
                    OutlinedButton(onClick = vm::readValue, modifier = Modifier.weight(1f)) {
                        Text("상태 확인")
                    }
                }
                if (ui.engineInstalled) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("자동 무음 유지", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "휴대폰을 켜거나 잠금을 풀 때 셔터음이 되살아나 있으면(업데이트·재시작 후) 다시 무음으로 바꿉니다.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = ui.autoKeep, onCheckedChange = vm::setAutoKeep)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "빠른 설정에 추가: 알림창을 두 번 내려 연필(편집) 버튼 → [무음딸깍이]를 끌어다 놓으면 터치 한 번으로 켜고 끕니다.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // 안내 문구는 셔터음 버튼 아래에 둔다. 위에 두면 문구가 생길 때 버튼이 밀려 잘못 눌린다.
            ui.message?.let { MessageCard(it, ui.error) }

            SetupCard(
                paired = ui.paired,
                engineReady = ui.engineInstalled && !ui.engineOutdated,
                pairing = pairing,
                onStartPairing = {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        startPairing(context)
                    }
                },
                onManualPair = { port, code ->
                    PairingService.pairManually(context, port, code) { error ->
                        if (error == null) vm.onPaired()
                        else vm.show("페어링 실패: ${error.message ?: error.javaClass.simpleName}", error = true)
                    }
                },
            )

            if (ui.engineInstalled && !ui.engineOutdated) {
                EngineInstalledCard()
            } else {
                SectionCard(if (ui.engineOutdated) "딸깍이 엔진 업데이트" else "딸깍이 엔진 (추천)") {
                    Text(
                        if (ui.engineOutdated) "새 버전의 딸깍이 엔진이 있습니다. 무선 디버깅을 켜고 업데이트하세요."
                        else "무선 디버깅으로 딸깍이 엔진을 한 번만 설치해 두면, 그다음부터는 디버깅 없이 " +
                            "[무음 적용] 버튼이나 빠른 설정 버튼 한 번으로 켜고 끌 수 있습니다. 엔진은 화면이 없는 보조 프로그램입니다.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "엔진은 옛 안드로이드 방식으로 동작하므로 설치할 때 Play 프로텍트 경고가 뜹니다. " +
                            "[세부정보 더보기 → 무시하고 설치하기]를 누르고 지문이나 PIN으로 인증하세요.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = vm::installEngine,
                        enabled = ui.busy == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (ui.engineOutdated) "엔진 업데이트" else "딸깍이 엔진 설치") }
                }
            }

            SectionCard("빅스비 루틴 (선택)") {
                Text(
                    "기기에 따라 무음 설정만으로 소리가 남는 경우가 있습니다. " +
                        "'카메라를 켜면 소리 모드 무음, 끄면 원래대로' 루틴을 함께 추가하면 확실합니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = vm::addRoutine, modifier = Modifier.fillMaxWidth()) {
                    Text("루틴 추가하기")
                }
            }

            SectionCard("마무리") {
                Text(
                    "작업이 끝나면 무선 디버깅을 꺼 두는 것이 안전합니다. 무음 설정은 꺼도 유지됩니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = vm::turnOffWirelessDebugging,
                    enabled = ui.busy == null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("무선 디버깅 끄기") }
            }

            TroubleshootingCard()
            Spacer(Modifier.height(24.dp))
        }

        if (ui.showBusy) ui.busy?.let { BusyOverlay(it) }
    }

    if (showAbout) AboutDialog { showAbout = false }
}

private fun startPairing(context: android.content.Context) {
    PairingService.start(context)
    openDeveloperOptions(context, highlight = "toggle_adb_wireless")
}

private fun openDeveloperOptions(context: android.content.Context, highlight: String? = null) {
    val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (highlight != null) {
        intent.putExtra(":settings:fragment_args_key", highlight)
        intent.putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", highlight) })
    }
    runCatching { context.startActivity(intent) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openAboutPhone(context: android.content.Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ---------------------------------------------------------------------- 조각

@Composable
private fun StatusCard(ui: UiState) {
    val (label, color) = when {
        !ui.valueKnown -> "확인 전" to MaterialTheme.colorScheme.outline
        ui.value == CameraMute.MUTE_VALUE -> "무음" to Good
        else -> CameraMute.describe(ui.value) to Warn
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("현재 셔터음", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).padding(0.dp)) {
                    Surface(shape = CircleShape, color = color, modifier = Modifier.fillMaxSize()) {}
                }
                Spacer(Modifier.width(10.dp))
                Text(label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    ui.engineInstalled -> "딸깍이 엔진 설치됨 · 무선 디버깅 없이 바로 바꿀 수 있습니다"
                    ui.paired -> "페어링됨 · 아래 '딸깍이 엔진'을 설치하면 디버깅 없이 쓸 수 있습니다"
                    else -> "아직 페어링하지 않았습니다 · 아래 '처음 한 번 준비'부터 진행하세요"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MessageCard(message: String, error: Boolean) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Text(
            message,
            Modifier.padding(16.dp),
            color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun Step(number: Int, title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text("$number", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            action?.let { Spacer(Modifier.height(6.dp)); it() }
        }
    }
}

/** 엔진이 설치돼 있을 때: 카드를 숨기지 않고 '설치됨'을 분명히 보여 준다. */
@Composable
private fun EngineInstalledCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(Engine.PACKAGE, 0).versionName }.getOrNull()
    }
    SectionCard("딸깍이 엔진") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp)) {
                Surface(shape = CircleShape, color = Good, modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                if (version != null) "설치됨 · 버전 $version" else "설치됨",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "무선 디버깅 없이 위의 [무음 적용]·[원래대로] 버튼이나 빠른 설정 [무음딸깍이] 버튼으로 바로 켜고 끕니다. " +
                "엔진은 화면이 없어 앱스 화면에는 아이콘이 없습니다.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "엔진을 지우면 셔터음이 다시 납니다. [설정 → 애플리케이션]의 '딸깍이 엔진'은 지우지 마세요.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SetupCard(
    paired: Boolean,
    engineReady: Boolean,
    pairing: PairingService.State,
    onStartPairing: () -> Unit,
    onManualPair: (Int, String) -> Unit,
) {
    val context = LocalContext.current
    // 엔진이 이미 있으면 페어링이 필요 없으므로 완료로 접어 둔다
    val done = paired || engineReady
    var expanded by rememberSaveable(done) { mutableStateOf(!done) }
    var manual by rememberSaveable { mutableStateOf(false) }

    SectionCard(if (done) "처음 한 번 준비 (완료)" else "처음 한 번 준비") {
        if (!expanded) {
            Text(
                if (paired) "페어링은 한 번만 하면 됩니다. 다시 하려면 펼치세요."
                else "딸깍이 엔진이 설치되어 있어 페어링 없이 쓸 수 있습니다. 엔진을 다시 설치할 때만 필요합니다.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { expanded = true }) { Text("펼치기") }
            return@SectionCard
        }
        Step(1, "개발자 옵션 켜기", "[설정 → 휴대전화 정보 → 소프트웨어 정보]에서 [빌드번호]를 7번 누릅니다.") {
            OutlinedButton(onClick = { openAboutPhone(context) }) { Text("휴대전화 정보 열기") }
        }
        Step(2, "Wi-Fi 연결", "무선 디버깅은 Wi-Fi에 연결돼 있어야 켜집니다. 인터넷은 필요 없습니다.")
        Step(3, "무선 디버깅 켜기", "[개발자 옵션 → 무선 디버깅]을 켭니다. '이 네트워크에서 무선 디버깅을 허용할까요?'에서 [허용].") {
            OutlinedButton(onClick = { openDeveloperOptions(context, "toggle_adb_wireless") }) { Text("개발자 옵션 열기") }
        }
        Step(
            4, "페어링",
            "아래 버튼을 누르면 개발자 옵션이 열립니다. [무선 디버깅]을 눌러 들어가 " +
                "[페어링 코드로 기기 페어링]을 누릅니다. 코드 창을 띄운 채 화면 위에서 알림창을 내리고, " +
                "'카메라 무음딸깍이' 알림을 펼쳐(∨) [페어링 코드 입력]에 6자리 숫자를 넣은 뒤 [전송]을 누르세요.",
        ) {
            val status = when (pairing) {
                PairingService.State.Searching -> "페어링 코드 창을 기다리는 중…"
                is PairingService.State.Ready -> "코드 창을 찾았습니다. 알림에서 코드를 입력하세요."
                PairingService.State.Pairing -> "페어링 중…"
                PairingService.State.Success -> "페어링 완료"
                else -> null
            }
            status?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStartPairing) { Text(if (paired) "다시 페어링" else "페어링 시작") }
                TextButton(onClick = { manual = !manual }) { Text("코드 직접 입력") }
            }
            if (manual) ManualPairing(onManualPair)
        }
    }
}

@Composable
private fun ManualPairing(onPair: (Int, String) -> Unit) {
    var port by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            "화면 분할로 설정과 이 앱을 함께 띄웠을 때 씁니다. 코드 창의 'IP 주소 및 포트'에서 콜론(:) 뒤 숫자가 포트입니다.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) },
                label = { Text("포트") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
                label = { Text("6자리 코드") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Spacer(Modifier.height(6.dp))
        FilledTonalButton(
            onClick = { onPair(port.toInt(), code) },
            enabled = port.isNotEmpty() && code.length == 6,
        ) { Text("페어링") }
    }
}

@Composable
private fun TroubleshootingCard() {
    var open by rememberSaveable { mutableStateOf(false) }
    SectionCard("문제 해결") {
        if (!open) {
            TextButton(onClick = { open = true }) { Text("펼치기") }
            return@SectionCard
        }
        val items = listOf(
            "무선 디버깅 스위치가 켜지지 않아요" to
                "Wi-Fi에 연결돼 있는지 확인하세요. [설정 → 보안 및 개인정보 보호 → 보안 위험 자동 차단]이 켜져 있으면 끄세요. " +
                "그 아래 [자동으로 켜기]도 끄지 않으면 30분 뒤 다시 켜집니다.",
            "알림에 코드 입력 칸이 안 보여요" to
                "알림을 아래로 끌어 펼치거나, 앱의 [코드 직접 입력]을 화면 분할과 함께 쓰세요.",
            "'연결하지 못했습니다'가 떠요" to
                "무선 디버깅은 휴대폰을 재시작하거나 Wi-Fi가 바뀌면 꺼집니다. 다시 켠 뒤 시도하세요.",
            "무음 적용 후에도 소리가 나요" to
                "카메라 앱을 완전히 종료(최근 앱에서 닫기)한 뒤 다시 여세요. 그래도 나면 빅스비 루틴을 함께 추가하세요.",
            "업데이트 후 소리가 다시 나요" to
                "펌웨어 업데이트나 초기화로 설정이 되돌아갈 수 있습니다. 딸깍이 엔진의 '자동 무음 유지'가 켜져 있으면 재시작하거나 " +
                "잠금을 풀 때 저절로 다시 무음이 됩니다. 아니면 [무음 적용]만 다시 누르면 됩니다.",
            "'딸깍이 엔진'을 지워도 되나요?" to
                "지우면 안드로이드가 엔진이 바꾼 셔터음 설정도 함께 지워서 셔터음이 다시 납니다. " +
                "[설정 → 애플리케이션]에 보이는 '딸깍이 엔진'은 지우지 마세요.",
        )
        items.forEach { (q, a) ->
            Text(q, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(a, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BusyOverlay(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(16.dp))
                Text(text)
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var licenses by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
        dismissButton = {
            TextButton(onClick = { licenses = !licenses }) { Text(if (licenses) "정보" else "라이선스") }
        },
        title = { Text(if (licenses) "오픈소스 라이선스" else "카메라 무음딸깍이") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (licenses) {
                    val text = remember {
                        runCatching { context.assets.open("licenses/NOTICES.txt").bufferedReader().readText() }
                            .getOrDefault("라이선스 파일을 읽지 못했습니다.")
                    }
                    Text(text, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("버전 ${BuildConfigCompat.versionName(context)}")
                    Spacer(Modifier.height(8.dp))
                    Text("휴대폰의 무선 디버깅으로 삼성 카메라 셔터음 강제 설정을 해제합니다. PC가 필요 없습니다.")
                    Spacer(Modifier.height(8.dp))
                    Text("© 2026 최승훈 · All rights reserved", style = MaterialTheme.typography.bodySmall)
                    Text("gwchoi.com · gwchoi96@gmail.com", style = MaterialTheme.typography.bodySmall)
                    Text("본인 소유 기기에만 사용하고, 타인의 동의 없는 촬영에 사용하지 마세요.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}

private object BuildConfigCompat {
    fun versionName(context: android.content.Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "-"
}
