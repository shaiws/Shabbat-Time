package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.db.ShabbatEvent
import com.example.data.model.City
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShabbatScreen(
    viewModel: ShabbatViewModel,
    onNavigateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedCity by viewModel.selectedCity.collectAsState()
    val isAlertEnabled by viewModel.isAlertEnabled.collectAsState()
    val alertOffsetMinutes by viewModel.alertOffsetMinutes.collectAsState()
    val events by viewModel.events.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val appLang by viewModel.appLang.collectAsState()

    var showCityDialog by remember { mutableStateOf(false) }

    // Handle runtime permissions for POST_NOTIFICATIONS in Android 13+
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
    }

    // Get today's state at midnight (00:00:00) in Asia/Jerusalem timezone to filter out past events
    val todayMidnight = remember {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Jerusalem")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // Active events starting from today onwards
    val activeEvents = remember(events, todayMidnight) {
        events.filter { it.epochTime >= todayMidnight }
    }

    // Split events into focal "Next Shabbat" timings and "Upcoming Calendar list"
    val upcomingCandles = remember(activeEvents) {
        activeEvents.filter { it.category == "candles" && it.epochTime > System.currentTimeMillis() }
            .sortedBy { it.epochTime }
    }

    val nextCandle = upcomingCandles.firstOrNull()

    val associatedHavdalah = remember(activeEvents, nextCandle) {
        if (nextCandle == null) null
        else {
            // Find havdalah which is after this candle lighting within 30 hours
            activeEvents.firstOrNull {
                it.category == "havdalah" &&
                it.epochTime > nextCandle.epochTime &&
                it.epochTime < nextCandle.epochTime + (30 * 60 * 60 * 1000)
            }
        }
    }

    val associatedParasha = remember(activeEvents, nextCandle) {
        if (nextCandle == null) null
        else {
            activeEvents.firstOrNull {
                it.category == "parashat" &&
                it.epochTime > nextCandle.epochTime &&
                it.epochTime < nextCandle.epochTime + (30 * 60 * 60 * 1000)
            }
        }
    }

    // List of non-focal events (upcoming holidays, future shabbats, parashot)
    val calendarEvents = remember(activeEvents, nextCandle) {
        if (nextCandle == null) activeEvents
        else {
            activeEvents.filter { event ->
                // Filter out current active Shabbat items (candles, associated havdalah & parasha)
                event.id != nextCandle.id &&
                (associatedHavdalah == null || event.id != associatedHavdalah.id) &&
                (associatedParasha == null || event.id != associatedParasha.id)
            }.sortedBy { it.epochTime }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.title_times),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.forceRefresh() },
                        modifier = Modifier.testTag("refresh_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.refresh_times),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = { onNavigateSettings() },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // City Selector Chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = stringResource(R.string.location),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.selected_city),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                }

                Surface(
                    onClick = { showCityDialog = true },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("location_dropdown")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedCity.nameHe} / ${selectedCity.nameEn}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = stringResource(R.string.change_city),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Error Banner
            errorMessage?.let { errorMsg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF5F0F1A)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.error),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMsg,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Notification permission prompt
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("permission_prompt_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.alert_service),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.alert_permission_desc),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp).testTag("grant_permission_btn")
                        ) {
                            Text(stringResource(R.string.enable), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Topic Card: Next Shabbat Focal Timings
                item {
                    NextShabbatCard(
                        city = selectedCity,
                        candleEvent = nextCandle,
                        havdalahEvent = associatedHavdalah,
                        parashaEvent = associatedParasha,
                        appLang = appLang
                    )
                }

                // Title Section
                item {
                    Text(
                        text = stringResource(R.string.upcoming_events),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                if (calendarEvents.isEmpty() && !isLoading) {
                    item {
                        EmptyCalendarState()
                    }
                } else {
                    items(calendarEvents) { event ->
                        CalendarItemRow(event = event)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // Modal dialogue for City selection
    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.select_city),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
            text = {
                Box(modifier = Modifier.heightIn(max = 350.dp)) {
                    LazyColumn {
                        items(City.ISRAEL_CITIES) { city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        viewModel.selectCity(city)
                                        showCityDialog = false
                                    }
                                    .padding(vertical = 12.dp, horizontal = 16.dp)
                                    .testTag("city_option_${city.geonameid}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (appLang == ShabbatViewModel.LANG_HE) city.nameHe else city.nameEn,
                                    fontSize = 16.sp,
                                    color = if (city.geonameid == selectedCity.geonameid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (city.geonameid == selectedCity.geonameid) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = if (appLang == ShabbatViewModel.LANG_HE) city.nameEn else city.nameHe,
                                    fontSize = 14.sp,
                                    color = if (city.geonameid == selectedCity.geonameid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) {
                    Text(stringResource(R.string.close), color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

// Gorgeous centerpiece card with Shabbat countdown and candle lighting times
@SuppressLint("DefaultLocale")
@Composable
fun NextShabbatCard(
    city: City,
    candleEvent: ShabbatEvent?,
    havdalahEvent: ShabbatEvent?,
    parashaEvent: ShabbatEvent?,
    appLang: Int
) {
    val context = LocalContext.current
    var countdownText by remember { mutableStateOf("Calculating...") }

    // Real-time Countdown Timer effect
    LaunchedEffect(candleEvent) {
        if (candleEvent == null) {
            countdownText = context.getString(R.string.offline_cache_msg)
            return@LaunchedEffect
        }
        while (true) {
            val now = System.currentTimeMillis()
            val diff = candleEvent.epochTime - now

            countdownText = when {
                diff <= 0 -> {
                    if (havdalahEvent != null && havdalahEvent.epochTime > now) {
                        val havDiff = havdalahEvent.epochTime - now
                        val hHours = havDiff / (60 * 60 * 1000)
                        val hMins = (havDiff % (60 * 60 * 1000)) / (60 * 1000)
                        val hSecs = (havDiff % (60 * 1000)) / 1000
                        val timeStr = String.format("%d:%02d:%02d", hHours, hMins, hSecs)
                        context.getString(R.string.shabbat_active, timeStr)
                    } else {
                        context.getString(R.string.week_concluded)
                    }
                }
                else -> {
                    val days = diff / (24 * 60 * 60 * 1000)
                    val hours = (diff % (24 * 60 * 60 * 1000)) / (60 * 60 * 1000)
                    val mins = (diff % (60 * 60 * 1000)) / (60 * 1000)
                    val secs = (diff % (60 * 1000)) / 1000

                    if (days > 0) {
                        val timeStr = String.format("%02d:%02d:%02d", hours, mins, secs)
                        context.getString(R.string.shabbat_starts_days, days, timeStr)
                    } else {
                        val timeStr = String.format("%02d:%02d:%02d", hours, mins, secs)
                        context.getString(R.string.shabbat_starts_hours, timeStr)
                    }
                }
            }
            delay(1000L)
        }
    }

    // Elegant Friday date extraction logic
    val formattedFridayDate = remember(candleEvent, appLang) {
        if (candleEvent == null) ""
        else {
            try {
                val inputDf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                val outLocale = if (appLang == ShabbatViewModel.LANG_HE) Locale("he") else Locale.US
                val outputDf = SimpleDateFormat("EEEE, MMM dd", outLocale)
                val cleanDate = candleEvent.date.substringBefore("+").substringBefore("Z")
                val date = if (cleanDate.contains("T")) {
                    inputDf.parse(cleanDate)
                } else {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(cleanDate)
                }
                outputDf.format(date ?: Date())
            } catch (e: Exception) {
                ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("next_shabbat_focal_card"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Location & Parasha Metadata (Dark Gray theme #2B2930)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        val cityName = if (appLang == ShabbatViewModel.LANG_HE) city.nameHe else city.nameEn
                        Text(
                            text = "${cityName.uppercase(Locale.getDefault())}, ${stringResource(R.string.israel)}",
                            color = MaterialTheme.colorScheme.primary, // Soft lavender
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = if (appLang == ShabbatViewModel.LANG_HE) parashaEvent?.hebrew ?: parashaEvent?.title ?: "שבת שלום" else parashaEvent?.title ?: "Shabbat Shalom",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Light,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    
                    // Month/Tag badge
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(100.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = parashaEvent?.hebrew ?: "SHABBAT",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(10.dp))
                
                Text(
                    text = countdownText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 20.sp
                )
            }
        }

        // Card 2: Candle Lighting Focal Main Display (Bold High-Contrast Lavender Theme #D0BCFF background)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.candle_lighting),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Huge displaying numbers: e.g. "18:42"
                Text(
                    text = if (candleEvent != null) candleEvent.title.substringAfter(":").trim() else "--:--",
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.height(80.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Subtle thin divider
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = formattedFridayDate,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        // Grid Cards (Row of 2 columns: Havdalah & Custom offset)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 3: Havdalah
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.havdalah),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (havdalahEvent != null) havdalahEvent.title.substringAfter(":").trim() else "--:--",
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.saturday_night),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }

            // Card 4: custom/additional offset custom information
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.city_custom),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "-${city.defaultCandleOffset}m",
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val cityName = if (appLang == ShabbatViewModel.LANG_HE) city.nameHe else city.nameEn
                    Text(
                        text = "$cityName ${stringResource(R.string.custom_offset_suffix)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

// Reminder: AlertSettingsCard has been moved to SettingsScreen.kt

// Layout Row displaying minor/major holidays, parashot and details
@Composable
fun CalendarItemRow(event: ShabbatEvent) {
    val currentLocale = LocalContext.current.resources.configuration.locale
    val dateText = remember(event.date, currentLocale) {
        try {
            if (event.date.contains("T")) {
                val inputDf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                val outputDf = SimpleDateFormat("EEE, dd MMM yyyy", currentLocale)
                val date = inputDf.parse(event.date.substringBefore("+"))
                outputDf.format(date ?: Date())
            } else {
                val inputDf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outputDf = SimpleDateFormat("EEE, dd MMM yyyy", currentLocale)
                val date = inputDf.parse(event.date)
                outputDf.format(date ?: Date())
            }
        } catch (e: Exception) {
            event.date.substringBefore("T")
        }
    }

    val icon = remember(event.category) {
        when (event.category) {
            "candles" -> Icons.Default.Notifications
            "havdalah" -> Icons.Default.Done
            "parashat" -> Icons.Default.Info
            else -> Icons.Default.DateRange
        }
    }

    val categoryColor = remember(event.category) {
        when (event.category) {
            "candles" -> Color(0xFFD0BCFF)
            "havdalah" -> Color(0xFFA8A3FF)
            "parashat" -> Color(0xFFE8DEF8)
            else -> Color(0xFFFFB2D2) // Soft pink for holidays
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_event_row_${event.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Topic circular badge decoration container
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .background(categoryColor.copy(alpha = 0.15f), CircleShape)
                        .border(1.dp, categoryColor.copy(alpha = 0.3f), CircleShape)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "Event category indicator",
                        tint = categoryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    // Hebrew and english titles matching
                    Text(
                        text = event.hebrew ?: event.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    // Show subtitle if they are not identical and the app language is not Hebrew
                    val showSubtitle = event.hebrew != null && 
                                       event.title != event.hebrew && 
                                       currentLocale.language != "he" && 
                                       currentLocale.language != "iw"
                    if (showSubtitle) {
                        Text(
                            text = event.title,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = dateText,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                if (event.memo != null) {
                    Text(
                        text = event.memo,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyCalendarState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = stringResource(R.string.error),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.no_events),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
    }
}
