package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.local.LocalPreferences
import com.example.data.model.AsyncState
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.GeminiRepository
import com.example.data.repository.WeatherRepository
import com.example.service.NotificationChannels
import com.example.ui.components.AminaBackground
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.AminaAITheme
import com.example.ui.theme.AminaTheme
import com.example.viewmodel.AminaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

object AminaRoutes {
    const val HOME = "home"
    const val VOICE = "voice"
    const val CHAT = "chat"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestination(AminaRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AminaRoutes.VOICE, R.string.nav_voice, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_voice"),
    NavDestination(AminaRoutes.CHAT, R.string.nav_chat, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    NavDestination(AminaRoutes.LIBRARY, R.string.nav_library, Icons.Filled.Layers, Icons.Outlined.Layers, "nav_library"),
    NavDestination(AminaRoutes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {

    private val pendingRoute = mutableStateOf<String?>(null)
    private val pendingAutoListen = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        NotificationChannels.ensureAll(this)
        handleIncomingIntent(intent)
        enableEdgeToEdge()

        setContent {
            val localPrefs = remember { LocalPreferences(applicationContext) }
            val localTheme by localPrefs.themeMode.collectAsStateWithLifecycle(initialValue = "DARK")
            var activeTheme by remember { mutableStateOf(localTheme) }
            LaunchedEffect(localTheme) { activeTheme = localTheme }

            AminaAITheme(themeMode = activeTheme) {
                AminaAppRoot(
                    localPrefs = localPrefs,
                    initialRoute = pendingRoute.value,
                    autoListen = pendingAutoListen.value,
                    onConsumeIntent = {
                        pendingRoute.value = null
                        pendingAutoListen.value = false
                    },
                    onThemeChanged = { activeTheme = it }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        pendingRoute.value = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        pendingAutoListen.value = intent?.getBooleanExtra(EXTRA_AUTO_LISTEN, false) == true
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
        const val EXTRA_AUTO_LISTEN = "extra_auto_listen"
    }
}

@Composable
private fun AminaAppRoot(
    localPrefs: LocalPreferences,
    initialRoute: String?,
    autoListen: Boolean,
    onConsumeIntent: () -> Unit,
    onThemeChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {}
        )
        delay(1350L)
        showSplash = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentUser == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val user = currentUser!!
            val uid = user.uid
            key(uid) {
                AminaAuthenticatedShell(
                    user = user,
                    uid = uid,
                    localPrefs = localPrefs,
                    initialRoute = initialRoute,
                    autoListen = autoListen,
                    onConsumeIntent = onConsumeIntent,
                    onThemeChanged = onThemeChanged,
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }

        SplashScreen(visible = showSplash)
    }
}

@Composable
private fun AminaAuthenticatedShell(
    user: FirebaseUser,
    uid: String,
    localPrefs: LocalPreferences,
    initialRoute: String?,
    autoListen: Boolean,
    onConsumeIntent: () -> Unit,
    onThemeChanged: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: AminaViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                AminaViewModel(
                    appContext = context.applicationContext,
                    firestoreRepo = FirestoreRepository(context.applicationContext),
                    geminiRepo = GeminiRepository(),
                    weatherRepo = WeatherRepository(),
                    localPrefs = localPrefs,
                    displayNameFallback = user.displayName ?: "Friend"
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? AsyncState.Success)?.data
    LaunchedEffect(profile?.themeMode) {
        profile?.themeMode?.let(onThemeChanged)
    }

    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val remindersState by vm.remindersState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val savedNotesState by vm.savedNotesState.collectAsStateWithLifecycle()
    val weatherState by vm.weatherState.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val voiceTurns by vm.voiceTurns.collectAsStateWithLifecycle()
    val voiceThinking by vm.voiceThinking.collectAsStateWithLifecycle()
    val voiceError by vm.voiceError.collectAsStateWithLifecycle()
    val voiceState by vm.voiceEngineState.collectAsStateWithLifecycle()
    val voiceAmp by vm.voiceAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val engineError by vm.voiceEngine.errorMessage.collectAsStateWithLifecycle()
    val availableVoices by vm.availableVoices.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusBanner()
        }
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: AminaRoutes.HOME
    var libraryInitialTab by remember { mutableIntStateOf(0) }
    var voiceAutoStart by remember { mutableStateOf(false) }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(AminaRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(initialRoute, autoListen) {
        if (initialRoute != null) {
            if (initialRoute == AminaRoutes.VOICE && autoListen) {
                voiceAutoStart = true
            }
            navigateTo(initialRoute)
            onConsumeIntent()
        }
    }

    val colors = AminaTheme.colors

    AminaBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = colors.backgroundBottom.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = colors.backgroundBottom.copy(alpha = 0.94f),
                                tonalElevation = 0.dp
                            ) {
                                TopDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.accentCyan,
                                            selectedTextColor = colors.accentCyan,
                                            indicatorColor = colors.accentCyan.copy(alpha = 0.16f),
                                            unselectedIconColor = colors.textMuted,
                                            unselectedTextColor = colors.textMuted
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = AminaRoutes.HOME,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        composable(AminaRoutes.HOME) {
                            HomeScreen(
                                profile = profile,
                                weatherState = weatherState,
                                tasksState = tasksState,
                                remindersState = remindersState,
                                wakeWordEnabled = profile?.wakeWordEnabled == true,
                                onOpenVoice = {
                                    voiceAutoStart = true
                                    navigateTo(AminaRoutes.VOICE)
                                },
                                onOpenChatWithMode = { mode ->
                                    vm.setMode(mode)
                                    navigateTo(AminaRoutes.CHAT)
                                },
                                onOpenLibraryTab = { tab ->
                                    libraryInitialTab = tab
                                    navigateTo(AminaRoutes.LIBRARY)
                                },
                                onToggleTask = vm::toggleTask,
                                onRefreshWeather = { vm.refreshWeather() },
                                onFetchWeatherCoords = vm::refreshWeatherByCoords
                            )
                        }
                        composable(AminaRoutes.VOICE) {
                            VoiceScreen(
                                profile = profile,
                                voiceState = voiceState,
                                amplitude = voiceAmp,
                                partialTranscript = partialTranscript,
                                isThinking = voiceThinking,
                                errorMessage = voiceError,
                                engineErrorMessage = engineError,
                                turns = voiceTurns,
                                autoStartListening = voiceAutoStart,
                                onAutoStartConsumed = { voiceAutoStart = false },
                                onStartListening = vm::startVoiceListening,
                                onPauseOrResume = vm::pauseOrResumeVoice,
                                onStopAll = vm::stopVoiceAll,
                                onRestart = vm::restartVoiceSession,
                                onToggleContinuous = { vm.updateProfileField(mapOf("continuousVoice" to it), null) },
                                onToggleWakeWord = vm::setWakeWordEnabled,
                                onCycleLanguage = vm::setLanguage
                            )
                        }
                        composable(AminaRoutes.CHAT) {
                            ChatScreen(
                                composerState = chatState,
                                messagesState = messagesState,
                                conversationsState = conversationsState,
                                onSetMode = vm::setMode,
                                onAttachImage = vm::attachImage,
                                onSendMessage = { vm.sendChatMessage(it) },
                                onRetry = vm::retryLastChat,
                                onStopGenerating = vm::stopGenerating,
                                onNewChat = { vm.startNewChat(chatState.mode) },
                                onOpenConversation = vm::openConversation,
                                onSpeakMessage = vm::speakText,
                                onSaveMessage = vm::saveMessageToLibrary
                            )
                        }
                        composable(AminaRoutes.LIBRARY) {
                            LibraryScreen(
                                initialTab = libraryInitialTab,
                                conversationsState = conversationsState,
                                tasksState = tasksState,
                                remindersState = remindersState,
                                memoriesState = memoriesState,
                                savedNotesState = savedNotesState,
                                onOpenConversation = { convId ->
                                    vm.openConversation(convId)
                                    navigateTo(AminaRoutes.CHAT)
                                },
                                onDeleteConversation = vm::deleteConversation,
                                onTogglePinConversation = vm::toggleConversationPin,
                                onAddTask = vm::addTask,
                                onToggleTask = vm::toggleTask,
                                onDeleteTask = vm::deleteTask,
                                onAddReminder = vm::addReminder,
                                onToggleReminder = vm::toggleReminder,
                                onDeleteReminder = vm::deleteReminder,
                                onAddMemory = vm::addMemory,
                                onToggleMemory = vm::toggleMemory,
                                onDeleteMemory = vm::deleteMemory,
                                onDeleteNote = vm::deleteSavedNote
                            )
                        }
                        composable(AminaRoutes.SETTINGS) {
                            SettingsScreen(
                                user = user,
                                profile = profile,
                                availableVoices = availableVoices,
                                onSetTheme = vm::setThemeMode,
                                onSetLanguage = vm::setLanguage,
                                onUpdateProfile = vm::updateProfileField,
                                onSetWakeWord = vm::setWakeWordEnabled,
                                onTestVoice = vm::speakText,
                                onRefreshWeatherCity = { vm.refreshWeather(it) },
                                onClearChats = vm::clearAllChats,
                                onClearMemories = vm::clearAllMemories,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
