package com.simplemusicplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simplemusicplayer.R
import com.simplemusicplayer.ui.components.ExpandedPlayerSheet
import com.simplemusicplayer.ui.components.ExpressiveMiniPlayer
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tabs = HomeTab.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val coroutineScope = rememberCoroutineScope()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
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
                            songs = uiState.songs,
                            currentSongId = uiState.currentSong?.id,
                            isPlaying = uiState.isPlaying,
                            onSongClick = viewModel::selectSong,
                        )
                        HomeTab.PLAYLISTS -> PlaylistsTab(
                            playlists = uiState.playlists,
                            onPlaylistClick = { /* Phase 4: navigate to playlist detail */ },
                        )
                    }
                }
            }

            // Persistent floating bottom music player
            uiState.currentSong?.let { activeSong ->
                ExpressiveMiniPlayer(
                    song = activeSong,
                    isPlaying = uiState.isPlaying,
                    progress = uiState.progressFraction,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onExpandClick = { viewModel.setPlayerExpanded(true) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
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
                        progress = uiState.progressFraction,
                        onSeek = viewModel::seekTo,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSkipNext = viewModel::skipNext,
                        onDismiss = { viewModel.setPlayerExpanded(false) },
                    )
                }
            }
        }
    }
}
