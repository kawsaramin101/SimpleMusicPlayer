package com.kerneltweakers.simplemusicplayer.ui.screens

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kerneltweakers.simplemusicplayer.R
import com.kerneltweakers.simplemusicplayer.data.model.Song
import com.kerneltweakers.simplemusicplayer.ui.components.AddSongsToPlaylistSheet
import com.kerneltweakers.simplemusicplayer.ui.components.AddToPlaylistBottomSheet
import com.kerneltweakers.simplemusicplayer.ui.components.DeleteSongConfirmationDialog
import com.kerneltweakers.simplemusicplayer.ui.components.ExpandedPlayerSheet
import com.kerneltweakers.simplemusicplayer.ui.components.ExpressiveMiniPlayer
import com.kerneltweakers.simplemusicplayer.ui.components.HiddenSongsBottomSheet
import com.kerneltweakers.simplemusicplayer.ui.components.PlaylistNameDialog
import com.kerneltweakers.simplemusicplayer.ui.components.SongFileDetailsDialog
import com.kerneltweakers.simplemusicplayer.ui.components.SongOptionsBottomSheet
import com.kerneltweakers.simplemusicplayer.ui.state.MusicPlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    var pendingSystemDeleteSong by remember { mutableStateOf<Song?>(null) }
    var headerMenuExpanded by remember { mutableStateOf(false) }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val targetSong = pendingSystemDeleteSong
        pendingSystemDeleteSong = null
        if (targetSong == null) return@rememberLauncherForActivityResult

        if (result.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                coroutineScope.launch {
                    val deleted = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.delete(Uri.parse(targetSong.contentUri), null, null) > 0
                        }.getOrDefault(false)
                    }
                    if (deleted) {
                        viewModel.onSongDeleted(targetSong)
                    } else {
                        viewModel.onSongDeleteFailed()
                    }
                }
            } else {
                viewModel.onSongDeleted(targetSong)
            }
        } else {
            viewModel.dismissDeleteConfirm()
        }
    }

    fun performDeviceDelete(song: Song) {
        val uri = Uri.parse(song.contentUri)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intentSender = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(uri),
                ).intentSender
                pendingSystemDeleteSong = song
                deleteSenderLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }.onFailure {
                viewModel.onSongDeleteFailed()
            }
        } else {
            coroutineScope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    try {
                        val rows = context.contentResolver.delete(uri, null, null)
                        if (rows > 0) DeleteOutcome.Deleted else DeleteOutcome.Failed
                    } catch (securityEx: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            securityEx is RecoverableSecurityException
                        ) {
                            DeleteOutcome.NeedsConfirmation(securityEx.userAction.actionIntent.intentSender)
                        } else {
                            DeleteOutcome.Failed
                        }
                    } catch (_: Exception) {
                        DeleteOutcome.Failed
                    }
                }
                when (outcome) {
                    DeleteOutcome.Deleted -> viewModel.onSongDeleted(song)
                    is DeleteOutcome.NeedsConfirmation -> {
                        pendingSystemDeleteSong = song
                        deleteSenderLauncher.launch(
                            IntentSenderRequest.Builder(outcome.intentSender).build(),
                        )
                    }
                    DeleteOutcome.Failed -> viewModel.onSongDeleteFailed()
                }
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage, uiState.lastHiddenSongId) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        val hiddenSongId = uiState.lastHiddenSongId
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (hiddenSongId != null) "Undo" else null,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed && hiddenSongId != null) {
            viewModel.unhideSong(hiddenSongId)
        } else {
            viewModel.clearSnackbar()
        }
    }

    val songsById = remember(uiState.allSongs) { uiState.allSongs.associateBy { it.id } }
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    BackHandler(
        enabled = uiState.isSearchActive && !uiState.isPlayerExpanded && uiState.selectedPlaylist == null,
    ) {
        viewModel.closeSearch()
    }

    LaunchedEffect(uiState.isSearchActive) {
        if (uiState.isSearchActive) {
            searchFocusRequester.requestFocus()
        }
    }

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
                val headerEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                AnimatedContent(
                    targetState = uiState.isSearchActive,
                    transitionSpec = {
                        fadeIn(animationSpec = headerEffectsSpec) togetherWith
                            fadeOut(animationSpec = headerEffectsSpec)
                    },
                    label = "home_header_search",
                ) { searchActive ->
                    if (searchActive) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        viewModel.closeSearch()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Close search",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search songs & playlists",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    BasicTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = viewModel::updateSearchQuery,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = { focusManager.clearFocus() },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester),
                                    )
                                }

                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalIconButton(onClick = viewModel::openSearch) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search",
                                    )
                                }
                                Box {
                                    IconButton(onClick = { headerMenuExpanded = true }) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "More options",
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = headerMenuExpanded,
                                        onDismissRequest = { headerMenuExpanded = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                val count = uiState.hiddenSongs.size
                                                Text(
                                                    if (count > 0) "Hidden songs ($count)" else "Hidden songs",
                                                )
                                            },
                                            onClick = {
                                                headerMenuExpanded = false
                                                viewModel.openHiddenSongsSheet()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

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
                            totalSongsCount = uiState.allSongs.size,
                            searchQuery = uiState.searchQuery,
                            sortOption = uiState.sortOption,
                            currentSongId = uiState.currentSong?.id,
                            isPlaying = uiState.isPlaying,
                            onRequestPermission = { permissionLauncher.launch(audioPermission) },
                            onClearSearch = { viewModel.updateSearchQuery("") },
                            onSortOptionSelected = viewModel::setSortOption,
                            onSongClick = viewModel::playSongFromAllSongs,
                            onSongOptionsClick = viewModel::openSongOptions,
                        )
                        HomeTab.PLAYLISTS -> PlaylistsTab(
                            playlists = uiState.playlists,
                            searchQuery = uiState.searchQuery,
                            songsById = songsById,
                            hasMiniPlayer = uiState.currentSong != null,
                            onClearSearch = { viewModel.updateSearchQuery("") },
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
                        onReorderSongs = { orderedIds -> viewModel.reorderPlaylistSongs(playlist, orderedIds) },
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
                        onOpenSongOptions = { viewModel.openSongOptions(activeSong) },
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
            playlists = uiState.allPlaylists,
            onSelectPlaylist = { playlist -> viewModel.addSongToPlaylist(playlist, song) },
            onCreatePlaylistWithSong = { name -> viewModel.createPlaylist(name, initialSong = song) },
            onDismiss = viewModel::dismissAddToPlaylistSheet,
        )
    }

    uiState.playlistPendingSongPicker?.let { playlist ->
        AddSongsToPlaylistSheet(
            playlist = playlist,
            allSongs = uiState.allSongs,
            onConfirmAdd = { songIds -> viewModel.addSongsToPlaylist(playlist, songIds) },
            onDismiss = viewModel::dismissAddSongsToPlaylistPicker,
        )
    }

    uiState.songPendingOptions?.let { song ->
        SongOptionsBottomSheet(
            song = song,
            onAddToPlaylist = { viewModel.openAddToPlaylistSheet(song) },
            onShare = {
                viewModel.dismissSongOptions()
                shareSongAudio(context, song)
            },
            onShowDetails = { viewModel.openSongDetails(song) },
            onHideFromApp = { viewModel.hideSong(song) },
            onDeleteFromDevice = { viewModel.requestDeleteSong(song) },
            onDismiss = viewModel::dismissSongOptions,
        )
    }

    uiState.songPendingDetails?.let { song ->
        SongFileDetailsDialog(
            song = song,
            onOpenInFileManager = {
                viewModel.dismissSongDetails()
                if (!openSongFolderInFileManager(context, song)) {
                    viewModel.onSongDeleteFailed("Could not open file manager")
                }
            },
            onDismiss = viewModel::dismissSongDetails,
        )
    }

    uiState.songPendingDeleteConfirm?.let { song ->
        DeleteSongConfirmationDialog(
            song = song,
            onConfirmDelete = {
                viewModel.dismissDeleteConfirm()
                performDeviceDelete(song)
            },
            onDismiss = viewModel::dismissDeleteConfirm,
        )
    }

    if (uiState.showHiddenSongsSheet) {
        HiddenSongsBottomSheet(
            hiddenSongs = uiState.hiddenSongs,
            onUnhideSong = { song -> viewModel.unhideSong(song.id) },
            onUnhideAll = viewModel::unhideAllSongs,
            onDismiss = viewModel::dismissHiddenSongsSheet,
        )
    }
}

private sealed interface DeleteOutcome {
    data object Deleted : DeleteOutcome
    data class NeedsConfirmation(val intentSender: android.content.IntentSender) : DeleteOutcome
    data object Failed : DeleteOutcome
}

private fun shareSongAudio(context: Context, song: Song) {
    if (song.contentUri.isBlank()) return
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = song.mimeType.ifBlank { "audio/*" }
        putExtra(Intent.EXTRA_STREAM, Uri.parse(song.contentUri))
        putExtra(Intent.EXTRA_TITLE, song.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(shareIntent, "Share \"${song.title}\""))
    }
}

private fun openSongFolderInFileManager(context: Context, song: Song): Boolean {
    val relativeFolder = song.folderPath
        .removePrefix("/storage/emulated/0/")
        .removePrefix("/storage/emulated/0")
        .trim('/')
    val relativeFile = song.formattedFilePath()
        .removePrefix("/storage/emulated/0/")
        .removePrefix("/storage/emulated/0")
        .trim('/')

    val folderDocUri = DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents",
        "primary:$relativeFolder",
    )
    val fileDocUri = DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents",
        "primary:$relativeFile",
    )

    // Avoid FLAG_ACTIVITY_NEW_TASK so pressing Back returns directly to Music Player.
    val candidateIntents = listOf(
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(folderDocUri, DocumentsContract.Document.MIME_TYPE_DIR)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, fileDocUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(folderDocUri, "resource/folder")
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, fileDocUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
        Intent(Intent.ACTION_VIEW).apply {
            val rootUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:",
            )
            setDataAndType(rootUri, DocumentsContract.Document.MIME_TYPE_DIR)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, fileDocUri)
        },
    )

    for (intent in candidateIntents) {
        if (runCatching { context.startActivity(intent) }.isSuccess) {
            return true
        }
    }
    return false
}
