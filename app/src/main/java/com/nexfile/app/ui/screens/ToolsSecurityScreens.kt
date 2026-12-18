package com.nexfile.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.AppLock
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.TrashManager
import com.nexfile.app.data.VaultEntry
import com.nexfile.app.data.VaultManager
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ============================================================
// Private vault
// ============================================================

@Composable
fun VaultScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = remember { VaultManager(context) }
    val lockNeeded = remember { AppLock.isEnabled(context) }
    var unlocked by remember { mutableStateOf(!lockNeeded) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<VaultEntry>>(emptyList()) }
    var totalBytes by remember { mutableStateOf(0L) }
    var picking by remember { mutableStateOf(false) }
    var confirmingImport by remember { mutableStateOf<List<File>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf<VaultEntry?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh, unlocked) {
        if (!unlocked) return@LaunchedEffect
        val (list, total) = withContext(Dispatchers.IO) {
            vault.list() to vault.totalBytes()
        }
        entries = list
        totalBytes = total
    }

    if (!unlocked) {
        ToolScreenFrame(title = "Private vault", subtitle = "Enter your app lock PIN to open the vault", onBack = onBack) {
            ToolCard {
                NexTextField(
                    value = pin,
                    onValueChange = { v -> pin = v.filter { it.isDigit() }.take(6) },
                    placeholder = "App lock PIN"
                )
                ToolPrimaryButton(
                    text = "Unlock vault",
                    onClick = {
                        if (AppLock.verifyPin(context, pin)) {
                            unlocked = true
                            pinError = null
                        } else {
                            pinError = "Wrong PIN"
                        }
                        pin = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                pinError?.let { ToolNote(it, NexColors.Amber) }
            }
        }
        return
    }

    if (picking) {
        ToolFilePicker(
            title = "Move files to Vault",
            subtitle = "Files are encrypted with AES-256. Originals go to the Recycle Bin.",
            multi = true,
            onBack = { picking = false },
            onPick = {
                picking = false
                if (it.isNotEmpty()) confirmingImport = it
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToolHeader(
                title = "Private vault",
                subtitle = "${entries.size} file${if (entries.size == 1) "" else "s"} · ${FileRepository.formatSize(totalBytes)} · AES-256-GCM",
                onBack = onBack,
                trailing = { ToolButton(text = "Add files", onClick = { picking = true }, tint = NexColors.Mint) }
            )
            notice?.let {
                Text(it, color = if (noticeOk) NexColors.Mint else NexColors.Amber, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
            if (entries.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Your vault is empty", color = NexColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap Add files to encrypt documents, photos or any file with AES-256. The key is kept in the Android Keystore and never leaves the device.",
                        color = NexColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    ToolPrimaryButton(text = "Choose files to protect", onClick = { picking = true }, modifier = Modifier.fillMaxWidth())
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(entry.name, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${FileRepository.formatSize(entry.size)} · encrypted ${FileRepository.formatDate(entry.addedAt)}",
                                    color = NexColors.TextSecondary, fontSize = 11.5.sp
                                )
                                Spacer(Modifier.height(7.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ToolButton(
                                        text = "Export",
                                        onClick = {
                                            if (busy != null) return@ToolButton
                                            busy = "Decrypting…"
                                            notice = null
                                            scope.launch {
                                                val destDir = File(FileRepository.root, "Download/NexFile_Vault")
                                                val (file, err) = withContext(Dispatchers.IO) { vault.exportEntry(entry, destDir) }
                                                busy = null
                                                noticeOk = err == null
                                                notice = if (file != null) "Exported to Download/NexFile_Vault/${file.name}" else err ?: "Could not export"
                                            }
                                        },
                                        tint = NexColors.Mint
                                    )
                                    ToolButton(
                                        text = "Delete",
                                        onClick = { confirmDelete = entry },
                                        tint = NexColors.Red
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        busy?.let { OperationOverlay(it) }
    }

    if (confirmingImport.isNotEmpty()) {
        ConfirmDialog(
            title = "Encrypt and move to Vault?",
            message = "${confirmingImport.size} file${if (confirmingImport.size == 1) "" else "s"} will be encrypted with AES-256 and the originals moved to the Recycle Bin.",
            confirmLabel = "Move to Vault",
            danger = false,
            onDismiss = { confirmingImport = emptyList() },
            onConfirm = {
                val files = confirmingImport
                confirmingImport = emptyList()
                busy = "Encrypting…"
                notice = null
                scope.launch {
                    val trash = TrashManager(context)
                    val (imported, error) = withContext(Dispatchers.IO) {
                        vault.importFiles(files, trash) { p -> busy = p }
                    }
                    busy = null
                    noticeOk = imported > 0
                    notice = if (imported > 0) "Moved $imported file${if (imported == 1) "" else "s"} to Vault" + (if (error != null) " · $error" else "") else error ?: "Nothing was imported"
                    refresh++
                }
            }
        )
    }

    confirmDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete from Vault?",
            message = "${entry.name} will be permanently deleted and cannot be restored.",
            confirmLabel = "Delete forever",
            danger = true,
            onDismiss = { confirmDelete = null },
            onConfirm = {
                confirmDelete = null
                busy = "Deleting…"
                scope.launch {
                    withContext(Dispatchers.IO) { vault.deleteEntry(entry) }
                    busy = null
                    noticeOk = true
                    notice = "Deleted ${entry.name}"
                    refresh++
                }
            }
        )
    }
}

// ============================================================
// App lock settings
// ============================================================

@Composable
fun AppLockSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(AppLock.isEnabled(context)) }
    var biometric by remember { mutableStateOf(AppLock.biometricEnabled(context)) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }

    ToolScreenFrame(
        title = "App lock",
        subtitle = "Protect NexFile with a PIN and biometrics",
        onBack = onBack
    ) {
        ToolCard(tint = NexColors.Sky.copy(alpha = 0.35f)) {
            ToolTitle(
                if (enabled) "App lock is ON" else "App lock is OFF",
                if (enabled) "NexFile asks for your PIN when it opens or returns from the background."
                else "Turn it on to require a 4 to 6 digit PIN before anyone can open NexFile."
            )
            if (enabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Biometric unlock", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Use fingerprint or face on the lock screen", color = NexColors.TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = biometric,
                        onCheckedChange = { on ->
                            AppLock.setBiometric(context, on)
                            biometric = on
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NexColors.OnMint,
                            checkedTrackColor = NexColors.Mint,
                            uncheckedThumbColor = NexColors.TextSecondary,
                            uncheckedTrackColor = NexColors.Surface3,
                            uncheckedBorderColor = NexColors.Outline
                        )
                    )
                }
            }
        }
        ToolCard {
            if (enabled) {
                ToolTitle("Change or disable", "Enter your current PIN first")
                NexTextField(value = currentPin, onValueChange = { currentPin = it.filter { c -> c.isDigit() }.take(6) }, placeholder = "Current PIN")
                NexTextField(value = newPin, onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) }, placeholder = "New PIN (4-6 digits)")
                NexTextField(value = confirmPin, onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(6) }, placeholder = "Confirm new PIN")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolButton(
                        text = "Change PIN",
                        onClick = {
                            when {
                                !AppLock.verifyPin(context, currentPin) -> {
                                    noticeOk = false
                                    notice = "Current PIN is wrong"
                                }
                                newPin != confirmPin -> {
                                    noticeOk = false
                                    notice = "New PIN and confirmation do not match"
                                }
                                else -> {
                                    val err = AppLock.setPin(context, newPin)
                                    noticeOk = err == null
                                    notice = err ?: "PIN changed"
                                    currentPin = ""; newPin = ""; confirmPin = ""
                                }
                            }
                        },
                        tint = NexColors.Mint
                    )
                    ToolButton(
                        text = "Disable lock",
                        onClick = {
                            if (!AppLock.verifyPin(context, currentPin)) {
                                noticeOk = false
                                notice = "Current PIN is wrong"
                            } else {
                                AppLock.disable(context)
                                selfLockReset(context)
                                enabled = false
                                biometric = false
                                currentPin = ""; newPin = ""; confirmPin = ""
                                noticeOk = true
                                notice = "App lock is off"
                            }
                        },
                        tint = NexColors.Red
                    )
                }
            } else {
                ToolTitle("Set a PIN", "Choose a 4 to 6 digit PIN")
                NexTextField(value = newPin, onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) }, placeholder = "New PIN (4-6 digits)")
                NexTextField(value = confirmPin, onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(6) }, placeholder = "Confirm PIN")
                ToolPrimaryButton(
                    text = "Enable app lock",
                    onClick = {
                        when {
                            !AppLock.isValidPin(newPin) -> {
                                noticeOk = false
                                notice = "PIN must be 4 to 6 digits"
                            }
                            newPin != confirmPin -> {
                                noticeOk = false
                                notice = "PIN and confirmation do not match"
                            }
                            else -> {
                                val err = AppLock.setPin(context, newPin)
                                noticeOk = err == null
                                notice = err ?: "App lock is on. Your PIN is stored only as a salted hash."
                                if (err == null) {
                                    enabled = true
                                    newPin = ""; confirmPin = ""
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        notice?.let { ToolNote(it, if (noticeOk) NexColors.Mint else NexColors.Amber) }
        ToolNote("If you forget your PIN, clearing NexFile app data from Android Settings removes the lock. Vault files need the Keystore key, so they cannot be decrypted after clearing app data.", NexColors.TextSecondary)
    }
    @Suppress("unused")
    val unusedScope = scope
}

/** After the lock is turned off, make sure the running activity does not keep asking for it. */
private fun selfLockReset(context: android.content.Context) {
    try {
        val intent = android.content.Intent("com.nexfile.app.LOCK_CHANGED").setPackage(context.packageName)
        context.sendBroadcast(intent)
    } catch (_: Exception) {
    }
}

@Suppress("unused")
private val unusedGlass = Glass
