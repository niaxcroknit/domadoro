package com.tomatotimer.app.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomatotimer.app.R
import com.tomatotimer.app.data.Durations
import com.tomatotimer.app.data.NoiseType
import com.tomatotimer.app.data.Prefs
import com.tomatotimer.app.data.ThemeMode
import com.tomatotimer.app.sound.Alerts
import com.tomatotimer.app.timer.Phase
import com.tomatotimer.app.timer.FocusDnd
import com.tomatotimer.app.timer.TimerEngine
import com.tomatotimer.app.tile.TimerTileService
import com.tomatotimer.app.widget.TimerWidget
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(bottomBar: @Composable () -> Unit) {
    val base = LocalPalette.current
    val colors = if (base.isDark) base else base.copy(bg = Color(0xFFFFF7F4), ink = base.sheetInk, sub = base.sheetSub)
    CompositionLocalProvider(LocalPalette provides colors) {
        Box(Modifier.fillMaxSize().background(colors.bg)) { SettingsContent(bottomBar) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsContent(bottomBar: @Composable () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme by Prefs.theme.collectAsStateWithLifecycle()
    val d by Prefs.durations.collectAsStateWithLifecycle()
    val alerts by Prefs.alerts.collectAsStateWithLifecycle()
    val noise by Prefs.noise.collectAsStateWithLifecycle()
    val goal by Prefs.goal.collectAsStateWithLifecycle()
    val labels by Prefs.labels.collectAsStateWithLifecycle()
    val focusDnd by Prefs.focusDnd.collectAsStateWithLifecycle()
    var addingLabel by remember { mutableStateOf(false) }
    // 시스템 설정에서 돌아올 때마다 권한 상태를 다시 확인해요.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }

    if (addingLabel) {
        AddLabelDialog(onDismiss = { addingLabel = false })
    }

    // 라벨 지우기 전에 한 번 더 물어봐요.
    var removingLabel by remember { mutableStateOf<String?>(null) }
    removingLabel?.let { label ->
        ConfirmDialog(
            title = "'$label' 라벨을 지울까요?",
            body = "이 라벨로 딴 지난 기록은 그대로 남아요.",
            confirm = "지우기",
            onConfirm = { Prefs.removeLabel(label); removingLabel = null },
            onDismiss = { removingLabel = null },
        )
    }

    // 기록 백업·불러오기 (파일 위치는 사용자가 직접 골라요. 인터넷으로 보내지 않아요)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(Prefs.exportCsv().toByteArray(Charsets.UTF_8)) }
                ?: error("no stream")
        }.isSuccess
        Toast.makeText(context, if (ok) "기록을 파일로 저장했어요." else "파일을 저장하지 못했어요.", Toast.LENGTH_SHORT).show()
    }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()
        if (text == null) {
            Toast.makeText(context, "파일을 열지 못했어요.", Toast.LENGTH_SHORT).show()
        } else {
            pendingImport = text
        }
    }
    pendingImport?.let { text ->
        ConfirmDialog(
            title = "이 파일로 기록을 바꿀까요?",
            body = "지금 폰에 있는 기록은 지워지고 파일의 기록으로 바뀌어요. 먼저 '기록 내보내기'로 지금 기록을 저장해 두면 안전해요.",
            confirm = "불러오기",
            onConfirm = {
                pendingImport = null
                val n = Prefs.importCsv(text)
                Toast.makeText(context,
                    if (n == null) "도마도로 기록 파일이 아니에요. 기록은 그대로예요." else "토마토 ${n}개 기록을 불러왔어요.",
                    Toast.LENGTH_LONG).show()
            },
            onDismiss = { pendingImport = null },
        )
    }

    ScreenFrame(
        sheetFills = true,
        bottomBar = bottomBar,
        top = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("설정", color = p.ink, fontFamily = BlackHanSans, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                    VSpace(6.dp)
                    Text("나에게 맞는 속도로, 한 알씩.", color = p.sub, fontSize = 13.sp)
                }
                TomatoIcon(p.full, p.fullLeaf, 48.dp)
            }
        },
        sheet = {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // ── 테마
                SectionTitle("화면 테마")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("자동", selected = theme == ThemeMode.AUTO) { Prefs.setTheme(ThemeMode.AUTO) }
                    Pill("낮 (토마토)", selected = theme == ThemeMode.DAY) { Prefs.setTheme(ThemeMode.DAY) }
                    Pill("밤", selected = theme == ThemeMode.NIGHT) { Prefs.setTheme(ThemeMode.NIGHT) }
                }
                Hint("자동은 휴대폰의 다크 모드를 따라가요.")

                Divider()
                // ── 시간
                SectionTitle("시간")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25 to 5, 50 to 10, 90 to 15).forEach { (f, r) ->
                        Pill("${f}분 · ${r}분", selected = d.focusMin == f && d.restMin == r) {
                            change(d.copy(focusMin = f, restMin = r))
                        }
                    }
                }
                VSpace(6.dp)
                StepperRow(
                    title = "집중",
                    valueText = "${d.focusMin}분",
                    canMinus = d.focusMin > 1,
                    canPlus = d.focusMin < 120,
                    onMinus = { change(d.copy(focusMin = if (d.focusMin > 5) d.focusMin - 5 else d.focusMin - 1)) },
                    onPlus = { change(d.copy(focusMin = if (d.focusMin >= 5) d.focusMin + 5 else d.focusMin + 1)) },
                )
                StepperRow(
                    title = "휴식",
                    valueText = "${d.restMin}분",
                    canMinus = d.restMin > 0,
                    canPlus = d.restMin < 30,
                    onMinus = { change(d.copy(restMin = d.restMin - 1)) },
                    onPlus = { change(d.copy(restMin = d.restMin + 1)) },
                )
                StepperRow(
                    title = "긴 휴식",
                    valueText = "${d.longRestMin}분",
                    canMinus = d.longRestMin > 5,
                    canPlus = d.longRestMin < 60,
                    onMinus = { change(d.copy(longRestMin = d.longRestMin - 5)) },
                    onPlus = { change(d.copy(longRestMin = d.longRestMin + 5)) },
                )
                StepperRow(
                    title = "긴 휴식 간격",
                    valueText = if (d.longEvery == 0) "끄기" else "${d.longEvery}번마다",
                    canMinus = d.longEvery > 0,
                    canPlus = d.longEvery < 8,
                    onMinus = { change(d.copy(longEvery = if (d.longEvery <= 2) 0 else d.longEvery - 1)) },
                    onPlus = { change(d.copy(longEvery = if (d.longEvery == 0) 2 else d.longEvery + 1)) },
                )
                Hint(if (d.longEvery > 0) "집중을 ${d.longEvery}번 마칠 때마다 짧은 휴식 대신 ${d.longRestMin}분 긴 휴식이 와요."
                    else "긴 휴식 없이 집중과 짧은 휴식만 번갈아 와요.")
                Hint("타이머가 멈춰 있을 때 바로 반영돼요.")

                Divider()
                // ── 하루 목표
                SectionTitle("하루 목표")
                StepperRow(
                    title = "토마토",
                    valueText = if (goal == 0) "끄기" else "${goal}개",
                    canMinus = goal > 0,
                    canPlus = goal < Prefs.MAX_GOAL,
                    onMinus = { Prefs.setGoal(goal - 1) },
                    onPlus = { Prefs.setGoal(goal + 1) },
                )
                Hint(if (goal > 0) "타이머 화면에 오늘 몇 개 땄는지 ${goal}개 중으로 보여주고, 다 채우면 축하해 드려요."
                    else "목표 없이 딴 개수만 보여줘요.")

                Divider()
                // ── 집중 라벨
                SectionTitle("집중 라벨")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    labels.forEach { label ->
                        Pill("$label  ×", selected = false) { removingLabel = label }
                    }
                    if (labels.size < Prefs.MAX_LABELS) {
                        Pill("+ 추가", selected = true) { addingLabel = true }
                    }
                }
                Hint("타이머 화면의 '# 라벨' 버튼으로 무엇에 집중할지 골라요. 바구니에서 라벨별로 몇 개 땄는지 볼 수 있어요. 라벨을 누르면 지울 수 있어요(기록은 남아요).")

                Divider()
                // ── 끝날 때 알려주기
                SectionTitle("끝날 때 알려주기")
                ToggleRow(
                    title = "소리",
                    hint = "집중 끝은 올라가는 '딩-동-댕', 휴식 끝은 '띵띵-띠링'. 두 번씩 울려요.",
                    checked = alerts.sound,
                ) { Prefs.setAlerts(alerts.copy(sound = it)) }
                ToggleRow(
                    title = "진동",
                    hint = "집중 끝은 짧게 두 번, 휴식 끝은 길게 세 번. 주머니 속에서도 구분돼요.",
                    checked = alerts.vibrate,
                ) { Prefs.setAlerts(alerts.copy(vibrate = it)) }
                ToggleRow(
                    title = "자동으로 이어서",
                    hint = "집중이 끝나면 휴식이, 휴식이 끝나면 집중이 바로 시작돼요.",
                    checked = alerts.autoNext,
                ) { Prefs.setAlerts(alerts.copy(autoNext = it)) }
                VSpace(4.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton("집중 끝 들어보기") {
                        Alerts.chime(Phase.FOCUS)
                        Alerts.vibrate(context, Phase.FOCUS)
                    }
                    SoftButton("휴식 끝 들어보기") {
                        Alerts.chime(Phase.BREAK)
                        Alerts.vibrate(context, Phase.BREAK)
                    }
                }
                Hint("화면이 꺼져 있어도 정해진 시각에 소리·진동과 함께 알림이 떠요.")

                Divider()
                // ── 방해 금지
                val dndAccess = remember(resumeTick) { FocusDnd.hasAccess(context) }
                SectionTitle("집중하는 동안 방해 금지")
                ToggleRow(
                    title = "방해 금지 자동으로 켜기",
                    hint = "집중이 시작되면 방해 금지(중요한 알림만)를 켜고, 휴식·멈춤·끝나면 다시 풀어요. 직접 켜 둔 방해 금지는 건드리지 않아요.",
                    checked = focusDnd && dndAccess,
                ) { on ->
                    Prefs.setFocusDnd(on)
                    if (on && !FocusDnd.hasAccess(context)) openDndAccess(context)
                    TimerEngine.syncFocusDnd()
                }
                if (focusDnd && !dndAccess) {
                    Hint("방해 금지 권한이 아직 없어요. 목록에서 도마도로를 찾아 허용해 주세요.")
                    VSpace(10.dp)
                    SoftButton("방해 금지 권한 허용하기") { openDndAccess(context) }
                }

                Divider()
                // ── 홈 화면 위젯 · 빠른 설정
                SectionTitle("앱을 열지 않고 시작하기")
                Hint("홈 화면 위젯과 알림창 빠른 설정 버튼에서 바로 시작·멈춤할 수 있어요.")
                VSpace(10.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton("홈 화면에 위젯 추가") {
                        if (!TimerWidget.canPin(context) || !TimerWidget.requestPin(context)) {
                            Toast.makeText(context, "홈 화면을 길게 누르고 위젯 › 도마도로를 골라 주세요.", Toast.LENGTH_LONG).show()
                        }
                    }
                    SoftButton("빠른 설정에 추가") {
                        if (TimerTileService.canRequestAdd()) {
                            TimerTileService.requestAdd(context) { added ->
                                if (!added) {
                                    Toast.makeText(context, "알림창을 내려 연필(편집) 버튼을 누르고 도마도로를 끌어다 놓아 주세요.", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "알림창을 내려 연필(편집) 버튼을 누르고 도마도로를 끌어다 놓아 주세요.", Toast.LENGTH_LONG).show()
                        }
                    }
                }

                Divider()
                // ── 기록 백업
                SectionTitle("기록 백업")
                Hint("바구니 기록을 파일(CSV)로 저장하고, 폰을 바꾸면 새 폰에서 불러와요. 파일은 직접 고른 곳에만 저장되고 인터넷으로 보내지 않아요.")
                VSpace(10.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton("기록 내보내기") {
                        val stamp = java.time.LocalDate.now().toString().replace("-", "")
                        runCatching { exportLauncher.launch("domadoro-기록-$stamp.csv") }
                    }
                    SoftButton("기록 불러오기") {
                        runCatching { importLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
                    }
                }

                Divider()
                // ── 백색소음
                SectionTitle("백색소음")
                ToggleRow(
                    title = "켜기",
                    hint = "타이머 화면의 스피커 버튼으로도 켜고 끌 수 있어요.",
                    checked = noise.on,
                ) { Prefs.setNoise(noise.copy(on = it)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoiseType.entries.forEach { t ->
                        Pill(t.label, selected = noise.type == t) { Prefs.setNoise(noise.copy(type = t)) }
                    }
                }
                VSpace(8.dp)
                Text("소리 크기", color = p.sheetInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = noise.volume,
                    onValueChange = { Prefs.setNoise(noise.copy(volume = it)) },
                    colors = SliderDefaults.colors(
                        thumbColor = p.primary,
                        activeTrackColor = p.primary,
                        inactiveTrackColor = p.barTrack,
                    ),
                )
                ToggleRow(
                    title = "휴식 땐 멈추기",
                    hint = "소리가 멈추면 쉬는 시간이라는 신호예요.",
                    checked = noise.breakOff,
                ) { Prefs.setNoise(noise.copy(breakOff = it)) }

                Divider()
                // ── 작은 창
                SectionTitle("앱 밖에서도 이어서")
                Hint("진행 중에 홈으로 나가면 작은 창으로 이어져요. 토마토를 누르면 재생·멈춤 버튼이 떠요.")
                Hint("화면을 잠그면 시스템 알림으로 남은 시간을 확인해요. 표시 위치와 AOD 표시는 기기·잠금화면 설정에 따라 달라요.")
                VSpace(10.dp)
                if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                    SoftButton("작은 창 허용 설정") {
                        val intent = Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",
                            Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + context.packageName)))
                        }
                    }
                    VSpace(8.dp)
                }
                SoftButton("잠금화면 알림 설정") {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }

                Divider()
                // ── 정확한 시간 · 배터리 (설정에서 돌아올 때마다 상태를 다시 확인)
                val exactOk = remember(resumeTick) { canScheduleExact(context) }
                SectionTitle("정확한 시간에 알림 받기")
                if (exactOk) {
                    Hint("켜져 있어요. 화면이 오래 꺼져 있어도 끝나는 시각에 바로 알려요.")
                } else {
                    Hint("지금은 꺼져 있어요. 화면이 오래 꺼져 있으면 종료 알림이 몇 분 늦을 수 있어요.")
                    VSpace(10.dp)
                    SoftButton("정확한 알림 허용하기") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + context.packageName)))
                            }
                        }
                    }
                }
                VSpace(4.dp)
                Hint("삼성·샤오미 등 일부 폰은 배터리 절약 기능이 타이머를 멈출 수 있어요. 도마도로를 '제한 없음'(최적화 안 함)으로 두면 안전해요.")
                VSpace(10.dp)
                SoftButton("배터리 절약 예외 설정") {
                    runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        .onFailure {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + context.packageName)))
                        }
                }
                VSpace(16.dp)
            }
        },
    )
}

private fun openDndAccess(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        .onFailure {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName)))
        }
}

/** 확인을 한 번 더 받는 창 */
@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = { Text(title, color = p.sheetInk, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = p.sheetSub, fontSize = 15.sp, lineHeight = 22.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = p.primary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", color = p.sheetSub) }
        },
    )
}

/** 새 집중 라벨 이름을 입력하는 창 */
@Composable
private fun AddLabelDialog(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var text by remember { mutableStateOf("") }
    val clean = Prefs.cleanLabel(text)
    val exists = clean in Prefs.labels.value
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.sheet,
        title = { Text("새 라벨", color = p.sheetInk, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(Prefs.MAX_LABEL_LENGTH) },
                    singleLine = true,
                    placeholder = { Text("예: 영어, 코딩, 운동") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = p.sheetInk,
                        unfocusedTextColor = p.sheetInk,
                        focusedBorderColor = p.primary,
                        cursorColor = p.primary,
                    ),
                )
                VSpace(6.dp)
                Text(
                    if (exists) "이미 있는 라벨이에요." else "최대 ${Prefs.MAX_LABEL_LENGTH}자",
                    color = p.sheetSub, fontSize = 13.sp,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = clean.isNotEmpty() && !exists,
                onClick = {
                    if (Prefs.addLabel(clean)) Prefs.setCurrentLabel(clean)
                    onDismiss()
                },
            ) { Text("추가", color = if (clean.isNotEmpty() && !exists) p.primary else p.sheetSub, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", color = p.sheetSub) }
        },
    )
}

private fun canScheduleExact(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

private fun change(d: Durations) {
    Prefs.setDurations(d)
    TimerEngine.refreshIfIdle()
}

@Composable
private fun SectionTitle(text: String) {
    val p = LocalPalette.current
    Text(text, color = p.sheetInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    VSpace(10.dp)
}

@Composable
private fun Hint(text: String) {
    val p = LocalPalette.current
    VSpace(6.dp)
    Text(text, color = p.sheetSub, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
private fun Divider() {
    val p = LocalPalette.current
    VSpace(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(p.barTrack),
    )
    VSpace(18.dp)
}

@Composable
private fun SoftButton(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.barTrack)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(text, color = p.sheetInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ToggleRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.sheetInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(hint, color = p.sheetSub, fontSize = 13.sp, lineHeight = 19.sp)
        }
        HSpace(12.dp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.primaryInk,
                checkedTrackColor = p.primary,
                uncheckedThumbColor = p.sheet,
                uncheckedTrackColor = p.empty,
                uncheckedBorderColor = p.empty,
            ),
        )
    }
}

@Composable
private fun StepperRow(
    title: String,
    valueText: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = p.sheetInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        StepButton(R.drawable.ic_minus, "$title 시간 줄이기", canMinus, onMinus)
        Text(
            text = valueText,
            color = p.sheetInk,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp),
        )
        StepButton(R.drawable.ic_plus, "$title 시간 늘리기", canPlus, onPlus)
    }
}

@Composable
private fun StepButton(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(p.chipOnBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = description, tint = p.chipOnInk, modifier = Modifier.size(18.dp))
        }
    }
}

