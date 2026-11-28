package com.rodnen.vydko.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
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
                UpdateActionButton(stringResource(R.string.update_install), primary = true, onClick = onStart)
                UpdateActionButton(stringResource(R.string.update_open_release), primary = false, onClick = onOpenRelease)
            }

            InstallState.Started -> {
                Text(
                    stringResource(R.string.update_download_started),
                    color = c.text,
                    fontSize = 14.sp
                )
                UpdateActionButton(stringResource(R.string.update_open_downloads), primary = true, onClick = onOpenDownloads)
            }

            is InstallState.Failed -> {
                Text(
                    state.text.asString(),
                    color = c.statusBadgeDanger,
                    fontSize = 14.sp
                )
                UpdateActionButton(stringResource(R.string.retry), primary = true, onClick = onStart)
                UpdateActionButton(stringResource(R.string.update_open_release), primary = false, onClick = onOpenRelease)
            }
        }
    }
}

@Composable
private fun UpdateActionButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val c = Vydko.colors
    val shape = RoundedCornerShape(14.dp)
    val base = Modifier
        .fillMaxWidth()
        .glass(shape)
        .let { if (primary) it.background(c.accent, shape) else it }
    Box(
        base.clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (primary) c.textForAccent else c.accentText,
            fontSize = 14.sp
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
