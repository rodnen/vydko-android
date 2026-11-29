package com.rodnen.vydko.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.config.SelectorSheet
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.data.local.NotificationSettings
import com.rodnen.vydko.domain.AddressItem
import com.rodnen.vydko.domain.HouseInfo
import com.rodnen.vydko.domain.address.AddressField
import com.rodnen.vydko.domain.address.AddressManager
import com.rodnen.vydko.ui.common.InfoBottomSheet
import com.rodnen.vydko.ui.common.OptionsBottomSheet
import com.rodnen.vydko.ui.preview.PreviewData
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass

/** Знімок стану блоку адреси — усе, що потрібно для відображення. */
data class AddressUiState(
    val extended: Boolean = false,
    val cityLocked: Boolean = false,
    val cityText: String = "",
    val streetText: String = "",
    val houseText: String = "",
    val suggestFor: AddressField? = null,
    val suggestions: List<AddressItem> = emptyList()
) {
    val summary: String
        get() = listOf(cityText, streetText, houseText).filter { it.isNotBlank() }
            .joinToString(", ")
}

/** Дії користувача над блоком адреси. За замовчуванням — порожні (для @Preview). */
class AddressActions(
    val onToggle: () -> Unit = {},
    val onTextChange: (AddressField, String) -> Unit = { _, _ -> },
    val onClear: (AddressField) -> Unit = {},
    val onFocusLost: (AddressField) -> Unit = {},
    val onSelect: (AddressField, AddressItem) -> Unit = { _, _ -> },
    val onCloseSuggestions: () -> Unit = {}
)

/** Stateful-обгортка: читає [AddressManager] і віддає стан у [AddressSectionContent]. */
@Composable
fun AddressSection(
    address: AddressManager,
    notif: NotificationSettings,
    fmt: Formatters,
    now: Long,
    next: Long?,
    modifier: Modifier = Modifier
) {
    val state = AddressUiState(
        extended = address.extended,
        cityLocked = address.cityLocked,
        cityText = address.cityText,
        streetText = address.streetText,
        houseText = address.houseText,
        suggestFor = address.suggestFor,
        suggestions = address.suggestions
    )
    val actions = remember(address) {
        AddressActions(
            onToggle = { address.toggleExtended() },
            onTextChange = { f, t -> address.onTextChange(f, t) },
            onClear = { address.clear(it) },
            onFocusLost = { address.onFocusLost(it) },
            onSelect = { f, item -> address.select(f, item) },
            onCloseSuggestions = { address.closeSuggestions() }
        )
    }
    AddressSectionContent(state, actions, notif, fmt, now, next, modifier)
}

@Composable
fun AddressSectionContent(
    state: AddressUiState,
    actions: AddressActions,
    notif: NotificationSettings,
    fmt: Formatters,
    now: Long,
    next: Long?,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors

    val address = state.summary.ifBlank {
        stringResource(R.string.address_not_set)
    }

    val formattedAddress = remember(address) {
        val commaIndex = address.indexOf(',')
        if (commaIndex != -1) {
            address.substring(0, commaIndex + 1) + "\n" +
                    address.substring(commaIndex + 1).trim()
        } else {
            address
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(14.dp))
            .clickable { actions.onToggle() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
        ) {

            Text(
                stringResource(R.string.address),
                color = c.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )

            val bell = if (notif.enabled && next != null) R.drawable.ic_bell_ringing else R.drawable.ic_bell_slash

            val text = when {
                !notif.enabled -> stringResource(R.string.disabled)
                next == null -> stringResource(R.string.dialog_timer_notifications_no_outage)
                else -> fmt.countdown(next - now) ?: stringResource(R.string.countdown_less_than_minute)
            }
                Row(
                    Modifier
                        .glass(RoundedCornerShape(13.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(bell,  tint = if (formattedAddress.isBlank()) c.textSecondary else c.text, size = 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(text, color = c.textSecondary, fontSize = 12.sp, maxLines = 1)
                }

        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                R.drawable.ic_location,
                tint = if (formattedAddress.isBlank()) c.textSecondary else c.text,
                size = 18.dp
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = formattedAddress.ifBlank { stringResource(R.string.address_not_set) },
                color = if (formattedAddress.isBlank()) c.textSecondary else c.text,
                fontSize = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            AppIcon(
                if (state.extended) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down,
                tint = if (formattedAddress.isBlank()) c.textSecondary else c.text,
                size = 12.dp
            )

        }

        if (state.extended) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SuggestField(
                    label = stringResource(R.string.input_city),
                    value = state.cityText,
                    enabled = !state.cityLocked,
                    state = state,
                    actions = actions,
                    field = AddressField.CITY
                )
                SuggestField(
                    label = stringResource(R.string.input_street),
                    value = state.streetText,
                    enabled = state.cityText.isNotBlank(),
                    state = state,
                    actions = actions,
                    field = AddressField.STREET
                )
                SuggestField(
                    label = stringResource(R.string.input_house_number),
                    value = state.houseText,
                    enabled = state.streetText.isNotBlank(),
                    state = state,
                    actions = actions,
                    field = AddressField.HOUSE
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuggestField(
    label: String,
    value: String,
    enabled: Boolean,
    state: AddressUiState,
    actions: AddressActions,
    field: AddressField
) {
    val c = Vydko.colors
    val expanded = state.suggestFor == field && state.suggestions.isNotEmpty()
    var hadFocus by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = {}) {
        OutlinedTextField(
            value = value,
            onValueChange = { actions.onTextChange(field, it) },
            label = { Text(label) },
            singleLine = true,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = {
                if (value.isNotEmpty() && enabled) {
                    AppIcon(
                        R.drawable.ic_cross, size = 18.dp, tint = c.textSecondary,
                        modifier = Modifier.clickable { actions.onClear(field) }
                    )
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.glassBorder,
                disabledBorderColor = c.glassBorder,
                focusedLabelColor = c.accentText,
                unfocusedLabelColor = c.textSecondary,
                disabledLabelColor = c.textSecondary,
                focusedTextColor = c.text,
                unfocusedTextColor = c.text,
                disabledTextColor = c.textSecondary,
                cursorColor = c.accent,
                unfocusedContainerColor = c.glass,
                focusedContainerColor = c.glass,
                disabledContainerColor = c.glass
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable, enabled)
                .onFocusChanged {
                    if (hadFocus && !it.isFocused) actions.onFocusLost(field)
                    hadFocus = it.isFocused
                }
        )
        if (expanded) {
            OptionsBottomSheet(
                title = label,
                options = state.suggestions.map { it to it.label },
                selected = null,
                contentAlignment = Alignment.CenterStart,
                onSelect = { item ->
                    actions.onSelect(field, item)
                },
                onDismiss = {
                    actions.onCloseSuggestions()
                },
                showHorizontalDivider = false
            )
        }
    }
}

// --- Стан електропостачання (DTEK) ---

@Composable
fun HouseStatusButton(info: HouseInfo?, loading: Boolean, fmt: Formatters) {
    val c = Vydko.colors
    var open by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .glass(RoundedCornerShape(14.dp), highlighted = info?.hasOutage == true)
            .clickable(enabled = info != null) { open = true }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            loading -> {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    color = c.accent,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.input_updating_data), color = c.text, fontSize = 14.sp)
            }

            info == null -> Text(
                stringResource(R.string.input_loading_title),
                color = c.textSecondary,
                fontSize = 14.sp
            )

            info.hasOutage -> {
                AppIcon(R.drawable.ic_warning, tint = c.accentText, size = 18.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.input_power_unavailable),
                    color = c.accentText,
                    fontSize = 14.sp
                )
            }

            else -> Text(
                stringResource(R.string.input_power_status),
                color = c.text,
                fontSize = 14.sp
            )
        }
    }

    if (open && info != null) {
        InfoBottomSheet(
            title = stringResource(R.string.input_power_status),
            onDismiss = { open = false }
        ) {
            HouseInfoBody(info, fmt)
        }
    }
}

@Composable
private fun HouseInfoBody(info: HouseInfo, fmt: Formatters) {
    val c = Vydko.colors

    @Composable
    fun line(label: String, value: String) {
        Text(
            buildAnnotatedString {
                append(label.trim() + " ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(value) }
            },
            color = c.text, fontSize = 15.sp, modifier = Modifier.padding(vertical = 3.dp)
        )
    }
    Column() {
        if (info.hasOutage) {
            if (info.group == null) {
                Text(
                    stringResource(R.string.outage_group_not_specified), color = c.text,
                    fontWeight = FontWeight.Bold, fontSize = 14.sp
                )
            }
            line(stringResource(R.string.outage_reason), info.subType.orEmpty())
            line(stringResource(R.string.outage_start), fmt.formatFullDateTime(info.startDate))
            line(
                stringResource(R.string.outage_end),
                stringResource(R.string.outage_end_prefix) + " " + fmt.formatFullDateTime(info.endDate)
            )
        } else {
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.no_power_before))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.no_power_emphasis)) }
                    append(stringResource(R.string.no_power_after))
                },
                color = c.text, fontSize = 15.sp
            )
            Spacer(Modifier.size(8.dp))
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.check_again_before))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.check_again_emphasis)) }
                    append(stringResource(R.string.check_again_after))
                },
                color = c.text, fontSize = 15.sp
            )
        }
        line(stringResource(R.string.outage_updated), fmt.formatFullDate(info.updateTimestamp))
    }
}

// --- Preview ---

@ThemePreviews
@Composable
private fun AddressSectionCollapsedPreview() = VydkoPreview {
    AddressSectionContent(
        AddressUiState(
            cityText = "Верхньодніпровськ",
            streetText = "вул. Соборна",
            houseText = "12"
        ),
        AddressActions(),
        notif = NotificationSettings(enabled = true),
        fmt = PreviewData.fmt,
        now = PreviewData.nowMillis,
        next = PreviewData.nowMillis + 95 * 60_000L
    )
}

@ThemePreviews
@Composable
private fun AddressSectionEmptyPreview() = VydkoPreview {
    AddressSectionContent(
        AddressUiState(),
        AddressActions(),
        notif = NotificationSettings(enabled = true),
        fmt = PreviewData.fmt,
        now = PreviewData.nowMillis,
        next = null
    )
}

@ThemePreviews
@Composable
private fun AddressSectionNotifDisabledPreview() = VydkoPreview {
    AddressSectionContent(
        AddressUiState(),
        AddressActions(),
        notif = NotificationSettings(enabled = false),
        fmt = PreviewData.fmt,
        now = PreviewData.nowMillis,
        next = null
    )
}


@ThemePreviews
@Composable
private fun AddressSectionExpandedPreview() = VydkoPreview {
    AddressSectionContent(
        AddressUiState(
            extended = true,
            cityText = "Верхньодніпровськ", streetText = "вул. Соборна", houseText = ""
        ),
        AddressActions(),
        notif = NotificationSettings(enabled = true),
        fmt = PreviewData.fmt,
        now = PreviewData.nowMillis,
        next = PreviewData.nowMillis + 95 * 60_000L
    )
}

@ThemePreviews
@Composable
private fun HouseStatusButtonPreview() = VydkoPreview {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HouseStatusButton(PreviewData.houseWithOutage, loading = false, fmt = PreviewData.fmt)
        HouseStatusButton(PreviewData.houseNoOutage, loading = false, fmt = PreviewData.fmt)
        HouseStatusButton(null, loading = true, fmt = PreviewData.fmt)
        HouseStatusButton(null, loading = false, fmt = PreviewData.fmt)
    }
}

@ThemePreviews
@Composable
private fun HouseInfoBodyOutagePreview() = VydkoPreview {
    HouseInfoBody(PreviewData.houseWithOutage, PreviewData.fmt)
}

@ThemePreviews
@Composable
private fun HouseInfoBodyNoOutagePreview() = VydkoPreview {
    HouseInfoBody(PreviewData.houseNoOutage, PreviewData.fmt)
}
