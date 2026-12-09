package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppPreferences
import com.example.data.local.FaunaDatabase
import com.example.data.model.AppPreferencesState
import com.example.data.model.WildlifeSpeciesEntity
import com.example.data.remote.FaunaFirestoreRepository
import com.example.data.remote.WildlifeAiRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutUser
import com.example.ui.components.ConnectivityStatusBar
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityForumScreen
import com.example.ui.screens.EncyclopediaScreen
import com.example.ui.screens.ExpeditionLogsScreen
import com.example.ui.screens.ExpeditionPrefill
import com.example.ui.screens.ExploreMapsScreen
import com.example.ui.screens.IdentifyScreen
import com.example.ui.theme.FaunaFieldTheme
import com.example.util.ConnectivityMonitor
import com.example.util.Localization
import com.example.util.OfflineMapTileManager
import com.example.util.RareSpeciesNotifier
import com.example.util.WildernessWeatherManager
import com.example.viewmodel.FaunaFieldViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        RareSpeciesNotifier.ensureChannel(this)

        val appPrefs = AppPreferences(applicationContext)

        setContent {
            val prefs by appPrefs.state.collectAsStateWithLifecycle(initialValue = AppPreferencesState())
            val redNightMode = prefs.darkMode == "red_night"
            val darkTheme = when (prefs.darkMode) {
                "dark", "red_night" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            FaunaFieldTheme(darkTheme = darkTheme, redNightMode = redNightMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FaunaFieldRoot(appPrefs = appPrefs)
                }
            }
        }
    }
}

@Composable
private fun FaunaFieldRoot(appPrefs: AppPreferences) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(user) {
        if (user != null) {
            isGuestMode = false
        }
    }

    if (user == null && !isGuestMode) {
        AuthScreen(
            onAuthSuccess = { /* authStateFlow reacts automatically */ },
            onContinueAsGuest = { isGuestMode = true }
        )
    } else {
        val sessionUid = user?.uid ?: FaunaFieldViewModel.GUEST_USER_ID
        val isGuest = user == null
        key(sessionUid) {
            FaunaFieldShell(
                currentUser = user,
                sessionUid = sessionUid,
                isGuest = isGuest,
                appPrefs = appPrefs
            )
        }
    }
}

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FaunaFieldShell(
    currentUser: FirebaseUser?,
    sessionUid: String,
    isGuest: Boolean,
    appPrefs: AppPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val tileManager = remember(context) { OfflineMapTileManager(context.applicationContext) }
    val weatherManager = remember(context) { WildernessWeatherManager(context.applicationContext) }

    val viewModel: FaunaFieldViewModel = viewModel(
        key = sessionUid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                FaunaFieldViewModel(
                    currentUserId = sessionUid,
                    isGuest = isGuest,
                    database = FaunaDatabase.getInstance(app),
                    firestoreRepository = FaunaFirestoreRepository(firestore),
                    aiRepository = WildlifeAiRepository(),
                    preferences = appPrefs,
                    connectivityMonitor = ConnectivityMonitor(app),
                    mapTileManager = OfflineMapTileManager(app),
                    weatherManager = WildernessWeatherManager(app),
                    onRareAlertReceived = { species, region, status ->
                        RareSpeciesNotifier.notifyRareSighting(app, species, region, status)
                    }
                )
            }
        }
    )

    val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { Localization.strings(prefs.language) }
    val isOnline by viewModel.isEffectiveOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()

    val filteredSpecies by viewModel.filteredSpecies.collectAsStateWithLifecycle()
    val allSpecies by viewModel.allSpecies.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    val aiIdState by viewModel.aiIdState.collectAsStateWithLifecycle()
    val expeditionLogs by viewModel.expeditionLogs.collectAsStateWithLifecycle()
    val savedTracks by viewModel.savedTracks.collectAsStateWithLifecycle()
    val gearChecklistItems by viewModel.gearChecklistItems.collectAsStateWithLifecycle()
    val cachedRegions by viewModel.cachedMapRegions.collectAsStateWithLifecycle()
    val cachingRegionId by viewModel.cachingRegionId.collectAsStateWithLifecycle()
    val cachedWeatherForecasts by viewModel.cachedWeatherForecasts.collectAsStateWithLifecycle()
    val cachingWeatherRegionId by viewModel.cachingWeatherRegionId.collectAsStateWithLifecycle()
    val sightseeingState by viewModel.sightseeingState.collectAsStateWithLifecycle()
    val communitySightingsState by viewModel.communitySightingsState.collectAsStateWithLifecycle()
    val selectedTipsState by viewModel.selectedSightingTips.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedSpecies by remember { mutableStateOf<WildlifeSpeciesEntity?>(null) }
    var expeditionPrefill by remember { mutableStateOf<ExpeditionPrefill?>(null) }
    var initialSightseeingQuery by remember { mutableStateOf<String?>(null) }
    var openSosRequest by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val triggerGoogleSignIn: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                showSettings = false
            },
            onAuthError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            scope = scope
        )
    }

    // Request POST_NOTIFICATIONS on Android 13+ when rare alerts are enabled
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    LaunchedEffect(prefs.rareAlertsEnabled) {
        if (prefs.rareAlertsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(syncMessage) {
        syncMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSyncMessage()
        }
    }

    val tabs = listOf(
        NavTab(strings.tabGuide, Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_guide"),
        NavTab(strings.tabIdentify, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_identify"),
        NavTab(strings.tabExpeditions, Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges, "nav_logs"),
        NavTab(strings.tabCommunity, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community"),
        NavTab(strings.tabExplore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_maps")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("FaunaField", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = strings.languageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    actions = {
                        IconButton(
                            onClick = {
                                openSosRequest = true
                                selectedTab = 4
                            },
                            modifier = Modifier.testTag("quick_sos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Emergency SOS Beacon & Compass",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        val systemDark = isSystemInDarkTheme()
                        val effectiveMode = when (prefs.darkMode) {
                            "light", "dark", "red_night" -> prefs.darkMode
                            else -> if (systemDark) "dark" else "light"
                        }
                        IconButton(
                            onClick = {
                                val nextMode = when (effectiveMode) {
                                    "light" -> "dark"
                                    "dark" -> "red_night"
                                    else -> "light"
                                }
                                viewModel.setDarkMode(nextMode)
                            },
                            modifier = Modifier.testTag("day_night_toggle_button")
                        ) {
                            Icon(
                                imageVector = when (effectiveMode) {
                                    "light" -> Icons.Default.DarkMode
                                    "dark" -> Icons.Default.RemoveRedEye
                                    else -> Icons.Default.LightMode
                                },
                                contentDescription = when (effectiveMode) {
                                    "light" -> "Switch to Dark / Night Mode"
                                    "dark" -> "Switch to Red Night-Vision Mode"
                                    else -> "Switch to Light / Day Mode"
                                }
                            )
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Field Settings")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    if (idx == 2 && !isGuest && pendingSyncCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingSyncCount.toString()) } }) {
                                            Icon(
                                                if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.weight(1f).fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        ConnectivityStatusBar(
                            isOnline = isOnline,
                            isGuest = isGuest,
                            pendingSyncCount = pendingSyncCount,
                            isSyncing = isSyncing,
                            strings = strings,
                            onSyncNow = { viewModel.syncPendingLogsNow(silent = false) },
                            onSignInClick = triggerGoogleSignIn,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        Box(modifier = Modifier.weight(1f)) {
                            when (selectedTab) {
                                0 -> EncyclopediaScreen(
                                    speciesList = filteredSpecies,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    selectedStatus = selectedStatus,
                                    strings = strings,
                                    selectedSpecies = selectedSpecies,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onCategoryChange = viewModel::selectCategory,
                                    onStatusChange = viewModel::selectStatus,
                                    onSelectSpecies = { selectedSpecies = it },
                                    onQuickLogSpecies = { sp ->
                                        expeditionPrefill = ExpeditionPrefill(
                                            speciesName = sp.commonName,
                                            scientificName = sp.scientificName,
                                            category = sp.category,
                                            conservationStatus = sp.conservationStatus,
                                            locationName = sp.region,
                                            latitude = sp.latitude,
                                            longitude = sp.longitude
                                        )
                                        selectedSpecies = null
                                        selectedTab = 2
                                    },
                                    onExploreRegion = { speciesQuery ->
                                        initialSightseeingQuery = speciesQuery
                                        selectedSpecies = null
                                        selectedTab = 4
                                    }
                                )
                                1 -> IdentifyScreen(
                                    aiState = aiIdState,
                                    isOnline = isOnline,
                                    strings = strings,
                                    onIdentifyBitmap = viewModel::identifyPhoto,
                                    onIdentifyTrackOrSign = viewModel::identifyTrackOrSign,
                                    onIdentifyAudioCall = viewModel::identifyAudioCall,
                                    onSaveToOfflineGuide = viewModel::saveAiResultToOfflineGuide,
                                    onLogResultToExpedition = { result, photoPath, audioPath, audioDurationSec ->
                                        expeditionPrefill = ExpeditionPrefill(
                                            speciesName = result.commonName,
                                            scientificName = result.scientificName,
                                            category = result.category,
                                            conservationStatus = result.conservationStatus,
                                            locationName = result.sightseeingAreas.firstOrNull() ?: "",
                                            localPhotoPath = photoPath,
                                            localAudioPath = audioPath,
                                            voiceDurationSec = audioDurationSec
                                        )
                                        selectedTab = 2
                                    }
                                )
                                2 -> ExpeditionLogsScreen(
                                    logs = expeditionLogs,
                                    savedTracks = savedTracks,
                                    gearItems = gearChecklistItems,
                                    allSpecies = allSpecies,
                                    pendingSyncCount = pendingSyncCount,
                                    isSyncing = isSyncing,
                                    researcherName = currentUser?.displayName ?: currentUser?.email ?: "Guest Researcher",
                                    strings = strings,
                                    prefill = expeditionPrefill,
                                    onClearPrefill = { expeditionPrefill = null },
                                    onAddLog = viewModel::addExpeditionLog,
                                    onDeleteLog = viewModel::deleteExpeditionLog,
                                    onSyncNow = { viewModel.syncPendingLogsNow(silent = false) },
                                    onSaveTrack = viewModel::saveExpeditionTrack,
                                    onDeleteTrack = viewModel::deleteExpeditionTrack,
                                    onToggleGearPacked = viewModel::toggleGearPacked,
                                    onUpdateGearQuantity = viewModel::updateGearQuantity,
                                    onSaveGearItem = viewModel::saveGearItem,
                                    onDeleteGearItem = viewModel::deleteGearItem,
                                    onLoadBiomeGearKit = viewModel::loadBiomeGearKit,
                                    onResetGearChecklist = viewModel::resetGearChecklist,
                                    onShowToast = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                                3 -> CommunityForumScreen(
                                    isGuest = isGuest,
                                    sightingsState = communitySightingsState,
                                    selectedTipsState = selectedTipsState,
                                    strings = strings,
                                    onSignInWithGoogle = triggerGoogleSignIn,
                                    onCreateSighting = viewModel::createCommunitySighting,
                                    onVerifySighting = viewModel::verifySighting,
                                    onOpenTips = { post -> viewModel.observeTips(post.id) },
                                    onPostTip = viewModel::postExpertTip
                                )
                                4 -> ExploreMapsScreen(
                                    cachedRegions = cachedRegions,
                                    cachedWeatherForecasts = cachedWeatherForecasts,
                                    savedTracks = savedTracks,
                                    expeditionLogs = expeditionLogs,
                                    presets = viewModel.mapPresets,
                                    cachingRegionId = cachingRegionId,
                                    cachingWeatherRegionId = cachingWeatherRegionId,
                                    isOnline = isOnline,
                                    sightseeingState = sightseeingState,
                                    tileManager = tileManager,
                                    weatherManager = weatherManager,
                                    initialSightseeingQuery = initialSightseeingQuery,
                                    openSosRequest = openSosRequest,
                                    strings = strings,
                                    onClearInitialQuery = { initialSightseeingQuery = null },
                                    onClearOpenSosRequest = { openSosRequest = false },
                                    onCachePreset = viewModel::cacheWildernessRegion,
                                    onDeleteCachedRegion = viewModel::deleteCachedRegion,
                                    onCachePresetWeather = viewModel::cachePresetWeather,
                                    onCacheCoordinatesWeather = viewModel::cacheWildernessWeather,
                                    onDeleteCachedWeather = viewModel::deleteCachedWeather,
                                    onSuggestAreas = viewModel::suggestSightseeingAreas,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsBottomSheet(
            prefs = prefs,
            strings = strings,
            isGuest = isGuest,
            userEmail = currentUser?.email,
            onSetDarkMode = viewModel::setDarkMode,
            onSetLanguage = viewModel::setLanguage,
            onSetOfflineMode = viewModel::setOfflineMode,
            onSetRareAlerts = viewModel::setRareAlertsEnabled,
            onSignInWithGoogle = triggerGoogleSignIn,
            onSignOut = {
                showSettings = false
                signOutUser(credentialManager = credentialManager, scope = scope)
            },
            onDismiss = { showSettings = false }
        )
    }
}
