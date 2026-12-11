package com.rodnen.vydko.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.ui.common.GlassCard
import com.rodnen.vydko.ui.common.RowTrailing
import com.rodnen.vydko.ui.common.SectionTitle
import com.rodnen.vydko.ui.common.SettingsRow
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.main.VersionState
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass

@Composable
fun SupportScreen(onBack: () -> Unit, onClose: () -> Unit, onCrypto: (String) -> Unit) {
    val c = Vydko.colors
    val ctx = LocalContext.current
    SubScreen(stringResource(R.string.dialog_support_title), onBack, onClose) {
        GlassCard {
            Text(stringResource(R.string.dialog_support_thanks), color = c.text, fontSize = 18.sp)
            Text(stringResource(R.string.dialog_support_intro), color = c.textSecondary, fontSize = 14.sp)
            Text(stringResource(R.string.dialog_support_ask), color = c.textSecondary, fontSize = 14.sp)
        }
        SettingsRow(
            icon = R.drawable.ic_coffee,
            title = "Donatello",
            trailing = RowTrailing.External,
            onClick = { openUrl(ctx, Constants.DONATE_URL) }
        )

        SettingsRow(
            icon = R.drawable.ic_btc,
            title = stringResource(R.string.dialog_crypto_title_btc),
            originalIconColor = true,
            trailing = RowTrailing.Arrow,
            onClick = { onCrypto("btc") }
        )

        SettingsRow(
            icon = R.drawable.ic_eth,
            title = stringResource(R.string.dialog_crypto_title_eth),
            originalIconColor = true,
            trailing = RowTrailing.Arrow,
            onClick = { onCrypto("eth") }
        )

        SettingsRow(
            icon = R.drawable.ic_usdt,
            title = stringResource(R.string.dialog_crypto_title_usdt),
            originalIconColor = true,
            trailing = RowTrailing.Arrow,
            onClick = { onCrypto("usdt") }
        )
    }
}

/** Stateful-обгортка: єдине, що потрібно від ViewModel, — показ toast. */
@Composable
fun CryptoScreen(key: String, vm: MainViewModel, onBack: () -> Unit, onClose: () -> Unit) {
    CryptoScreenContent(key, onToast = { vm.toast(it) }, onBack = onBack, onClose = onClose)
}

@Composable
private fun CryptoScreenContent(key: String, onToast: (UiText) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    val c = Vydko.colors
    val ctx = LocalContext.current
    val info = Constants.CRYPTO[key]
    SubScreen(info?.let { stringResource(it.title) } ?: "", onBack, onClose) {
        if (info == null) return@SubScreen
        GlassCard {
            Text(stringResource(R.string.dialog_crypto_details), color = c.text, fontSize = 16.sp)
            Text(stringResource(R.string.dialog_crypto_instructions), color = c.textSecondary, fontSize = 13.sp)
            Column(
                Modifier
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Одна спільна біла картка: QR + підпис виглядають як єдиний блок.
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // QR завжди на білому тлі, щоб його можна було зчитати і в темній темі.
                    Image(
                        painterResource(info.qr),
                        contentDescription = null,
                        modifier = Modifier.size(200.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painterResource(info.icon),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${stringResource(info.title)} (${stringResource(info.titleShort)})",
                            color = Color.Black,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            SectionTitle(stringResource(R.string.dialog_crypto_deposit_address))
            Text(info.address, color = c.text, fontSize = 12.sp, textAlign = TextAlign.Start,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(10.dp))
                        .padding(vertical = 8.dp, horizontal =10.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(14.dp))
                    .background(c.accent, RoundedCornerShape(14.dp))
                    .clickable(
                        onClick = {
                            val ok = runCatching {
                                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("address", info.address))
                            }.isSuccess
                            onToast(UiText.res(if (ok) R.string.dialog_copy_success else R.string.dialog_copy_failure))
                        },
                    )
                    .padding(vertical = 8.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.dialog_crypto_copy),
                    color = c.textForAccent,
                    fontSize = 14.sp
                )

                Spacer(Modifier.width(8.dp))

                AppIcon(
                    R.drawable.ic_copy,
                    tint = c.textForAccent,
                    size = 18.dp
                )
            }
        }
    }
}

// --- Preview ---

@ScreenPreviews
@Composable
private fun SupportScreenPreview() = VydkoPreview(fillScreen = true) {
    SupportScreen(onBack = {}, onClose = {}, onCrypto = {})
}

@ScreenPreviews
@Composable
private fun CryptoScreenPreview() = VydkoPreview(fillScreen = true) {
    CryptoScreenContent("btc", onToast = {}, onClose = {}, onBack = {})
}
