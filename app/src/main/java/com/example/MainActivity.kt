package com.example

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.shortcut.ShortcutNotificationManager
import com.example.shortcut.ShortcutNotificationPreferences
import com.example.shortcut.ShortcutNotificationScreen
import com.example.tutorial.LiveTourGuideOverlay
import com.example.tutorial.TourStep
import com.example.wifi.WifiUsageTabScreen
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import kotlin.math.min
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.provider.MediaStore
import android.app.ActivityManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.hypot
import java.io.File
import java.io.FileOutputStream
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.text.style.TextDirection
import com.example.ui.components.OrbitMetricReadout
import com.example.ui.components.OrbitProportionalBar
import com.example.ui.components.OrbitRadii
import com.example.ui.components.OrbitScreenHeader
import com.example.ui.components.OrbitSectionCard
import com.example.ui.components.OrbitSegmentedControl
import com.example.ui.components.OrbitStatusPill
import com.example.ui.theme.*
import com.example.data.ArtworkEntry
import com.example.data.OrbitDatabase
import com.example.data.OrbitRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val isOverlayGranted = MutableStateFlow(false)
    private val isUsageGranted = MutableStateFlow(false)
    private val isNotificationGranted = MutableStateFlow(false)
    private val openWifiTabSignal = MutableStateFlow(0)

    // Shared theme state to trigger instant recreate or refresh
    private val activeThemeState = mutableStateOf<NeonTheme?>(null)

    private fun setLocale(context: Context, langCode: String) {
        val locale = java.util.Locale(langCode)
        java.util.Locale.setDefault(locale)
        try {
            val appLocales = LocaleListCompat.forLanguageTags(langCode)
            AppCompatDelegate.setApplicationLocales(appLocales)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        val resources = context.resources
        val config = resources.configuration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            config.setLocale(locale)
            config.setLayoutDirection(locale)
        } else {
            @Suppress("DEPRECATION")
            config.locale = locale
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = android.os.LocaleList(locale)
            config.setLocales(localeList)
        }
        @Suppress("DEPRECATION")
        resources.updateConfiguration(config, resources.displayMetrics)
        
        val appContext = context.applicationContext
        val appResources = appContext.resources
        val appConfig = appResources.configuration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            appConfig.setLocale(locale)
            appConfig.setLayoutDirection(locale)
        } else {
            @Suppress("DEPRECATION")
            appConfig.locale = locale
        }
        @Suppress("DEPRECATION")
        appResources.updateConfiguration(appConfig, appResources.displayMetrics)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setLocale(this, ThemePreferences.getLanguage(this))
        
        // Initialize permission flows with real-time values on startup
        isOverlayGranted.value = Settings.canDrawOverlays(this)
        isUsageGranted.value = hasUsageStatsPermission(this)
        isNotificationGranted.value = hasNotificationsPermission(this)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            var activeTheme by remember { mutableStateOf(ThemePreferences.getSelectedTheme(context)) }
            var appearanceMode by remember { mutableStateOf(ThemePreferences.getAppearanceMode(context)) }
            var currentLanguage by remember { mutableStateOf(ThemePreferences.getLanguage(context)) }
            var showLangSelect by remember { mutableStateOf(!ThemePreferences.isLangSelected(context)) }
            var showUsernameInput by remember { mutableStateOf(!ThemePreferences.hasUsername(context)) }
            var showIntro by remember { mutableStateOf(!ThemePreferences.isIntroSeen(context)) }

            val layoutDirection = if (currentLanguage == "ar" || currentLanguage == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                MyApplicationTheme(
                    accentColor = activeTheme.getColor(),
                    secondaryColor = activeTheme.getSecondaryColor(),
                    accentThemeId = activeTheme.id,
                    appearanceMode = appearanceMode
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background
                    ) { innerPadding ->
                        if (showLangSelect) {
                            LanguageSelectionScreen(
                                currentLanguage = currentLanguage,
                                onLanguageSelected = { lang ->
                                    if (currentLanguage != lang) {
                                        ThemePreferences.setLanguage(context, lang)
                                        setLocale(context, lang)
                                        currentLanguage = lang
                                        (context as? Activity)?.recreate()
                                    }
                                },
                                onContinue = {
                                    ThemePreferences.setLangSelected(context, true)
                                    showLangSelect = false
                                },
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        } else if (showUsernameInput) {
                            UsernameOnboardingScreen(
                                accentColor = MaterialTheme.colorScheme.primary,
                                onFinished = {
                                    showUsernameInput = false
                                }
                            )
                        } else if (showIntro) {
                            IntroSequenceScreen(
                                accentColor = MaterialTheme.colorScheme.primary,
                                onFinished = {
                                    ThemePreferences.setIntroSeen(context, true)
                                    showIntro = false
                                }
                            )
                        } else {
                            MainScreen(
                                paddingValues = innerPadding,
                                activeTheme = activeTheme,
                                onThemeChanged = { newTheme -> activeTheme = newTheme },
                                appearanceMode = appearanceMode,
                                onAppearanceModeChanged = { newMode ->
                                    ThemePreferences.setAppearanceMode(context, newMode)
                                    appearanceMode = newMode
                                },
                                currentLanguage = currentLanguage,
                                onLanguageChanged = { lang ->
                                    if (currentLanguage != lang) {
                                        ThemePreferences.setLanguage(context, lang)
                                        setLocale(context, lang)
                                        currentLanguage = lang
                                        (context as? Activity)?.recreate()
                                    }
                                },
                                isOverlayGrantedFlow = isOverlayGranted,
                                isUsageGrantedFlow = isUsageGranted,
                                isNotificationGrantedFlow = isNotificationGranted,
                                openWifiTabSignalFlow = openWifiTabSignal,
                                onRequestOverlay = { requestOverlayPermission() },
                                onRequestUsage = { requestUsageStatsPermission() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // Query permissions in real-time when returning from system settings screens
        val overlay = Settings.canDrawOverlays(this)
        isOverlayGranted.value = overlay
        isUsageGranted.value = hasUsageStatsPermission(this)
        isNotificationGranted.value = hasNotificationsPermission(this)

        if (overlay && ThemePreferences.isServiceUserEnabled(this) && !FloatingLauncherService.isServiceRunning.value) {
            FloatingLauncherService.startIfPermitted(this)
        }

        // Notify shortcut screens that the app resumed in case actions were triggered in notification shade
        com.example.shortcut.ShortcutNotificationPreferences.shortcutsUpdateEvent.tryEmit("ALL")
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (e: Exception) {
            // General settings fallback
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        }
    }

    private fun requestUsageStatsPermission() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                data = Uri.parse("package:$packageName")
            }
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    private fun hasUsageStatsPermission(context: Context): Boolean {
        return WifiMonitorManager.hasUsageStatsPermission(context)
    }

    private fun hasNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

@Composable
fun MainScreen(
    paddingValues: PaddingValues,
    activeTheme: NeonTheme,
    onThemeChanged: (NeonTheme) -> Unit,
    appearanceMode: String = ThemePreferences.APPEARANCE_SYSTEM,
    onAppearanceModeChanged: (String) -> Unit = {},
    currentLanguage: String,
    onLanguageChanged: (String) -> Unit,
    isOverlayGrantedFlow: MutableStateFlow<Boolean>,
    isUsageGrantedFlow: MutableStateFlow<Boolean>,
    isNotificationGrantedFlow: MutableStateFlow<Boolean>,
    openWifiTabSignalFlow: MutableStateFlow<Int> = MutableStateFlow(0),
    onRequestOverlay: () -> Unit,
    onRequestUsage: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(MainTab.ORBIT) }
    val openWifiTabSignal by openWifiTabSignalFlow.collectAsState()

    val accentColor = MaterialTheme.colorScheme.primary

    // Live interactive tour state
    var isLiveTourActive by remember { mutableStateOf(!ThemePreferences.isLiveTourCompleted(context)) }
    var currentTourStep by remember { mutableStateOf(TourStep.ACTIVATE_ORBIT) }

    // Collect permissions state dynamically
    val isOverlayGranted by isOverlayGrantedFlow.collectAsState()
    val isUsageGranted by isUsageGrantedFlow.collectAsState()
    val isNotificationGranted by isNotificationGrantedFlow.collectAsState()

    var currentUsername by remember {
        mutableStateOf(
            ThemePreferences.getUsername(context).ifBlank {
                context.getString(R.string.default_user_fallback)
            }
        )
    }
    var orbitHeaderPictureVersion by remember { mutableIntStateOf(0) }
    var orbitHeaderPictureSizeDp by remember { mutableIntStateOf(ThemePreferences.getOrbitHeaderPictureSizeDp(context)) }
    var orbitAvatarRingColorId by remember { mutableStateOf(ThemePreferences.getOrbitAvatarRingColorId(context)) }
    var openStudioPhotoSignal by remember { mutableIntStateOf(0) }

    var isUsageSkipped by remember { mutableStateOf(ThemePreferences.isUsagePermissionSkipped(context)) }

    val activity = context as? Activity
    var openShortcutDirectly by remember {
        mutableStateOf(activity?.intent?.getBooleanExtra(ShortcutNotificationManager.EXTRA_OPEN_SHORTCUT_CONFIG, false) == true)
    }

    fun handleTourStepChange(newStep: TourStep) {
        currentTourStep = newStep
        when (newStep) {
            TourStep.ACTIVATE_ORBIT,
            TourStep.HOME_RAM_AND_TELEMETRY,
            TourStep.ORBIT_OVERLAY_TOOLS -> {
                selectedTab = MainTab.ORBIT
            }
            TourStep.TOOLS_TOGGLES -> {
                selectedTab = MainTab.TOOLS
            }
            TourStep.STUDIO_BUBBLE_AND_COLLECTION -> {
                openShortcutDirectly = false
                selectedTab = MainTab.STUDIO
            }
            TourStep.STUDIO_PROFILE_AND_COLORS -> {
                openShortcutDirectly = false
                openStudioPhotoSignal++
                selectedTab = MainTab.STUDIO
            }
            TourStep.PIN_SYSTEM_SHORTCUTS -> {
                openShortcutDirectly = true
                selectedTab = MainTab.STUDIO
            }
            TourStep.WIFI_MONTHLY_AND_APPS -> {
                selectedTab = MainTab.WIFI
            }
            TourStep.SETUP_AND_PREFERENCES -> {
                selectedTab = MainTab.SETTINGS
            }
        }
    }

    fun dismissLiveTour() {
        isLiveTourActive = false
        ThemePreferences.setLiveTourCompleted(context, true)
    }

    LaunchedEffect(Unit) {
        val appNotFoundPkg = activity?.intent?.getStringExtra(ShortcutNotificationManager.EXTRA_SHORTCUT_APP_NOT_FOUND)
        if (!appNotFoundPkg.isNullOrBlank()) {
            Toast.makeText(context, context.getString(R.string.app_unavailable_toast), Toast.LENGTH_LONG).show()
            selectedTab = MainTab.STUDIO
            openShortcutDirectly = true
        } else if (openShortcutDirectly) {
            selectedTab = MainTab.STUDIO
        }
    }

    LaunchedEffect(isUsageGranted) {
        if (isUsageGranted && isUsageSkipped) {
            ThemePreferences.setUsagePermissionSkipped(context, false)
            isUsageSkipped = false
        }
    }

    // Collect service state
    val isServiceRunning by FloatingLauncherService.isServiceRunning.collectAsState()

    val isUsageAllowed = isUsageGranted || isUsageSkipped
    val isServiceRunnable = isOverlayGranted && isNotificationGranted && isUsageAllowed

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            isNotificationGrantedFlow.value = isGranted
            if (!isGranted) {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    )

    val ext = OrbitTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(OrbitRadii.cardLarge),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.borderSubtle),
                    tonalElevation = if (ext.isDark) 0.dp else 2.dp,
                    shadowElevation = if (ext.isDark) 0.dp else 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MainTab.values().forEach { tab ->
                            val isSelected = selectedTab == tab

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(
                                            alpha = if (ext.isDark) 0.7f else 0.9f
                                        ) else Color.Transparent
                                    )
                                    .clickable { selectedTab = tab }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                    .testTag("main_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(id = tab.titleResId),
                                        tint = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = stringResource(id = tab.titleResId),
                                        color = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            letterSpacing = rtlSafeLetterSpacing(0.2.sp, layoutDirection)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                MainTab.ORBIT -> OrbitTabContent(
                    context = context,
                    accentColor = primary,
                    username = currentUsername,
                    isServiceRunning = isServiceRunning,
                    isServiceRunnable = isServiceRunnable,
                    orbitHeaderPictureVersion = orbitHeaderPictureVersion,
                    orbitHeaderPictureSizeDp = orbitHeaderPictureSizeDp,
                    orbitAvatarRingColorId = orbitAvatarRingColorId,
                    onRequestOverlay = onRequestOverlay,
                    onOpenStudioPhotoSection = {
                        openShortcutDirectly = false
                        openStudioPhotoSignal++
                        selectedTab = MainTab.STUDIO
                    },
                    onNavigateToStudio = { selectedTab = MainTab.STUDIO },
                    onNavigateToSettings = { selectedTab = MainTab.SETTINGS },
                    onToggleService = {
                        if (!Settings.canDrawOverlays(context)) {
                            onRequestOverlay()
                        } else {
                            if (isServiceRunning) {
                                ThemePreferences.setServiceUserEnabled(context, false)
                                val intent = Intent(context, FloatingLauncherService::class.java)
                                context.stopService(intent)
                            } else {
                                ThemePreferences.setServiceUserEnabled(context, true)
                                FloatingLauncherService.startIfPermitted(context, force = true)
                            }
                        }
                    }
                )
                MainTab.WIFI -> WifiUsageTabScreen(
                    context = context,
                    accentColor = primary
                )
                MainTab.STUDIO -> StudioTabContent(
                    context = context,
                    accentColor = primary,
                    activeTheme = activeTheme,
                    onThemeChanged = onThemeChanged,
                    isServiceRunning = isServiceRunning,
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            isNotificationGrantedFlow.value = true
                        }
                    },
                    isNotificationGranted = isNotificationGranted,
                    initialStudioMode = if (openShortcutDirectly || (isLiveTourActive && currentTourStep == TourStep.PIN_SYSTEM_SHORTCUTS)) 3 else 0,
                    orbitHeaderPictureVersion = orbitHeaderPictureVersion,
                    onOrbitHeaderPictureUpdated = { orbitHeaderPictureVersion++ },
                    orbitHeaderPictureSizeDp = orbitHeaderPictureSizeDp,
                    onOrbitHeaderPictureSizeChanged = { newSize ->
                        orbitHeaderPictureSizeDp = newSize
                        ThemePreferences.setOrbitHeaderPictureSizeDp(context, newSize)
                    },
                    orbitAvatarRingColorId = orbitAvatarRingColorId,
                    onOrbitAvatarRingColorChanged = { newColorId ->
                        orbitAvatarRingColorId = newColorId
                        ThemePreferences.setOrbitAvatarRingColorId(context, newColorId)
                    },
                    openPhotoSectionSignal = openStudioPhotoSignal
                )
                MainTab.TOOLS -> ToolsTabContent(
                    context = context,
                    accentColor = primary
                )
                MainTab.SETTINGS -> SettingsTabContent(
                    context = context,
                    accentColor = primary,
                    activeTheme = activeTheme,
                    onThemeChanged = onThemeChanged,
                    isServiceRunning = isServiceRunning,
                    appearanceMode = appearanceMode,
                    onAppearanceModeChanged = onAppearanceModeChanged,
                    currentUsername = currentUsername,
                    onUsernameChanged = { newUsername -> currentUsername = newUsername },
                    onNavigateToStudio = {
                        openShortcutDirectly = false
                        selectedTab = MainTab.STUDIO
                    },
                    currentLanguage = currentLanguage,
                    onLanguageChanged = onLanguageChanged,
                    isOverlayGranted = isOverlayGranted,
                    isUsageGranted = isUsageGranted,
                    isNotificationGranted = isNotificationGranted,
                    isUsageSkipped = isUsageSkipped,
                    onRequestOverlay = onRequestOverlay,
                    onRequestUsage = onRequestUsage,
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            isNotificationGrantedFlow.value = true
                        }
                    },
                    onSkipUsage = { skipped ->
                        ThemePreferences.setUsagePermissionSkipped(context, skipped)
                        isUsageSkipped = skipped
                    },
                    onRestartLiveTour = {
                        isLiveTourActive = true
                        handleTourStepChange(TourStep.ACTIVATE_ORBIT)
                    }
                )
            }

            if (isLiveTourActive) {
                LiveTourGuideOverlay(
                    currentStep = currentTourStep,
                    isServiceRunning = isServiceRunning,
                    onStepChange = { nextStep -> handleTourStepChange(nextStep) },
                    onDismissTour = { dismissLiveTour() }
                )
            }
        }
    }
}

enum class MainTab(val titleResId: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    ORBIT(R.string.tab_orbit, Icons.Default.Public),
    WIFI(R.string.tab_wifi, Icons.Default.Wifi),
    STUDIO(R.string.tab_studio, Icons.Default.Palette),
    TOOLS(R.string.tab_tools, Icons.Default.Code),
    SETTINGS(R.string.tab_setup, Icons.Default.Settings)
}

@Composable
fun OrbitTabContent(
    context: Context,
    accentColor: Color,
    username: String = ThemePreferences.getUsername(context).ifBlank { context.getString(R.string.default_user_fallback) },
    isServiceRunning: Boolean,
    isServiceRunnable: Boolean,
    orbitHeaderPictureVersion: Int = 0,
    orbitHeaderPictureSizeDp: Int = ThemePreferences.getOrbitHeaderPictureSizeDp(context),
    orbitAvatarRingColorId: String = ThemePreferences.getOrbitAvatarRingColorId(context),
    onRequestOverlay: () -> Unit,
    onToggleService: () -> Unit,
    onOpenStudioPhotoSection: () -> Unit = {},
    onNavigateToStudio: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    val bubbleSize by remember { mutableStateOf(ThemePreferences.getBubbleSize(context)) }
    val ext = OrbitTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val layoutDirection = LocalLayoutDirection.current
    val scrollState = rememberScrollState()
    val hasOverlayPermission = Settings.canDrawOverlays(context)
    val isFloatingActive = isServiceRunning && hasOverlayPermission
    val headerBitmap = remember(orbitHeaderPictureVersion) {
        ThemePreferences.loadOrbitHeaderBitmap(context)
    }
    val ringOption = ThemePreferences.orbitAvatarRingColors.firstOrNull { it.id == orbitAvatarRingColorId }
        ?: ThemePreferences.orbitAvatarRingColors.first()
    val ringColor = ringOption.colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Eyebrow + Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(id = R.string.launch_control_header),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = rtlSafeLetterSpacing(1.1.sp, layoutDirection)
                ),
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            OrbitStatusPill(
                text = if (isServiceRunning) stringResource(id = R.string.service_active) else stringResource(id = R.string.service_inactive),
                color = if (isServiceRunning) ext.statusSuccess else ext.statusDanger,
                isPulsing = isServiceRunning,
                onClick = {
                    if (!hasOverlayPermission) {
                        onRequestOverlay()
                    } else {
                        onToggleService()
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Greeting header: renders circular avatar with chosen ring & 3dp gap only when a photo is set
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (headerBitmap != null) {
                val pictureSizeDp = orbitHeaderPictureSizeDp.coerceIn(
                    ThemePreferences.MIN_ORBIT_HEADER_PICTURE_SIZE_DP,
                    ThemePreferences.MAX_ORBIT_HEADER_PICTURE_SIZE_DP
                )
                val ringStrokeWidth = 2.dp
                val ringGap = 3.dp
                Box(
                    modifier = Modifier
                        .size(pictureSizeDp.dp)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .border(
                            width = ringStrokeWidth,
                            color = ringColor,
                            shape = CircleShape
                        )
                        .padding(ringStrokeWidth + ringGap)
                        .clickable { onOpenStudioPhotoSection() }
                        .testTag("orbit_header_picture_window"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = headerBitmap.asImageBitmap(),
                        contentDescription = stringResource(id = R.string.orbit_header_picture_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Text(
                text = stringResource(id = R.string.hello_username, username),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        SystemPerformanceRamCard(
            context = context,
            accentColor = primary,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Controls 2-Column Equal-Height Cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card 1: Floating Bubble Service
            OrbitSectionCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                    .clickable {
                        if (!hasOverlayPermission) onRequestOverlay() else onToggleService()
                    },
                cornerRadius = OrbitRadii.cardMedium,
                borderColor = if (isFloatingActive) ext.statusSuccess.copy(alpha = 0.45f) else ext.borderSubtle,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isFloatingActive) ext.statusSuccess.copy(alpha = 0.16f)
                                else ext.cardElevated
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            tint = if (isFloatingActive) ext.statusSuccess else ext.telemetryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = isFloatingActive,
                        onCheckedChange = { _ ->
                            if (!hasOverlayPermission) onRequestOverlay() else onToggleService()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ext.statusSuccess,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = ext.cardElevated,
                            uncheckedBorderColor = ext.borderSubtle
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(id = R.string.floating_service),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (hasOverlayPermission) {
                        stringResource(id = R.string.tap_bubble_to_launch)
                    } else {
                        stringResource(id = R.string.needs_overlay_perm_short)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasOverlayPermission) MaterialTheme.colorScheme.onSurfaceVariant else ext.statusWarning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Card 2: Bubble Size
            OrbitSectionCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                    .clickable { onNavigateToStudio() },
                cornerRadius = OrbitRadii.cardMedium,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RadioButtonChecked,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OrbitMetricReadout(
                        value = "$bubbleSize",
                        unit = "dp",
                        valueColor = primary,
                        valueStyle = OrbitNumericStyles.heroTotal
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(id = R.string.bubble_size_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(id = R.string.bubble_size_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

private data class SystemMemoryMetrics(
    val availMemBytes: Long = 0L,
    val totalMemBytes: Long = 1L,
    val appHeapBytes: Long = 0L,
    val isLowMemory: Boolean = false
)

private fun readSystemMemoryMetrics(context: Context): SystemMemoryMetrics {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memoryInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memoryInfo)

    val runtime = Runtime.getRuntime()
    val javaHeap = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)

    val total = if (memoryInfo.totalMem > 0L) memoryInfo.totalMem else (4L * 1024L * 1024L * 1024L)
    val avail = memoryInfo.availMem.coerceIn(0L, total)

    return SystemMemoryMetrics(
        availMemBytes = avail,
        totalMemBytes = total,
        appHeapBytes = javaHeap,
        isLowMemory = memoryInfo.lowMemory || (avail.toDouble() / total <= 0.10)
    )
}

private fun performOrbitRamClean(context: Context): Float {
    val runtime = Runtime.getRuntime()
    val beforeHeap = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)

    // 1. Purge loaded app launcher cache & icon ImageBitmaps
    AppCache.clearMemoryCache()

    // 2. Clear Coil image memory cache if active
    try {
        val imageLoader = coil.Coil.imageLoader(context)
        imageLoader.memoryCache?.clear()
    } catch (_: Throwable) {}

    // 3. Clear browser retained webview caches & trim memory
    try {
        BrowserStateManager.getRetainedWebView()?.apply {
            clearCache(true)
            clearFormData()
            clearHistory()
        }
    } catch (_: Throwable) {}

    // 4. Force JVM garbage collection & finalization passes
    System.gc()
    runtime.runFinalization()
    System.gc()

    val afterHeap = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
    val freedBytes = (beforeHeap - afterHeap).coerceAtLeast(0L)
    return (freedBytes.toDouble() / (1024.0 * 1024.0)).toFloat()
}

@Composable
fun SystemPerformanceRamCard(
    context: Context,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var metrics by remember { mutableStateOf(readSystemMemoryMetrics(context)) }
    var selectedMonitorMode by remember { mutableStateOf(WifiMonitorPreferences.getSelectedMode(context)) }
    var showWifiSettingsDialog by remember { mutableStateOf(false) }
    var wifiConfigVersion by remember { mutableIntStateOf(0) }

    if (showWifiSettingsDialog) {
        WifiMonitorSettingsDialog(
            context = context,
            onDismiss = { showWifiSettingsDialog = false },
            onConfigChanged = { wifiConfigVersion++ }
        )
    }

    LaunchedEffect(Unit) {
        while (coroutineContext.isActive) {
            metrics = readSystemMemoryMetrics(context)
            delay(2000)
        }
    }

    val ext = OrbitTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val layoutDirection = LocalLayoutDirection.current

    val totalMem = metrics.totalMemBytes.coerceAtLeast(1L)
    val availMem = metrics.availMemBytes.coerceIn(0L, totalMem)
    val usedMem = (totalMem - availMem).coerceAtLeast(0L)
    val usedPercent = (usedMem.toDouble() / totalMem).toFloat().coerceIn(0.01f, 1f)

    val availGb = (availMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    val totalGb = (totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    val heapMb = (metrics.appHeapBytes.toDouble() / (1024.0 * 1024.0)).toFloat()

    val isOptimal = !metrics.isLowMemory && ((availMem.toDouble() / totalMem) > 0.12)
    val statusText = if (isOptimal) {
        stringResource(id = R.string.status_optimal_performance)
    } else {
        stringResource(id = R.string.status_high_usage_warning)
    }
    val statusColor = if (isOptimal) ext.statusSuccess else ext.statusDanger

    var isCleaning by remember { mutableStateOf(false) }
    var cleanResultMsg by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val performClean: () -> Unit = {
        if (!isCleaning) {
            coroutineScope.launch {
                isCleaning = true
                val freed = performOrbitRamClean(context)
                delay(600)
                metrics = readSystemMemoryMetrics(context)
                val afterMb = (metrics.appHeapBytes.toDouble() / (1024.0 * 1024.0)).toFloat()
                isCleaning = false

                val msg = if (freed > 0.5f) {
                    context.getString(R.string.msg_ram_cleaned, freed)
                } else {
                    context.getString(R.string.msg_ram_already_optimal, afterMb)
                }
                cleanResultMsg = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                delay(3500)
                if (cleanResultMsg == msg) {
                    cleanResultMsg = null
                }
            }
        }
    }

    val animatedPercent by animateFloatAsState(
        targetValue = usedPercent,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "RamPercentAnim"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "RamTelemetryPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val waveScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutLinearInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveScale"
    )
    val waveAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutLinearInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveAlpha"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OrbitRadii.cardLarge),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 2.dp),
        border = BorderStroke(1.dp, ext.borderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Clean 2.5dp Accent Cap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                primary,
                                if (selectedMonitorMode == WifiMonitorPreferences.MODE_RAM) statusColor else ext.telemetryCyan
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header Row: Telemetry Title + RAM / Wi-Fi Mode Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ext.telemetryCyan.copy(alpha = pulseAlpha))
                            )
                            Text(
                                text = if (selectedMonitorMode == WifiMonitorPreferences.MODE_RAM) {
                                    stringResource(id = R.string.telemetry_live_hardware)
                                } else {
                                    stringResource(id = R.string.telemetry_live_network)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = rtlSafeLetterSpacing(0.6.sp, layoutDirection)
                                ),
                                color = ext.telemetryCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (selectedMonitorMode == WifiMonitorPreferences.MODE_RAM) {
                                stringResource(id = R.string.ram_monitor_title)
                            } else {
                                stringResource(id = R.string.wifi_monitor_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Mode Switcher Pill (RAM / Wi-Fi)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.cardElevated,
                        border = BorderStroke(1.dp, ext.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val isRam = selectedMonitorMode == WifiMonitorPreferences.MODE_RAM
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isRam) primary else Color.Transparent)
                                    .clickable {
                                        selectedMonitorMode = WifiMonitorPreferences.MODE_RAM
                                        WifiMonitorPreferences.setSelectedMode(context, WifiMonitorPreferences.MODE_RAM)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Memory,
                                        contentDescription = null,
                                        tint = if (isRam) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = stringResource(id = R.string.mode_ram),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRam) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (!isRam) ext.telemetryCyan else Color.Transparent)
                                    .clickable {
                                        selectedMonitorMode = WifiMonitorPreferences.MODE_WIFI
                                        WifiMonitorPreferences.setSelectedMode(context, WifiMonitorPreferences.MODE_WIFI)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Wifi,
                                        contentDescription = null,
                                        tint = if (!isRam) (if (ext.isDark) Color(0xFF041E24) else Color.White) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = stringResource(id = R.string.mode_wifi),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!isRam) (if (ext.isDark) Color(0xFF041E24) else Color.White) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (selectedMonitorMode == WifiMonitorPreferences.MODE_RAM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.system_memory_usage),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OrbitStatusPill(
                            text = if (isOptimal) stringResource(id = R.string.status_optimal) else stringResource(id = R.string.status_high_usage),
                            color = statusColor,
                            isPulsing = true
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Balanced 2-Column HUD Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                            .background(ext.cardElevated)
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Circular Arc Gauge
                        Box(
                            modifier = Modifier.size(104.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val trackAlphaColor = ext.borderSubtle
                            val tipDotColor = MaterialTheme.colorScheme.onSurface
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 9.dp.toPx()
                                val padding = strokeWidth / 2f + 4.dp.toPx()
                                val arcRadius = (size.minDimension - padding * 2f) / 2f
                                val arcCenter = Offset(size.width / 2f, size.height / 2f)

                                val totalTicks = 18
                                val startAngleDeg = 135f
                                val sweepAngleDeg = 270f
                                val activeSweepAngle = sweepAngleDeg * animatedPercent

                                for (i in 0..totalTicks) {
                                    val tickAngleDeg = startAngleDeg + (sweepAngleDeg * (i.toFloat() / totalTicks))
                                    val tickAngleRad = Math.toRadians(tickAngleDeg.toDouble())
                                    val isTickActive = (tickAngleDeg - startAngleDeg) <= activeSweepAngle

                                    val outerR = arcRadius + 5.dp.toPx()
                                    val innerR = arcRadius + 2.dp.toPx()

                                    drawLine(
                                        color = if (isTickActive) primary.copy(alpha = 0.85f) else trackAlphaColor,
                                        start = Offset(
                                            arcCenter.x + innerR * Math.cos(tickAngleRad).toFloat(),
                                            arcCenter.y + innerR * Math.sin(tickAngleRad).toFloat()
                                        ),
                                        end = Offset(
                                            arcCenter.x + outerR * Math.cos(tickAngleRad).toFloat(),
                                            arcCenter.y + outerR * Math.sin(tickAngleRad).toFloat()
                                        ),
                                        strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }

                                drawArc(
                                    color = trackAlphaColor.copy(alpha = 0.65f),
                                    startAngle = startAngleDeg,
                                    sweepAngle = sweepAngleDeg,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )

                                val arcGradient = Brush.sweepGradient(
                                    0.0f to ext.telemetryCyan,
                                    0.5f to primary,
                                    0.85f to statusColor,
                                    1.0f to ext.telemetryCyan
                                )
                                drawArc(
                                    brush = arcGradient,
                                    startAngle = startAngleDeg,
                                    sweepAngle = activeSweepAngle,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )

                                if (activeSweepAngle > 5f) {
                                    val tipAngleRad = Math.toRadians((startAngleDeg + activeSweepAngle).toDouble())
                                    val tipX = arcCenter.x + arcRadius * Math.cos(tipAngleRad).toFloat()
                                    val tipY = arcCenter.y + arcRadius * Math.sin(tipAngleRad).toFloat()
                                    drawCircle(
                                        color = primary.copy(alpha = 0.45f),
                                        radius = 6.dp.toPx(),
                                        center = Offset(tipX, tipY)
                                    )
                                    drawCircle(
                                        color = tipDotColor,
                                        radius = 3.dp.toPx(),
                                        center = Offset(tipX, tipY)
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "${(animatedPercent * 100).toInt()}%",
                                    style = OrbitNumericStyles.heroTotal.copy(
                                        textDirection = TextDirection.Ltr
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(id = R.string.ram_load_label),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = rtlSafeLetterSpacing(0.6.sp, layoutDirection)
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        // Right Readout + 14-Segment Bar
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(id = R.string.ram_usage_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${"%.1f".format(availGb)} GB ${stringResource(id = R.string.unit_free)}",
                                    style = OrbitNumericStyles.metricCompact,
                                    color = ext.statusSuccess,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val usedGb = (usedMem.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "%.1f".format(usedGb),
                                        style = OrbitNumericStyles.heroTotal,
                                        color = primary
                                    )
                                    Text(
                                        text = stringResource(id = R.string.gb_used_label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = primary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                    Text(
                                        text = stringResource(id = R.string.unit_gb_fmt, totalGb),
                                        style = OrbitNumericStyles.metricCompact,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 14-Segment Load Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val segmentCount = 14
                                for (idx in 0 until segmentCount) {
                                    val segFrac = (idx + 1).toFloat() / segmentCount
                                    val isLit = segFrac <= (animatedPercent + 0.04f)
                                    val segColor = when {
                                        segFrac > 0.8f -> ext.statusDanger
                                        segFrac > 0.5f -> primary
                                        else -> ext.telemetryCyan
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (isLit) segColor else ext.borderSubtle.copy(alpha = 0.7f)
                                            )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Memory,
                                    contentDescription = null,
                                    tint = ext.telemetryBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(id = R.string.active_engine_buffering),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                                    ),
                                    color = ext.telemetryBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 3 Metric Pods (Available, Total, clickable Orbit Heap)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RamMetricPod(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.CheckCircle,
                            label = stringResource(id = R.string.ram_available_title),
                            valueText = stringResource(id = R.string.ram_available_fmt, availGb),
                            accentColor = ext.statusSuccess
                        )
                        RamMetricPod(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.Storage,
                            label = stringResource(id = R.string.ram_total_title),
                            valueText = stringResource(id = R.string.ram_total_fmt, totalGb),
                            accentColor = ext.telemetryBlue
                        )
                        RamMetricPod(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { performClean() },
                            icon = Icons.Default.Layers,
                            label = stringResource(id = R.string.app_heap_title),
                            valueText = stringResource(id = R.string.app_heap_fmt, heapMb),
                            accentColor = primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Clean Orbit RAM Primary Action Button
                    Button(
                        onClick = { performClean() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("clean_ram_button"),
                        enabled = !isCleaning,
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            disabledContainerColor = ext.cardElevated,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isCleaning) ext.telemetryCyan else primary.copy(alpha = 0.45f)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (isCleaning) {
                            val rotation by rememberInfiniteTransition(label = "cleanSpin").animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(800, easing = LinearEasing)
                                ),
                                label = "cleanSpinAngle"
                            )
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(16.dp)
                                    .rotate(rotation),
                                tint = ext.telemetryCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.btn_cleaning),
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.telemetryCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = stringResource(id = R.string.btn_clean_ram),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.btn_clean_ram),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(OrbitRadii.badge),
                                color = primary.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.orbit_heap_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                                    ),
                                    color = primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = cleanResultMsg != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        cleanResultMsg?.let { msg ->
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(OrbitRadii.control),
                                    color = ext.statusSuccess.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, ext.statusSuccess.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = ext.statusSuccess,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.statusSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Overlay Service Impact Footer
                    Surface(
                        shape = RoundedCornerShape(OrbitRadii.control),
                        color = ext.cardElevated,
                        border = BorderStroke(1.dp, ext.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp * waveScale)
                                            .clip(CircleShape)
                                            .border(1.dp, statusColor.copy(alpha = waveAlpha), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                }
                                Text(
                                    text = stringResource(id = R.string.overlay_impact_title),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    WifiMonitorCockpitContent(
                        context = context,
                        accentColor = primary,
                        onOpenSettings = { showWifiSettingsDialog = true },
                        configVersion = wifiConfigVersion
                    )
                }
            }
        }
    }
}

@Composable
private fun RamMetricPod(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = OrbitTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ext.cardElevated,
        border = BorderStroke(1.dp, ext.borderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 0.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = valueText,
                    style = OrbitNumericStyles.metricReadout.copy(
                        textDirection = TextDirection.Ltr
                    ),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RealTimeStatsCard(context: Context, accentColor: Color) {
    var topApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    val primary = MaterialTheme.colorScheme.primary

    LaunchedEffect(Unit) {
        val apps = AppCache.getApps(context)
        topApps = apps.sortedByDescending { it.usageTimeMs }.take(5)
    }

    OrbitSectionCard(
        cornerRadius = OrbitRadii.cardMedium,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.recent_usage_title),
                style = MaterialTheme.typography.titleMedium,
                color = primary
            )
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(id = R.string.recent_usage_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (topApps.isEmpty()) {
            Text(
                text = stringResource(id = R.string.no_recent_activity),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        } else {
            topApps.forEach { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(OrbitRadii.badge),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        val timeMinutes = app.usageTimeMs / (1000 * 60)
                        Text(
                            text = if (timeMinutes > 0) {
                                stringResource(id = R.string.minutes_used_short_fmt, timeMinutes)
                            } else {
                                stringResource(id = R.string.recently_active)
                            },
                            style = OrbitNumericStyles.metricCompact,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CircularCropDialog(
    imageUri: Uri,
    context: Context,
    accentColor: Color,
    onDismiss: () -> Unit,
    onCropped: (Bitmap) -> Unit,
    isCircular: Boolean = true,
    dialogTitle: String? = null,
    outputSize: Int = 256
) {
    val sourceBitmap = remember(imageUri) {
        try {
            val loaded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, imageUri)) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, imageUri)
            }
            if (loaded != null && loaded.config == Bitmap.Config.HARDWARE) {
                loaded.copy(Bitmap.Config.ARGB_8888, true)
            } else {
                loaded
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    var scale by remember(imageUri) { mutableFloatStateOf(1f) }
    var imageOffset by remember(imageUri) { mutableStateOf(Offset.Zero) }
    var cropCenterOffset by remember(imageUri) { mutableStateOf(Offset.Zero) }

    val primary = MaterialTheme.colorScheme.primary
    val outerGlow = OrbitTheme.colors.telemetryCyan
    val cropCanvasBg = SlateDarkBackground
    val cropMaskColor = Color(0xEE06080C)
    val resolvedTitle = dialogTitle ?: stringResource(id = R.string.crop_floating_bubble)
    val density = LocalDensity.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cropCanvasBg)
        ) {
            if (sourceBitmap != null) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val containerWidth = constraints.maxWidth.toFloat()
                    val containerHeight = constraints.maxHeight.toFloat()
                    val minSide = min(containerWidth, containerHeight)

                    val srcW = sourceBitmap.width.toFloat()
                    val srcH = sourceBitmap.height.toFloat()
                    // Fit the full photo inside the workspace so the user can move the circle cropper to any area
                    val baseFitScale = min(
                        (containerWidth * 0.92f) / srcW,
                        (containerHeight * 0.64f) / srcH
                    )

                    val minDesiredRadius = (minSide * 0.11f).coerceAtLeast(32f)
                    val maxDesiredRadius = (minSide * 0.44f).coerceAtLeast(minDesiredRadius + 2f)
                    var desiredCropRadius by remember(imageUri, minSide) {
                        mutableFloatStateOf((minSide * 0.28f).coerceIn(minDesiredRadius, maxDesiredRadius))
                    }

                    val curDrawW = srcW * baseFitScale * scale
                    val curDrawH = srcH * baseFitScale * scale
                    val maxImageBoundRadius = (min(curDrawW, curDrawH) / 2f).coerceAtLeast(16f)
                    val effectiveCropRadius = desiredCropRadius.coerceIn(
                        minDesiredRadius.coerceAtMost(maxImageBoundRadius),
                        min(maxDesiredRadius, maxImageBoundRadius)
                    )

                    fun clampImageOffset(desired: Offset, curScale: Float): Offset {
                        val w = srcW * baseFitScale * curScale
                        val h = srcH * baseFitScale * curScale
                        val maxPanX = ((w - containerWidth * 0.72f) / 2f).coerceAtLeast(0f)
                        val maxPanY = ((h - containerHeight * 0.50f) / 2f).coerceAtLeast(0f)
                        return Offset(
                            x = desired.x.coerceIn(-maxPanX, maxPanX),
                            y = desired.y.coerceIn(-maxPanY, maxPanY)
                        )
                    }

                    fun clampCropOffset(desired: Offset, imgOff: Offset, curScale: Float, cropR: Float): Offset {
                        val w = srcW * baseFitScale * curScale
                        val h = srcH * baseFitScale * curScale
                        val minX = (imgOff.x - w / 2f) + cropR
                        val maxX = (imgOff.x + w / 2f) - cropR
                        val minY = (imgOff.y - h / 2f) + cropR
                        val maxY = (imgOff.y + h / 2f) - cropR
                        return Offset(
                            x = if (minX <= maxX) desired.x.coerceIn(minX, maxX) else imgOff.x,
                            y = if (minY <= maxY) desired.y.coerceIn(minY, maxY) else imgOff.y
                        )
                    }

                    val currentScaleState by rememberUpdatedState(scale)
                    val currentImageOffsetState by rememberUpdatedState(imageOffset)
                    val currentCropOffsetState by rememberUpdatedState(cropCenterOffset)
                    val currentEffectiveRadiusState by rememberUpdatedState(effectiveCropRadius)
                    val currentDesiredRadiusState by rememberUpdatedState(desiredCropRadius)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(sourceBitmap, containerWidth, containerHeight) {
                                val touchMarginPx = with(density) { 28.dp.toPx() }
                                awaitEachGesture {
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    val cX = containerWidth / 2f
                                    val cY = containerHeight / 2f
                                    val cropCenter = Offset(
                                        x = cX + currentCropOffsetState.x,
                                        y = cY + currentCropOffsetState.y
                                    )
                                    val distance = hypot(
                                        firstDown.position.x - cropCenter.x,
                                        firstDown.position.y - cropCenter.y
                                    )
                                    val startedInsideCropper = distance <= (currentEffectiveRadiusState + touchMarginPx)
                                    var multiTouchActive = false

                                    do {
                                        val event = awaitPointerEvent()
                                        val pressedCount = event.changes.count { it.pressed }
                                        if (pressedCount == 0) break

                                        if (pressedCount >= 2) {
                                            multiTouchActive = true
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val nextScale = (currentScaleState * zoom).coerceIn(1f, 5f)
                                            val nextImgOff = clampImageOffset(currentImageOffsetState + pan, nextScale)
                                            val w = srcW * baseFitScale * nextScale
                                            val h = srcH * baseFitScale * nextScale
                                            val maxImgR = (min(w, h) / 2f).coerceAtLeast(16f)
                                            val nextCropR = currentDesiredRadiusState.coerceIn(
                                                minDesiredRadius.coerceAtMost(maxImgR),
                                                min(maxDesiredRadius, maxImgR)
                                            )
                                            scale = nextScale
                                            imageOffset = nextImgOff
                                            cropCenterOffset = clampCropOffset(
                                                currentCropOffsetState,
                                                nextImgOff,
                                                nextScale,
                                                nextCropR
                                            )
                                            event.changes.forEach { it.consume() }
                                        } else if (!multiTouchActive) {
                                            val change = event.changes.firstOrNull { it.pressed } ?: break
                                            val delta = change.positionChange()
                                            if (delta != Offset.Zero) {
                                                if (startedInsideCropper) {
                                                    cropCenterOffset = clampCropOffset(
                                                        desired = currentCropOffsetState + delta,
                                                        imgOff = currentImageOffsetState,
                                                        curScale = currentScaleState,
                                                        cropR = currentEffectiveRadiusState
                                                    )
                                                } else {
                                                    val nextImgOff = clampImageOffset(
                                                        currentImageOffsetState + delta,
                                                        currentScaleState
                                                    )
                                                    imageOffset = nextImgOff
                                                    cropCenterOffset = clampCropOffset(
                                                        desired = currentCropOffsetState,
                                                        imgOff = nextImgOff,
                                                        curScale = currentScaleState,
                                                        cropR = currentEffectiveRadiusState
                                                    )
                                                }
                                                change.consume()
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cX = size.width / 2f
                            val cY = size.height / 2f

                            val displayScale = baseFitScale * scale
                            val drawW = srcW * displayScale
                            val drawH = srcH * displayScale

                            val left = (cX + imageOffset.x) - (drawW / 2f)
                            val top = (cY + imageOffset.y) - (drawH / 2f)

                            // 1. Draw full source bitmap at current zoom/pan
                            drawImage(
                                image = sourceBitmap.asImageBitmap(),
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                                filterQuality = FilterQuality.High
                            )

                            val cropCenterX = cX + cropCenterOffset.x
                            val cropCenterY = cY + cropCenterOffset.y
                            val cropCenter = Offset(cropCenterX, cropCenterY)

                            if (isCircular) {
                                val overlayPath = Path().apply {
                                    fillType = PathFillType.EvenOdd
                                    addRect(Rect(0f, 0f, size.width, size.height))
                                    addOval(
                                        Rect(
                                            cropCenterX - effectiveCropRadius,
                                            cropCenterY - effectiveCropRadius,
                                            cropCenterX + effectiveCropRadius,
                                            cropCenterY + effectiveCropRadius
                                        )
                                    )
                                }
                                drawPath(overlayPath, color = cropMaskColor)

                                drawCircle(
                                    color = outerGlow.copy(alpha = 0.35f),
                                    radius = effectiveCropRadius + 4.dp.toPx(),
                                    center = cropCenter,
                                    style = Stroke(width = 6.dp.toPx())
                                )

                                drawCircle(
                                    color = primary,
                                    radius = effectiveCropRadius,
                                    center = cropCenter,
                                    style = Stroke(width = 3.dp.toPx())
                                )

                                // Cardinal grab handles & subtle center crosshair showing the circle itself can be moved
                                val tickLen = 8.dp.toPx()
                                val handleColor = SlateDarkInkPrimary.copy(alpha = 0.85f)
                                drawLine(
                                    color = handleColor,
                                    start = Offset(cropCenterX - tickLen, cropCenterY),
                                    end = Offset(cropCenterX + tickLen, cropCenterY),
                                    strokeWidth = 1.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = handleColor,
                                    start = Offset(cropCenterX, cropCenterY - tickLen),
                                    end = Offset(cropCenterX, cropCenterY + tickLen),
                                    strokeWidth = 1.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            } else {
                                val cornerPx = 28.dp.toPx()
                                val frameRect = Rect(
                                    cropCenterX - effectiveCropRadius,
                                    cropCenterY - effectiveCropRadius,
                                    cropCenterX + effectiveCropRadius,
                                    cropCenterY + effectiveCropRadius
                                )
                                val overlayPath = Path().apply {
                                    fillType = PathFillType.EvenOdd
                                    addRect(Rect(0f, 0f, size.width, size.height))
                                    addRoundRect(
                                        androidx.compose.ui.geometry.RoundRect(
                                            rect = frameRect,
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerPx, cornerPx)
                                        )
                                    )
                                }
                                drawPath(overlayPath, color = cropMaskColor)

                                drawRoundRect(
                                    color = outerGlow.copy(alpha = 0.35f),
                                    topLeft = Offset(frameRect.left - 4.dp.toPx(), frameRect.top - 4.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(frameRect.width + 8.dp.toPx(), frameRect.height + 8.dp.toPx()),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerPx + 4.dp.toPx(), cornerPx + 4.dp.toPx()),
                                    style = Stroke(width = 6.dp.toPx())
                                )

                                drawRoundRect(
                                    color = primary,
                                    topLeft = Offset(frameRect.left, frameRect.top),
                                    size = androidx.compose.ui.geometry.Size(frameRect.width, frameRect.height),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerPx, cornerPx),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }
                        }
                    }

                    // Top Bar Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(id = R.string.cancel),
                                tint = SlateDarkInkPrimary
                            )
                        }
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateDarkInkPrimary
                        )
                        IconButton(
                            onClick = {
                                val cropped = performCircularCrop(
                                    source = sourceBitmap,
                                    baseDisplayScale = baseFitScale,
                                    userScale = scale,
                                    imageOffset = imageOffset,
                                    cropCenterOffset = cropCenterOffset,
                                    cropRadiusOnScreen = effectiveCropRadius,
                                    containerWidth = containerWidth,
                                    containerHeight = containerHeight,
                                    isCircular = isCircular,
                                    outputSize = outputSize
                                )
                                onCropped(cropped)
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(id = R.string.save_changes),
                                tint = primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Bottom Controls: Crop Circle Size Slider + Hint
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 20.dp, start = 20.dp, end = 20.dp),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        color = SlateDarkSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val sliderMax = min(maxDesiredRadius, maxImageBoundRadius).coerceAtLeast(minDesiredRadius + 1f)
                            val sliderMin = minDesiredRadius.coerceAtMost(sliderMax - 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.crop_circle_size_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateDarkInkPrimary
                                )
                                Slider(
                                    value = effectiveCropRadius.coerceIn(sliderMin, sliderMax),
                                    onValueChange = { newRadius ->
                                        desiredCropRadius = newRadius
                                        cropCenterOffset = clampCropOffset(
                                            desired = cropCenterOffset,
                                            imgOff = imageOffset,
                                            curScale = scale,
                                            cropR = newRadius.coerceAtMost(maxImageBoundRadius)
                                        )
                                    },
                                    valueRange = sliderMin..sliderMax,
                                    colors = SliderDefaults.colors(
                                        thumbColor = primary,
                                        activeTrackColor = primary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = if (isCircular) stringResource(id = R.string.crop_guide_hint) else stringResource(id = R.string.crop_guide_hint_square),
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateDarkInkPrimary.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = primary)
                }
            }
        }
    }
}

private fun performCircularCrop(
    source: Bitmap,
    baseDisplayScale: Float,
    userScale: Float,
    imageOffset: Offset,
    cropCenterOffset: Offset,
    cropRadiusOnScreen: Float,
    containerWidth: Float,
    containerHeight: Float,
    isCircular: Boolean = true,
    outputSize: Int = 256
): Bitmap {
    val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
        source.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        source
    }

    val outputRadius = outputSize / 2f
    val output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(output)

    val srcW = safeSource.width.toFloat()
    val srcH = safeSource.height.toFloat()

    val totalDisplayScale = baseDisplayScale * userScale
    val drawW = srcW * totalDisplayScale
    val drawH = srcH * totalDisplayScale

    val cX = containerWidth / 2f
    val cY = containerHeight / 2f

    val imgLeftOnScreen = (cX + imageOffset.x) - (drawW / 2f)
    val imgTopOnScreen = (cY + imageOffset.y) - (drawH / 2f)

    val cropLeftOnScreen = (cX + cropCenterOffset.x) - cropRadiusOnScreen
    val cropTopOnScreen = (cY + cropCenterOffset.y) - cropRadiusOnScreen

    val cropDiameterOnScreen = (cropRadiusOnScreen * 2f).coerceAtLeast(1f)
    val screenToOutputRatio = outputSize / cropDiameterOnScreen

    val drawX = (imgLeftOnScreen - cropLeftOnScreen) * screenToOutputRatio
    val drawY = (imgTopOnScreen - cropTopOnScreen) * screenToOutputRatio

    val matrix = Matrix()
    matrix.postScale(totalDisplayScale * screenToOutputRatio, totalDisplayScale * screenToOutputRatio)
    matrix.postTranslate(drawX, drawY)

    if (isCircular) {
        val saveCount = canvas.saveLayer(0f, 0f, outputSize.toFloat(), outputSize.toFloat(), null)
        val maskPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
        }
        canvas.drawCircle(outputRadius, outputRadius, outputRadius, maskPaint)
        val bitmapPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(safeSource, matrix, bitmapPaint)
        canvas.restoreToCount(saveCount)
    } else {
        val bitmapPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(safeSource, matrix, bitmapPaint)
    }

    return output
}

data class DrawnPath(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float,
    val isEraser: Boolean = false
)

@Composable
fun CreativeDrawingCanvasSection(
    context: Context,
    repository: OrbitRepository,
    accentColor: Color,
    isServiceRunning: Boolean,
    onDrawingSaved: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    var paths by remember { mutableStateOf(listOf<DrawnPath>()) }
    var currentPoints by remember { mutableStateOf(listOf<Offset>()) }
    var currentColor by remember { mutableStateOf(Color(0xFF22D3EE)) }
    var brushSize by remember { mutableStateOf(10f) }
    var isEraserMode by remember { mutableStateOf(false) }

    var canvasSizePx by remember { mutableStateOf(0f) }

    val canvasWellColor = SlateDarkBackground
    val presetColors = listOf(
        Color(0xFF22D3EE), // Cyan
        Color(0xFFFF3B8D), // Pink
        Color(0xFF10E882), // Green
        Color(0xFFD946EF), // Purple
        Color(0xFFFACC15), // Yellow
        Color(0xFFFF6B35), // Orange
        Color(0xFFFFFFFF), // White
        Color(0xFF0B0E14)  // Slate Black
    )

    fun renderDrawnBitmap(): Bitmap {
        val outputSize = 256
        val boxPx = if (canvasSizePx > 0f) canvasSizePx else 600f
        val centerX = boxPx / 2f
        val centerY = boxPx / 2f
        val radiusPx = boxPx / 2f
        val cropLeft = centerX - radiusPx
        val cropTop = centerY - radiusPx
        val cropDiameter = radiusPx * 2f
        val scale = outputSize / cropDiameter

        val tempDrawing = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val tempCanvas = android.graphics.Canvas(tempDrawing)
        val linePaint = android.graphics.Paint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }

        paths.forEach { pathItem ->
            linePaint.strokeWidth = pathItem.strokeWidth * scale
            if (pathItem.isEraser) {
                linePaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                linePaint.color = android.graphics.Color.TRANSPARENT
            } else {
                linePaint.xfermode = null
                linePaint.color = pathItem.color.toArgb()
            }

            if (pathItem.points.size > 1) {
                for (i in 0 until pathItem.points.size - 1) {
                    val p1 = pathItem.points[i]
                    val p2 = pathItem.points[i + 1]
                    val x1 = (p1.x - cropLeft) * scale
                    val y1 = (p1.y - cropTop) * scale
                    val x2 = (p2.x - cropLeft) * scale
                    val y2 = (p2.y - cropTop) * scale

                    tempCanvas.drawLine(x1, y1, x2, y2, linePaint)
                }
            }
        }

        val finalBitmap = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val finalCanvas = android.graphics.Canvas(finalBitmap)
        val maskPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.BLACK
        }
        finalCanvas.drawCircle(outputSize / 2f, outputSize / 2f, outputSize / 2f, maskPaint)

        val cropPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        finalCanvas.drawBitmap(tempDrawing, 0f, 0f, cropPaint)
        return finalBitmap
    }

    OrbitSectionCard(
        cornerRadius = OrbitRadii.cardLarge,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Brush,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.canvas_painter_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { if (paths.isNotEmpty()) paths = paths.dropLast(1) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ext.cardElevated)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Undo,
                            contentDescription = stringResource(id = R.string.undo),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { paths = emptyList() },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ext.statusDanger.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = R.string.clear),
                            tint = ext.statusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Circular Drawing Canvas Box
            BoxWithConstraints(
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(canvasWellColor)
                    .border(2.dp, primary.copy(alpha = 0.65f), CircleShape)
                    .pointerInput(isEraserMode, currentColor, brushSize) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentPoints = listOf(offset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPoints = currentPoints + change.position
                            },
                            onDragEnd = {
                                if (currentPoints.isNotEmpty()) {
                                    paths = paths + DrawnPath(
                                        points = currentPoints,
                                        color = if (isEraserMode) canvasWellColor else currentColor,
                                        strokeWidth = brushSize,
                                        isEraser = isEraserMode
                                    )
                                    currentPoints = emptyList()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val wPx = with(density) { constraints.maxWidth.toFloat() }
                SideEffect {
                    canvasSizePx = wPx
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw saved paths
                    paths.forEach { pathItem ->
                        if (pathItem.points.size > 1) {
                            for (i in 0 until pathItem.points.size - 1) {
                                drawLine(
                                    color = pathItem.color,
                                    start = pathItem.points[i],
                                    end = pathItem.points[i + 1],
                                    strokeWidth = pathItem.strokeWidth,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Draw active path
                    if (currentPoints.size > 1) {
                        for (i in 0 until currentPoints.size - 1) {
                            drawLine(
                                color = if (isEraserMode) canvasWellColor else currentColor,
                                start = currentPoints[i],
                                end = currentPoints[i + 1],
                                strokeWidth = brushSize,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Brush Size & Eraser Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isEraserMode = !isEraserMode },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isEraserMode) primary else ext.cardElevated)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = stringResource(id = R.string.eraser_size_label),
                        tint = if (isEraserMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                id = if (isEraserMode) R.string.eraser_size_label else R.string.brush_thickness_label
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(id = R.string.px_unit_fmt, brushSize.toInt()),
                            style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                            color = primary
                        )
                    }
                    Slider(
                        value = brushSize,
                        onValueChange = { brushSize = it },
                        valueRange = 2f..36f,
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                            inactiveTrackColor = ext.cardElevated
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Palette Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                presetColors.forEach { color ->
                    val isSelected = !isEraserMode && currentColor == color
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) primary else ext.borderSubtle,
                                shape = CircleShape
                            )
                            .clickable {
                                currentColor = color
                                isEraserMode = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(if (color == Color.White) Color.Black else Color.White, CircleShape)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions: Save to Collection & Apply Drawing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Save to Collection
                OutlinedButton(
                    onClick = {
                        try {
                            val finalBitmap = renderDrawnBitmap()
                            val artworksDir = File(context.filesDir, "artworks").apply { if (!exists()) mkdirs() }
                            val timestamp = System.currentTimeMillis()
                            val artworkFile = File(artworksDir, "canvas_$timestamp.png")
                            FileOutputStream(artworkFile).use { out ->
                                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            coroutineScope.launch(Dispatchers.IO) {
                                repository.insertArtwork(
                                    ArtworkEntry(
                                        title = context.getString(R.string.canvas_art_title_fmt, timestamp % 10000),
                                        filePath = artworkFile.absolutePath,
                                        type = "CANVAS"
                                    )
                                )
                            }
                            Toast.makeText(context, context.getString(R.string.saved_to_collection), Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            e.printStackTrace()
                            Toast.makeText(context, context.getString(R.string.failed_to_render_drawing), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Collections,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.save_to_collection),
                        style = MaterialTheme.typography.labelLarge,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Apply Drawing to Bubble
                Button(
                    onClick = {
                        try {
                            val finalBitmap = renderDrawnBitmap()

                            val file = File(context.filesDir, "custom_bubble_icon.png")
                            FileOutputStream(file).use { out ->
                                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }

                            val artworksDir = File(context.filesDir, "artworks").apply { if (!exists()) mkdirs() }
                            val timestamp = System.currentTimeMillis()
                            val artworkFile = File(artworksDir, "canvas_$timestamp.png")
                            FileOutputStream(artworkFile).use { out ->
                                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            coroutineScope.launch(Dispatchers.IO) {
                                repository.insertArtwork(
                                    ArtworkEntry(
                                        title = context.getString(R.string.canvas_art_title_fmt, timestamp % 10000),
                                        filePath = artworkFile.absolutePath,
                                        type = "CANVAS"
                                    )
                                )
                            }

                            ThemePreferences.setBubbleSymbol(context, "custom")
                            Toast.makeText(context, context.getString(R.string.drawing_saved_to_bubble), Toast.LENGTH_SHORT).show()
                            onDrawingSaved()

                            if (isServiceRunning) {
                                val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                                    action = FloatingLauncherService.ACTION_UPDATE_THEME
                                }
                                context.startService(serviceIntent)
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            Toast.makeText(context, context.getString(R.string.failed_to_render_drawing), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Brush,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.apply_drawing),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StudioTabContent(
    context: Context,
    accentColor: Color,
    activeTheme: NeonTheme,
    onThemeChanged: (NeonTheme) -> Unit,
    isServiceRunning: Boolean,
    onRequestNotification: () -> Unit = {},
    isNotificationGranted: Boolean = true,
    initialStudioMode: Int = 0,
    orbitHeaderPictureVersion: Int = 0,
    onOrbitHeaderPictureUpdated: () -> Unit = {},
    orbitHeaderPictureSizeDp: Int = ThemePreferences.getOrbitHeaderPictureSizeDp(context),
    onOrbitHeaderPictureSizeChanged: (Int) -> Unit = {},
    orbitAvatarRingColorId: String = ThemePreferences.getOrbitAvatarRingColorId(context),
    onOrbitAvatarRingColorChanged: (String) -> Unit = {},
    openPhotoSectionSignal: Int = 0
) {
    val coroutineScope = rememberCoroutineScope()
    val database = remember { OrbitDatabase.getDatabase(context) }
    val repository = remember { OrbitRepository(database) }

    val scrollState = rememberScrollState()
    var selectedSymbol by remember { mutableStateOf(ThemePreferences.getBubbleSymbol(context)) }
    var bubbleSize by remember { mutableStateOf(ThemePreferences.getBubbleSize(context).toFloat()) }
    var glowIntensity by remember { mutableStateOf(ThemePreferences.getGlowIntensity(context)) }
    var bubbleOpacity by remember { mutableStateOf(ThemePreferences.getBubbleOpacity(context)) }
    var borderStroke by remember { mutableStateOf(ThemePreferences.getBorderStrokeDp(context).toFloat()) }
    var innerTintColor by remember { mutableStateOf(ThemePreferences.getInnerTintColor(context)) }
    var studioMode by remember { mutableStateOf(if (openPhotoSectionSignal > 0) 0 else initialStudioMode) } // 0 = Presets & Upload, 1 = Canvas Painter, 2 = My Collection, 3 = Shortcut Notification
    var showSavedMessage by remember { mutableStateOf(false) }

    var photoSectionY by remember { mutableIntStateOf(0) }
    var photoSectionMeasured by remember { mutableStateOf(false) }
    var lastHandledPhotoSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialStudioMode, openPhotoSectionSignal) {
        studioMode = if (openPhotoSectionSignal > lastHandledPhotoSignal) 0 else initialStudioMode
    }
    LaunchedEffect(openPhotoSectionSignal, photoSectionMeasured, studioMode) {
        if (openPhotoSectionSignal > lastHandledPhotoSignal && photoSectionMeasured && studioMode == 0) {
            lastHandledPhotoSignal = openPhotoSectionSignal
            scrollState.animateScrollTo((photoSectionY - 16).coerceAtLeast(0))
        }
    }

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var customImageVersion by remember { mutableStateOf(0) }
    var pendingProfilePhotoUri by remember { mutableStateOf<Uri?>(null) }

    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { selectedImageUri = it }
    }

    val profilePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { pendingProfilePhotoUri = it }
    }

    val headerBitmap = remember(orbitHeaderPictureVersion) {
        ThemePreferences.loadOrbitHeaderBitmap(context)
    }

    val customBitmap = remember(selectedSymbol, customImageVersion) {
        if (selectedSymbol == "custom") ThemePreferences.loadCustomBubbleBitmap(context) else null
    }

    val innerTintPresetColors = listOf(
        0L to "Default",
        0xFF22D3EE to "Cyan",
        0xFFFF6B35 to "Orange",
        0xFFFACC15 to "Yellow",
        0xFFFF3B8D to "Pink",
        0xFF10E882 to "Green",
        0xFFFFFFFF to "White",
        0xFFD946EF to "Purple"
    )

    if (pendingProfilePhotoUri != null) {
        CircularCropDialog(
            imageUri = pendingProfilePhotoUri!!,
            context = context,
            accentColor = primary,
            isCircular = true,
            dialogTitle = stringResource(id = R.string.crop_orbit_picture),
            outputSize = 512,
            onDismiss = { pendingProfilePhotoUri = null },
            onCropped = { croppedBitmap ->
                val saved = ThemePreferences.saveOrbitHeaderBitmap(context, croppedBitmap)
                if (saved) {
                    onOrbitHeaderPictureUpdated()
                    Toast.makeText(
                        context,
                        context.getString(R.string.orbit_header_picture_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.orbit_header_picture_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                pendingProfilePhotoUri = null
            }
        )
    }

    if (selectedImageUri != null) {
        CircularCropDialog(
            imageUri = selectedImageUri!!,
            context = context,
            accentColor = accentColor,
            onDismiss = { selectedImageUri = null },
            onCropped = { croppedBitmap ->
                try {
                    val file = File(context.filesDir, "custom_bubble_icon.png")
                    FileOutputStream(file).use { out ->
                        croppedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }

                    // Also save to My Collection
                    val artworksDir = File(context.filesDir, "artworks").apply { if (!exists()) mkdirs() }
                    val timestamp = System.currentTimeMillis()
                    val artworkFile = File(artworksDir, "photo_$timestamp.png")
                    FileOutputStream(artworkFile).use { out ->
                        croppedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    coroutineScope.launch(Dispatchers.IO) {
                        repository.insertArtwork(
                            ArtworkEntry(
                                title = context.getString(R.string.photo_crop_title_fmt, timestamp % 10000),
                                filePath = artworkFile.absolutePath,
                                type = "PHOTO_CROP"
                            )
                        )
                    }

                    selectedSymbol = "custom"
                    ThemePreferences.setBubbleSymbol(context, "custom")
                    customImageVersion++
                    Toast.makeText(context, context.getString(R.string.bubble_saved_toast), Toast.LENGTH_SHORT).show()

                    if (isServiceRunning) {
                        val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                            action = FloatingLauncherService.ACTION_UPDATE_THEME
                        }
                        context.startService(serviceIntent)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, context.getString(R.string.bubble_crop_failed_toast), Toast.LENGTH_SHORT).show()
                }
                selectedImageUri = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .then(if (studioMode != 2 && studioMode != 3) Modifier.verticalScroll(scrollState) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        OrbitScreenHeader(
            eyebrow = stringResource(id = R.string.floating_bubble_header),
            title = stringResource(id = R.string.tab_studio),
            eyebrowColor = primary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 4-Tab Mode Switcher Tabs
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(OrbitRadii.control),
            color = ext.cardElevated,
            border = BorderStroke(1.dp, ext.borderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    0 to stringResource(id = R.string.presets),
                    1 to stringResource(id = R.string.canvas),
                    2 to stringResource(id = R.string.tab_collection),
                    3 to stringResource(id = R.string.tab_shortcut_notif)
                )
                tabs.forEach { (modeIdx, title) ->
                    val isSelected = studioMode == modeIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (ext.isDark) 0.75f else 0.95f
                                ) else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) primary.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { studioMode = modeIdx }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.sp
                            ),
                            color = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (studioMode == 2) {
            // Dedicated "My Collection" visual gallery area
            StudioCollectionSection(
                context = context,
                repository = repository,
                accentColor = primary,
                isServiceRunning = isServiceRunning,
                onNavigateToCanvas = { studioMode = 1 },
                onNavigateToUpload = { imagePickerLauncher.launch("image/*") }
            )
        } else if (studioMode == 3) {
            // Dedicated "Shortcut Notification" visual configuration section
            ShortcutNotificationScreen(
                onDismiss = null,
                onRequestNotificationPermission = onRequestNotification,
                isNotificationPermissionGranted = isNotificationGranted,
                isEmbedded = true
            )
        } else {
            // Live Bubble Stage Preview
            OrbitSectionCard(
                borderColor = primary.copy(alpha = 0.35f),
                cornerRadius = OrbitRadii.cardLarge,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.live_bubble_preview),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                        ),
                        color = primary
                    )
                    Text(
                        text = stringResource(
                            id = R.string.studio_preview_size_opacity_fmt,
                            bubbleSize.toInt(),
                            (bubbleOpacity * 100).toInt()
                        ),
                        style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(OrbitRadii.cardMedium),
                    color = SlateDarkBackground,
                    border = BorderStroke(1.dp, ext.borderSubtle)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(bubbleSize.dp.coerceIn(40.dp, 100.dp))
                                .alpha(bubbleOpacity.coerceIn(0.1f, 1.0f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minDim = min(size.width, size.height)
                                val strokeWidthPx = borderStroke.dp.toPx()

                                // Radial gradient glow inside
                                if (glowIntensity > 0f) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(accentColor.copy(alpha = glowIntensity), Color.Transparent),
                                            center = center,
                                            radius = minDim / 2f
                                        ),
                                        radius = minDim / 2f,
                                        center = center
                                    )
                                }

                                // Outer border stroke fitting INSIDE bounds
                                if (strokeWidthPx > 0f) {
                                    val radius = (minDim / 2f) - (strokeWidthPx / 2f)
                                    if (radius > 0f) {
                                        drawCircle(
                                            color = accentColor,
                                            radius = radius,
                                            center = center,
                                            style = Stroke(width = strokeWidthPx)
                                        )
                                    }
                                }
                            }
                            if (selectedSymbol == "custom" && customBitmap != null) {
                                Image(
                                    bitmap = customBitmap.asImageBitmap(),
                                    contentDescription = stringResource(id = R.string.cd_custom_preview_icon),
                                    modifier = Modifier
                                        .fillMaxSize(0.72f)
                                        .clip(CircleShape)
                                        .graphicsLayer(alpha = (0.3f + (0.7f * glowIntensity)).coerceIn(0.3f, 1.0f))
                                )
                            } else {
                                val innerFilter = if (innerTintColor != 0L) ColorFilter.tint(Color(innerTintColor)) else null
                                Image(
                                    painter = safePainterResource(id = ThemePreferences.getBubbleIconDrawableRes(selectedSymbol)),
                                    contentDescription = stringResource(id = R.string.cd_preview_icon),
                                    colorFilter = innerFilter,
                                    modifier = Modifier
                                        .fillMaxSize(0.65f)
                                        .graphicsLayer(alpha = (0.3f + (0.7f * glowIntensity)).coerceIn(0.3f, 1.0f))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (studioMode == 1) {
                // Interactive Drawing Canvas Mode
                CreativeDrawingCanvasSection(
                    context = context,
                    repository = repository,
                    accentColor = primary,
                    isServiceRunning = isServiceRunning,
                    onDrawingSaved = {
                        selectedSymbol = "custom"
                        customImageVersion++
                    }
                )
            } else {
                // Presets & Upload Mode
                // Upload Custom Image Card
                OrbitSectionCard(
                    modifier = Modifier.clickable { imagePickerLauncher.launch("image/*") },
                    borderColor = primary.copy(alpha = 0.35f),
                    cornerRadius = OrbitRadii.cardMedium,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(OrbitRadii.control))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.dp, primary.copy(alpha = 0.5f), RoundedCornerShape(OrbitRadii.control)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = stringResource(id = R.string.upload_custom_image),
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.upload_custom_image),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(id = R.string.upload_custom_image_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Icon & Vector Symbol Selector
                OrbitSectionCard(
                    cornerRadius = OrbitRadii.cardMedium,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.bubble_vector_symbol),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                        ),
                        color = primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ThemePreferences.bubbleIcons.take(4).forEach { iconItem ->
                            val isSelected = selectedSymbol == iconItem.id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated)
                                    .border(
                                        1.5.dp,
                                        if (isSelected) primary else ext.borderSubtle,
                                        RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { selectedSymbol = iconItem.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = safePainterResource(id = iconItem.drawableRes),
                                    contentDescription = iconItem.name,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        if (ThemePreferences.isCustomBubbleImageAvailable(context)) {
                            val isSelected = selectedSymbol == "custom"
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated)
                                    .border(
                                        1.5.dp,
                                        if (isSelected) primary else ext.borderSubtle,
                                        RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { selectedSymbol = "custom" },
                                contentAlignment = Alignment.Center
                            ) {
                                val thumbBitmap = remember(customImageVersion) { ThemePreferences.loadCustomBubbleBitmap(context) }
                                if (thumbBitmap != null) {
                                    Image(
                                        bitmap = thumbBitmap.asImageBitmap(),
                                        contentDescription = stringResource(id = R.string.cd_custom_image),
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = stringResource(id = R.string.cd_custom_image),
                                        tint = primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ThemePreferences.bubbleIcons.drop(4).take(4).forEach { iconItem ->
                            val isSelected = selectedSymbol == iconItem.id
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated)
                                    .border(
                                        1.5.dp,
                                        if (isSelected) primary else ext.borderSubtle,
                                        RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { selectedSymbol = iconItem.id },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = safePainterResource(id = iconItem.drawableRes),
                                    contentDescription = iconItem.name,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Inner Content Tint Customization
                OrbitSectionCard(
                    cornerRadius = OrbitRadii.cardMedium,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.inner_element_tint),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                            ),
                            color = primary
                        )
                        Text(
                            text = if (innerTintColor == 0L) stringResource(id = R.string.default_label) else stringResource(id = R.string.custom_tint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        innerTintPresetColors.forEach { (colorVal, name) ->
                            val isSelected = innerTintColor == colorVal
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (colorVal == 0L) ext.cardElevated else Color(colorVal))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) primary else ext.borderSubtle,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        innerTintColor = colorVal
                                        ThemePreferences.setInnerTintColor(context, colorVal)
                                        if (isServiceRunning) {
                                            val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                                                action = FloatingLauncherService.ACTION_UPDATE_THEME
                                            }
                                            context.startService(serviceIntent)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (colorVal == 0L) {
                                    Text(
                                        text = "D",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(if (colorVal == 0xFFFFFFFFL) Color.Black else Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Compact Grid Control Sliders (2 Columns)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OrbitSectionCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = OrbitRadii.cardMedium,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.bubble_size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(id = R.string.unit_dp_fmt, bubbleSize.toInt()),
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                color = primary
                            )
                        }
                        Slider(
                            value = bubbleSize,
                            onValueChange = { bubbleSize = it },
                            valueRange = 40f..96f,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            )
                        )
                    }

                    OrbitSectionCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = OrbitRadii.cardMedium,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.opacity),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(bubbleOpacity * 100).toInt()}%",
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                color = primary
                            )
                        }
                        Slider(
                            value = bubbleOpacity,
                            onValueChange = { bubbleOpacity = it },
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OrbitSectionCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = OrbitRadii.cardMedium,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.glow_intensity),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(glowIntensity * 100).toInt()}%",
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                color = primary
                            )
                        }
                        Slider(
                            value = glowIntensity,
                            onValueChange = { glowIntensity = it },
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            )
                        )
                    }

                    OrbitSectionCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = OrbitRadii.cardMedium,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.border_stroke),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(id = R.string.unit_dp_fmt, borderStroke.toInt()),
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                color = primary
                            )
                        }
                        Slider(
                            value = borderStroke,
                            onValueChange = { newValue ->
                                borderStroke = newValue
                                ThemePreferences.setBorderStrokeDp(context, newValue.toInt())
                                if (isServiceRunning) {
                                    val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                                        action = FloatingLauncherService.ACTION_UPDATE_THEME
                                    }
                                    context.startService(serviceIntent)
                                }
                            },
                            valueRange = 0f..8f,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Outer Theme Accent Palette Selector
                OrbitSectionCard(
                    cornerRadius = OrbitRadii.cardMedium,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.theme_glow_palette),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                        ),
                        color = primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.studio_accent_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemePreferences.themes.chunked(6).forEach { rowThemes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowThemes.forEach { theme ->
                                    val isSelected = theme.id == activeTheme.id
                                    val adapted = resolveAccentTokens(theme.id, ext.isDark)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(adapted.primary)
                                            .border(
                                                width = if (isSelected) 3.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else ext.borderSubtle,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                ThemePreferences.setSelectedTheme(context, theme.id)
                                                onThemeChanged(theme)
                                                if (isServiceRunning) {
                                                    val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                                                        action = FloatingLauncherService.ACTION_UPDATE_THEME
                                                    }
                                                    context.startService(serviceIntent)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = stringResource(id = R.string.cd_selected),
                                                tint = adapted.onPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Profile Photo & Ring Customisation Card
                val selectedRingOption = ThemePreferences.orbitAvatarRingColors.firstOrNull { it.id == orbitAvatarRingColorId }
                    ?: ThemePreferences.orbitAvatarRingColors.first()
                val selectedRingColor = selectedRingOption.colorHex?.let { Color(it) }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant

                OrbitSectionCard(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            photoSectionY = coords.positionInParent().y.roundToInt()
                            photoSectionMeasured = true
                        }
                        .testTag("studio_profile_photo_section"),
                    cornerRadius = OrbitRadii.cardMedium,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.studio_profile_photo_header),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                        ),
                        color = primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(id = R.string.studio_profile_photo_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            id = if (headerBitmap != null) R.string.orbit_header_picture_desc_set else R.string.orbit_header_picture_desc_empty
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (headerBitmap != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val previewRingStroke = 2.5.dp
                            val previewRingGap = 3.dp
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = previewRingStroke,
                                        color = selectedRingColor,
                                        shape = CircleShape
                                    )
                                    .padding(previewRingStroke + previewRingGap)
                                    .testTag("studio_profile_photo_preview"),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = headerBitmap.asImageBitmap(),
                                    contentDescription = stringResource(id = R.string.orbit_header_picture_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                profilePhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("studio_pick_photo_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(OrbitRadii.control)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    id = if (headerBitmap != null) R.string.studio_profile_photo_change else R.string.studio_profile_photo_pick
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (headerBitmap != null) {
                            OutlinedButton(
                                onClick = {
                                    ThemePreferences.clearOrbitHeaderPicture(context)
                                    onOrbitHeaderPictureUpdated()
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.orbit_header_picture_removed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("studio_remove_photo_button"),
                                border = BorderStroke(1.dp, ext.statusDanger.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = ext.statusDanger
                                ),
                                shape = RoundedCornerShape(OrbitRadii.control)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = stringResource(id = R.string.orbit_header_picture_remove_cd),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.studio_profile_photo_remove),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(id = R.string.studio_profile_photo_ring_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_ring_color_swatches"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThemePreferences.orbitAvatarRingColors.forEach { option ->
                            val swatchColor = option.colorHex?.let { Color(it) }
                                ?: MaterialTheme.colorScheme.onSurfaceVariant
                            val isSelected = orbitAvatarRingColorId == option.id
                            val checkTint = when (option.id) {
                                ThemePreferences.RING_COLOR_WHITE,
                                ThemePreferences.RING_COLOR_AMBER -> Color.Black
                                ThemePreferences.RING_COLOR_GREY -> MaterialTheme.colorScheme.surface
                                else -> Color.White
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onOrbitAvatarRingColorChanged(option.id) }
                                    .testTag("studio_ring_swatch_${option.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else ext.borderSubtle,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = stringResource(id = option.labelResId),
                                            tint = checkTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (headerBitmap != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(id = R.string.orbit_header_picture_size_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(id = R.string.orbit_header_picture_size_value_fmt, orbitHeaderPictureSizeDp),
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                color = primary
                            )
                        }
                        Slider(
                            value = orbitHeaderPictureSizeDp.toFloat(),
                            onValueChange = { newValue ->
                                onOrbitHeaderPictureSizeChanged(newValue.roundToInt())
                            },
                            valueRange = ThemePreferences.MIN_ORBIT_HEADER_PICTURE_SIZE_DP.toFloat()..ThemePreferences.MAX_ORBIT_HEADER_PICTURE_SIZE_DP.toFloat(),
                            steps = 15,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_orbit_picture_size_slider")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Custom 2-Color App Theme Picker (Main & Secondary)
                StudioCustomAppColorCard(
                    context = context,
                    activeTheme = activeTheme,
                    onThemeChanged = onThemeChanged,
                    isServiceRunning = isServiceRunning
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Save Configurations Action Button
                Button(
                    onClick = {
                        ThemePreferences.setBubbleSymbol(context, selectedSymbol)
                        ThemePreferences.setBubbleSize(context, bubbleSize.toInt())
                        ThemePreferences.setGlowIntensity(context, glowIntensity)
                        ThemePreferences.setBubbleOpacity(context, bubbleOpacity)
                        ThemePreferences.setBorderStrokeDp(context, borderStroke.toInt())
                        ThemePreferences.setInnerTintColor(context, innerTintColor)
                        showSavedMessage = true
                        Toast.makeText(context, context.getString(R.string.studio_config_saved), Toast.LENGTH_SHORT).show()
                        if (isServiceRunning) {
                            val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                                action = FloatingLauncherService.ACTION_UPDATE_THEME
                            }
                            context.startService(serviceIntent)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control)
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.save_studio_config),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
fun ToolsTabContent(
    context: Context,
    accentColor: Color
) {
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    var refreshCounter by remember { mutableStateOf(0) }

    val tools = listOf(
        Triple(stringResource(id = R.string.tool_launcher_name), stringResource(id = R.string.app_desc), ToolsPreferences.KEY_LAUNCHPAD) to Icons.Default.Apps,
        Triple(stringResource(id = R.string.tool_vault_name), stringResource(id = R.string.vault_desc), ToolsPreferences.KEY_VAULT) to Icons.Default.Lock,
        Triple(stringResource(id = R.string.tool_calc_name), stringResource(id = R.string.calc_desc), ToolsPreferences.KEY_CALCULATOR) to Icons.Default.Calculate,
        Triple(stringResource(id = R.string.tool_ocr_name), stringResource(id = R.string.ocr_desc), ToolsPreferences.KEY_OCR) to Icons.Default.CameraAlt,
        Triple(stringResource(id = R.string.tool_dial_name), stringResource(id = R.string.dial_desc), ToolsPreferences.KEY_SPEED_DIAL) to Icons.Default.Link,
        Triple(stringResource(id = R.string.tool_browser_name), stringResource(id = R.string.browser_desc), ToolsPreferences.KEY_BROWSER) to Icons.Default.Language
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        OrbitScreenHeader(
            eyebrow = stringResource(id = R.string.tools_track_header),
            title = stringResource(id = R.string.tab_tools),
            eyebrowColor = primary
        )

        Spacer(modifier = Modifier.height(18.dp))

        OrbitSectionCard(
            cornerRadius = OrbitRadii.cardLarge,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            @Suppress("UNUSED_VARIABLE")
            val trigger = refreshCounter

            tools.forEachIndexed { index, (info, icon) ->
                val (title, subtitle, key) = info
                val isPermanent = (key == ToolsPreferences.KEY_LAUNCHPAD || key == ToolsPreferences.KEY_OCR)
                val isEnabled = if (isPermanent) true else ToolsPreferences.isToolEnabled(context, key)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(
                                if (isEnabled) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = if (isEnabled) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(13.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (isPermanent) {
                        OrbitStatusPill(
                            text = stringResource(id = R.string.tool_always_active),
                            color = primary,
                            icon = Icons.Default.Lock
                        )
                    } else {
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { checked ->
                                ToolsPreferences.setToolEnabled(context, key, checked)
                                refreshCounter++
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = primary,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = ext.cardElevated,
                                uncheckedBorderColor = ext.borderSubtle
                            )
                        )
                    }
                }

                if (index < tools.size - 1) {
                    HorizontalDivider(color = ext.borderSubtle)
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun SetupSectionTitle(text: String) {
    val layoutDirection = LocalLayoutDirection.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = rtlSafeLetterSpacing(0.9.sp, layoutDirection)
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
    )
}

@Composable
fun SettingsTabContent(
    context: Context,
    accentColor: Color,
    activeTheme: NeonTheme = ThemePreferences.getSelectedTheme(context),
    onThemeChanged: (NeonTheme) -> Unit = {},
    isServiceRunning: Boolean = false,
    appearanceMode: String = ThemePreferences.APPEARANCE_SYSTEM,
    onAppearanceModeChanged: (String) -> Unit = {},
    currentUsername: String = ThemePreferences.getUsername(context).ifBlank { context.getString(R.string.default_user_fallback) },
    onUsernameChanged: (String) -> Unit = {},
    onNavigateToStudio: () -> Unit = {},
    currentLanguage: String,
    onLanguageChanged: (String) -> Unit,
    isOverlayGranted: Boolean,
    isUsageGranted: Boolean,
    isNotificationGranted: Boolean,
    isUsageSkipped: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestUsage: () -> Unit,
    onRequestNotification: () -> Unit,
    onSkipUsage: (Boolean) -> Unit,
    onRestartLiveTour: (() -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    var showChangeUsernameDialog by remember { mutableStateOf(false) }
    var selectedEngine by remember { mutableStateOf(SearchEnginePreferences.getSelectedEngine(context)) }
    var showSearchEngineDialog by remember { mutableStateOf(false) }

    if (showChangeUsernameDialog) {
        ChangeUsernameDialog(
            currentUsername = currentUsername,
            onDismiss = { showChangeUsernameDialog = false },
            onSave = { newName ->
                ThemePreferences.setUsername(context, newName)
                onUsernameChanged(newName)
                showChangeUsernameDialog = false
                Toast.makeText(context, context.getString(R.string.username_updated_toast), Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showSearchEngineDialog) {
        SearchEngineDialog(
            selectedEngineId = selectedEngine.id,
            onDismiss = { showSearchEngineDialog = false },
            onSelectEngine = { newEngine ->
                SearchEnginePreferences.setSelectedEngine(context, newEngine.id)
                selectedEngine = newEngine
                showSearchEngineDialog = false
                Toast.makeText(context, context.getString(R.string.search_engine_selected_toast, newEngine.name), Toast.LENGTH_SHORT).show()
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        OrbitScreenHeader(
            eyebrow = stringResource(id = R.string.setup_eyebrow),
            title = stringResource(id = R.string.setup_title),
            eyebrowColor = primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Section 1: Appearance & Identity
        SetupSectionTitle(stringResource(id = R.string.setup_section_appearance))
        OrbitSectionCard(
            cornerRadius = OrbitRadii.cardMedium,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            // Theme Appearance Toggle (System / Light / Dark)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.appearance_mode_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(id = R.string.appearance_mode_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ThemePreferences.APPEARANCE_SYSTEM to stringResource(id = R.string.appearance_system),
                        ThemePreferences.APPEARANCE_LIGHT to stringResource(id = R.string.appearance_light),
                        ThemePreferences.APPEARANCE_DARK to stringResource(id = R.string.appearance_dark)
                    ).forEach { (mode, label) ->
                        val isSelected = appearanceMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) primary else ext.borderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    ThemePreferences.setAppearanceMode(context, mode)
                                    onAppearanceModeChanged(mode)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.borderSubtle)

            // App Color Sets Picker (Colors & 10 Combined Mixes)
            AppColorSetSection(
                context = context,
                activeTheme = activeTheme,
                onThemeChanged = onThemeChanged,
                isServiceRunning = isServiceRunning,
                onNavigateToStudioCustomColor = onNavigateToStudio
            )

            HorizontalDivider(color = ext.borderSubtle)

            // Language Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(ext.cardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.select_language),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = R.string.select_language_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("en" to "EN", "ar" to "AR", "fa" to "FA").forEach { (code, label) ->
                        val isSelected = currentLanguage == code
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(OrbitRadii.badge))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) primary else ext.borderSubtle,
                                    RoundedCornerShape(OrbitRadii.badge)
                                )
                                .clickable { onLanguageChanged(code) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.borderSubtle)

            // Change Username Row
            SetupOptionRow(
                title = stringResource(id = R.string.change_username),
                subtitle = stringResource(id = R.string.current_username_prefix, currentUsername),
                icon = Icons.Default.Edit,
                iconColor = primary,
                iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { showChangeUsernameDialog = true },
                trailingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            if (onRestartLiveTour != null) {
                HorizontalDivider(color = ext.borderSubtle)

                SetupOptionRow(
                    title = stringResource(id = R.string.live_tour_replay_setting),
                    subtitle = stringResource(id = R.string.live_tour_replay_setting_desc),
                    icon = Icons.Default.Explore,
                    iconColor = primary,
                    iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                    onClick = onRestartLiveTour,
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 2: Permissions & Auto-Start
        SetupSectionTitle(stringResource(id = R.string.setup_section_permissions))
        OrbitSectionCard(
            cornerRadius = OrbitRadii.cardMedium,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            SetupOptionRow(
                title = stringResource(id = R.string.display_over_apps),
                subtitle = stringResource(id = R.string.display_over_apps_desc),
                icon = Icons.Default.Layers,
                iconColor = if (isOverlayGranted) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                iconBgColor = if (isOverlayGranted) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated,
                onClick = { if (!isOverlayGranted) onRequestOverlay() },
                trailingContent = {
                    Switch(
                        checked = isOverlayGranted,
                        onCheckedChange = { onRequestOverlay() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = ext.cardElevated,
                            uncheckedBorderColor = ext.borderSubtle
                        )
                    )
                }
            )

            HorizontalDivider(color = ext.borderSubtle)

            SetupOptionRow(
                title = stringResource(id = R.string.usage_stats),
                subtitle = if (isUsageGranted) stringResource(id = R.string.usage_stats_desc)
                else if (isUsageSkipped) stringResource(id = R.string.permission_skipped)
                else stringResource(id = R.string.usage_stats_desc),
                icon = Icons.Default.Analytics,
                iconColor = if (isUsageGranted) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                iconBgColor = if (isUsageGranted) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated,
                onClick = { if (!isUsageGranted) onRequestUsage() },
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!isUsageGranted) {
                            TextButton(
                                onClick = { onSkipUsage(!isUsageSkipped) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isUsageSkipped) stringResource(id = R.string.permission_skipped) else stringResource(id = R.string.permission_skip),
                                    color = if (isUsageSkipped) MaterialTheme.colorScheme.onSurfaceVariant else primary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Switch(
                            checked = isUsageGranted || isUsageSkipped,
                            onCheckedChange = { checked ->
                                if (!checked) {
                                    onSkipUsage(false)
                                } else {
                                    onRequestUsage()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = primary,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = ext.cardElevated,
                                uncheckedBorderColor = ext.borderSubtle
                            )
                        )
                    }
                }
            )

            HorizontalDivider(color = ext.borderSubtle)

            SetupOptionRow(
                title = stringResource(id = R.string.foreground_notifications),
                subtitle = stringResource(id = R.string.foreground_notifications_desc),
                icon = Icons.Default.Notifications,
                iconColor = if (isNotificationGranted) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                iconBgColor = if (isNotificationGranted) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated,
                onClick = { if (!isNotificationGranted) onRequestNotification() },
                trailingContent = {
                    Switch(
                        checked = isNotificationGranted,
                        onCheckedChange = { onRequestNotification() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = ext.cardElevated,
                            uncheckedBorderColor = ext.borderSubtle
                        )
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 3: Bubble & Browser
        SetupSectionTitle(stringResource(id = R.string.setup_section_bubble_browser))
        OrbitSectionCard(
            cornerRadius = OrbitRadii.cardMedium,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            SetupOptionRow(
                title = stringResource(id = R.string.search_engine_title),
                subtitle = selectedEngine.name,
                icon = Icons.Default.Search,
                iconColor = primary,
                iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { showSearchEngineDialog = true },
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedEngine.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )

            HorizontalDivider(color = ext.borderSubtle)

            var currentBubbleSize by remember { mutableStateOf(ThemePreferences.getBubbleSize(context).toFloat()) }

            SetupOptionRow(
                title = stringResource(id = R.string.bubble_size_title),
                subtitle = stringResource(id = R.string.bubble_size_dp, currentBubbleSize.toInt()),
                icon = Icons.Default.RadioButtonUnchecked,
                iconColor = primary,
                iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                trailingContent = {
                    Box(modifier = Modifier.width(116.dp)) {
                        Slider(
                            value = currentBubbleSize,
                            onValueChange = { newSize ->
                                currentBubbleSize = newSize
                                ThemePreferences.setBubbleSize(context, newSize.toInt())
                                val intent = Intent(context, FloatingLauncherService::class.java).apply {
                                    action = FloatingLauncherService.ACTION_UPDATE_THEME
                                }
                                context.startService(intent)
                            },
                            valueRange = 40f..90f,
                            colors = SliderDefaults.colors(
                                thumbColor = primary,
                                activeTrackColor = primary,
                                inactiveTrackColor = ext.cardElevated
                            )
                        )
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 4: Network & Storage
        SetupSectionTitle(stringResource(id = R.string.setup_section_network_storage))
        OrbitSectionCard(
            cornerRadius = OrbitRadii.cardMedium,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            var showSettingsWifiDialog by remember { mutableStateOf(false) }

            if (showSettingsWifiDialog) {
                WifiMonitorSettingsDialog(
                    context = context,
                    onDismiss = { showSettingsWifiDialog = false }
                )
            }

            val currentLimitMb = remember(showSettingsWifiDialog) { WifiMonitorPreferences.getDailyLimitMb(context) }
            val currentDisplayMode = remember(showSettingsWifiDialog) { WifiMonitorPreferences.getDisplayMode(context) }
            val displayModeLabel = when (currentDisplayMode) {
                WifiMonitorPreferences.DISPLAY_SPEED_ONLY -> stringResource(id = R.string.display_mode_speed)
                WifiMonitorPreferences.DISPLAY_USAGE_ONLY -> stringResource(id = R.string.display_mode_usage)
                else -> stringResource(id = R.string.display_mode_all)
            }
            val wifiSummarySubtitle = if (currentLimitMb > 0f) {
                stringResource(id = R.string.wifi_config_summary_limit_fmt, currentLimitMb.toInt(), displayModeLabel)
            } else {
                stringResource(
                    id = R.string.wifi_config_summary_none_fmt,
                    stringResource(id = R.string.daily_limit_none),
                    displayModeLabel
                )
            }

            SetupOptionRow(
                title = stringResource(id = R.string.wifi_monitor_title),
                subtitle = wifiSummarySubtitle,
                icon = Icons.Default.Wifi,
                iconColor = ext.telemetryCyan,
                iconBgColor = ext.telemetryCyan.copy(alpha = 0.14f),
                onClick = { showSettingsWifiDialog = true },
                trailingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )

            HorizontalDivider(color = ext.borderSubtle)

            val cacheSizeFormatted by CacheManager.cacheSizeFormattedFlow.collectAsState()
            var isClearingCache by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                CacheManager.refreshCacheSize(context)
            }

            SetupOptionRow(
                title = stringResource(id = R.string.cache_management_title),
                subtitle = stringResource(id = R.string.cache_management_subtitle, cacheSizeFormatted),
                icon = Icons.Default.CleaningServices,
                iconColor = primary,
                iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 38.dp)
                            .clip(RoundedCornerShape(OrbitRadii.badge))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isClearingCache) 0.4f else 0.9f))
                            .border(
                                1.dp,
                                primary.copy(alpha = if (isClearingCache) 0.3f else 0.7f),
                                RoundedCornerShape(OrbitRadii.badge)
                            )
                            .clickable(enabled = !isClearingCache) {
                                isClearingCache = true
                                CacheManager.clearCacheNow(context) { freedMb ->
                                    isClearingCache = false
                                    val freedStr = if (freedMb < 1.0) {
                                        String.format(Locale.US, "%.0f KB", freedMb * 1024.0)
                                    } else {
                                        String.format(Locale.US, "%.1f MB", freedMb)
                                    }
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.cache_cleared_toast, freedStr),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isClearingCache) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(id = R.string.clear_cache_button),
                                style = MaterialTheme.typography.labelMedium,
                                color = primary
                            )
                        }
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
fun SetupOptionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconBgColor: Color = OrbitTheme.colors.cardElevated,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(OrbitRadii.control))
                .background(iconBgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
fun OnboardingScreen(
    onDismiss: () -> Unit,
    currentLanguage: String,
    onLanguageChanged: (String) -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.select_language),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple("en", "English", "ltr"),
                Triple("ar", "العربية", "rtl"),
                Triple("fa", "فارسی", "rtl")
            ).forEach { (code, name, _) ->
                val isSelected = currentLanguage == code
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(if (isSelected) primary else MaterialTheme.colorScheme.surface)
                        .border(1.dp, if (isSelected) primary else ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                        .clickable { onLanguageChanged(code) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(104.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent)
                    ),
                    shape = CircleShape
                )
                .border(2.dp, primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = safePainterResource(id = R.drawable.ic_orbit_neon),
                contentDescription = stringResource(id = R.string.cd_logo),
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(id = R.string.onboarding_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(id = R.string.onboarding_funny_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = primary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(OrbitRadii.badge))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(id = R.string.onboarding_simple_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        OrbitSectionCard(
            containerColor = ext.statusSuccess.copy(alpha = 0.08f),
            borderColor = ext.statusSuccess.copy(alpha = 0.35f),
            cornerRadius = OrbitRadii.cardMedium,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(id = R.string.cd_privacy_badge),
                    tint = ext.statusSuccess,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(id = R.string.onboarding_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                ThemePreferences.setFirstRun(context, false)
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(OrbitRadii.control),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
        ) {
            Text(
                text = stringResource(id = R.string.onboarding_get_started),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun UsernameOnboardingScreen(
    accentColor: Color,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    var usernameText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(OrbitRadii.cardLarge))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.5.dp, primary.copy(alpha = 0.7f), RoundedCornerShape(OrbitRadii.cardLarge)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = stringResource(id = R.string.cd_user_profile),
                    tint = primary,
                    modifier = Modifier.size(46.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = stringResource(id = R.string.welcome_to_orbit),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = rtlSafeLetterSpacing(1.4.sp, layoutDirection)
                ),
                color = primary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(id = R.string.choose_username),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(id = R.string.username_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            OrbitSectionCard(
                cornerRadius = OrbitRadii.cardLarge,
                contentPadding = PaddingValues(16.dp)
            ) {
                OutlinedTextField(
                    value = usernameText,
                    onValueChange = {
                        usernameText = it
                        if (errorMessage != null && it.trim().isNotEmpty()) {
                            errorMessage = null
                        }
                    },
                    label = { Text(stringResource(id = R.string.username_label)) },
                    placeholder = { Text(stringResource(id = R.string.username_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.cardElevated,
                        unfocusedContainerColor = ext.cardElevated,
                        focusedBorderColor = primary,
                        unfocusedBorderColor = ext.borderSubtle,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = primary,
                        focusedLabelColor = primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control)
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val invalidUsernameError = stringResource(id = R.string.enter_valid_username)
            Button(
                onClick = {
                    val trimmed = usernameText.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = invalidUsernameError
                    } else {
                        ThemePreferences.setUsername(context, trimmed)
                        onFinished()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.continue_btn),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

fun isResourceResolvable(context: android.content.Context, @androidx.annotation.DrawableRes id: Int): Boolean {
    val isRobolectric = android.os.Build.FINGERPRINT == "robolectric" ||
                        android.os.Build.FINGERPRINT.startsWith("robolectric") ||
                        android.os.Build.DEVICE == "robolectric" ||
                        android.os.Build.HARDWARE == "robolectric"
    if (isRobolectric) {
        return false
    }
    return try {
        androidx.core.content.ContextCompat.getDrawable(context, id) != null
    } catch (e: Throwable) {
        false
    }
}

@Composable
fun safePainterResource(@androidx.annotation.DrawableRes id: Int): androidx.compose.ui.graphics.painter.Painter {
    val context = LocalContext.current
    val resolvable = remember(id) { isResourceResolvable(context, id) }
    return if (resolvable) {
        painterResource(id)
    } else {
        remember {
            object : androidx.compose.ui.graphics.painter.Painter() {
                override val intrinsicSize: androidx.compose.ui.geometry.Size = androidx.compose.ui.geometry.Size.Unspecified
                override fun androidx.compose.ui.graphics.drawscope.DrawScope.onDraw() {
                    drawCircle(color = Color.Gray, radius = size.minDimension / 2)
                }
            }
        }
    }
}

@Composable
fun ChangeUsernameDialog(
    currentUsername: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var usernameText by remember { mutableStateOf(currentUsername) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, ext.borderSubtle),
            tonalElevation = if (ext.isDark) 0.dp else 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(id = R.string.cd_edit_username),
                            tint = primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(id = R.string.change_username),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = R.string.utf8_support_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = usernameText,
                    onValueChange = {
                        usernameText = it
                        if (errorMessage != null && it.trim().isNotEmpty()) {
                            errorMessage = null
                        }
                    },
                    label = { Text(stringResource(id = R.string.username_label)) },
                    placeholder = { Text(stringResource(id = R.string.username_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.cardElevated,
                        unfocusedContainerColor = ext.cardElevated,
                        focusedBorderColor = primary,
                        unfocusedBorderColor = ext.borderSubtle,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = primary,
                        focusedLabelColor = primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control)
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val invalidUsernameError = stringResource(id = R.string.enter_valid_username)
                    Button(
                        onClick = {
                            val trimmed = usernameText.trim()
                            if (trimmed.isEmpty()) {
                                errorMessage = invalidUsernameError
                            } else {
                                onSave(trimmed)
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.save_changes),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchEngineDialog(
    selectedEngineId: String,
    onDismiss: () -> Unit,
    onSelectEngine: (SearchEngine) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(id = R.string.search_engine_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.search_engine_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                SearchEnginePreferences.ENGINES.forEach { engine ->
                    val isSelected = engine.id == selectedEngineId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated)
                            .border(
                                1.dp,
                                if (isSelected) primary else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.control)
                            )
                            .clickable { onSelectEngine(engine) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = engine.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = engine.homeUrl.removePrefix("https://").removePrefix("www."),
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = stringResource(id = R.string.cd_selected),
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(id = R.string.cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = primary
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(OrbitRadii.cardLarge)
    )
}

