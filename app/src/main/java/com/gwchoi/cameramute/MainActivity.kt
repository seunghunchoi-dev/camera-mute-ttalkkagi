package com.gwchoi.cameramute

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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

private val LightColors = lightColorScheme(
    primary = Color(0xFF354BAA),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E9FF),
    onPrimaryContainer = Color(0xFF18254B),
    secondary = Color(0xFF51628B),
    secondaryContainer = Color(0xFFE7EDFA),
    onSecondaryContainer = Color(0xFF25375D),
    surface = Color(0xFFF3F6FC),
    onSurface = Color(0xFF17243A),
    onSurfaceVariant = Color(0xFF495873),
    surfaceContainer = Color.White,
    outline = Color(0xFF65728D),
    outlineVariant = Color(0xFFDAE2F0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB8C6FF),
    onPrimary = Color(0xFF162651),
    primaryContainer = Color(0xFF2C3D74),
    onPrimaryContainer = Color(0xFFF0F4FF),
    secondary = Color(0xFFBBC9E8),
    secondaryContainer = Color(0xFF283755),
    onSecondaryContainer = Color(0xFFDBE5FD),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFE9EFFB),
    onSurfaceVariant = Color(0xFFB8C5DF),
    surfaceContainer = Color(0xFF1C263A),
    outline = Color(0xFF95A3C0),
    outlineVariant = Color(0xFF3A4965),
)

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}

private val MainContentMaxWidth = 560.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val pairing by PairingService.state.collectAsState()
    val context = LocalContext.current
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()

    // 화면 아래에서 실행한 작업의 결과도 같은 위치에서 보여 준다.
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

    LaunchedEffect(ui.legacyEngineInstalled) {
        if (ui.legacyEngineInstalled && CameraMute.shouldShowLegacyEngineRemovalPrompt(context)) {
            CameraMute.rememberValueBeforeEngineRemoval(context)
            val engineUri = Uri.fromParts("package", CameraMute.LEGACY_ENGINE_PACKAGE, null)
            try {
                context.startActivity(Intent(Intent.ACTION_DELETE, engineUri))
            } catch (_: ActivityNotFoundException) {
                vm.show("아래 [딸깍이 엔진 앱 정보 열기]에서 기존 엔진을 삭제할 수 있습니다.")
            } catch (_: SecurityException) {
                vm.show("아래 [딸깍이 엔진 앱 정보 열기]에서 기존 엔진을 삭제할 수 있습니다.")
            }
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startPairing(context) else vm.show(
            "알림 권한이 없으면 알림에서 코드를 넣을 수 없습니다. [코드 직접 입력]을 이용하세요.", error = true,
        )
    }

    Scaffold(
        topBar = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                TopAppBar(
                    modifier = Modifier.widthIn(max = MainContentMaxWidth).fillMaxWidth(),
                    title = {
                        Text(
                            "카메라 무음딸깍이",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    actions = { TextButton(onClick = { showAbout = true }) { Text("정보") } },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = MainContentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ShutterCard(ui, vm::mute, vm::unmute, vm::readValue)
                if (ui.showBusy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                ui.message?.let { MessageCard(it, ui.error) }

                if (ui.legacyEngineInstalled) {
                    SectionCard("이전 버전에서 업데이트했다면") {
                        Text(
                            "예전 딸깍이 엔진이 설치돼 있습니다. 삭제 전에 현재 셔터음 상태를 확인할 수 있으면 기록합니다.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            CameraMute.rememberValueBeforeEngineRemoval(context)
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", CameraMute.LEGACY_ENGINE_PACKAGE, null)),
                            )
                        }) { Text("딸깍이 엔진 앱 정보 열기") }
                    }
                } else {
                    ui.valueBeforeEngineRemoval?.let { previous ->
                        SectionCard("이전 셔터음 설정") {
                            Text(
                                "이전 설정은 ${CameraMute.describe(previous)}입니다. 무선 디버깅을 켠 뒤 다시 적용할 수 있습니다.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = vm::reapplyPreviousValue, enabled = ui.busy == null) {
                                Text("이전 설정 다시 적용")
                            }
                        }
                    }
                }

                SetupCard(
                    paired = ui.paired,
                    pairing = pairing,
                    busy = ui.busy != null,
                    onTurnOff = vm::turnOffWirelessDebugging,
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

                ToolsCard(onAddRoutine = vm::addRoutine)
            }
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShutterCard(ui: UiState, onMute: () -> Unit, onUnmute: () -> Unit, onRead: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val heroBrush = Brush.linearGradient(
        listOf(
            colors.primaryContainer,
            if (dark) Color(0xFF244561) else Color(0xFFE0F1FA),
            if (dark) Color(0xFF194844) else Color(0xFFC8EEE6),
        ),
    )
    val muted = ui.valueKnown && ui.value == CameraMute.MUTE_VALUE
    val label = if (ui.valueKnown) CameraMute.describe(ui.value) else "미확인"
    val enabled = ui.busy == null
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(
            Modifier.background(heroBrush).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("현재 셔터음", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.surface,
                    contentColor = colors.onSurface,
                ) {
                    Text(
                        if (ui.paired) "페어링됨" else "페어링 필요",
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = if (muted) Color(0xFF116050) else colors.onPrimaryContainer,
                    contentColor = if (muted) Color(0xFFD0F5E9) else colors.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (muted) Icons.Filled.Check else Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            if (ui.paired) {
                Button(
                    onClick = onMute,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("무음 적용") }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onUnmute, enabled = enabled) { Text("원래대로") }
                    OutlinedButton(onClick = onRead, enabled = enabled) { Text("상태 확인") }
                }
            }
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
            Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupCard(
    paired: Boolean,
    pairing: PairingService.State,
    busy: Boolean,
    onTurnOff: () -> Unit,
    onStartPairing: () -> Unit,
    onManualPair: (Int, String) -> Unit,
) {
    val context = LocalContext.current
    var showSteps by rememberSaveable(paired) { mutableStateOf(false) }
    var manual by rememberSaveable(paired) { mutableStateOf(false) }
    val openSettings = { openDeveloperOptions(context, "toggle_adb_wireless") }
    val pairingStatus = when (pairing) {
        PairingService.State.Searching -> "페어링 코드 창을 기다리는 중…"
        is PairingService.State.Ready -> "알림창에서 페어링 코드를 입력하세요."
        PairingService.State.Pairing -> "페어링 중…"
        else -> null
    }

    SectionCard(if (paired) "무선 디버깅" else "처음 연결하기") {
        Text(
            if (paired) "셔터음 설정을 바꿀 때만 무선 디버깅을 켜세요."
            else "Wi-Fi에 연결하고 무선 디버깅을 켠 뒤 한 번만 페어링하세요.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))

        if (paired) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = openSettings) { Text("설정 열기") }
                OutlinedButton(onClick = onTurnOff, enabled = !busy) { Text("무선 디버깅 끄기") }
            }
        } else {
            Button(onClick = onStartPairing, modifier = Modifier.fillMaxWidth()) {
                Text("페어링 시작")
            }
        }

        pairingStatus?.let {
            Text(
                it,
                Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { showSteps = !showSteps }) {
                Text(if (showSteps) "설정 순서 접기" else "설정 순서 보기")
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (showSteps) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            TextButton(onClick = { manual = !manual }) {
                Text(if (manual) "직접 입력 접기" else "코드 직접 입력")
            }
        }
        if (showSteps) {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Step(1, "개발자 옵션 열기", "[휴대전화 정보 → 소프트웨어 정보]에서 [빌드번호]를 7번 누르세요.") {
                TextButton(onClick = { openAboutPhone(context) }) { Text("휴대전화 정보 열기") }
            }
            Step(2, "무선 디버깅 켜기", "Wi-Fi에 연결한 뒤 [개발자 옵션 → 무선 디버깅]을 켜고 네트워크를 허용하세요.") {
                TextButton(onClick = openSettings) { Text("개발자 옵션 열기") }
            }
            Step(3, "페어링 코드 입력", "[페어링 코드로 기기 페어링]을 누르세요. 코드 창을 띄운 채 알림창을 내려 ‘카메라 무음딸깍이’ 알림을 펼치고 6자리 코드를 보내세요.")
            if (paired) {
                TextButton(onClick = onStartPairing) { Text("다시 페어링") }
            }
        }
        if (manual) {
            HorizontalDivider()
            ManualPairing(onManualPair)
        }
    }
}

@Composable
private fun ManualPairing(onPair: (Int, String) -> Unit) {
    var port by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            "화면 분할로 설정과 이 앱을 함께 열고, 페어링 창의 포트와 코드를 입력하세요.",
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
        val portNumber = port.toIntOrNull()?.takeIf { it in 1..65535 }
        FilledTonalButton(
            onClick = { portNumber?.let { onPair(it, code) } },
            enabled = portNumber != null && code.length == 6,
        ) { Text("페어링") }
    }
}

@Composable
private fun ToolsCard(onAddRoutine: () -> Unit) {
    var routineExpanded by rememberSaveable { mutableStateOf(false) }
    var helpsExpanded by rememberSaveable { mutableStateOf(false) }

    SectionCard("도구 및 도움말") {
        ExpandableRow("빅스비 루틴", routineExpanded) { routineExpanded = it }
        if (routineExpanded) {
            Text(
                "카메라를 열면 휴대폰을 무음으로 바꾸고, 닫으면 원래 소리 모드로 돌아가는 루틴입니다.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onAddRoutine) { Text("루틴 추가하기") }
            Spacer(Modifier.height(8.dp))
        }
        HorizontalDivider()
        ExpandableRow("문제 해결", helpsExpanded) { helpsExpanded = it }
        if (helpsExpanded) Troubleshooting()
    }
}

@Composable
private fun ExpandableRow(title: String, expanded: Boolean, onExpand: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = expanded, role = Role.Button, onValueChange = onExpand)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "접기" else "펼치기",
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun Troubleshooting() {
    val items = listOf(
        "무선 디버깅을 켤 수 없어요" to
            "Wi-Fi 연결과 개발자 옵션을 확인하세요. 갤럭시에서는 보안 위험 자동 차단이 켜져 있으면 디버깅이 제한될 수 있습니다.",
        "알림에 코드 입력 칸이 안 보여요" to
            "알림을 펼치거나 앱의 [코드 직접 입력]을 화면 분할과 함께 이용하세요.",
        "연결하지 못했어요" to
            "재시작하거나 Wi-Fi를 바꾸면 무선 디버깅이 꺼질 수 있습니다. 설정에서 다시 켜세요.",
        "무음 적용 후에도 소리가 나요" to
            "최근 앱 목록에서 카메라를 완전히 닫고 다시 여세요. 그래도 소리가 나면 빅스비 루틴을 추가해 보세요.",
        "업데이트 후 소리가 다시 나요" to
            "셔터음 설정이 초기화될 수 있습니다. 무선 디버깅을 켜고 [무음 적용]을 다시 누르세요.",
        "빠른 설정에서 바꾸고 싶어요" to
            "알림창을 두 번 내린 뒤 편집 화면에서 [무음딸깍이]를 추가하세요. 무선 디버깅이 켜져 있어야 동작합니다.",
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEach { (question, answer) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(answer, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.nokdosoft_mark),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "녹도소프트(NokdoSoft)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "v${BuildConfigCompat.versionName(context)} · 개인용 무료 배포",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        Text(
                            "휴대폰에서 갤럭시 카메라 셔터음을 설정하는 앱입니다.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("문의", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("nokdosoft@gmail.com", style = MaterialTheme.typography.bodyMedium)
                            Text("gwchoi.com", style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "무단 배포 금지",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "앱을 재업로드하지 말고 공식 배포 링크를 공유해 주세요.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "© 2026 최승훈 · All rights reserved.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "본인 소유 기기에서 사용하고, 타인의 동의 없는 촬영에 사용하지 마세요.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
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
