package com.rodnen.vydko.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.ui.common.GlassCard
import com.rodnen.vydko.ui.common.SettingsRow
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.Vydko

@Composable
fun SupportScreen(onBack: () -> Unit, onCrypto: (String) -> Unit) {
    val c = Vydko.colors
    val ctx = LocalContext.current
    SubScreen(stringResource(R.string.dialog_support_title), onBack) {
        GlassCard {
            Text(stringResource(R.string.dialog_support_thanks), color = c.text, fontSize = 18.sp)
            Text(stringResource(R.string.dialog_support_intro), color = c.textSecondary, fontSize = 14.sp)
            Text(stringResource(R.string.dialog_support_ask), color = c.textSecondary, fontSize = 14.sp)
        }
        SettingsRow(R.drawable.ic_coffee, "Donatello") { openUrl(ctx, Constants.DONATE_URL) }
        SettingsRow(R.drawable.ic_btc, stringResource(R.string.dialog_crypto_title_btc), originalIconColor = true) { onCrypto("btc") }
        SettingsRow(R.drawable.ic_eth, stringResource(R.string.dialog_crypto_title_eth), originalIconColor = true) { onCrypto("eth") }
        SettingsRow(R.drawable.ic_usdt, stringResource(R.string.dialog_crypto_title_usdt), originalIconColor = true) { onCrypto("usdt") }
    }
}

/** Stateful-обгортка: єдине, що потрібно від ViewModel, — показ toast. */
@Composable
fun CryptoScreen(key: String, vm: MainViewModel, onBack: () -> Unit) {
    CryptoScreenContent(key, onToast = { vm.toast(it) }, onBack = onBack)
}

@Composable
private fun CryptoScreenContent(key: String, onToast: (UiText) -> Unit, onBack: () -> Unit) {
    val c = Vydko.colors
    val ctx = LocalContext.current
    val info = Constants.CRYPTO[key]
    SubScreen(info?.let { stringResource(it.title) } ?: "", onBack) {
        if (info == null) return@SubScreen
        GlassCard {
            Text(stringResource(R.string.dialog_crypto_details), color = c.text, fontSize = 16.sp)
            Text(stringResource(R.string.dialog_crypto_instructions), color = c.textSecondary, fontSize = 13.sp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // QR завжди на білому тлі, щоб його можна було зчитати і в темній темі.
                Image(
                    painterResource(info.qr), null,
                    Modifier.size(220.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(10.dp)
                )
            }
            Text(stringResource(R.string.dialog_crypto_deposit_address), color = c.textSecondary, fontSize = 13.sp)
            Text(info.address, color = c.text, fontSize = 14.sp, textAlign = TextAlign.Start)
            Button(
                onClick = {
                    val ok = runCatching {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("address", info.address))
                    }.isSuccess
                    onToast(UiText.res(if (ok) R.string.dialog_copy_success else R.string.dialog_copy_failure))
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.dialog_crypto_copy)) }
        }
    }
}

// --- Preview ---

@ScreenPreviews
@Composable
private fun SupportScreenPreview() = VydkoPreview(fillScreen = true) {
    SupportScreen(onBack = {}, onCrypto = {})
}

@ScreenPreviews
@Composable
private fun CryptoScreenPreview() = VydkoPreview(fillScreen = true) {
    CryptoScreenContent("btc", onToast = {}, onBack = {})
}
