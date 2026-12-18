package com.nexfile.app.data

import android.content.Context
import android.provider.MediaStore
import java.io.File

data class MediaImage(
    val path: String,
    val name: String,
    val bucket: String,
    val dateAddedMs: Long,
    val size: Long
)

data class MediaSong(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val size: Long
)

/** Reads images, albums and songs from MediaStore. Falls back gracefully when a column is missing. */
object MediaLibrary {

    fun images(context: Context, limit: Int = 4000): List<MediaImage> {
        val list = ArrayList<MediaImage>()
        try {
            val projection = arrayOf(
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.SIZE
            )
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val pathIdx = c.getColumnIndex(MediaStore.Images.Media.DATA)
                val nameIdx = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val dateIdx = c.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val sizeIdx = c.getColumnIndex(MediaStore.Images.Media.SIZE)
                while (c.moveToNext() && list.size < limit) {
                    val path = if (pathIdx >= 0) c.getString(pathIdx) else null
                    if (path.isNullOrEmpty()) continue
                    val file = File(path)
                    if (!file.exists()) continue
                    val name = if (nameIdx >= 0) c.getString(nameIdx) ?: file.name else file.name
                    val bucket = file.parentFile?.name ?: "Other"
                    val added = if (dateIdx >= 0) c.getLong(dateIdx) * 1000L else file.lastModified()
                    val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else file.length()
                    list.add(MediaImage(path, name, bucket, added, size))
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun songs(context: Context, limit: Int = 3000): List<MediaSong> {
        val list = ArrayList<MediaSong>()
        try {
            val projection = arrayOf(
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE
            )
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val pathIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val titleIdx = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durIdx = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeIdx = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                while (c.moveToNext() && list.size < limit) {
                    val path = if (pathIdx >= 0) c.getString(pathIdx) else null
                    if (path.isNullOrEmpty()) continue
                    val file = File(path)
                    if (!file.exists()) continue
                    list.add(
                        MediaSong(
                            path = path,
                            title = (if (titleIdx >= 0) c.getString(titleIdx) else null)?.ifBlank { null } ?: file.nameWithoutExtension,
                            artist = (if (artistIdx >= 0) c.getString(artistIdx) else null)?.ifBlank { null }?.takeIf { it != "<unknown>" } ?: "Unknown artist",
                            album = (if (albumIdx >= 0) c.getString(albumIdx) else null)?.ifBlank { null }?.takeIf { it != "<unknown>" } ?: "Unknown album",
                            durationMs = if (durIdx >= 0) c.getLong(durIdx) else 0L,
                            size = if (sizeIdx >= 0) c.getLong(sizeIdx) else file.length()
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }
}
