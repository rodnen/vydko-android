package com.rodnen.vydko.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.VydkoTheme
import com.rodnen.vydko.ui.theme.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ToastKind { INFO, SUCCESS, WARNING, ERROR }

data class ToastMessage(val text: UiText, val kind: ToastKind = ToastKind.INFO)

@Stable
class ToastState {
    var current by mutableStateOf<ToastMessage?>(null); private set
    var visible by mutableStateOf(false); private set
    private val mutex = Mutex()

    suspend fun show(message: ToastMessage, durationMs: Long = 2_500) {
        mutex.withLock {
            current = message
            visible = true
            delay(durationMs)
            visible = false
            delay(250)
        }
    }
}

@Composable
fun ToastHost(state: ToastState, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = state.visible,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
    ) {
        state.current?.let { ToastView(it) }
    }
}

@Composable
fun ToastView(message: ToastMessage) {
    val c = Vydko.colors
    val (icon, bg, tint) = when (message.kind) {
        ToastKind.SUCCESS -> Triple(R.drawable.ic_check, c.toastOkBg, c.toastOk)
        ToastKind.ERROR -> Triple(R.drawable.ic_error, c.toastDangerBg, c.toastDanger)
        ToastKind.WARNING -> Triple(R.drawable.ic_warning, c.toastWarnBg, c.toastWarn)
        ToastKind.INFO -> Triple(R.drawable.ic_info, c.toastInfoBg, c.toastInfo)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .widthIn(max = 420.dp)
                .glass(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(icon, tint = tint, size = 20.dp)
            Spacer(Modifier.width(10.dp))
            Text(message.text.asString(), color = tint, fontSize = 14.sp)
        }
    }
}

@ThemePreviews
@Composable
private fun ToastPreviewContent() {
    VydkoTheme {
        Box(Modifier.background(Vydko.colors.scene).padding(vertical = 24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ToastView(ToastMessage(UiText.plain("Інформаційне повідомлення"), ToastKind.INFO))
                ToastView(ToastMessage(UiText.plain("Налаштування збережено"), ToastKind.SUCCESS))
                ToastView(ToastMessage(UiText.plain("Помилка відправлення звіту"), ToastKind.ERROR))
                ToastView(ToastMessage(UiText.plain("Повідомлення про попередження"), ToastKind.WARNING))
            }
        }
    }
}
