package com.nexfile.app.data

import android.content.Context
import android.provider.MediaStore
import java.io.File

object RecentManager {

    fun loadRecents(context: Context, limit: Int = 60): List<FileItem> {
        val result = ArrayList<FileItem>()
        try {
            val collection = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )
            val sort = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            context.contentResolver.query(collection, projection, null, null, sort)?.use { cursor ->
                val dataIndex = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                if (dataIndex < 0) return@use
                while (cursor.moveToNext() && result.size < limit) {
                    val path = cursor.getString(dataIndex) ?: continue
                    if (path.startsWith("/storage/emulated/0/Android/")) continue
                    val file = File(path)
                    try {
                        if (file.exists() && file.isFile && !file.isHidden) {
                            result.add(file.toItem())
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
        }
        return result
    }
}
