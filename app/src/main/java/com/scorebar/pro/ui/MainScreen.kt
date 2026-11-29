package com.scorebar.pro.ui

import android.Manifest
import android.os.Build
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.scorebar.pro.data.ClubDatabase
import com.scorebar.pro.data.MatchRepository
import com.scorebar.pro.data.SettingsRepository
import com.scorebar.pro.engine.DeviceInspector
import com.scorebar.pro.engine.DeviceProfile
import com.scorebar.pro.engine.ExactSetupStep
import com.scorebar.pro.engine.LiveUpdateCompat
import com.scorebar.pro.model.AppSettings
import com.scorebar.pro.model.ColorThemeMode
import com.scorebar.pro.model.DiagnosticLogEntry
import com.scorebar.pro.model.LiveMatchState
import com.scorebar.pro.model.MatchEventType
import com.scorebar.pro.model.PillFormat
import com.scorebar.pro.model.VibrationStyle
import com.scorebar.pro.ui.theme.BorderSubtle
import com.scorebar.pro.ui.theme.CardDark
import com.scorebar.pro.ui.theme.CardElevated
import com.scorebar.pro.ui.theme.DeepObsidian
import com.scorebar.pro.ui.theme.EmeraldAccent
import com.scorebar.pro.ui.theme.GoldHighlight
import com.scorebar.pro.ui.theme.GoogleBlue
import com.scorebar.pro.ui.theme.LiveRed
import com.scorebar.pro.ui.theme.TextMuted
import com.scorebar.pro.ui.theme.TextPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(settingsRepository: SettingsRepository) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by settingsRepository.settings.collectAsState()
    val todayMatches by MatchRepository.todayMatches.collectAsState()
    val pinnedMatches by MatchRepository.pinnedMatches.collectAsState()
    val activeMatchId by MatchRepository.activeMatchId.collectAsState()
    val isRefreshing by MatchRepository.isRefreshing.collectAsState()
    val lastSyncError by MatchRepository.lastSyncError.collectAsState()
    val logs by MatchRepository.logs.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var deviceProfile by remember { mutableStateOf(DeviceInspector.inspect(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        deviceProfile = DeviceInspector.inspect(context)
    }

    // Fetch real today's matches & club logos immediately on launch!
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !deviceProfile.postNotificationsGranted) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        MatchRepository.refreshLiveFromInternet(silent = false)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                deviceProfile = DeviceInspector.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeMatch = remember(pinnedMatches, activeMatchId) {
        pinnedMatches.firstOrNull { it.id == activeMatchId } ?: pinnedMatches.firstOrNull()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = DeepObsidian,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DeepObsidian,
                        titleContentColor = TextPrimary
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFA50044), Color(0xFF004D98))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsSoccer,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ScoreBar Pro",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "مباريات حية • Now Bar & الشريط العلوي",
                                    fontSize = 11.sp,
                                    color = TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    actions = {
                        if (selectedTab == 0) {
                            IconButton(
                                onClick = { MatchRepository.refreshLiveFromInternet(silent = false) },
                                enabled = !isRefreshing
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = EmeraldAccent
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = TextPrimary)
                                }
                            }
                        }
                        Switch(
                            checked = settings.bridgeEnabled,
                            onCheckedChange = { enabled ->
                                settingsRepository.update { it.copy(bridgeEnabled = enabled) }
                                if (!enabled) MatchRepository.clearAllMatches()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = DeepObsidian,
                                checkedTrackColor = EmeraldAccent
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = CardDark,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DeepObsidian,
                        selectedTextColor = EmeraldAccent,
                        indicatorColor = EmeraldAccent,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.SportsSoccer, null) },
                        label = { Text("المباريات", maxLines = 1) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.Palette, null) },
                        label = { Text("المظهر", maxLines = 1) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = {
                            deviceProfile = DeviceInspector.inspect(context)
                            selectedTab = 2
                        },
                        icon = { Icon(Icons.Rounded.PhoneAndroid, null) },
                        label = { Text("جهازي", maxLines = 1) },
                        colors = navColors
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
                    0 -> MatchesTab(
                        todayMatches = todayMatches,
                        activeMatch = activeMatch,
                        isRefreshing = isRefreshing,
                        lastSyncError = lastSyncError,
                        settings = settings,
                        deviceProfile = deviceProfile,
                        onOpenDeviceGuide = { selectedTab = 2 }
                    )

                    1 -> StyleTab(
                        activeMatch = activeMatch,
                        settings = settings,
                        settingsRepository = settingsRepository,
                        overlayGranted = deviceProfile.overlayGranted,
                        onRequestOverlay = {
                            DeviceInspector.executeStepAction(context, "overlay", deviceProfile)
                        }
                    )

                    2 -> DeviceGuideTab(
                        profile = deviceProfile,
                        logs = logs,
                        onExecuteStep = { stepId ->
                            DeviceInspector.executeStepAction(context, stepId, deviceProfile)
                        },
                        onRefreshDevice = {
                            deviceProfile = DeviceInspector.inspect(context)
                        }
                    )
                }
            }
        }
    }
}

// ==========================================
// TAB 1: MATCHES (Real Live Games + Real Club Logos!)
// ==========================================
@Composable
private fun MatchesTab(
    todayMatches: List<LiveMatchState>,
    activeMatch: LiveMatchState?,
    isRefreshing: Boolean,
    lastSyncError: String?,
    settings: AppSettings,
    deviceProfile: DeviceProfile,
    onOpenDeviceGuide: () -> Unit
) {
    val filters = remember {
        listOf(
            "all" to "الكل",
            "live" to "🔴 مباشر",
            "esp.1" to "إسبانيا",
            "eng.1" to "إنجلترا",
            "ita.1" to "إيطاليا",
            "uefa.champions" to "أبطال أوروبا",
            "egy.1" to "مصر",
            "ksa.1" to "السعودية"
        )
    }
    var selectedFilter by remember { mutableStateOf("all") }

    val filteredMatches = remember(todayMatches, selectedFilter) {
        when (selectedFilter) {
            "all" -> todayMatches
            "live" -> todayMatches.filter { it.isLive }
            else -> todayMatches.filter { it.leagueSlug == selectedFilter }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Smart compact Device Detection Banner
        item {
            DeviceCompactBanner(
                profile = deviceProfile,
                onClick = onOpenDeviceGuide
            )
        }

        // Currently Pinned Match Hero Card (if any match is pinned)
        if (activeMatch != null) {
            item {
                PinnedMatchHeroCard(
                    match = activeMatch,
                    settings = settings
                )
            }
        }

        // League Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (key, label) ->
                    val selected = selectedFilter == key
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = key },
                        label = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldAccent.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldAccent,
                            containerColor = CardDark,
                            labelColor = TextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = EmeraldAccent
                        )
                    )
                }
            }
        }

        // Error or Loading or Empty states
        if (lastSyncError != null && todayMatches.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(lastSyncError, color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { MatchRepository.refreshLiveFromInternet(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepObsidian)
                        ) {
                            Text("إعادة المحاولة", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        } else if (isRefreshing && todayMatches.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = EmeraldAccent)
                        Spacer(Modifier.height(12.dp))
                        Text("جاري جلب مباريات اليوم وشعارات الأندية...", color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        } else if (filteredMatches.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (selectedFilter == "live") "لا توجد مباريات جارية الآن في هذا التوقيت" else "لا توجد مباريات مجدولة في هذا الدوري اليوم",
                            color = TextMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { MatchRepository.triggerQuickGoalTest() }) {
                            Icon(Icons.Rounded.Bolt, null, tint = GoldHighlight, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تجربة كلاسيكو بشعارات حقيقية الآن", maxLines = 1)
                        }
                    }
                }
            }
        } else {
            items(filteredMatches, key = { it.id }) { match ->
                val isPinned = activeMatch?.id == match.id
                MatchRowCard(
                    match = match,
                    isPinned = isPinned,
                    onPinToggle = {
                        if (isPinned) MatchRepository.dismissActiveMatch() else MatchRepository.pinMatch(match)
                    }
                )
            }
        }
    }
}

@Composable
private fun DeviceCompactBanner(
    profile: DeviceProfile,
    onClick: () -> Unit
) {
    val ready = profile.allCoreReady
    val bgColor = if (ready) Color(0xFF0E2118) else Color(0xFF211A0E)
    val borderColor = if (ready) EmeraldAccent.copy(alpha = 0.45f) else GoldHighlight.copy(alpha = 0.5f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.PhoneAndroid,
            contentDescription = null,
            tint = if (ready) EmeraldAccent else GoldHighlight,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "جهازك: ${profile.friendlyName} • Android ${profile.androidVersion}",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (ready) {
                    "الإعدادات الأساسية جاهزة • اضغط لدليل Now Bar المخصص لجهازك"
                } else {
                    "اضغط هنا لمعرفة أسماء إعدادات جهازك بالظبط لتفعيل الكبسولة و Now Bar"
                },
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.OpenInNew, null, tint = TextMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun PinnedMatchHeroCard(
    match: LiveMatchState,
    settings: AppSettings
) {
    val (c1, c2, _) = LiveUpdateCompat.resolveDynamicColors(match, settings)

    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(listOf(Color(c1), Color(c2))),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (match.isLive) LiveRed else EmeraldAccent)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "مثبّت في Now Bar • ${match.leagueName}",
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { MatchRepository.dismissActiveMatch() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "إزالة", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Force LTR row for scoreboard so [Home] [Score] [Away] is always crisp & symmetrical
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        ClubLogoImage(
                            logoUrl = match.homeLogoUrl,
                            code = match.homeCode,
                            primaryColor = match.homePrimaryColor,
                            secondaryColor = match.homeSecondaryColor,
                            size = 44.dp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = match.homeTeam,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = if (match.isUpcoming) match.clockLabel else "${match.homeScore}  -  ${match.awayScore}",
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = if (match.isUpcoming) 18.sp else 28.sp,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (match.isLive) LiveRed.copy(alpha = 0.2f) else CardElevated)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = match.minuteDisplay,
                                color = if (match.isLive) LiveRed else TextMuted,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        ClubLogoImage(
                            logoUrl = match.awayLogoUrl,
                            code = match.awayCode,
                            primaryColor = match.awayPrimaryColor,
                            secondaryColor = match.awaySecondaryColor,
                            size = 44.dp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = match.awayTeam,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Dynamic Dual-Color Progress Track with Goal Points
            val progressFraction = (match.minute.toFloat() / match.maxProgressMinute.toFloat()).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                val trackY = size.height / 2f
                val barH = 5.dp.toPx()
                val halfX = size.width * 0.5f

                drawRoundRect(
                    color = Color(0xFF23283B),
                    topLeft = Offset(0f, trackY - barH / 2f),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(barH, barH)
                )

                val filled = size.width * progressFraction
                val seg1W = filled.coerceAtMost(halfX)
                if (seg1W > 0f) {
                    drawRoundRect(
                        color = Color(c1),
                        topLeft = Offset(0f, trackY - barH / 2f),
                        size = Size(seg1W, barH),
                        cornerRadius = CornerRadius(barH, barH)
                    )
                }
                if (filled > halfX) {
                    drawRoundRect(
                        color = Color(c2),
                        topLeft = Offset(halfX, trackY - barH / 2f),
                        size = Size(filled - halfX, barH),
                        cornerRadius = CornerRadius(barH, barH)
                    )
                }

                for (pt in match.timelinePoints) {
                    val px = size.width * (pt.minute.toFloat() / match.maxProgressMinute.toFloat()).coerceIn(0.03f, 0.97f)
                    val ptCol = if (pt.type == MatchEventType.RED_CARD) LiveRed else Color(pt.colorInt)
                    drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(px, trackY))
                    drawCircle(color = ptCol, radius = 3.dp.toPx(), center = Offset(px, trackY))
                }
            }

            if (match.lastEventBanner.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = match.lastEventBanner,
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MatchRowCard(
    match: LiveMatchState,
    isPinned: Boolean,
    onPinToggle: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isPinned) Color(0xFF13221B) else CardDark),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isPinned) EmeraldAccent.copy(alpha = 0.6f) else BorderSubtle,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onPinToggle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.leagueName,
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (match.isLive) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(LiveRed)
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = match.minuteDisplay,
                        color = when {
                            match.isLive -> LiveRed
                            match.isUpcoming -> GoldHighlight
                            else -> TextMuted
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = match.homeTeam,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        ClubLogoImage(
                            logoUrl = match.homeLogoUrl,
                            code = match.homeCode,
                            primaryColor = match.homePrimaryColor,
                            secondaryColor = match.homeSecondaryColor,
                            size = 28.dp
                        )
                    }

                    // Score Box
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardElevated)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (match.isUpcoming) "VS" else "${match.homeScore} - ${match.awayScore}",
                            color = if (match.isLive) EmeraldAccent else TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }

                    // Away
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        ClubLogoImage(
                            logoUrl = match.awayLogoUrl,
                            code = match.awayCode,
                            primaryColor = match.awayPrimaryColor,
                            secondaryColor = match.awaySecondaryColor,
                            size = 28.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = match.awayTeam,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isPinned) EmeraldAccent else CardElevated)
                        .clickable(onClick = onPinToggle)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = if (isPinned) DeepObsidian else TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPinned) "مثبّت الآن في Now Bar" else "تثبيت في الشريط و Now Bar",
                            color = if (isPinned) DeepObsidian else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 2: STYLE & WIDE PILL STUDIO
// ==========================================
@Composable
private fun StyleTab(
    activeMatch: LiveMatchState?,
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    overlayGranted: Boolean,
    onRequestOverlay: () -> Unit
) {
    val previewMatch = activeMatch ?: remember {
        val fcb = ClubDatabase.findByCode("FCB")!!
        val rma = ClubDatabase.findByCode("RMA")!!
        LiveMatchState(
            id = "preview",
            homeTeam = fcb.displayNameAr,
            awayTeam = rma.displayNameAr,
            homeCode = fcb.code,
            awayCode = rma.code,
            homeLogoUrl = fcb.logoUrl,
            awayLogoUrl = rma.logoUrl,
            homeScore = 2,
            awayScore = 1,
            minute = 67,
            isLive = true,
            homePrimaryColor = fcb.primaryColor,
            homeSecondaryColor = fcb.secondaryColor,
            awayPrimaryColor = rma.primaryColor,
            awaySecondaryColor = rma.secondaryColor
        )
    }

    val (c1, c2, _) = LiveUpdateCompat.resolveDynamicColors(previewMatch, settings)
    val favClubs = remember { listOf("FCB", "JUV", "RMA", "ARS", "LIV", "MCI", "BAY", "PSG", "AHL", "ZAM") }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Wide Pill Visual Preview + Instant Goal Test!
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("معاينة كبسولة شريط الحالة العريضة (بشعارات الناديين)", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))

                    // Mock Status Bar Pill Preview
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(Color(c1), Color(c2))))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClubLogoImage(
                                logoUrl = previewMatch.homeLogoUrl,
                                code = previewMatch.homeCode,
                                primaryColor = previewMatch.homePrimaryColor,
                                secondaryColor = previewMatch.homeSecondaryColor,
                                size = 22.dp
                            )
                            Text(
                                text = "${previewMatch.homeScore}-${previewMatch.awayScore}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            ClubLogoImage(
                                logoUrl = previewMatch.awayLogoUrl,
                                code = previewMatch.awayCode,
                                primaryColor = previewMatch.awayPrimaryColor,
                                secondaryColor = previewMatch.awaySecondaryColor,
                                size = 22.dp
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { MatchRepository.triggerQuickGoalTest() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepObsidian),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("⚽ تجربة هدف + الكبسولة + Edge Glow الآن", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // Wide Status Bar Pill Controls
        item {
            SettingsCard("كبسولة شعارات الناديين العريضة (جنب الساعة)") {
                if (!overlayGranted) {
                    OutlinedButton(
                        onClick = onRequestOverlay,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("اضغط هنا لتفعيل صلاحية (الظهور في الأعلى) أولاً", maxLines = 1, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                ToggleItem(
                    title = "تفعيل الكبسولة العريضة أثناء التصفح",
                    subtitle = "تظهر شعارات الفريقين والنتيجة جنب الساعة بالظبط زي جوجل، وعند الضغط تفتح كارت الماتش",
                    checked = settings.statusBarPillEnabled,
                    onCheckedChange = { v ->
                        settingsRepository.update { it.copy(statusBarPillEnabled = v) }
                        MatchRepository.refreshNowBarAndPill()
                    }
                )

                if (settings.statusBarPillEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Text("المسافة من الساعة (أفقياً): ${settings.pillOffsetXDp}dp", color = TextMuted, fontSize = 12.sp)
                    Slider(
                        value = settings.pillOffsetXDp.toFloat(),
                        onValueChange = { v ->
                            settingsRepository.update { it.copy(pillOffsetXDp = v.toInt()) }
                            MatchRepository.refreshNowBarAndPill()
                        },
                        valueRange = 0f..220f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldAccent, activeTrackColor = EmeraldAccent)
                    )

                    Text("الارتفاع من أعلى الشاشة (رأسياً): ${settings.pillOffsetYDp}dp", color = TextMuted, fontSize = 12.sp)
                    Slider(
                        value = settings.pillOffsetYDp.toFloat(),
                        onValueChange = { v ->
                            settingsRepository.update { it.copy(pillOffsetYDp = v.toInt()) }
                            MatchRepository.refreshNowBarAndPill()
                        },
                        valueRange = 0f..55f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldAccent, activeTrackColor = EmeraldAccent)
                    )

                    Text("حجم الكبسولة: ${(settings.pillScale * 100).toInt()}%", color = TextMuted, fontSize = 12.sp)
                    Slider(
                        value = settings.pillScale,
                        onValueChange = { v ->
                            settingsRepository.update { it.copy(pillScale = v) }
                            MatchRepository.refreshNowBarAndPill()
                        },
                        valueRange = 0.85f..1.25f,
                        colors = SliderDefaults.colors(thumbColor = EmeraldAccent, activeTrackColor = EmeraldAccent)
                    )
                }
            }
        }

        // Color Themes
        item {
            SettingsCard("ألوان الكبسولة وشريط التقدم") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorThemeMode.entries.forEach { mode ->
                        val selected = settings.colorThemeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) EmeraldAccent.copy(alpha = 0.16f) else CardElevated)
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) EmeraldAccent else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    settingsRepository.update { it.copy(colorThemeMode = mode) }
                                    MatchRepository.refreshNowBarAndPill()
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mode.labelAr, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Favorite Club Auto-Pin
        item {
            SettingsCard("ناديك المفضل (تثبيت تلقائي وقت الماتش)") {
                ToggleItem(
                    title = "تثبيت ماتش فريقي تلقائياً عند بدايته",
                    subtitle = "أول ما يبدأ ماتش ناديك المفضل يظهر فوراً في Now Bar",
                    checked = settings.autoPinFavorite,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(autoPinFavorite = v) } }
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favClubs) { code ->
                        val club = ClubDatabase.findByCode(code)
                        val selected = settings.favoriteClubCode.equals(code, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                settingsRepository.update { it.copy(favoriteClubCode = code) }
                                MatchRepository.refreshNowBarAndPill()
                            },
                            label = { Text(club?.displayNameAr ?: code, maxLines = 1) },
                            leadingIcon = {
                                if (club != null) {
                                    ClubLogoImage(
                                        logoUrl = club.logoUrl,
                                        code = club.code,
                                        primaryColor = club.primaryColor,
                                        secondaryColor = club.secondaryColor,
                                        size = 18.dp
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Goal Effects & Pill Text Format
        item {
            SettingsCard("تأثيرات الهدف والاهتزاز") {
                ToggleItem(
                    title = "توهّج الحواف عند الهدف (Edge Glow)",
                    subtitle = "إطار نيون متحرك بلون النادي المسجّل + بانر عائم",
                    checked = settings.edgeGlowEnabled,
                    onCheckedChange = { v -> settingsRepository.update { it.copy(edgeGlowEnabled = v) } }
                )
                Spacer(Modifier.height(6.dp))
                ToggleItem(
                    title = "شعار الهدف بالعربي (⚽ جووول)",
                    subtitle = "بدل ⚽ GOAL لحظة التسجيل",
                    checked = settings.arabicGoalBanner,
                    onCheckedChange = { v ->
                        settingsRepository.update { it.copy(arabicGoalBanner = v) }
                        MatchRepository.refreshNowBarAndPill()
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text("نمط الاهتزاز عند الهدف", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VibrationStyle.entries) { style ->
                        FilterChip(
                            selected = settings.vibrationStyle == style,
                            onClick = { settingsRepository.update { it.copy(vibrationStyle = style) } },
                            label = { Text(style.labelAr, maxLines = 1) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("نص إشعار Now Bar المختصر", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PillFormat.entries) { fmt ->
                        FilterChip(
                            selected = settings.pillFormat == fmt,
                            onClick = {
                                settingsRepository.update { it.copy(pillFormat = fmt) }
                                MatchRepository.refreshNowBarAndPill()
                            },
                            label = { Text("${fmt.labelAr} (${fmt.preview})", maxLines = 1) }
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 3: DEVICE INSPECTOR & EXACT SAMSUNG SETUP GUIDE
// ==========================================
@Composable
private fun DeviceGuideTab(
    profile: DeviceProfile,
    logs: List<DiagnosticLogEntry>,
    onExecuteStep: (String) -> Unit,
    onRefreshDevice: () -> Unit
) {
    val steps = remember(profile) { DeviceInspector.buildExactSteps(profile) }
    var showLogs by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Detected Device Hardware & System Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GoogleBlue.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PhoneAndroid, null, tint = EmeraldAccent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "تم التعرف على جهازك تلقائياً",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        IconButton(onClick = onRefreshDevice, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Refresh, null, tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = profile.friendlyName,
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Android ${profile.androidVersion} (API ${profile.sdkInt})")
                            if (profile.oneUiVersion != null) append("  •  One UI ${profile.oneUiVersion}")
                        },
                        color = TextMuted,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = BorderSubtle)
                    Spacer(Modifier.height(10.dp))

                    val promoStatus = when (profile.lastNotificationPromotable) {
                        true -> "✅ الإشعار متوافق 100% مع Now Bar (Promotable = true)"
                        false -> "⚠️ النظام لم يرقّ الإشعار — راجع الخطوات 1 و 3 بالأسفل"
                        null -> "ℹ️ ثبّت أي مباراة أو جرّب هدف عشان نختبر توافق Now Bar"
                    }
                    Text(text = promoStatus, color = TextPrimary, fontSize = 12.sp)
                }
            }
        }

        // Exact Named Settings Steps for THIS device
        items(steps, key = { it.id }) { step ->
            ExactStepCard(step = step, onClick = { onExecuteStep(step.id) })
        }

        // Collapsible 365Scores Bridge Log
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLogs = !showLogs },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سجل إشعارات 365Scores الملتقطة (${logs.size})",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (logs.isNotEmpty()) {
                                IconButton(onClick = { MatchRepository.clearLogs() }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, null, tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                            Icon(
                                imageVector = if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TextMuted
                            )
                        }
                    }

                    if (showLogs) {
                        Spacer(Modifier.height(10.dp))
                        if (logs.isEmpty()) {
                            Text("لا توجد إشعارات ملتقطة بعد.", color = TextMuted, fontSize = 12.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                logs.take(12).forEach { entry ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardElevated)
                                            .padding(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (entry.accepted) "✅ تم قبوله" else "🚫 تم تجاهله",
                                                color = if (entry.accepted) EmeraldAccent else TextMuted,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                            Text(timeFmt.format(Date(entry.timestampMs)), color = TextMuted, fontSize = 10.sp)
                                        }
                                        Text(entry.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(entry.text, color = TextMuted, fontSize = 11.sp)
                                        Text("الحالة: ${entry.reason}", color = GoldHighlight, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactStepCard(
    step: ExactSetupStep,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (step.isDone) EmeraldAccent.copy(alpha = 0.4f) else BorderSubtle,
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (step.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = if (step.isDone) EmeraldAccent else GoldHighlight,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = step.title,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))

            // Exact Menu Path Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardElevated)
                    .padding(10.dp)
            ) {
                Text(
                    text = step.exactMenuPath,
                    color = EmeraldAccent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = step.whyItMatters,
                color = TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )

            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(step.buttonLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepObsidian,
                checkedTrackColor = EmeraldAccent
            )
        )
    }
}
