package com.aistudio.birthdayautopilot.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aistudio.birthdayautopilot.data.AccountDeleteResult
import com.aistudio.birthdayautopilot.data.BirthdayRepository
import com.aistudio.birthdayautopilot.data.FirebaseAiService
import com.aistudio.birthdayautopilot.data.GeminiChatService
import com.aistudio.birthdayautopilot.data.LyriaMusicService
import com.aistudio.birthdayautopilot.data.PreferencesStore
import com.aistudio.birthdayautopilot.data.attemptAutoSignIn
import com.aistudio.birthdayautopilot.data.deleteFirebaseAuthUserAndSignOut
import com.aistudio.birthdayautopilot.data.signOutGoogle
import com.aistudio.birthdayautopilot.reminders.ReminderAlarmScheduler
import com.aistudio.birthdayautopilot.ui.screens.AuthScreen
import com.aistudio.birthdayautopilot.ui.screens.CalendarScreen
import com.aistudio.birthdayautopilot.ui.screens.ChatScreen
import com.aistudio.birthdayautopilot.ui.screens.DashboardScreen
import com.aistudio.birthdayautopilot.ui.screens.HistoryScreen
import com.aistudio.birthdayautopilot.ui.screens.MessageStudioScreen
import com.aistudio.birthdayautopilot.ui.screens.MusicStudioScreen
import com.aistudio.birthdayautopilot.ui.screens.OnboardingScreen
import com.aistudio.birthdayautopilot.ui.screens.PeopleScreen
import com.aistudio.birthdayautopilot.ui.screens.PersonFormScreen
import com.aistudio.birthdayautopilot.ui.screens.SettingsScreen
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.BirthdayViewModel
import com.aistudio.birthdayautopilot.ui.viewmodel.ChatViewModel
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.MusicStudioViewModel
import com.aistudio.birthdayautopilot.ui.viewmodel.UiEvent
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class ShellTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val SHELL_TABS = listOf(
    ShellTab(DashboardRoute, "Today", Icons.Rounded.Today, Icons.Outlined.Today, "tab_today"),
    ShellTab(PeopleRoute, "People", Icons.Rounded.People, Icons.Outlined.PeopleOutline, "tab_people"),
    ShellTab(CalendarRoute, "Calendar", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "tab_calendar"),
    ShellTab(ChatRoute, "Chat", Icons.Rounded.Forum, Icons.Outlined.Forum, "tab_chat"),
    ShellTab(HistoryRoute, "Activity", Icons.Rounded.History, Icons.Outlined.History, "tab_activity"),
)

@Composable
fun BirthdayAutopilotApp(
    preferencesStore: PreferencesStore,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var checkedAutoSignIn by remember { mutableStateOf(currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkedAutoSignIn = true
                },
                onUnauthenticated = {
                    checkedAutoSignIn = true
                },
            )
        }
    }

    val onboardingCompleted by preferencesStore.onboardingCompleted.collectAsStateWithLifecycle(initialValue = null)
    val followSystemTheme by preferencesStore.followSystemTheme.collectAsStateWithLifecycle(initialValue = true)
    val useDarkTheme by preferencesStore.useDarkTheme.collectAsStateWithLifecycle(initialValue = false)

    val user = currentUser
    when {
        user == null && !checkedAutoSignIn -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.appColors.background) {
                Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        user == null -> {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
        onboardingCompleted == null -> {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.appColors.background) {
                Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        onboardingCompleted == false -> {
            OnboardingScreen(
                isReplay = false,
                onFinish = {
                    scope.launch { preferencesStore.setOnboardingCompleted(true) }
                },
            )
        }
        else -> {
            val uid = user.uid
            key(uid) {
                val repository = remember(uid) { BirthdayRepository(context.applicationContext) }
                val aiService = remember(uid) { FirebaseAiService() }
                val musicService = remember(uid) { LyriaMusicService(context.applicationContext) }
                val chatService = remember(uid) { GeminiChatService() }
                val viewModel: BirthdayViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            BirthdayViewModel(
                                repository = repository,
                                aiService = aiService,
                                appContext = context.applicationContext,
                            )
                        }
                    },
                )
                val musicViewModel: MusicStudioViewModel = viewModel(
                    key = "music_$uid",
                    factory = viewModelFactory {
                        initializer { MusicStudioViewModel(musicService) }
                    },
                )
                val chatViewModel: ChatViewModel = viewModel(
                    key = "chat_$uid",
                    factory = viewModelFactory {
                        initializer { ChatViewModel(chatService) }
                    },
                )
                AuthenticatedShell(
                    viewModel = viewModel,
                    musicViewModel = musicViewModel,
                    chatViewModel = chatViewModel,
                    preferencesStore = preferencesStore,
                    followSystemTheme = followSystemTheme,
                    useDarkTheme = useDarkTheme,
                    onSignOut = {
                        viewModel.clearLocalReminders()
                        musicService.clearCachedTracks()
                        signOutGoogle(credentialManager, scope) {
                            currentUser = null
                        }
                    },
                    onDeleteAccount = { onError ->
                        viewModel.deleteAllCloudData(
                            onSuccess = {
                                scope.launch {
                                    preferencesStore.clearAll()
                                    musicService.clearCachedTracks()
                                    ReminderAlarmScheduler.clearCache(context.applicationContext)
                                    val authRes = deleteFirebaseAuthUserAndSignOut(credentialManager)
                                    if (authRes is AccountDeleteResult.Error) {
                                        onError(authRes.message)
                                    } else {
                                        currentUser = null
                                    }
                                }
                            },
                            onFailure = onError,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    viewModel: BirthdayViewModel,
    musicViewModel: MusicStudioViewModel,
    chatViewModel: ChatViewModel,
    preferencesStore: PreferencesStore,
    followSystemTheme: Boolean,
    useDarkTheme: Boolean,
    onSignOut: () -> Unit,
    onDeleteAccount: (onError: (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val mainState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()

    val readyState = mainState as? MainUiState.Ready
    LaunchedEffect(readyState?.people, readyState?.settings) {
        readyState?.let { viewModel.syncReminderSchedule(it.people, it.settings) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.undoPerson != null) "Undo" else null,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoPerson != null) {
                        viewModel.undoDelete(event.undoPerson)
                    }
                }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val dest = backStackEntry?.destination
    val isShellRoute = dest != null && SHELL_TABS.any { dest.hasRoute(it.route::class) }
    val showFab = dest != null && (dest.hasRoute(DashboardRoute::class) || dest.hasRoute(PeopleRoute::class))

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp
        val palette = MaterialTheme.appColors

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isShellRoute) {
                NavigationRail(containerColor = palette.surface) {
                    Spacer(Modifier.height(16.dp))
                    SHELL_TABS.forEach { tab ->
                        val selected = dest.hasRoute(tab.route::class)
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(DashboardRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                containerColor = palette.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (showFab && mainState is MainUiState.Ready) {
                        FloatingActionButton(
                            onClick = { navController.navigate(PersonFormRoute()) },
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                            modifier = Modifier.testTag("add_person_fab"),
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = "Add birthday")
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && isShellRoute) {
                        NavigationBar(containerColor = palette.surface) {
                            SHELL_TABS.forEach { tab ->
                                val selected = dest.hasRoute(tab.route::class)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                when (val state = mainState) {
                    is MainUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(innerPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is MainUiState.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Could not load your birthdays", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(state.message, textAlign = TextAlign.Center, color = palette.textSecondary)
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.retryLoad() },
                                    modifier = Modifier.testTag("error_retry_button"),
                                ) {
                                    Text("Retry")
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = onSignOut) {
                                    Text("Sign out")
                                }
                            }
                        }
                    }
                    is MainUiState.Ready -> {
                        NavHost(
                            navController = navController,
                            startDestination = DashboardRoute,
                            modifier = Modifier.padding(innerPadding),
                        ) {
                            composable<DashboardRoute> {
                                DashboardScreen(
                                    state = state,
                                    onAddPerson = { navController.navigate(PersonFormRoute()) },
                                    onOpenCalendar = {
                                        navController.navigate(CalendarRoute) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenPeople = {
                                        navController.navigate(PeopleRoute) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onOpenStudio = { bId, pId ->
                                        navController.navigate(MessageStudioRoute(birthdayId = bId, personId = pId))
                                    },
                                    onEditPerson = { pId ->
                                        navController.navigate(PersonFormRoute(personId = pId))
                                    },
                                    onOpenChat = {
                                        navController.navigate(ChatRoute) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenMusicStudio = {
                                        navController.navigate(MusicStudioRoute())
                                    },
                                )
                            }
                            composable<PeopleRoute> {
                                PeopleScreen(
                                    state = state,
                                    onAddPerson = { navController.navigate(PersonFormRoute()) },
                                    onEditPerson = { pId -> navController.navigate(PersonFormRoute(personId = pId)) },
                                    onDeletePerson = { person -> viewModel.deletePerson(person) },
                                    onOpenStudioForPerson = { bId, pId ->
                                        navController.navigate(MessageStudioRoute(birthdayId = bId, personId = pId))
                                    },
                                    onLoadDeviceContacts = { viewModel.loadDeviceContacts(state.people) },
                                    onParseCsv = { raw ->
                                        val preview = viewModel.parseCsv(raw, state.people)
                                        preview.candidates to preview.errorMessage
                                    },
                                    onImportPeople = { viewModel.importCandidates(it) },
                                    onExportCsv = { viewModel.exportCsvAndShare(context, state.people) },
                                )
                            }
                            composable<CalendarRoute> {
                                CalendarScreen(
                                    state = state,
                                    onOpenStudio = { bId, pId ->
                                        navController.navigate(MessageStudioRoute(birthdayId = bId, personId = pId))
                                    },
                                )
                            }
                            composable<HistoryRoute> {
                                HistoryScreen(
                                    state = state,
                                    onOpenStudio = { bId, pId ->
                                        navController.navigate(MessageStudioRoute(birthdayId = bId, personId = pId))
                                    },
                                    onCopiedMessage = {
                                        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard.") }
                                    },
                                )
                            }
                            composable<PersonFormRoute> { entry ->
                                val route = entry.toRoute<PersonFormRoute>()
                                val existing = state.people.firstOrNull { it.id == route.personId }
                                PersonFormScreen(
                                    existingPerson = existing,
                                    onSave = { person ->
                                        viewModel.savePerson(person) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable<MessageStudioRoute> { entry ->
                                val route = entry.toRoute<MessageStudioRoute>()
                                MessageStudioScreen(
                                    birthdayId = route.birthdayId,
                                    personId = route.personId,
                                    state = state,
                                    viewModel = viewModel,
                                    onEditPerson = { pId ->
                                        navController.navigate(PersonFormRoute(personId = pId))
                                    },
                                    onBack = { navController.popBackStack() },
                                    onOpenHistory = {
                                        navController.navigate(HistoryRoute) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onCreateSong = { pId ->
                                        navController.navigate(MusicStudioRoute(personId = pId))
                                    },
                                )
                            }
                            composable<ChatRoute> {
                                ChatScreen(
                                    people = state.people,
                                    userTimezone = state.settings.userTimezone ?: java.util.TimeZone.getDefault().id,
                                    viewModel = chatViewModel,
                                    onOpenMusicStudio = { pId ->
                                        navController.navigate(MusicStudioRoute(personId = pId))
                                    },
                                    onCopiedMessage = {
                                        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard.") }
                                    },
                                )
                            }
                            composable<MusicStudioRoute> { entry ->
                                val route = entry.toRoute<MusicStudioRoute>()
                                MusicStudioScreen(
                                    initialPersonId = route.personId,
                                    people = state.people,
                                    userTimezone = state.settings.userTimezone ?: java.util.TimeZone.getDefault().id,
                                    viewModel = musicViewModel,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable<SettingsRoute> {
                                SettingsScreen(
                                    state = state,
                                    followSystemTheme = followSystemTheme,
                                    useDarkTheme = useDarkTheme,
                                    onChangeTheme = { follow, dark ->
                                        scope.launch { preferencesStore.setThemePreference(follow, dark) }
                                    },
                                    onUpdateSettings = { viewModel.saveSettings(it) },
                                    onTestNotification = { viewModel.sendTestNotification() },
                                    onExportJson = { viewModel.exportJsonAndShare(context, state) },
                                    onReplayOnboarding = { navController.navigate(OnboardingRoute(isReplay = true)) },
                                    onSignOut = onSignOut,
                                    onDeleteAccount = onDeleteAccount,
                                    isDeletingAccount = isDeletingAccount,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                            composable<OnboardingRoute> { entry ->
                                val route = entry.toRoute<OnboardingRoute>()
                                OnboardingScreen(
                                    isReplay = route.isReplay,
                                    onFinish = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
