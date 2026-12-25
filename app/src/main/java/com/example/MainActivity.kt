package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.VideoEntity
import com.example.ui.MainViewModel
import com.example.ui.components.DeleteWithSecretDialog
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsSheetScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.screens.WatchScreen
import com.example.ui.theme.YoutubeMsTheme

enum class MainTab { HOME, SHORTS, UPLOAD, EXPLORE, LIBRARY }

sealed interface OverlayDestination {
    data object None : OverlayDestination
    data class Watch(val videoId: String) : OverlayDestination
    data object Search : OverlayDestination
    data object Settings : OverlayDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            YoutubeMsTheme(darkTheme = prefs.isDarkTheme) {
                YoutubeMsApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun YoutubeMsApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val feedVideos by viewModel.filteredFeedVideos.collectAsStateWithLifecycle()
    val shorts by viewModel.shorts.collectAsStateWithLifecycle()
    val savedVideos by viewModel.savedVideos.collectAsStateWithLifecycle()
    val likedVideos by viewModel.likedVideos.collectAsStateWithLifecycle()
    val historyVideos by viewModel.historyVideos.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val deleteState by viewModel.deleteState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchTypeFilter by viewModel.searchTypeFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var overlay by remember { mutableStateOf<OverlayDestination>(OverlayDestination.None) }
    var initialShortId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun shareVideo(video: VideoEntity) {
        val shareText = "${video.title}\nYoutube MS অ্যাপে দেখুন!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "ভিডিও শেয়ার করুন"))
    }

    fun openVideo(video: VideoEntity) {
        if (video.isShort) {
            initialShortId = video.id
            overlay = OverlayDestination.None
            currentTab = MainTab.SHORTS
        } else {
            overlay = OverlayDestination.Watch(video.id)
        }
    }

    // All videos sync automatically with the built-in Google Sheet backend.

    // Full-screen overlay routes (Watch, Search, Settings)
    when (val dest = overlay) {
        is OverlayDestination.Watch -> {
            val activeVideo by viewModel.observeVideo(dest.videoId).collectAsStateWithLifecycle(initialValue = null)
            val video = activeVideo ?: allVideos.firstOrNull { it.id == dest.videoId }
            if (video != null) {
                val related = allVideos.filter { it.id != video.id && !it.isShort }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { padding ->
                    WatchScreen(
                        video = video,
                        relatedVideos = related,
                        observeComments = viewModel::observeComments,
                        onBack = { overlay = OverlayDestination.None },
                        onRecordView = viewModel::recordView,
                        onRefreshComments = viewModel::refreshComments,
                        onPostComment = viewModel::postComment,
                        onToggleLike = { viewModel.toggleLike(it.id) },
                        onToggleSave = { viewModel.toggleSave(it.id) },
                        onShare = ::shareVideo,
                        onRequestDelete = viewModel::requestDeleteVideo,
                        onRelatedClick = ::openVideo,
                        onTagClick = { tag ->
                            viewModel.submitSearch(tag)
                            overlay = OverlayDestination.Search
                        },
                        modifier = Modifier.padding(padding)
                    )
                }
            } else {
                overlay = OverlayDestination.None
            }
        }

        OverlayDestination.Search -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { padding ->
                SearchScreen(
                    query = searchQuery,
                    typeFilter = searchTypeFilter,
                    results = searchResults,
                    recentSearches = prefs.recentSearches,
                    onQueryChange = viewModel::updateSearchQuery,
                    onSubmitSearch = viewModel::submitSearch,
                    onTypeFilterChange = viewModel::updateSearchTypeFilter,
                    onClearHistory = viewModel::clearRecentSearches,
                    onVideoClick = ::openVideo,
                    onBack = { overlay = OverlayDestination.None },
                    modifier = Modifier.padding(padding)
                )
            }
        }

        OverlayDestination.Settings -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { padding ->
                SettingsSheetScreen(
                    isDarkTheme = prefs.isDarkTheme,
                    lastSyncTime = prefs.lastSyncTimestamp,
                    syncState = syncState,
                    onSyncNow = viewModel::syncFromSheet,
                    onToggleTheme = viewModel::setDarkTheme,
                    onClearCache = viewModel::clearLocalCache,
                    onBack = { overlay = OverlayDestination.None },
                    modifier = Modifier.padding(padding)
                )
            }
        }

        OverlayDestination.None -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val isShortsTab = currentTab == MainTab.SHORTS

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = if (isShortsTab) Color.Black else MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useRail) {
                            YoutubeMsBottomBar(
                                currentTab = currentTab,
                                isDarkBar = isShortsTab || prefs.isDarkTheme,
                                onSelectTab = { tab ->
                                    if (tab == MainTab.SHORTS && currentTab != MainTab.SHORTS) {
                                        initialShortId = null
                                    }
                                    currentTab = tab
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = if (isShortsTab) Color(0xFF0A0A0A) else MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { TabIcon(tab, currentTab == tab) },
                                        label = {
                                            Text(
                                                tabLabel(tab),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .then(if (!isShortsTab) Modifier.statusBarsPadding() else Modifier)
                        ) {
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    videos = feedVideos,
                                    shorts = shorts,
                                    selectedCategory = selectedCategory,
                                    syncState = syncState,
                                    onSelectCategory = viewModel::selectCategory,
                                    onVideoClick = ::openVideo,
                                    onShortClick = { short ->
                                        initialShortId = short.id
                                        currentTab = MainTab.SHORTS
                                    },
                                    onOpenSearch = { overlay = OverlayDestination.Search },
                                    onOpenSettings = { overlay = OverlayDestination.Settings },
                                    onOpenUpload = { currentTab = MainTab.UPLOAD },
                                    onSync = viewModel::syncFromSheet,
                                    onToggleSave = { viewModel.toggleSave(it.id) },
                                    onShare = ::shareVideo,
                                    onRequestDelete = viewModel::requestDeleteVideo
                                )

                                MainTab.SHORTS -> ShortsScreen(
                                    shorts = shorts,
                                    initialShortId = initialShortId,
                                    observeComments = viewModel::observeComments,
                                    onRefreshComments = viewModel::refreshComments,
                                    onPostComment = viewModel::postComment,
                                    onRecordView = viewModel::recordView,
                                    onToggleLike = { viewModel.toggleLike(it.id) },
                                    onToggleSave = { viewModel.toggleSave(it.id) },
                                    onShare = ::shareVideo,
                                    onTagClick = { tag ->
                                        viewModel.submitSearch(tag)
                                        overlay = OverlayDestination.Search
                                    },
                                    onRequestDelete = viewModel::requestDeleteVideo,
                                    onOpenUpload = { currentTab = MainTab.UPLOAD }
                                )

                                MainTab.UPLOAD -> UploadScreen(
                                    state = uploadState,
                                    onLinkChange = viewModel::onUploadLinkChange,
                                    onFetchMetadata = viewModel::fetchUploadMetadata,
                                    onDescriptionChange = viewModel::onUploadDescriptionChange,
                                    onTagsChange = viewModel::onUploadTagsChange,
                                    onCategoryChange = viewModel::onUploadCategoryChange,
                                    onTypeChange = viewModel::onUploadTypeChange,
                                    onDurationChange = viewModel::onUploadDurationChange,
                                    onSecretChange = viewModel::onUploadSecretChange,
                                    onPublish = {
                                        viewModel.publishCurrentVideo { published ->
                                            if (published.isShort) {
                                                initialShortId = published.id
                                                currentTab = MainTab.SHORTS
                                            } else {
                                                currentTab = MainTab.HOME
                                            }
                                        }
                                    }
                                )

                                MainTab.EXPLORE -> ExploreScreen(
                                    allVideos = allVideos,
                                    onSelectCategory = { cat ->
                                        viewModel.selectCategory(cat)
                                        currentTab = MainTab.HOME
                                    },
                                    onTagClick = { tag ->
                                        viewModel.submitSearch(tag)
                                        overlay = OverlayDestination.Search
                                    }
                                )

                                MainTab.LIBRARY -> LibraryScreen(
                                    historyVideos = historyVideos,
                                    savedVideos = savedVideos,
                                    likedVideos = likedVideos,
                                    totalVideosCount = allVideos.size,
                                    lastSyncTime = prefs.lastSyncTimestamp,
                                    isDarkTheme = prefs.isDarkTheme,
                                    onToggleTheme = viewModel::setDarkTheme,
                                    onOpenSettings = { overlay = OverlayDestination.Settings },
                                    onSyncNow = viewModel::syncFromSheet,
                                    onVideoClick = ::openVideo,
                                    onRequestDelete = viewModel::requestDeleteVideo
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Secret-protected delete dialog available across all screens
    deleteState.targetVideo?.let { target ->
        DeleteWithSecretDialog(
            videoTitle = target.title,
            isLoading = deleteState.isDeleting,
            errorMessage = deleteState.errorMessage,
            onDismiss = viewModel::dismissDeleteDialog,
            onConfirm = { code ->
                viewModel.confirmDeleteVideo(code) {
                    if (overlay is OverlayDestination.Watch &&
                        (overlay as OverlayDestination.Watch).videoId == target.id
                    ) {
                        overlay = OverlayDestination.None
                    }
                }
            }
        )
    }
}

@Composable
private fun YoutubeMsBottomBar(
    currentTab: MainTab,
    isDarkBar: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val containerColor = if (isDarkBar) Color(0xFF0F0F0F) else MaterialTheme.colorScheme.surface
    val activeColor = if (isDarkBar) Color.White else MaterialTheme.colorScheme.onSurface
    val inactiveColor = if (isDarkBar) Color(0xFF9E9E9E) else MaterialTheme.colorScheme.onSurfaceVariant

    NavigationBar(
        containerColor = containerColor,
        tonalElevation = 0.dp
    ) {
        MainTab.entries.forEach { tab ->
            val selected = currentTab == tab
            if (tab == MainTab.UPLOAD) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically)
                        .size(56.dp)
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_upload"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else if (isDarkBar) Color(0xFF272727)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "আপলোড",
                            tint = if (selected) Color.White else activeColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else {
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = { TabIcon(tab, selected) },
                    label = {
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = activeColor,
                        selectedTextColor = activeColor,
                        unselectedIconColor = inactiveColor,
                        unselectedTextColor = inactiveColor,
                        indicatorColor = if (isDarkBar) Color(0xFF262626) else MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
        MainTab.SHORTS -> Icons.Rounded.Bolt
        MainTab.UPLOAD -> Icons.Rounded.Add
        MainTab.EXPLORE -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
        MainTab.LIBRARY -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
    }
    Icon(
        imageVector = icon,
        contentDescription = tabLabel(tab),
        modifier = Modifier.size(24.dp)
    )
}

private fun tabLabel(tab: MainTab): String = when (tab) {
    MainTab.HOME -> "হোম"
    MainTab.SHORTS -> "শর্টস"
    MainTab.UPLOAD -> "আপলোড"
    MainTab.EXPLORE -> "ক্যাটাগরি"
    MainTab.LIBRARY -> "লাইব্রেরি"
}
