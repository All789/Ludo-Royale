package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.auth.signOut
import com.example.data.firebase.LudoRepository
import com.example.data.local.SettingsRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalGameScreen
import com.example.ui.screens.OnlineGameScreen
import com.example.ui.screens.OnlineLobbyScreen
import com.example.ui.screens.SupportAndPolicyScreen
import com.example.ui.theme.LudoRoyaleTheme
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.LocalGameViewModel
import com.example.viewmodel.OnlineGameViewModel
import com.example.ui.components.InterstitialAdController
import com.google.android.gms.ads.MobileAds
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_AUTH = "auth"
const val ROUTE_SUPPORT = "support/{tab}"
const val ROUTE_LOCAL_GAME = "local_game"
const val ROUTE_ONLINE_LOBBY = "online_lobby"
const val ROUTE_ONLINE_GAME = "online_game/{roomId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MobileAds.initialize(appContext) {
                    CoroutineScope(Dispatchers.Main).launch {
                        InterstitialAdController.preload(appContext)
                    }
                }
            } catch (_: Throwable) { }
        }
        setContent {
            LudoRoyaleTheme {
                LudoAppRoot()
            }
        }
    }
}

@Composable
fun LudoAppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var openOnlineAfterAuth by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val uid = user?.uid
    val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Player 1"
    val userEmail = user?.email.orEmpty()

    key(uid ?: "guest") {
        LudoNavHost(
            currentUserId = uid,
            initialDisplayName = displayName,
            initialUserEmail = userEmail,
            openOnlineAfterAuth = openOnlineAfterAuth,
            onSetOpenOnlineAfterAuth = { openOnlineAfterAuth = it },
            onUserChanged = { currentUser = Firebase.auth.currentUser }
        )
    }
}

@Composable
private fun LudoNavHost(
    currentUserId: String?,
    initialDisplayName: String,
    initialUserEmail: String,
    openOnlineAfterAuth: Boolean,
    onSetOpenOnlineAfterAuth: (Boolean) -> Unit,
    onUserChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val sessionKey = currentUserId ?: "guest"

    LaunchedEffect(currentUserId, openOnlineAfterAuth) {
        if (currentUserId != null && openOnlineAfterAuth) {
            onSetOpenOnlineAfterAuth(false)
            navController.navigate(ROUTE_ONLINE_LOBBY) {
                launchSingleTop = true
            }
        }
    }

    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HomeViewModel(
                    repository = LudoRepository(db),
                    settingsRepository = SettingsRepository(app),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val localGameViewModel: LocalGameViewModel = viewModel(
        key = "local_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                LocalGameViewModel(
                    repository = LudoRepository(db),
                    settingsRepository = SettingsRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val preferences by homeViewModel.preferences.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                homeViewModel = homeViewModel,
                isAuthenticated = currentUserId != null,
                fallbackUserName = initialDisplayName,
                onStartLocalMatch = { players ->
                    localGameViewModel.startMatch(players, preferences.autoMoveSingleChoice)
                    navController.navigate(ROUTE_LOCAL_GAME)
                },
                onOpenOnlineLobby = {
                    if (currentUserId != null) {
                        navController.navigate(ROUTE_ONLINE_LOBBY)
                    } else {
                        onSetOpenOnlineAfterAuth(true)
                        navController.navigate(ROUTE_AUTH)
                    }
                },
                onOpenSupport = { initialTab ->
                    navController.navigate("support/$initialTab")
                },
                onSignInClick = {
                    onSetOpenOnlineAfterAuth(false)
                    navController.navigate(ROUTE_AUTH)
                },
                onSignOut = {
                    onSetOpenOnlineAfterAuth(false)
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }

        composable(ROUTE_AUTH) {
            AuthScreen(
                onAuthSuccess = {
                    onUserChanged()
                },
                onContinueAsGuest = {
                    onSetOpenOnlineAfterAuth(false)
                    navController.popBackStack()
                },
                onOpenPrivacyPolicy = {
                    navController.navigate("support/1")
                }
            )
        }

        composable(
            route = ROUTE_SUPPORT,
            arguments = listOf(navArgument("tab") { type = NavType.IntType })
        ) { backStackEntry ->
            val tab = backStackEntry.arguments?.getInt("tab") ?: 0
            SupportAndPolicyScreen(
                initialTab = tab,
                defaultSenderName = if (currentUserId != null) initialDisplayName else "",
                defaultSenderEmail = initialUserEmail,
                onBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_LOCAL_GAME) {
            LocalGameScreen(
                viewModel = localGameViewModel,
                preferences = preferences,
                onExitMatch = { navController.popBackStack() }
            )
        }

        composable(ROUTE_ONLINE_LOBBY) {
            if (currentUserId == null) {
                AuthScreen(
                    onAuthSuccess = onUserChanged,
                    onContinueAsGuest = {
                        onSetOpenOnlineAfterAuth(false)
                        navController.popBackStack(ROUTE_HOME, inclusive = false)
                    },
                    onOpenPrivacyPolicy = {
                        navController.navigate("support/1")
                    }
                )
            } else {
                OnlineLobbyScreen(
                    homeViewModel = homeViewModel,
                    onBack = { navController.popBackStack() },
                    onEnterRoom = { roomId ->
                        navController.navigate("online_game/$roomId")
                    }
                )
            }
        }

        composable(
            route = ROUTE_ONLINE_GAME,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId") ?: return@composable
            if (currentUserId == null) {
                AuthScreen(
                    onAuthSuccess = onUserChanged,
                    onContinueAsGuest = {
                        onSetOpenOnlineAfterAuth(false)
                        navController.popBackStack(ROUTE_HOME, inclusive = false)
                    },
                    onOpenPrivacyPolicy = {
                        navController.navigate("support/1")
                    }
                )
            } else {
                val onlineGameViewModel: OnlineGameViewModel = viewModel(
                    key = "${currentUserId}_$roomId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                            OnlineGameViewModel(
                                repository = LudoRepository(db),
                                currentUserId = currentUserId,
                                roomId = roomId
                            )
                        }
                    }
                )
                OnlineGameScreen(
                    viewModel = onlineGameViewModel,
                    currentUserId = currentUserId,
                    preferences = preferences,
                    onExitRoom = { navController.popBackStack() }
                )
            }
        }
    }
}
