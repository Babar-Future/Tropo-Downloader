package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ads.RewardedAdManager
import com.example.ui.MainViewModel
import com.example.ui.components.FullscreenPlayerDialog
import com.example.ui.screens.GrabScreen
import com.example.ui.screens.InfoScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.ClipVaultTheme
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.CrimsonPulseDark
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateText

const val ROUTE_GRAB = "grab"
const val ROUTE_VAULT = "vault"
const val ROUTE_INFO = "info"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private lateinit var rewardedAdManager: RewardedAdManager

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        rewardedAdManager = RewardedAdManager(applicationContext).apply {
            initializeAndPreload()
        }
        handleShareIntent(intent)

        setContent {
            ClipVaultTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                val useRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
                ClipVaultApp(
                    viewModel = viewModel,
                    adManager = rewardedAdManager,
                    onRequestDownloadWithAd = { requiredAdCount ->
                        rewardedAdManager.showVideoAdsBeforeDownload(
                            activity = this@MainActivity,
                            requiredAdCount = requiredAdCount,
                            onAllAdsCompleted = {
                                viewModel.startDownload()
                            },
                            onAdDismissedEarly = { completed, required ->
                                if (required > 1) {
                                    viewModel.notifyMessage(
                                        "Watch all $required video ads to unlock 4K download ($completed/$required completed)."
                                    )
                                } else {
                                    viewModel.notifyMessage(
                                        "Watch the full video ad to start your download."
                                    )
                                }
                            },
                            onAdUnavailableFallback = {
                                viewModel.startDownload()
                            }
                        )
                    },
                    useNavigationRail = useRail
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                viewModel.handleIncomingSharedText(shared)
            }
        }
    }
}

@Composable
private fun ClipVaultApp(
    viewModel: MainViewModel,
    adManager: RewardedAdManager,
    onRequestDownloadWithAd: (requiredAdCount: Int) -> Unit,
    useNavigationRail: Boolean
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val resolveState by viewModel.resolveState.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val filteredDownloads by viewModel.filteredDownloads.collectAsStateWithLifecycle()
    val vaultFilter by viewModel.vaultFilter.collectAsStateWithLifecycle()
    val activeCount by viewModel.activeDownloadCount.collectAsStateWithLifecycle()
    val fullscreenVideo by viewModel.fullscreenVideo.collectAsStateWithLifecycle()
    val directoryConfig by viewModel.directoryConfig.collectAsStateWithLifecycle()
    val isPreparingAd by adManager.isPreparingAd.collectAsStateWithLifecycle()
    val adProgressLabel by adManager.adProgressLabel.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val tabs = listOf(
        NavTab(
            route = ROUTE_GRAB,
            labelRes = R.string.nav_grab,
            selectedIcon = Icons.Rounded.DownloadForOffline,
            unselectedIcon = Icons.Outlined.DownloadForOffline,
            testTag = "nav_tab_grab"
        ),
        NavTab(
            route = ROUTE_VAULT,
            labelRes = R.string.nav_vault,
            selectedIcon = Icons.Rounded.VideoLibrary,
            unselectedIcon = Icons.Outlined.VideoLibrary,
            testTag = "nav_tab_vault"
        ),
        NavTab(
            route = ROUTE_INFO,
            labelRes = R.string.nav_info,
            selectedIcon = Icons.Rounded.Info,
            unselectedIcon = Icons.Outlined.Info,
            testTag = "nav_tab_info"
        )
    )

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianSurfaceElevated,
                    contentColor = AlabasterText,
                    actionColor = CyanPulse
                )
            }
        },
        bottomBar = {
            if (!useNavigationRail) {
                NavigationBar(
                    containerColor = ObsidianSurface,
                    tonalElevation = 0.dp
                ) {
                    tabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToRoute(tab.route) },
                            icon = {
                                TabBadgeIcon(
                                    tab = tab,
                                    selected = selected,
                                    activeCount = activeCount
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CrimsonPulse,
                                selectedTextColor = AlabasterText,
                                indicatorColor = CrimsonPulseDark,
                                unselectedIconColor = SlateText,
                                unselectedTextColor = SlateText
                            ),
                            modifier = Modifier.testTag(tab.testTag)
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
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    tabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToRoute(tab.route) },
                            icon = {
                                TabBadgeIcon(
                                    tab = tab,
                                    selected = selected,
                                    activeCount = activeCount
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = CrimsonPulse,
                                selectedTextColor = AlabasterText,
                                indicatorColor = CrimsonPulseDark,
                                unselectedIconColor = SlateText,
                                unselectedTextColor = SlateText
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(ObsidianVoid)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_GRAB
                ) {
                    composable(ROUTE_GRAB) {
                        GrabScreen(
                            urlInput = urlInput,
                            resolveState = resolveState,
                            sampleClips = viewModel.sampleClips,
                            activeDownloadCount = activeCount,
                            isPreparingAd = isPreparingAd,
                            adProgressLabel = adProgressLabel,
                            onUrlChanged = viewModel::onUrlChanged,
                            onClearInput = viewModel::clearInput,
                            onInspectUrl = viewModel::inspectUrl,
                            onSelectOption = viewModel::selectStreamOption,
                            onStartDownload = onRequestDownloadWithAd,
                            onOpenFullscreenPreview = viewModel::openFullscreenPreview,
                            onNavigateToVault = { navigateToRoute(ROUTE_VAULT) }
                        )
                    }

                    composable(ROUTE_VAULT) {
                        VaultScreen(
                            downloads = filteredDownloads,
                            allCount = allDownloads.size,
                            selectedFilter = vaultFilter,
                            saveLocationLabel = directoryConfig.displayPath,
                            onFilterSelected = viewModel::setVaultFilter,
                            onCancelDownload = viewModel::cancelDownload,
                            onRetryDownload = viewModel::retryDownload,
                            onDeleteDownload = viewModel::deleteDownload,
                            onPlaySavedVideo = { item ->
                                val uri = item.localUri
                                if (!uri.isNullOrBlank()) {
                                    viewModel.openFullscreenPreview(
                                        title = item.title,
                                        subtitle = item.qualityLabel,
                                        uriString = uri
                                    )
                                }
                            },
                            onNavigateToGrab = { navigateToRoute(ROUTE_GRAB) }
                        )
                    }

                    composable(ROUTE_INFO) {
                        InfoScreen(
                            directoryConfig = directoryConfig,
                            onSelectDefaultMedia = viewModel::selectDefaultMediaDirectory,
                            onSelectDownloadsFolder = viewModel::selectDownloadsDirectory,
                            onSelectCustomFolder = viewModel::selectCustomDirectory,
                            onShowMessage = viewModel::notifyMessage
                        )
                    }
                }
            }
        }
    }

    fullscreenVideo?.let { video ->
        FullscreenPlayerDialog(
            title = video.title,
            subtitle = video.subtitle,
            uriString = video.uriString,
            onDismiss = viewModel::closeFullscreenPreview
        )
    }
}

@Composable
private fun TabBadgeIcon(
    tab: NavTab,
    selected: Boolean,
    activeCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab.route == ROUTE_VAULT && activeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = CyanPulse,
                    contentColor = ObsidianVoid
                ) {
                    Text(text = activeCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(tab.labelRes)
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(tab.labelRes)
        )
    }
}
