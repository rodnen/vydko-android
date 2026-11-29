package com.rodnen.vydko.ui.main

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass


@Composable
fun UpdateInstallSection(
    state: InstallState,
    onStart: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (state) {
            InstallState.Idle -> {
                UpdateActionButton(stringResource(R.string.update_install), R.drawable.ic_download, onClick = onStart)
                HorizontalDivider(color = c.glassBorderSubtle)
                UpdateActionButton(stringResource(R.string.update_open_release), R.drawable.ic_open_external, onClick = onOpenRelease)
            }

            InstallState.Started -> {
                Text(
                    stringResource(R.string.update_download_started),
                    color = c.text,
                    fontSize = 14.sp
                )
                HorizontalDivider(color = c.glassBorderSubtle)
                UpdateActionButton(stringResource(R.string.update_open_downloads), R.drawable.ic_arrow_next, onClick = onOpenDownloads)
            }

            is InstallState.Failed -> {
                Text(
                    state.text.asString(),
                    color = c.statusBadgeDanger,
                    fontSize = 14.sp
                )
                HorizontalDivider(color = c.glassBorderSubtle)
                UpdateActionButton(stringResource(R.string.retry), R.drawable.ic_refresh, onClick = onStart)
                HorizontalDivider(color = c.glassBorderSubtle)
                UpdateActionButton(stringResource(R.string.update_open_release), R.drawable.ic_open_external, onClick = onOpenRelease)
            }
        }
    }
}

@Composable
private fun UpdateActionButton(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = c.accentText,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp)
        )
        AppIcon(
            icon,
            tint = c.accentText,
            size = 18.dp
        )
    }
}

@Composable
private fun PreviewUpdateInstall(state: InstallState) =
    VydkoPreview(fillScreen = true) {
        UpdateInstallSection(
            state = state,
            onStart = {},
            onOpenDownloads = {},
            onOpenRelease = {}
        )
    }

@ScreenPreviews
@Composable
private fun UpdateInstallIdlePreview() = PreviewUpdateInstall(InstallState.Idle)

@ScreenPreviews
@Composable
private fun UpdateInstallStartedPreview() = PreviewUpdateInstall(InstallState.Started)
