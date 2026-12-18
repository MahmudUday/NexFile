package com.nexfile.app.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.ViewerKind
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private fun formatTime(ms: Int): String {
    val total = (ms.coerceAtLeast(0)) / 1000
    val m = total / 60
    val s = total % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

/** Built-in video player with system media controls. */
@Composable
fun VideoViewer(file: File) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Glass.border, shape)
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(file.absolutePath)
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                        controller.show(0)
                    }
                    setOnErrorListener { _, _, _ -> true }
                    setOnCompletionListener { controller.show(0) }
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { view ->
                try {
                    view.stopPlayback()
                } catch (_: Exception) {
                }
            }
        )
    }
}

/** Built-in music player with artwork disc, seek bar and playlist support. */
@Composable
fun AudioViewer(file: File, autoPlayNext: Boolean) {
    val playlist = remember(file.parentFile?.absolutePath) {
        try {
            file.parentFile?.listFiles()
                ?.filter { it.isFile && FileRepository.viewerKind(it) == ViewerKind.AUDIO }
                ?.sortedBy { it.name.lowercase(Locale.US) }
                ?: listOf(file)
        } catch (_: Exception) {
            listOf(file)
        }
    }
    val startIndex = remember(file.absolutePath) {
        playlist.indexOfFirst { it.absolutePath == file.absolutePath }.let { if (it < 0) 0 else it }
    }
    var index by remember(file.absolutePath) { mutableIntStateOf(startIndex) }
    val current = playlist.getOrNull(index) ?: file

    var playing by remember { mutableStateOf(false) }
    var prepared by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val playerRef = remember { arrayOfNulls<MediaPlayer>(1) }
    val autoNext by rememberUpdatedState(autoPlayNext)
    val indexRef = remember { intArrayOf(index) }
    indexRef[0] = index

    DisposableEffect(current.absolutePath) {
        val mp = MediaPlayer()
        playerRef[0] = mp
        prepared = false
        playing = false
        position = 0
        duration = 0
        error = null
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setDataSource(current.absolutePath)
            mp.setOnPreparedListener { p ->
                prepared = true
                duration = try {
                    p.duration.coerceAtLeast(0)
                } catch (_: Exception) {
                    0
                }
                try {
                    p.start()
                    playing = true
                } catch (_: Exception) {
                    error = "This audio file cannot be played"
                }
            }
            mp.setOnCompletionListener {
                playing = false
                position = duration
                if (autoNext && indexRef[0] < playlist.lastIndex) {
                    index = indexRef[0] + 1
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                error = "This audio file cannot be played"
                playing = false
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            error = "This audio file cannot be played"
        }
        onDispose {
            try {
                mp.release()
            } catch (_: Exception) {
            }
            if (playerRef[0] === mp) playerRef[0] = null
        }
    }

    LaunchedEffect(current.absolutePath, playing, prepared) {
        while (playing && prepared) {
            position = try {
                playerRef[0]?.currentPosition ?: 0
            } catch (_: Exception) {
                0
            }
            delay(200)
        }
    }

    fun toggle() {
        val mp = playerRef[0] ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                playing = false
            } else {
                mp.start()
                playing = true
            }
        } catch (_: Exception) {
        }
    }

    fun jump(delta: Int) {
        val next = (index + delta).coerceIn(0, playlist.lastIndex)
        if (next != index) index = next
    }

    if (error != null && !prepared) {
        ViewerFallback(error ?: "This audio file cannot be played.", current)
        return
    }

    var rotation by remember { mutableStateOf(0f) }
    LaunchedEffect(playing) {
        while (true) {
            if (playing) rotation = (rotation + 4f) % 360f
            delay(33)
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(240.dp)
                .graphicsLayer {
                    rotationZ = rotation
                    val pulse = if (playing) 1f else 0.96f
                    scaleX = pulse
                    scaleY = pulse
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(NexColors.Indigo.copy(alpha = 0.55f), NexColors.Violet.copy(alpha = 0.25f), Color.White.copy(alpha = 0.05f))
                    )
                )
                .border(1.dp, Glass.borderFor(NexColors.Violet), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Glass.fillFor(NexColors.Mint))
                    .border(1.dp, Glass.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(26.dp))

        Text(
            current.nameWithoutExtension,
            color = NexColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            if (playlist.size > 1) "Track ${index + 1} of ${playlist.size} · ${current.name}" else current.name,
            color = NexColors.TextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Spacer(Modifier.height(22.dp))

        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Slider(
                value = position.toFloat().coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                onValueChange = { position = it.toInt() },
                onValueChangeFinished = {
                    try {
                        playerRef[0]?.seekTo(position)
                    } catch (_: Exception) {
                    }
                },
                valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = NexColors.Mint,
                    activeTrackColor = NexColors.Mint,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                )
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(position), color = NexColors.TextSecondary, fontSize = 11.5.sp)
                Spacer(Modifier.weight(1f))
                Text(formatTime(duration), color = NexColors.TextSecondary, fontSize = 11.5.sp)
            }
        }
        Spacer(Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            GlassIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                onClick = { jump(-1) },
                enabled = index > 0,
                size = 50.dp,
                iconSize = 26.dp,
                tint = NexColors.TextPrimary
            )
            Spacer(Modifier.width(22.dp))
            GlassCard(
                modifier = Modifier.size(78.dp),
                shape = CircleShape,
                tint = NexColors.Mint,
                onClick = { toggle() }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = NexColors.TextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Spacer(Modifier.width(22.dp))
            GlassIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                onClick = { jump(1) },
                enabled = index < playlist.lastIndex,
                size = 50.dp,
                iconSize = 26.dp,
                tint = NexColors.TextPrimary
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (playing) "Now playing" else if (prepared) "Paused" else "Loading…",
            color = NexColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
