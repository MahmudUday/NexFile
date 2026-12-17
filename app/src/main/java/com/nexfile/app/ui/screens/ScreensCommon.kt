package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.delay

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    action: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 10.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = TextStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    brush = NexColors.textGradient,
                    letterSpacing = 0.2.sp
                )
            )
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        action()
    }
}

@Composable
fun LoadingBox(label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(12.dp))
        Text(label, color = NexColors.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
fun TransientNotice(
    message: String?,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message == null) return
    val currentOnExpire by rememberUpdatedState(onExpire)
    LaunchedEffect(message) {
        delay(2600)
        currentOnExpire()
    }
    Surface(
        modifier = modifier.padding(horizontal = 24.dp),
        shape = RoundedCornerShape(50),
        color = NexColors.Surface3,
        border = BorderStroke(1.dp, NexColors.Mint.copy(alpha = 0.35f)),
        shadowElevation = 8.dp
    ) {
        Text(
            message,
            color = NexColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
