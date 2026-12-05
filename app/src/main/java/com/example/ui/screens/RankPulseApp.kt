package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.NetworkMonitor
import com.example.data.local.OfflinePdfManager
import com.example.data.remote.ExamRepository
import com.example.data.remote.authStateFlow
import com.example.data.remote.signOut
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PdfReaderScreen
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val HOME = "home"
    const val TESTS = "tests"
    const val LIBRARY = "library"
    const val DOUBTS = "doubts"
    const val RANK = "rank"
    const val ADMIN = "admin"
    const val TEST_RUNNER = "test_runner"
    const val TEST_RESULT = "test_result"
    const val PDF_READER = "pdf_reader"
    const val SUBSCRIPTION = "subscription"
    const val NOTIFICATIONS = "notifications"
}

private data class NavDest(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AppContent() {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShell(
                currentUserId = uid,
                initialDisplayName = user.displayName ?: "Aspirant",
                initialEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    initialDisplayName: String,
    initialEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = ExamRepository(db),
                    appDb = AppDatabase.getInstance(app),
                    pdfManager = OfflinePdfManager(app),
                    networkMonitor = NetworkMonitor(app),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    initialEmail = initialEmail
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val testsState by viewModel.testsState.collectAsStateWithLifecycle()
    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.attemptsState.collectAsStateWithLifecycle()
    val ranksState by viewModel.publicRanksState.collectAsStateWithLifecycle()
    val doubtsState by viewModel.doubtsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val paymentSettings by viewModel.paymentSettingsState.collectAsStateWithLifecycle()
    val subscriptionPlans by viewModel.subscriptionPlansState.collectAsStateWithLifecycle()

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val previewAsStudent by viewModel.previewAsStudent.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val offlineMaterials by viewModel.offlineMaterials.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val activeTestSession by viewModel.activeTestSession.collectAsStateWithLifecycle()
    val lastCompletedTest by viewModel.lastCompletedTest.collectAsStateWithLifecycle()
    val pdfViewerSession by viewModel.pdfViewerSession.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val tests = (testsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val leaderboard = (ranksState as? UiState.Success)?.data.orEmpty()
    val doubts = (doubtsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val adminUsers = (adminUsersState as? UiState.Success)?.data.orEmpty()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var libraryInitialTab by remember { mutableIntStateOf(0) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    val showAdminTab = isAdmin && !previewAsStudent
    val navItems = remember(showAdminTab) {
        buildList {
            add(NavDest(Routes.HOME, "Home", Icons.Default.Home))
            add(NavDest(Routes.TESTS, "Tests", Icons.Default.Quiz))
            add(NavDest(Routes.LIBRARY, "Library", Icons.Default.MenuBook))
            add(NavDest(Routes.DOUBTS, "Doubts", Icons.Default.PhotoCamera))
            add(NavDest(Routes.RANK, "Rank", Icons.Default.Leaderboard))
            if (showAdminTab) {
                add(NavDest(Routes.ADMIN, "Admin", Icons.Default.AdminPanelSettings))
            }
        }
    }
    val showPrimaryNav = currentRoute in navItems.map { it.route }

    fun navigatePrimary(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showPrimaryNav && !useRail) {
                    NavigationBar {
                        navItems.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigatePrimary(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) }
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
                if (showPrimaryNav && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigatePrimary(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OfflineBanner(isOnline = isOnline)
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME
                        ) {
                            composable(Routes.HOME) {
                                HomeScreen(
                                    profile = profile,
                                    isAdmin = isAdmin,
                                    previewAsStudent = previewAsStudent,
                                    tests = tests,
                                    attempts = attempts,
                                    notifications = notifications,
                                    offlineMaterials = offlineMaterials,
                                    paymentSettings = paymentSettings,
                                    onNavigateTests = { navigatePrimary(Routes.TESTS) },
                                    onNavigateLibrary = {
                                        libraryInitialTab = 0
                                        navigatePrimary(Routes.LIBRARY)
                                    },
                                    onNavigateOffline = {
                                        libraryInitialTab = 2
                                        navigatePrimary(Routes.LIBRARY)
                                    },
                                    onNavigateDoubts = { navigatePrimary(Routes.DOUBTS) },
                                    onNavigateSubscription = { navController.navigate(Routes.SUBSCRIPTION) },
                                    onNavigateNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                    onNavigateAdmin = { navigatePrimary(Routes.ADMIN) },
                                    onTogglePreviewStudent = viewModel::togglePreviewAsStudent,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }

                            composable(Routes.TESTS) {
                                TestsScreen(
                                    tests = tests,
                                    profile = profile,
                                    isAdminView = showAdminTab,
                                    onStartTest = { test ->
                                        viewModel.startTest(test) {
                                            navController.navigate(Routes.TEST_RUNNER)
                                        }
                                    },
                                    onUpgradePass = { navController.navigate(Routes.SUBSCRIPTION) },
                                    onOpenAdmin = { navigatePrimary(Routes.ADMIN) }
                                )
                            }

                            composable(Routes.LIBRARY) {
                                MaterialsScreen(
                                    materials = materials,
                                    offlineMaterials = offlineMaterials,
                                    bookmarks = bookmarks,
                                    profile = profile,
                                    isAdminView = showAdminTab,
                                    initialTab = libraryInitialTab,
                                    onOpenMaterial = { mat ->
                                        viewModel.openMaterialPdf(mat) {
                                            navController.navigate(Routes.PDF_READER)
                                        }
                                    },
                                    onSaveOffline = viewModel::saveMaterialOffline,
                                    onOpenOffline = { offline ->
                                        viewModel.openOfflineMaterial(offline) {
                                            navController.navigate(Routes.PDF_READER)
                                        }
                                    },
                                    onRemoveOffline = viewModel::removeOfflineMaterial,
                                    onToggleBookmark = { mat ->
                                        viewModel.toggleBookmark(
                                            itemId = mat.id,
                                            itemType = "MATERIAL",
                                            title = mat.title,
                                            subtitle = "${mat.categoryEnum.label} • ${mat.year}"
                                        )
                                    },
                                    onUpgradePass = { navController.navigate(Routes.SUBSCRIPTION) }
                                )
                            }

                            composable(Routes.DOUBTS) {
                                DoubtsScreen(
                                    doubts = doubts,
                                    pdfManager = viewModel.pdfManager,
                                    isBusy = isBusy,
                                    onSubmitDoubt = viewModel::submitDoubtWithUri
                                )
                            }

                            composable(Routes.RANK) {
                                ProgressRankScreen(
                                    attempts = attempts,
                                    leaderboard = leaderboard,
                                    currentUserId = currentUserId
                                )
                            }

                            composable(Routes.ADMIN) {
                                AdminControlScreen(
                                    viewModel = viewModel,
                                    tests = tests,
                                    materials = materials,
                                    doubts = doubts,
                                    payments = payments,
                                    paymentSettings = paymentSettings,
                                    users = adminUsers,
                                    notifications = notifications,
                                    isBusy = isBusy
                                )
                            }

                            composable(Routes.TEST_RUNNER) {
                                val session = activeTestSession
                                if (session == null) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    TestRunnerScreen(
                                        session = session,
                                        onTickTimer = viewModel::tickTestTimer,
                                        onSelectOption = viewModel::selectAnswer,
                                        onClearOption = viewModel::clearAnswer,
                                        onToggleReview = viewModel::toggleMarkForReview,
                                        onJumpToQuestion = viewModel::jumpToQuestion,
                                        onSubmitTest = {
                                            viewModel.submitActiveTest {
                                                navController.navigate(Routes.TEST_RESULT) {
                                                    popUpTo(Routes.TEST_RUNNER) { inclusive = true }
                                                }
                                            }
                                        },
                                        onExitTest = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable(Routes.TEST_RESULT) {
                                val summary = lastCompletedTest
                                if (summary != null) {
                                    TestResultScreen(
                                        summary = summary,
                                        rankingsFlow = viewModel.observeRankingsForTest(summary.test.id),
                                        currentUserId = currentUserId,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable(Routes.PDF_READER) {
                                val pdfSession = pdfViewerSession
                                if (pdfSession != null) {
                                    val isBookmarked = bookmarks.any { it.itemId == pdfSession.materialId }
                                    val matchingMat = materials.firstOrNull { it.id == pdfSession.materialId }
                                    PdfReaderScreen(
                                        session = pdfSession,
                                        pdfManager = viewModel.pdfManager,
                                        isBookmarked = isBookmarked,
                                        onToggleBookmark = {
                                            viewModel.toggleBookmark(
                                                itemId = pdfSession.materialId,
                                                itemType = "MATERIAL",
                                                title = pdfSession.title,
                                                subtitle = pdfSession.subtitle
                                            )
                                        },
                                        onSaveOffline = {
                                            if (matchingMat != null) {
                                                viewModel.saveMaterialOffline(matchingMat)
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            composable(Routes.SUBSCRIPTION) {
                                SubscriptionScreen(
                                    profile = profile,
                                    plans = subscriptionPlans,
                                    paymentSettings = paymentSettings,
                                    payments = payments,
                                    pdfManager = viewModel.pdfManager,
                                    isBusy = isBusy,
                                    onSubmitPayment = viewModel::submitManualPayment,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.NOTIFICATIONS) {
                                NotificationsScreen(
                                    notifications = notifications,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
