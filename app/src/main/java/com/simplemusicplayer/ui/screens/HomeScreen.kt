package com.simplemusicplayer.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simplemusicplayer.R
import com.simplemusicplayer.ui.components.AddSongsToPlaylistSheet
import com.simplemusicplayer.ui.components.AddToPlaylistBottomSheet
import com.simplemusicplayer.ui.components.ExpandedPlayerSheet
import com.simplemusicplayer.ui.components.ExpressiveMiniPlayer
import com.simplemusicplayer.ui.components.PlaylistNameDialog
import com.simplemusicplayer.ui.state.MusicPlayerViewModel
import kotlinx.coroutines.launch

private enum class HomeTab(val labelRes: Int) {
    SONGS(R.string.tab_songs),
    PLAYLISTS(R.string.tab_playlists),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    viewModel: MusicPlayerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tabs = HomeTab.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionStatusChanged(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusChanged(granted)
        if (!granted) {
            permissionLauncher.launch(audioPermission)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val songsById = remember(uiState.songs) { uiState.songs.associateBy { it.id } }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )

                PrimaryTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            text = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            },
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { page ->
                    when (tabs[page]) {
                        HomeTab.SONGS -> SongsTab(
                            hasAudioPermission = uiState.hasAudioPermission,
                            isLoading = uiState.isLoadingSongs,
                            songs = uiState.songs,
                            sortOption = uiState.sortOption,
                            currentSongId = uiState.currentSong?.id,
                            isPlaying = uiState.isPlaying,
                            onRequestPermission = { permissionLauncher.launch(audioPermission) },
                            onSortOptionSelected = viewModel::setSortOption,
                            onSongClick = viewModel::playSongFromAllSongs,
                            onAddToPlaylistClick = viewModel::openAddToPlaylistSheet,
                        )
                        HomeTab.PLAYLISTS -> PlaylistsTab(
                            playlists = uiState.playlists,
                            songsById = songsById,
                            hasMiniPlayer = uiState.currentSong != null,
                            onPlaylistClick = viewModel::openPlaylist,
                            onPlayPlaylistClick = { playlist -> viewModel.playPlaylist(playlist) },
                            onAddSongsToPlaylistClick = viewModel::openAddSongsToPlaylistPicker,
                            onCreatePlaylistClick = viewModel::openCreatePlaylistDialog,
                            onRenamePlaylistClick = viewModel::openRenamePlaylistDialog,
                            onDeletePlaylistClick = viewModel::deletePlaylist,
                        )
                    }
                }
            }

            // Playlist Detail animated overlay
            AnimatedVisibility(
                visible = uiState.selectedPlaylist != null,
                enter = slideInHorizontally(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    initialOffsetX = { it },
                ) + fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = slideOutHorizontally(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    targetOffsetX = { it },
                ) + fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                uiState.selectedPlaylist?.let { playlist ->
                    PlaylistDetailScreen(
                        playlist = playlist,
                        songs = uiState.songsForPlaylist(playlist),
                        currentSongId = uiState.currentSong?.id,
                        isPlaying = uiState.isPlaying,
                        hasMiniPlayer = uiState.currentSong != null,
                        onBack = viewModel::closePlaylistDetail,
                        onAddSongs = { viewModel.openAddSongsToPlaylistPicker(playlist) },
                        onPlayAll = { viewModel.playPlaylist(playlist, shuffle = false) },
                        onShuffleAll = { viewModel.playPlaylist(playlist, shuffle = true) },
                        onSongClick = { song -> viewModel.playPlaylist(playlist, startSong = song) },
                        onRemoveSong = { song -> viewModel.removeSongFromPlaylist(playlist, song) },
                        onRenamePlaylist = { viewModel.openRenamePlaylistDialog(playlist) },
                        onDeletePlaylist = { viewModel.deletePlaylist(playlist) },
                    )
                }
            }

            // Snackbar above bottom mini-player
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (uiState.currentSong != null) 152.dp else 16.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
            )

            // Soft bottom gradient fade behind the floating playbar so scrolling cards dissolve smoothly
            AnimatedVisibility(
                visible = uiState.currentSong != null && !uiState.isPlayerExpanded,
                enter = fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.45f to MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                    1.0f to MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                                )
                            )
                        ),
                )
            }

            // Persistent floating bottom music player
            AnimatedVisibility(
                visible = uiState.currentSong != null && !uiState.isPlayerExpanded,
                enter = slideInVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    initialOffsetY = { it },
                ) + fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = slideOutVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    targetOffsetY = { it },
                ) + fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                uiState.currentSong?.let { activeSong ->
                    ExpressiveMiniPlayer(
                        song = activeSong,
                        isPlaying = uiState.isPlaying,
                        positionMs = uiState.positionMs,
                        durationMs = uiState.durationMs,
                        progress = uiState.progressFraction,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onRewind5s = viewModel::rewind5Seconds,
                        onForward5s = viewModel::forward5Seconds,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onExpandClick = { viewModel.setPlayerExpanded(true) },
                    )
                }
            }

            // Fluid full-screen Now Playing overlay
            AnimatedVisibility(
                visible = uiState.isPlayerExpanded && uiState.currentSong != null,
                enter = slideInVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    initialOffsetY = { it },
                ) + fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = slideOutVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    targetOffsetY = { it },
                ) + fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                uiState.currentSong?.let { activeSong ->
                    ExpandedPlayerSheet(
                        song = activeSong,
                        isPlaying = uiState.isPlaying,
                        positionMs = uiState.positionMs,
                        durationMs = uiState.durationMs,
                        progress = uiState.progressFraction,
                        shuffleEnabled = uiState.shuffleEnabled,
                        repeatMode = uiState.repeatMode,
                        onSeek = viewModel::seekToFraction,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onRewind5s = viewModel::rewind5Seconds,
                        onForward5s = viewModel::forward5Seconds,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onAddToPlaylist = { viewModel.openAddToPlaylistSheet(activeSong) },
                        onDismiss = { viewModel.setPlayerExpanded(false) },
                    )
                }
            }
        }
    }

    // Dialogs & Bottom Sheets
    if (uiState.showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name -> viewModel.createPlaylist(name) },
            onDismiss = viewModel::dismissCreatePlaylistDialog,
        )
    }

    uiState.playlistPendingRename?.let { playlist ->
        PlaylistNameDialog(
            title = "Rename playlist",
            confirmLabel = "Save",
            initialName = playlist.name,
            onConfirm = { newName -> viewModel.renamePlaylist(playlist.id, newName) },
            onDismiss = viewModel::dismissRenamePlaylistDialog,
        )
    }

    uiState.songPendingPlaylistAdd?.let { song ->
        AddToPlaylistBottomSheet(
            song = song,
            playlists = uiState.playlists,
            onSelectPlaylist = { playlist -> viewModel.addSongToPlaylist(playlist, song) },
            onCreatePlaylistWithSong = { name -> viewModel.createPlaylist(name, initialSong = song) },
            onDismiss = viewModel::dismissAddToPlaylistSheet,
        )
    }

    uiState.playlistPendingSongPicker?.let { playlist ->
        AddSongsToPlaylistSheet(
            playlist = playlist,
            allSongs = uiState.songs,
            onConfirmAdd = { songIds -> viewModel.addSongsToPlaylist(playlist, songIds) },
            onDismiss = viewModel::dismissAddSongsToPlaylistPicker,
        )
    }
}
