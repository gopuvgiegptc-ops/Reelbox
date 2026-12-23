package com.example

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ReelboxViewModel
import com.example.ui.components.AddStreamUrlDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ReelboxTheme

const val ROUTE_LIBRARY = "library"
const val ROUTE_HISTORY = "history"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_PLAYER = "player"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
    ),
    TopLevelDestination(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
    ),
    TopLevelDestination(
        route = ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
)

class MainActivity : ComponentActivity() {
    private val viewModel: ReelboxViewModel by viewModels()
    private val pendingVideoUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleIncomingIntent(intent)

        setContent {
            ReelboxTheme(darkTheme = true) {
                val incomingUri by pendingVideoUri
                ReelboxApp(
                    viewModel = viewModel,
                    incomingVideoUri = incomingUri,
                    onIncomingUriConsumed = { pendingVideoUri.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        viewModel.onHostPause()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            pendingVideoUri.value = intent.data
        }
    }
}

@Composable
private fun ReelboxApp(
    viewModel: ReelboxViewModel,
    incomingVideoUri: Uri?,
    onIncomingUriConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIBRARY

    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val historyVideos by viewModel.historyVideos.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val activeVideo by viewModel.activeVideo.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreen.collectAsStateWithLifecycle()
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showAddUrlDialog by remember { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.handlePickedLocalVideo(uri) {
                    navController.navigate(ROUTE_PLAYER) {
                        launchSingleTop = true
                    }
                }
            }
        },
    )

    LaunchedEffect(incomingVideoUri) {
        val uri = incomingVideoUri ?: return@LaunchedEffect
        viewModel.handlePickedLocalVideo(uri) {
            navController.navigate(ROUTE_PLAYER) {
                launchSingleTop = true
            }
        }
        onIncomingUriConsumed()
    }

    LaunchedEffect(userMessage) {
        val msg = userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    val isPlayerRoute = currentRoute == ROUTE_PLAYER
    val showMiniPlayer = !isPlayerRoute && activeVideo != null

    val openPlayerFor: (com.example.data.model.VideoItem) -> Unit = { video ->
        viewModel.openVideo(video)
        navController.navigate(ROUTE_PLAYER) {
            launchSingleTop = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isPlayerRoute) {
                Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                    if (showMiniPlayer) {
                        val progress = if (playbackState.durationMs > 0L) {
                            (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
                                .coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        MiniPlayerBar(
                            title = playbackState.currentVideoTitle.ifBlank { activeVideo?.title ?: "" },
                            isPlaying = playbackState.isPlaying,
                            progressFraction = progress,
                            onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                            onOpenPlayer = {
                                navController.navigate(ROUTE_PLAYER) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                    ) {
                        TopLevelDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val label = stringResource(destination.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_${destination.route}"),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_LIBRARY,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(
                    if (isPlayerRoute) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars),
                ),
        ) {
            composable(ROUTE_LIBRARY) {
                LibraryScreen(
                    uiState = libraryState,
                    activeVideoId = activeVideo?.id,
                    onPickLocalVideo = {
                        openDocumentLauncher.launch(arrayOf("video/*"))
                    },
                    onAddStreamUrl = { showAddUrlDialog = true },
                    onFilterSelected = viewModel::selectFilter,
                    onPlayVideo = openPlayerFor,
                    onDeleteVideo = viewModel::removeVideo,
                )
            }

            composable(ROUTE_HISTORY) {
                HistoryScreen(
                    historyVideos = historyVideos,
                    activeVideoId = activeVideo?.id,
                    onPlayVideo = openPlayerFor,
                    onClearHistory = viewModel::clearHistory,
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    preferences = preferences,
                    onAutoPlayChange = viewModel::setAutoPlayOnOpen,
                    onResumeChange = viewModel::setResumePosition,
                    onDefaultSpeedChange = viewModel::setDefaultSpeed,
                    onDefaultVolumeChange = viewModel::setDefaultVolume,
                )
            }

            composable(ROUTE_PLAYER) {
                PlayerScreen(
                    playerController = viewModel.playerController,
                    playbackState = playbackState,
                    activeVideo = activeVideo,
                    allVideos = libraryState.allVideos,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = viewModel::toggleFullscreen,
                    onExitFullscreen = { viewModel.setFullscreen(false) },
                    onSelectVideo = { viewModel.openVideo(it, forceAutoPlay = true) },
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    if (showAddUrlDialog) {
        AddStreamUrlDialog(
            onDismiss = { showAddUrlDialog = false },
            onConfirm = { url, title ->
                showAddUrlDialog = false
                viewModel.addAndPlayStreamUrl(url, title) {
                    navController.navigate(ROUTE_PLAYER) {
                        launchSingleTop = true
                    }
                }
            },
        )
    }
}
