package com.scorebar.pro.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.scorebar.pro.data.ClubDatabase
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.data.SettingsRepository
import com.scorebar.pro.engine.LiveUpdateCompat
import com.scorebar.pro.engine.ScoreParserEngine
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.ColorThemeMode
import com.scorebar.pro.model.DiagnosticLogEntry
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.PillFormat
import com.scorebar.pro.model.VibrationStyle
import com.scorebar.pro.service.ScoreNotificationListener
import com.scorebar.pro.ui.theme.AlertRed
import com.scorebar.pro.ui.theme.CardSurface
import com.scorebar.pro.ui.theme.CardSurfaceElevated
import com.scorebar.pro.ui.theme.EmeraldLive
import com.scorebar.pro.ui.theme.GoalGold
import com.scorebar.pro.ui.theme.PitchBlack
import com.scorebar.pro.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemPermissionStatus(
    val postNotifications: Boolean,
    val notificationListener: Boolean,
    val promotedLiveUpdates: Boolean?,
    val overlayAllowed: Boolean,
    val batteryUnrestricted: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(settingsRepository: SettingsRepository) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by settingsRepository.settings.collectAsState()
    val matches by MatchRepository.matches.collectAsState()
    val activeMatchId by MatchRepository.activeMatchId.collectAsState()
    val logs by MatchRepository.logs.collectAsState()
    val listenerConnected by MatchRepository.listenerConnected.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var permStatus by remember { mutableStateOf(checkPermissions(context)) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permStatus = checkPermissions(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permStatus = checkPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeMatch = remember(matches, activeMatchId) {
        matches.firstOrNull { it.id == activeMatchId } ?: matches.firstOrNull()
    }

    Scaffold(
        containerColor = PitchBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PitchBlack,
                    titleContentColor = Color.White
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SportsSoccer,
                            contentDescription = null,
                            tint = EmeraldLive,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ScoreBar Pro",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp
                            )
                            Text(
                                text = "365Scores → Now Bar Bridge v1.0",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                actions = {
                    Switch(
                        checked = settings.bridgeEnabled,
                        onCheckedChange = { enabled ->
                            settingsRepository.update { it.copy(bridgeEnabled = enabled) }
                            if (!enabled) MatchRepository.clearAllMatches()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PitchBlack,
                            checkedTrackColor = EmeraldLive
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CardSurface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.NotificationsActive, null) },
                    label = { Text("الرئيسية") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Tune, null) },
                    label = { Text("التخصيص") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Science, null) },
                    label = { Text("المختبر") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.BugReport, null) },
                    label = { Text("السجل") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeTab(
                    context = context,
                    settings = settings,
                    activeMatch = activeMatch,
                    totalMatches = matches.size,
                    permStatus = permStatus,
                    listenerConnected = listenerConnected,
                    onRequestPostNotif = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenNowBarPromotionSettings = { openPromotionSettings(context) },
                    onOpenListenerSettings = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onOpenOverlaySettings = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    },
                    onOpenBatterySettings = { openBatterySettings(context) }
                )

                1 -> CustomizeTab(
                    settings = settings,
                    settingsRepository = settingsRepository
                )

                2 -> LabTab(
                    activeMatch = activeMatch,
                    settings = settings
                )

                3 -> LogsTab(logs = logs)
            }
        }
    }
}

@Composable
private fun HomeTab(
    context: Context,
    settings: AppSettings,
    activeMatch: LiveMatchState?,
    totalMatches: Int,
    permStatus: SystemPermissionStatus,
    listenerConnected: Boolean,
    onRequestPostNotif: () -> Unit,
    onOpenNowBarPromotionSettings: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NowBarLivePreviewCard(
                match = activeMatch,
                settings = settings,
                totalMatches = totalMatches
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "تجربة فورية للـ Now Bar",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "اختبر شكل الكبسولة، الألوان الديناميكية، وتأثير الجون دلوقتي فوراً",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { MatchRepository.startDemoMatch("FCB", "RMA") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = PitchBlack)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تشغيل كلاسيكو", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { MatchRepository.triggerDemoGoal(true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(18.dp), tint = GoalGold)
                            Spacer(Modifier.width(4.dp))
                            Text("⚽ هدف تجريبي")
                        }
                    }
                    if (activeMatch != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { MatchRepository.clearAllMatches() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إيقاف وإزالة الإشعار من الـ Now Bar")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "تجهيز النظام والـ Now Bar (خطوات لمرة واحدة)",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionRow(
                        title = "1. صلاحية الإشعارات",
                        subtitle = if (permStatus.postNotifications) "مفعّلة وجاهزة" else "مطلوبة لعرض إشعارات الماتش",
                        granted = permStatus.postNotifications,
                        actionLabel = "تفعيل",
                        onClick = onRequestPostNotif
                    )
                    HorizontalDivider(color = Color(0xFF1F2333))
                    PermissionRow(
                        title = "2. تفعيل التحديثات الحية (Now Bar)",
                        subtitle = when (permStatus.promotedLiveUpdates) {
                            true -> "مفعّل في Live Notifications (بديل جوجل جاهز!)"
                            false -> "افتح إعدادات التحديثات الحية وفعّل ScoreBar Pro"
                            null -> "افتح الإعدادات وتأكد من تفعيل Live notifications"
                        },
                        granted = permStatus.promotedLiveUpdates == true,
                        actionLabel = "فتح الإعداد",
                        onClick = onOpenNowBarPromotionSettings
                    )
                    HorizontalDivider(color = Color(0xFF1F2333))
                    PermissionRow(
                        title = "3. قراءة إشعارات 365Scores",
                        subtitle = when {
                            permStatus.notificationListener && listenerConnected -> "متصل بنجاح ويراقب 365Scores"
                            permStatus.notificationListener -> "مفعّل (بانتظار ربط النظام)"
                            else -> "مطلوبة لالتقاط الأهداف والنتائج من 365Scores"
                        },
                        granted = permStatus.notificationListener,
                        actionLabel = "تفعيل",
                        onClick = onOpenListenerSettings
                    )
                    HorizontalDivider(color = Color(0xFF1F2333))
                    PermissionRow(
                        title = "4. توهّج الحواف عند الهدف (Edge Glow)",
                        subtitle = if (permStatus.overlayAllowed) "مفعّل — احتفال ألوان النادي شغال" else "اختياري: تأثير نيون على الشاشة لحظة الجون",
                        granted = permStatus.overlayAllowed,
                        actionLabel = "سماح",
                        onClick = onOpenOverlaySettings
                    )
                    HorizontalDivider(color = Color(0xFF1F2333))
                    PermissionRow(
                        title = "5. استثناء توفير البطارية",
                        subtitle = if (permStatus.batteryUnrestricted) "غير مقيد — العداد هيفضل شغال 90 دقيقة" else "مهم عشان سامسونج ما توقفش التايمر في الخلفية",
                        granted = permStatus.batteryUnrestricted,
                        actionLabel = "ضبط",
                        onClick = onOpenBatterySettings
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = EmeraldLive)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "لجعله التطبيق الافتراضي بدل جوجل في Now Bar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "الضبط ← شاشة القفل و AOD ← Now bar ← Live notifications ← اقفل Sports from Google وسيب ScoreBar Pro شغال.",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowBarLivePreviewCard(
    match: LiveMatchState?,
    settings: AppSettings,
    totalMatches: Int
) {
    val previewMatch = match ?: LiveMatchState(
        id = "preview",
        sourcePackage = "com.scores365",
        homeTeam = "برشلونة",
        awayTeam = "ريال مدريد",
        homeCode = "FCB",
        awayCode = "RMA",
        homeScore = 2,
        awayScore = 1,
        minute = 67,
        leagueName = "لا ليغا • معاينة حية",
        homePrimaryColor = 0xFFA50044.toInt(),
        homeSecondaryColor = 0xFF004D98.toInt(),
        awayPrimaryColor = 0xFFFEBE10.toInt(),
        awaySecondaryColor = 0xFF00529F.toInt(),
        lastEventBanner = "لامين يامال 64'",
        isDemo = true
    )

    val (seg1, seg2, accent) = LiveUpdateCompat.resolveDynamicColors(previewMatch, settings)
    val chipText = LiveUpdateCompat.formatShortChipText(previewMatch, settings)

    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(Color(seg1), Color(seg2))),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (match != null) "مباشر الآن في Now Bar ($totalMatches)" else "معاينة شكل الـ Now Bar",
                    color = if (match != null) EmeraldLive else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                // Status Bar Pill Preview
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(accent))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = chipText,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(previewMatch.homePrimaryColor))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = previewMatch.homeTeam,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(previewMatch.homeCode, color = TextSecondary, fontSize = 11.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${previewMatch.homeScore}  -  ${previewMatch.awayScore}",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 26.sp
                    )
                    Text(
                        text = previewMatch.minuteDisplay,
                        color = EmeraldLive,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = previewMatch.awayTeam,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(previewMatch.awayPrimaryColor))
                        )
                    }
                    Text(previewMatch.awayCode, color = TextSecondary, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Dynamic ProgressStyle visual preview
            val progressFraction = (previewMatch.minute.toFloat() / previewMatch.maxProgressMinute.toFloat()).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val trackY = size.height / 2f
                val barHeight = 6.dp.toPx()
                val halfX = size.width * 0.5f

                // Background track
                drawRoundRect(
                    color = Color(0xFF232738),
                    topLeft = Offset(0f, trackY - barHeight / 2f),
                    size = Size(size.width, barHeight),
                    cornerRadius = CornerRadius(barHeight, barHeight)
                )

                val filledW = size.width * progressFraction
                // Segment 1 (1st half)
                val seg1W = filledW.coerceAtMost(halfX)
                if (seg1W > 0f) {
                    drawRoundRect(
                        color = Color(seg1),
                        topLeft = Offset(0f, trackY - barHeight / 2f),
                        size = Size(seg1W, barHeight),
                        cornerRadius = CornerRadius(barHeight, barHeight)
                    )
                }
                // Segment 2 (2nd half)
                if (filledW > halfX) {
                    drawRoundRect(
                        color = Color(seg2),
                        topLeft = Offset(halfX, trackY - barHeight / 2f),
                        size = Size(filledW - halfX, barHeight),
                        cornerRadius = CornerRadius(barHeight, barHeight)
                    )
                }

                // Event Points
                for (pt in previewMatch.timelinePoints) {
                    val px = size.width * (pt.minute.toFloat() / previewMatch.maxProgressMinute.toFloat()).coerceIn(0.03f, 0.97f)
                    val ptColor = if (pt.type == MatchEventType.RED_CARD) AlertRed else Color(pt.colorInt)
                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(px, trackY))
                    drawCircle(color = ptColor, radius = 3.5.dp.toPx(), center = Offset(px, trackY))
                }

                // Tracker ball dot
                val trackerX = filledW.coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
                drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = Offset(trackerX, trackY))
                drawCircle(color = Color(accent), radius = 4.5.dp.toPx(), center = Offset(trackerX, trackY))
            }

            if (previewMatch.lastEventBanner.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = previewMatch.lastEventBanner,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = if (granted) EmeraldLive else GoalGold,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(actionLabel, fontSize = 12.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun CustomizeTab(
    settings: AppSettings,
    settingsRepository: SettingsRepository
) {
    val favoriteClubs = remember {
        listOf("FCB", "JUV", "RMA", "ARS", "LIV", "MCI", "BAY", "PSG", "INT", "ACM", "AHL", "ZAM", "EGY")
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard("شكل النص داخل كبسولة الـ Now Bar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillFormat.entries.forEach { fmt ->
                        val selected = settings.pillFormat == fmt
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0xFF1A2922) else CardSurfaceElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) EmeraldLive else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    settingsRepository.update { it.copy(pillFormat = fmt) }
                                    MatchRepository.refreshNowBar()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fmt.labelAr, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PitchBlack)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(fmt.preview, color = EmeraldLive, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard("نظام الألوان الديناميكي") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorThemeMode.entries.forEach { mode ->
                        val selected = settings.colorThemeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                settingsRepository.update { it.copy(colorThemeMode = mode) }
                                MatchRepository.refreshNowBar()
                            },
                            label = { Text(mode.labelAr, modifier = Modifier.fillMaxWidth()) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldLive.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldLive
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            SectionCard("النادي المفضل (أولوية تلقائية + ألوان خاصة)") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favoriteClubs) { code ->
                        val club = ClubDatabase.findByCode(code)
                        val selected = settings.favoriteClubCode.equals(code, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                settingsRepository.update { it.copy(favoriteClubCode = code) }
                                MatchRepository.refreshNowBar()
                            },
                            label = {
                                Text(club?.let { "${it.displayNameAr} ($code)" } ?: code)
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(club?.primaryColor ?: 0xFF00E676.toInt()))
                                )
                            }
                        )
                    }
                }
            }
        }

        item {
            SectionCard("تأثيرات الهدف والاحتفال") {
                ToggleRow(
                    title = "توهّج الحواف عند الهدف (Edge Glow)",
                    subtitle = "إطار نيون متحرك بلون النادي المسجّل + بانر عائم",
                    checked = settings.edgeGlowEnabled,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(edgeGlowEnabled = v) } }
                )

                if (settings.edgeGlowEnabled) {
                    Spacer(Modifier.height(6.dp))
                    Text("سمك توهّج الحواف: ${settings.edgeGlowThicknessDp}dp", color = TextSecondary, fontSize = 12.sp)
                    Slider(
                        value = settings.edgeGlowThicknessDp.toFloat(),
                        onValueChange = { v -> settingsRepository.update { it.copy(edgeGlowThicknessDp = v.toInt()) } },
                        valueRange = 5f..18f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive)
                    )
                }

                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = "شعار الهدف بالعربي (⚽ جووول)",
                    subtitle = "بدل ⚽ GOAL في الكبسولة وعنوان الإشعار",
                    checked = settings.arabicGoalBanner,
                    onCheckedChange = { v ->
                        settingsRepository.update { it.copy(arabicGoalBanner = v) }
                        MatchRepository.refreshNowBar()
                    }
                )

                Spacer(Modifier.height(8.dp))
                Text("مدة عرض تأثير الهدف في الـ Now Bar: ${settings.celebrationSeconds} ثانية", color = TextSecondary, fontSize = 12.sp)
                Slider(
                    value = settings.celebrationSeconds.toFloat(),
                    onValueChange = { v -> settingsRepository.update { it.copy(celebrationSeconds = v.toInt()) } },
                    valueRange = 4f..15f,
                    colors = SliderDefaults.colors(thumbColor = GoalGold, activeTrackColor = GoalGold)
                )

                Spacer(Modifier.height(8.dp))
                Text("نمط الاهتزاز عند الهدف", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VibrationStyle.entries) { style ->
                        FilterChip(
                            selected = settings.vibrationStyle == style,
                            onClick = { settingsRepository.update { it.copy(vibrationStyle = style) } },
                            label = { Text(style.labelAr) }
                        )
                    }
                }
            }
        }

        item {
            SectionCard("الذكاء والفلترة ومصادر الإشعارات") {
                ToggleRow(
                    title = "فلترة أخبار 365Scores الذكية",
                    subtitle = "تجاهل أخبار الصفقات والاجتماعات والتركيز على الماتشات الحية فقط",
                    checked = settings.smartNewsFilter,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(smartNewsFilter = v) } }
                )
                HorizontalDivider(color = Color(0xFF1F2333), modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow(
                    title = "تايمر الدقيقة التلقائي",
                    subtitle = "يحسب الدقيقة تلقائياً بين إشعارات 365Scores ويعيد المزامنة مع كل حدث",
                    checked = settings.autoMinuteTicker,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(autoMinuteTicker = v) } }
                )
                HorizontalDivider(color = Color(0xFF1F2333), modifier = Modifier.padding(vertical = 8.dp))
                ToggleRow(
                    title = "365Scores (المصدر الأساسي)",
                    subtitle = "com.scores365",
                    checked = settings.listen365Scores,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(listen365Scores = v) } }
                )
                ToggleRow(
                    title = "FotMob (اختياري)",
                    subtitle = "com.mobilefootie.wc2010",
                    checked = settings.listenFotMob,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(listenFotMob = v) } }
                )
                ToggleRow(
                    title = "Sofascore (اختياري)",
                    subtitle = "com.sofascore.results",
                    checked = settings.listenSofascore,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(listenSofascore = v) } }
                )
            }
        }
    }
}

@Composable
private fun LabTab(
    activeMatch: LiveMatchState?,
    settings: AppSettings
) {
    var testTitle by remember { mutableStateOf("⚽ هدف! برشلونة 2 - 1 ريال مدريد") }
    var testBody by remember { mutableStateOf("الدقيقة 68' - لامين يامال يسجل هدفاً عالمياً!") }
    var lastTestFeedback by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard("بدء ماتش تجريبي في الـ Now Bar") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { MatchRepository.startDemoMatch("FCB", "RMA") },
                        modifier = Modifier.weight(1f)
                    ) { Text("FCB vs RMA", fontSize = 12.sp) }
                    FilledTonalButton(
                        onClick = { MatchRepository.startDemoMatch("JUV", "INT") },
                        modifier = Modifier.weight(1f)
                    ) { Text("JUV vs INT", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { MatchRepository.startDemoMatch("ARS", "LIV") },
                        modifier = Modifier.weight(1f)
                    ) { Text("ARS vs LIV", fontSize = 12.sp) }
                    FilledTonalButton(
                        onClick = { MatchRepository.startDemoMatch("AHL", "ZAM") },
                        modifier = Modifier.weight(1f)
                    ) { Text("AHL vs ZAM", fontSize = 12.sp) }
                }
            }
        }

        item {
            SectionCard("تحكم كامل في أحداث الماتش التجريبي") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { MatchRepository.triggerDemoGoal(true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = PitchBlack)
                    ) { Text("⚽ هدف صاحب الأرض", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    Button(
                        onClick = { MatchRepository.triggerDemoGoal(false) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = GoalGold, contentColor = PitchBlack)
                    ) { Text("⚽ هدف الضيف", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { MatchRepository.triggerDemoRedCard() },
                        modifier = Modifier.weight(1f)
                    ) { Text("🟥 بطاقة حمراء", fontSize = 12.sp) }
                    FilledTonalButton(
                        onClick = { MatchRepository.bumpActiveMinute(15) },
                        modifier = Modifier.weight(1f)
                    ) { Text("⏱ +15 دقيقة", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { MatchRepository.triggerDemoHalfTime() },
                        modifier = Modifier.weight(1f)
                    ) { Text("⏸ HT", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { MatchRepository.triggerDemoFullTime() },
                        modifier = Modifier.weight(1f)
                    ) { Text("🏁 FT", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { MatchRepository.clearAllMatches() },
                        modifier = Modifier.weight(1f)
                    ) { Text("مسح", fontSize = 12.sp) }
                }
                if (activeMatch != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "الحالي: ${activeMatch.homeTeam} ${activeMatch.homeScore}-${activeMatch.awayScore} ${activeMatch.awayTeam} (${activeMatch.minuteDisplay}) • نقاط مسجلة على الشريط: ${activeMatch.timelinePoints.size}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        item {
            SectionCard("اختبار محرك قراءة إشعارات 365Scores") {
                OutlinedTextField(
                    value = testTitle,
                    onValueChange = { testTitle = it },
                    label = { Text("عنوان الإشعار") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = testBody,
                    onValueChange = { testBody = it },
                    label = { Text("نص الإشعار") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val existing = MatchRepository.findMatchByTeamHint(testTitle, testBody)
                        val res = ScoreParserEngine.parseNotification(
                            sourcePackage = "com.scores365",
                            rawTitle = testTitle,
                            rawText = testBody,
                            rawSubText = "365Scores Test",
                            bigText = testBody,
                            existingMatch = existing,
                            largeIcon = null,
                            contentIntent = null,
                            smartNewsFilter = settings.smartNewsFilter,
                            celebrationSeconds = settings.celebrationSeconds
                        )
                        lastTestFeedback = res.reason
                        res.match?.let { m ->
                            MatchRepository.upsertMatch(
                                match = m,
                                triggerGoalEffects = res.isUrgentGoal,
                                triggerRedEffects = res.isUrgentRedCard
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("محاكاة إشعار 365Scores وإرساله للـ Now Bar")
                }
                if (lastTestFeedback.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("النتيجة: $lastTestFeedback", color = EmeraldLive, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun LogsTab(logs: List<DiagnosticLogEntry>) {
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "سجل الإشعارات الملتقطة (${logs.size})",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            IconButton(onClick = { MatchRepository.clearLogs() }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Clear", tint = TextSecondary)
            }
        }

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "لا توجد إشعارات ملتقطة بعد.\nبمجرد وصول أي إشعار من 365Scores سيظهر هنا مع تفاصيل تحليله.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(logs) { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (entry.accepted) "✅ تم العرض" else "🚫 تم تجاهله",
                                    color = if (entry.accepted) EmeraldLive else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = formatter.format(Date(entry.timestampMs)),
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(entry.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(entry.text, color = TextSecondary, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("السبب: ${entry.reason}", color = GoalGold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PitchBlack,
                checkedTrackColor = EmeraldLive
            )
        )
    }
}

private fun checkPermissions(context: Context): SystemPermissionStatus {
    val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    val enabledListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
    val expectedComponent = ComponentName(context, ScoreNotificationListener::class.java).flattenToString()
    val listenerGranted = enabledListeners.contains(expectedComponent) || enabledListeners.contains(context.packageName)

    val promoted = LiveUpdateCompat.canPostPromotedNotifications(context)
    val overlay = Settings.canDrawOverlays(context)
    val pm = context.getSystemService(PowerManager::class.java)
    val battery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

    return SystemPermissionStatus(
        postNotifications = postNotif,
        notificationListener = listenerGranted,
        promotedLiveUpdates = promoted,
        overlayAllowed = overlay,
        batteryUnrestricted = battery
    )
}

private fun openPromotionSettings(context: Context) {
    val attempts = listOf(
        Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        },
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    )
    for (intent in attempts) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Throwable) {
        }
    }
}

private fun openBatterySettings(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Throwable) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Throwable) {
        }
    }
}
