package com.nexfile.app.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.nexfile.app.data.AppLock
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexBackground
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors

/** Full-screen PIN / biometric lock shown when app lock is enabled. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var biometricReady by remember { mutableStateOf(false) }
    val activity = remember(context) { context.findFragmentActivity() }

    LaunchedEffect(Unit) {
        biometricReady = try {
            AppLock.biometricEnabled(context) &&
                BiometricManager.from(context)
                    .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun verify() {
        if (pin.length < 4) {
            error = "Enter your PIN"
            return
        }
        if (AppLock.verifyPin(context, pin)) {
            error = null
            onUnlock()
        } else {
            error = "Wrong PIN. Try again."
            pin = ""
        }
    }

    fun promptBiometric() {
        val act = activity ?: return
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    error = null
                    onUnlock()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON && errorCode != BiometricPrompt.ERROR_USER_CANCELED) {
                        error = errString.toString()
                    }
                }
            }
            val prompt = BiometricPrompt(act, executor, callback)
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock NexFile")
                .setSubtitle("Use your fingerprint or face")
                .setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
            prompt.authenticate(info)
        } catch (_: Exception) {
            error = "Biometric unlock is not available right now"
        }
    }

    LaunchedEffect(biometricReady) {
        if (biometricReady) promptBiometric()
    }

    NexBackground {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(NexColors.Mint.copy(alpha = 0.16f))
                    .border(1.dp, Glass.borderFor(NexColors.Mint), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("NexFile is locked", color = NexColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text("Enter your PIN to continue", color = NexColors.TextSecondary, fontSize = 13.sp)

            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(6) { index ->
                    val filled = index < pin.length
                    val visible = index < pin.length && pin.length <= 6
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (filled) NexColors.Mint else Color.White.copy(alpha = 0.10f))
                            .border(1.dp, if (filled) Glass.borderFor(NexColors.Mint) else Glass.border, CircleShape)
                    )
                    @Suppress("UNUSED_VARIABLE")
                    val _v = visible
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                error ?: "PIN is 4 to 6 digits",
                color = if (error != null) NexColors.Amber else NexColors.TextSecondary.copy(alpha = 0.8f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))

            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                keys.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val shape = RoundedCornerShape(20.dp)
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .clip(shape)
                                        .background(Glass.fill)
                                        .border(1.dp, Glass.border, shape)
                                        .clickable {
                                            error = null
                                            pin = when (key) {
                                                "⌫" -> pin.dropLast(1)
                                                else -> if (pin.length < 6) pin + key else pin
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(key, color = NexColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            NexButton(
                text = "Unlock",
                onClick = { verify() },
                modifier = Modifier.fillMaxWidth(),
                enabled = pin.length >= 4
            )
            if (biometricReady) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { promptBiometric() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = NexColors.Sky, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(0.dp))
                    Text("  Use fingerprint or face", color = NexColors.Sky, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassCard(
                shape = RoundedCornerShape(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    "Your PIN is stored only as a salted hash on this device.",
                    color = NexColors.TextSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
