package com.kerneltweakers.simplemusicplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kerneltweakers.simplemusicplayer.data.model.Playlist
import com.kerneltweakers.simplemusicplayer.data.model.Song
import com.kerneltweakers.simplemusicplayer.ui.components.AlbumArtwork
import kotlinx.coroutines.delay

@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    onAddSongs: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onReorderSongs: (List<Long>) -> Unit,
    onRenamePlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var menuExpanded by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var localSongs by remember(playlist.id) { mutableStateOf(songs) }
    var draggingSongId by remember(playlist.id) { mutableStateOf<Long?>(null) }
    var draggingOffsetY by remember(playlist.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(songs, draggingSongId) {
        if (draggingSongId == null) {
            localSongs = songs
        }
    }

    // Smooth auto-scroll when dragging near the top or bottom edges of the list
    LaunchedEffect(draggingSongId) {
        while (draggingSongId != null) {
            val activeId = draggingSongId ?: break
            val layoutInfo = listState.layoutInfo
            val activeItem = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId }
            if (activeItem != null) {
                val itemTop = activeItem.offset + draggingOffsetY
                val itemBottom = itemTop + activeItem.size
                val edgeThreshold = 120f
                val scrollSpeed = when {
                    itemTop < layoutInfo.viewportStartOffset + edgeThreshold -> -18f
                    itemBottom > layoutInfo.viewportEndOffset - edgeThreshold -> 18f
                    else -> 0f
                }
                if (scrollSpeed != 0f) {
                    val consumed = listState.scrollBy(scrollSpeed)
                    if (consumed != 0f) {
                        draggingOffsetY += consumed
                    }
                }
            }
            delay(16L)
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (localSongs.size == 1) "1 song" else "${localSongs.size} songs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onAddSongs) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Add songs",
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Options")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Add songs") },
                                onClick = {
                                    menuExpanded = false
                                    onAddSongs()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename playlist") },
                                onClick = {
                                    menuExpanded = false
                                    onRenamePlaylist()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete playlist") },
                                onClick = {
                                    menuExpanded = false
                                    onDeletePlaylist()
                                },
                            )
                        }
                    }
                }

                if (localSongs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onPlayAll,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play")
                        }
                        FilledTonalButton(
                            onClick = onShuffleAll,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                    }
                }

                if (localSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(72.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "This playlist is empty",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Pick songs from your library to add them right here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onAddSongs,
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Songs")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = if (hasMiniPlayer) 232.dp else 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = localSongs,
                            key = { _, song -> song.id },
                        ) { _, song ->
                            val isCurrent = song.id == currentSongId
                            val isDragging = song.id == draggingSongId

                            val containerColor by animateColorAsState(
                                targetValue = when {
                                    isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                label = "playlist_song_container",
                            )
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.03f else 1f,
                                label = "playlist_drag_scale",
                            )
                            val elevation by animateDpAsState(
                                targetValue = if (isDragging) 10.dp else 0.dp,
                                label = "playlist_drag_elevation",
                            )

                            val itemModifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) draggingOffsetY else 0f
                                    scaleX = dragScale
                                    scaleY = dragScale
                                }
                                .then(if (!isDragging) Modifier.animateItem() else Modifier)

                            Surface(
                                modifier = itemModifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(enabled = draggingSongId == null) { onSongClick(song) },
                                color = containerColor,
                                shadowElevation = elevation,
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .pointerInput(song.id) {
                                                detectDragGestures(
                                                    onDragStart = {
                                                        draggingSongId = song.id
                                                        draggingOffsetY = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragEnd = {
                                                        val finalIds = localSongs.map { it.id }
                                                        draggingSongId = null
                                                        draggingOffsetY = 0f
                                                        onReorderSongs(finalIds)
                                                    },
                                                    onDragCancel = {
                                                        val finalIds = localSongs.map { it.id }
                                                        draggingSongId = null
                                                        draggingOffsetY = 0f
                                                        onReorderSongs(finalIds)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        draggingOffsetY += dragAmount.y

                                                        val visible = listState.layoutInfo.visibleItemsInfo
                                                        val currentInfo = visible.firstOrNull { it.key == song.id }
                                                            ?: return@detectDragGestures
                                                        val currentIndex = localSongs.indexOfFirst { it.id == song.id }
                                                        if (currentIndex == -1) return@detectDragGestures

                                                        val draggedCenterY =
                                                            currentInfo.offset + currentInfo.size / 2f + draggingOffsetY

                                                        if (draggingOffsetY > 0f && currentIndex < localSongs.lastIndex) {
                                                            val nextInfo = visible.firstOrNull { it.index == currentIndex + 1 }
                                                            if (nextInfo != null &&
                                                                draggedCenterY > nextInfo.offset + nextInfo.size / 2f
                                                            ) {
                                                                localSongs = localSongs.toMutableList().apply {
                                                                    val item = removeAt(currentIndex)
                                                                    add(currentIndex + 1, item)
                                                                }
                                                                draggingOffsetY -= (nextInfo.offset - currentInfo.offset)
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        } else if (draggingOffsetY < 0f && currentIndex > 0) {
                                                            val prevInfo = visible.firstOrNull { it.index == currentIndex - 1 }
                                                            if (prevInfo != null &&
                                                                draggedCenterY < prevInfo.offset + prevInfo.size / 2f
                                                            ) {
                                                                localSongs = localSongs.toMutableList().apply {
                                                                    val item = removeAt(currentIndex)
                                                                    add(currentIndex - 1, item)
                                                                }
                                                                draggingOffsetY += (currentInfo.offset - prevInfo.offset)
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    },
                                                )
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragHandle,
                                            contentDescription = "Reorder song",
                                            tint = if (isDragging) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                            },
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    AlbumArtwork(
                                        albumArtUri = song.albumArtUri,
                                        contentDescription = song.album,
                                        modifier = Modifier.size(46.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        showPlayingIndicator = isCurrent && isPlaying,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${song.artist} • ${song.formattedDuration()}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onRemoveSong(song) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove from playlist",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (localSongs.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAddSongs,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Songs") },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 16.dp,
                            bottom = if (hasMiniPlayer) 152.dp else 20.dp,
                        ),
                )
            }
        }
    }
}
