package com.nexfile.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.MediaImage
import com.nexfile.app.data.MediaLibrary
import com.nexfile.app.data.toItem
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.rememberThumbnail
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

// ============================================================
// Gallery with timeline and albums
// ============================================================

@Composable
fun GalleryScreen(vm: FilesViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var images by remember { mutableStateOf<List<MediaImage>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(0) } // 0 timeline, 1 albums, 2 album detail
    var album by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        images = withContext(Dispatchers.IO) { MediaLibrary.images(context) }
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        ToolHeader(
            title = if (mode == 2) album ?: "Album" else "Gallery",
            subtitle = "${images.size} photo${if (images.size == 1) "" else "s"} · timeline and albums",
            onBack = {
                when (mode) {
                    2 -> mode = 1
                    1 -> mode = 0
                    else -> onBack()
                }
            }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChoiceChip("Timeline", mode == 0) { mode = 0 }
            ChoiceChip("Albums", mode == 1) { mode = 1 }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading photos…", color = NexColors.TextSecondary, fontSize = 13.sp)
            }
            images.isEmpty() -> EmptyState(
                icon = Icons.Rounded.PhotoLibrary,
                title = "No photos found",
                subtitle = "Photos on your device appear here after the media scanner finds them."
            )
            mode == 1 -> {
                val albums = remember(images) { images.groupBy { it.bucket }.toList().sortedByDescending { it.second.size } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(albums, key = { it.first }) { (name, list) ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = {
                                album = name
                                mode = 2
                            },
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                val cover = rememberThumbnail(File(list.first().path), 160)
                                Box(
                                    Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NexColors.Mint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cover != null) {
                                        Image(
                                            bitmap = cover.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, color = NexColors.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${list.size} photo${if (list.size == 1) "" else "s"}", color = NexColors.TextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            mode == 2 -> {
                val list = remember(images, album) { images.filter { it.bucket == album } }
                PhotoGrid(list = list, onClick = { img ->
                    val file = File(img.path)
                    if (file.exists()) vm.openItem(file.toItem())
                })
            }
            else -> {
                val groups = remember(images) {
                    val fmt = SimpleDateFormat("MMMM yyyy", Locale.US)
                    images.groupBy { fmt.format(java.util.Date(it.dateAddedMs)) }
                        .entries.sortedByDescending { it.value.firstOrNull()?.dateAddedMs ?: 0L }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((month, list) in groups) {
                        item(key = "m_$month") {
                            Text(
                                "$month · ${list.size}",
                                color = NexColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                            )
                        }
                        item(key = "g_$month") {
                            // Grid bento style: 3 columns, fixed rows of 3
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                list.chunked(3).forEach { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        rowItems.forEach { img ->
                                            PhotoTile(
                                                img = img,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    val file = File(img.path)
                                                    if (file.exists()) vm.openItem(file.toItem())
                                                }
                                            )
                                        }
                                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoTile(img: MediaImage, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val px = with(LocalDensity.current) { 120.dp.roundToPx() }
    val thumb = rememberThumbnail(File(img.path), px)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Glass.border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb.asImageBitmap(),
                contentDescription = img.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("…", color = NexColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PhotoGrid(list: List<MediaImage>, onClick: (MediaImage) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(list, key = { it.path }) { img ->
            PhotoTile(img = img, onClick = { onClick(img) })
        }
    }
}
