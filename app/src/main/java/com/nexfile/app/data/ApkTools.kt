package com.nexfile.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.graphics.drawable.Drawable
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class AppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val size: Long,
    val apkPath: String,
    val system: Boolean,
    val icon: Drawable? = null
)

data class ApkDetails(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val size: Long,
    val permissions: List<String>,
    val signatures: List<String>,
    val activities: Int,
    val path: String
)

object ApkTools {

    private fun flagsRead(): Int {
        return if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
    }

    fun installedApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val list = ArrayList<AppEntry>()
        try {
            val packages = pm.getInstalledPackages(0)
            for (p in packages) {
                val app = p.applicationInfo ?: continue
                val label = try {
                    app.loadLabel(pm).toString()
                } catch (_: Exception) {
                    p.packageName
                }
                val code = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else {
                    @Suppress("DEPRECATION")
                    p.versionCode.toLong()
                }
                val icon = try {
                    app.loadIcon(pm)
                } catch (_: Exception) {
                    null
                }
                val path = app.sourceDir ?: ""
                val size = if (path.isNotEmpty()) File(path).length() else 0L
                list.add(
                    AppEntry(
                        label = label.ifBlank { p.packageName },
                        packageName = p.packageName,
                        versionName = p.versionName ?: "",
                        versionCode = code,
                        size = size,
                        apkPath = path,
                        system = (app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                        icon = icon
                    )
                )
            }
        } catch (_: Exception) {
        }
        return list.sortedBy { it.label.lowercase() }
    }

    fun inspectApk(context: Context, file: File): ApkDetails? {
        return try {
            val pm = context.packageManager
            val flags = flagsRead()
            @Suppress("DEPRECATION")
            val info = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return null
            val app = info.applicationInfo ?: return null
            app.sourceDir = file.absolutePath
            app.publicSourceDir = file.absolutePath
            val label = try {
                app.loadLabel(pm).toString()
            } catch (_: Exception) {
                info.packageName
            }
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            val signatures = ArrayList<String>()
            try {
                val sigs: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
                    info.signingInfo?.apkContentsSigners
                        ?: info.signingInfo?.signingCertificateHistory
                } else {
                    @Suppress("DEPRECATION")
                    info.signatures
                }
                sigs?.forEach { sig -> signatures.add(sha256(sig.toByteArray())) }
            } catch (_: Exception) {
            }
            val activities = try {
                info.activities?.size ?: 0
            } catch (_: Exception) {
                0
            }
            ApkDetails(
                label = label,
                packageName = info.packageName,
                versionName = info.versionName ?: "",
                versionCode = code,
                minSdk = app.minSdkVersion,
                targetSdk = app.targetSdkVersion,
                size = file.length(),
                permissions = info.requestedPermissions?.toList() ?: emptyList(),
                signatures = signatures,
                activities = activities,
                path = file.absolutePath
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }

    /** Copies installed APKs to destDir. Returns (copied, failed). */
    fun backupApks(apps: List<AppEntry>, destDir: File, onProgress: (String) -> Unit = {}): Pair<Int, Int> {
        if (!destDir.exists()) destDir.mkdirs()
        var copied = 0
        var failed = 0
        for (app in apps) {
            val src = File(app.apkPath)
            if (app.apkPath.isEmpty() || !src.exists()) {
                failed++
                continue
            }
            onProgress("Backing up ${app.label}…")
            val safeLabel = FileTools.sanitizeFileName(app.label)
            val name = "${safeLabel}_${app.versionName.ifBlank { "app" }}.apk"
            val dest = FileRepository.uniqueFile(destDir, name)
            try {
                FileInputStream(src).use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output, 64 * 1024) }
                }
                if (dest.length() == src.length()) copied++ else {
                    dest.delete()
                    failed++
                }
            } catch (_: Exception) {
                failed++
            }
        }
        onProgress("Done")
        return copied to failed
    }

    fun defaultBackupDir(): File = File(FileRepository.root, "Download/NexFile_APK_Backups")
}
