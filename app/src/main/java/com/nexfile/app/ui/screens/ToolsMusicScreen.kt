package com.nexfile.app.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileTools
import com.nexfile.app.data.MediaLibrary
import com.nexfile.app.data.MediaSong
import com.nexfile.app.data.ToolStore
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

// ============================================================
// Music library and playlists
// ============================================================

@Composable
fun MusicScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ToolStore(context) }
    val player = remember { MediaPlayer() }
    var songs by remember { mutableStateOf<List<MediaSong>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var playlists by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var queue by remember { mutableStateOf<List<MediaSong>>(emptyList()) }
    var queueName by remember { mutableStateOf("") }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var notice by remember { mutableStateOf<String?>(null) }
    var addTarget by remember { mutableStateOf<MediaSong?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var refreshPlaylists by remember { mutableIntStateOf(0) }

    val current = queue.getOrNull(currentIndex)
    val filtered = remember(songs, query) {
        if (query.isBlank()) songs else songs.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true)
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        songs = withContext(Dispatchers.IO) { MediaLibrary.songs(context) }
        loading = false
    }
    LaunchedEffect(refreshPlaylists) {
        playlists = withContext(Dispatchers.IO) { store.playlists() }
    }
    LaunchedEffect(playing, current?.path) {
        while (playing) {
            try {
                positionMs = player.currentPosition.toLong()
            } catch (_: Exception) {
            }
            delay(500)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                player.release()
            } catch (_: Exception) {
            }
        }
    }

    fun playIndex(list: List<MediaSong>, index: Int, name: String) {
        val song = list.getOrNull(index) ?: return
        queue = list
        queueName = name
        currentIndex = index
        positionMs = 0L
        try {
            player.reset()
            player.setDataSource(song.path)
            player.setOnPreparedListener { mp ->
                mp.start()
                playing = true
            }
            player.setOnCompletionListener {
                val next = currentIndex + 1
                if (next < queue.size) playIndex(queue, next, queueName) else playing = false
            }
            player.setOnErrorListener { _, _, _ ->
                playing = false
                notice = "Could not play ${song.title}"
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            playing = false
            notice = "Could not play this file"
        }
    }

    fun togglePause() {
        try {
            if (player.isPlaying) {
                player.pause()
                playing = false
            } else {
                player.start()
                playing = true
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            player.reset()
        } catch (_: Exception) {
        }
        playing = false
        positionMs = 0L
        currentIndex = -1
    }

    Column(Modifier.fillMaxSize()) {
        ToolHeader(
            title = "Music",
            subtitle = "${songs.size} song${if (songs.size == 1) "" else "s"} · local playlists",
            onBack = {
                stop()
                onBack()
            }
        )
        if (current != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(24.dp),
                tint = NexColors.Lavender.copy(alpha = 0.5f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        current.title,
                        color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${current.artist} · ${current.album}" + if (queueName.isNotBlank()) " · $queueName" else "",
                        color = NexColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    val dur = current.durationMs.coerceAtLeast(1L)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(NexColors.iridescent)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${FileTools.formatDuration(positionMs)} / ${FileTools.formatDuration(current.durationMs)}",
                            color = NexColors.TextSecondary, fontSize = 11.5.sp, modifier = Modifier.weight(1f)
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "Next song",
                            onClick = {
                                val next = currentIndex + 1
                                if (next < queue.size) playIndex(queue, next, queueName) else stop()
                            },
                            size = 36.dp,
                            iconSize = 18.dp,
                            tint = NexColors.TextPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(
                            icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            onClick = { togglePause() },
                            size = 42.dp,
                            iconSize = 21.dp,
                            tint = NexColors.Mint
                        )
                        Spacer(Modifier.width(8.dp))
                        GlassIconButton(
                            icon = Icons.Rounded.Stop,
                            contentDescription = "Stop",
                            onClick = { stop() },
                            size = 36.dp,
                            iconSize = 18.dp,
                            tint = NexColors.TextSecondary
                        )
                    }
                }
            }
        }
        notice?.let {
            Text(it, color = NexColors.Amber, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 3.dp))
        }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading music…", color = NexColors.TextSecondary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    NexTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Search songs, artists or albums"
                    )
                }
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        tint = NexColors.Mint.copy(alpha = 0.3f),
                        contentPadding = PaddingValues(13.dp)
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Playlists", color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                ToolButton(text = "New playlist", onClick = { showNewPlaylist = true }, tint = NexColors.Mint)
                            }
                            if (playlists.isEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("No playlists yet. Tap the + on any song to add it to a playlist.", color = NexColors.TextSecondary, fontSize = 12.sp)
                            }
                            playlists.forEach { (name, paths) ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(name, color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${paths.size} song${if (paths.size == 1) "" else "s"}", color = NexColors.TextSecondary, fontSize = 11.5.sp)
                                    }
                                    ToolButton(
                                        text = "Play",
                                        onClick = {
                                            val byPath = songs.associateBy { it.path }
                                            val list = paths.mapNotNull { byPath[it] }
                                            if (list.isEmpty()) {
                                                notice = "This playlist has no playable songs on this device"
                                            } else {
                                                playIndex(list, 0, name)
                                            }
                                        },
                                        tint = NexColors.Sky
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    ToolButton(
                                        text = "Delete",
                                        onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { store.deletePlaylist(name) }
                                                refreshPlaylists++
                                            }
                                        },
                                        tint = NexColors.Red
                                    )
                                }
                            }
                        }
                    }
                }
                if (songs.isEmpty()) {
                    item {
                        ToolNote("No music files were found on this device.", NexColors.TextSecondary)
                    }
                } else {
                    items(filtered.take(300), key = { it.path }) { song ->
                        val isCurrent = current?.path == song.path
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            tint = if (isCurrent) NexColors.Lavender.copy(alpha = 0.5f) else Color.Transparent,
                            onClick = {
                                val index = filtered.indexOf(song).coerceAtLeast(0)
                                playIndex(filtered, index, "All songs")
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(NexColors.Lavender.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isCurrent && playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null, tint = NexColors.Lavender, modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${song.artist} · ${song.album}",
                                        color = NexColors.TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(FileTools.formatDuration(song.durationMs), color = NexColors.TextSecondary, fontSize = 11.sp)
                                Spacer(Modifier.width(6.dp))
                                ToolButton(
                                    text = "+",
                                    onClick = {
                                        addTarget = song
                                        newPlaylistName = ""
                                    },
                                    tint = NexColors.Mint
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPlaylist) {
        NameInputDialog(
            title = "New playlist",
            placeholder = "Playlist name",
            confirmLabel = "Create",
            initial = "",
            onDismiss = { showNewPlaylist = false },
            onConfirm = { name ->
                scope.launch {
                    val err = withContext(Dispatchers.IO) { store.createPlaylist(name) }
                    showNewPlaylist = false
                    if (err != null) notice = err
                    refreshPlaylists++
                }
            }
        )
    }

    addTarget?.let { song ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { addTarget = null },
            containerColor = Color(0xFF0B1017),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Add to playlist", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Column {
                    Text(song.title, color = NexColors.TextSecondary, fontSize = 12.5.sp)
                    Spacer(Modifier.height(8.dp))
                    if (playlists.isEmpty()) {
                        Text("No playlists yet. Create one below.", color = NexColors.TextSecondary, fontSize = 12.5.sp)
                        Spacer(Modifier.height(6.dp))
                    }
                    playlists.keys.forEach { name ->
                        ToolButton(
                            text = name,
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { store.addToPlaylist(name, song.path) }
                                    addTarget = null
                                    notice = "Added to $name"
                                    refreshPlaylists++
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            tint = NexColors.Sky
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    NexTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = "New playlist name"
                    )
                }
            },
            confirmButton = {
                ToolButton(
                    text = "Create & add",
                    onClick = {
                        val name = newPlaylistName.trim()
                        if (name.isEmpty()) return@ToolButton
                        scope.launch {
                            var err: String? = null
                            withContext(Dispatchers.IO) {
                                err = store.createPlaylist(name)
                                if (err == null) store.addToPlaylist(name, song.path)
                            }
                            addTarget = null
                            if (err != null) notice = err else notice = "Added to $name"
                            refreshPlaylists++
                        }
                    },
                    enabled = newPlaylistName.isNotBlank(),
                    tint = NexColors.Mint
                )
            },
            dismissButton = {
                ToolButton(text = "Close", onClick = { addTarget = null }, tint = NexColors.TextSecondary)
            }
        )
    }

    @Suppress("unused")
    val unusedCal = Calendar.getInstance()
}
