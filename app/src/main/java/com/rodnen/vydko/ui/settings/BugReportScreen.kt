package com.rodnen.vydko.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.core.ApiException
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.ui.common.GlassCard
import com.rodnen.vydko.ui.common.SectionDescription
import com.rodnen.vydko.ui.common.SectionTitle
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.IconSide
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.main.NavActionBar
import com.rodnen.vydko.ui.main.NavButton
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.Vydko
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val MIN_PROBLEM = 10
private const val MAX_PROBLEM = 500
private const val MIN_STEPS = 30
private const val MAX_STEPS = 1000

/** Двокроковий звіт про помилку: 1) опис проблеми, 2) кроки для відтворення. */
@Composable
fun  BugReportScreen(vm: MainViewModel, onBack: () -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var problem by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var sending by rememberSaveable { mutableStateOf(false) }

    fun validate(): Boolean {
        val text = (if (step == 1) problem else steps).trim()
        val (min, max) = if (step == 1) MIN_PROBLEM to MAX_PROBLEM else MIN_STEPS to MAX_STEPS
        error = when {
            text.isEmpty() -> if (step == 1) R.string.dialog_bug_problem_required else R.string.dialog_bug_steps_required
            text.length < min -> if (step == 1) R.string.dialog_bug_min10 else R.string.dialog_bug_min30
            text.length > max -> if (step == 1) R.string.dialog_bug_problem_too_long else R.string.dialog_bug_steps_too_long
            else -> null
        }
        return error == null
    }

    fun send() {
        sending = true
        vm.toast(UiText.res(R.string.dialog_bug_sending))
        scope.launch {
            try {
                vm.sendBugReport(problem.trim(), steps.trim())
                vm.toast(UiText.res(R.string.dialog_bug_sent))
                onBack()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                vm.toast(e.text)
            } catch (e: Exception) {
                vm.toast(UiText.res(R.string.dialog_bug_send_error))
            } finally {
                sending = false
            }
        }
    }

    BugReportContent(
        step = step,
        value = if (step == 1) problem else steps,
        errorRes = error,
        sending = sending,
        onValueChange = {
            val max = if (step == 1) MAX_PROBLEM else MAX_STEPS
            val v = it.take(max + 50)
            if (step == 1) problem = v else steps = v
            error = null
        },
        onBack = { if (step == 2 && !sending) step = 1 else onBack() },
        onClose = { onClose() },
        onSecondary = { if (step == 2) step = 1 else onBack() },
        onPrimary = {
            if (validate()) {
                if (step == 1) step = 2 else send()
            }
        }
    )
}

/** Чиста розмітка форми звіту: стан і дії приходять ззовні. */
@Composable
private fun BugReportContent(
    step: Int,
    value: String,
    @StringRes errorRes: Int?,
    sending: Boolean,
    onValueChange: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onSecondary: () -> Unit,
    onPrimary: () -> Unit
) {
    val c = Vydko.colors
    val max = if (step == 1) MAX_PROBLEM else MAX_STEPS

    val fText = if(step == 1) R.string.dialog_cancel else R.string.dialog_back
    val fIcon = if(step == 1) null else R.drawable.ic_arrow_back

    val sText = if(step == 1) R.string.dialog_next else R.string.dialog_send
    val sIcon = if(step == 1) R.drawable.ic_arrow_next else null

    SubScreen(
        title = stringResource(R.string.dialog_bug_report_title),
        onBack = onBack,
        onClose = onClose,
        bottomBar = {
            NavActionBar(
                first = NavButton(
                    text = stringResource(fText),
                    icon = fIcon,
                    onClick = onSecondary,
                    enabled = !sending
                ),
                second = NavButton(
                    text = stringResource(sText),
                    icon = sIcon,
                    iconSide = IconSide.END,
                    primary = true,
                    onClick = onPrimary,
                    enabled = !sending,
                )
            )
        }
    ) {
        SectionTitle(stringResource(if (step == 1) R.string.dialog_bug_problem_title else R.string.dialog_bug_steps_title))

        GlassCard {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = {
                    Text(
                        stringResource(
                            if (step == 1) R.string.dialog_bug_problem_placeholder
                            else R.string.dialog_bug_steps_placeholder
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                isError = errorRes != null,
                enabled = !sending,
                minLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    errorBorderColor = Color.Transparent
                )
            )

            Box(Modifier
                .fillMaxWidth()
            ) {
                Text(
                    stringResource(R.string.bug_step_counter, step, 2),
                    color = c.textSecondary,
                    fontSize = 13.sp
                )

                Text(
                    text = errorRes?.let { stringResource(it) } ?: "${value.length}/$max",
                    fontSize = 13.sp,
                    color = if (errorRes != null) c.statusBadgeDanger else c.textSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        SectionDescription(stringResource(if (step == 1) R.string.dialog_bug_problem_hint else R.string.dialog_bug_steps_hint))
    }
}

// --- Preview ---

@Composable
private fun PreviewBugReport(
    step: Int,
    value: String,
    errorRes: Int? = null,
    sending: Boolean = false
) =
    VydkoPreview(fillScreen = true) {
        BugReportContent(step, value, errorRes, sending, {}, {}, {}, {}, {})
    }

@ScreenPreviews
@Composable
private fun BugReportStep1Preview() = PreviewBugReport(step = 1, value = "")

@ScreenPreviews
@Composable
private fun BugReportStep1ErrorPreview() =
    PreviewBugReport(step = 1, value = "Не працює", errorRes = R.string.dialog_bug_min10)

@ScreenPreviews
@Composable
private fun BugReportStep2SendingPreview() = PreviewBugReport(
    step = 2,
    value = "1. Відкрити застосунок\n2. Обрати чергу 3.1\n3. Натиснути «Оновити»",
    sending = true
)
