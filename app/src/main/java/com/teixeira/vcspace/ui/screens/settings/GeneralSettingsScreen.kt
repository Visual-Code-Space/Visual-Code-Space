/*
 * This file is part of Visual Code Space.
 *
 * Visual Code Space is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 *
 * Visual Code Space is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Visual Code Space.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package com.teixeira.vcspace.ui.screens.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.teixeira.vcspace.core.ai.Gemini
import com.teixeira.vcspace.core.settings.Settings.General.AMOLED_MODE
import com.teixeira.vcspace.core.settings.Settings.General.DARK_MODE
import com.teixeira.vcspace.core.settings.Settings.General.DYNAMIC_COLOR
import com.teixeira.vcspace.core.settings.Settings.General.ENABLE_GESTURE_IN_DRAWER
import com.teixeira.vcspace.core.settings.Settings.General.FOLLOW_SYSTEM_THEME
import com.teixeira.vcspace.core.settings.Settings.General.rememberEnableGestureInDrawer
import com.teixeira.vcspace.core.settings.Settings.General.rememberFollowSystemTheme
import com.teixeira.vcspace.core.settings.Settings.General.rememberIsAmoledMode
import com.teixeira.vcspace.core.settings.Settings.General.rememberIsDarkMode
import com.teixeira.vcspace.core.settings.Settings.General.rememberIsDynamicColor
import com.teixeira.vcspace.resources.R
import me.zhanghai.compose.preference.preference
import me.zhanghai.compose.preference.preferenceCategory
import me.zhanghai.compose.preference.switchPreference

@Composable
fun GeneralSettingsScreen(
    modifier: Modifier = Modifier,
    onNavigateUp: () -> Unit
) {
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val isSystemDarkTheme by remember(isSystemInDarkTheme) { mutableStateOf(isSystemInDarkTheme) }

    val followSystemTheme = rememberFollowSystemTheme()
    val darkMode = rememberIsDarkMode()
    val amoledMode = rememberIsAmoledMode()
    val dynamicColor = rememberIsDynamicColor()
    val enableGestureInDrawer = rememberEnableGestureInDrawer()

    var savedApiKey by remember { mutableStateOf(Gemini.getApiKey()) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onNavigateUp)

    val backgroundColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        preferenceCategory(
            key = "general_settings_category",
            title = { Text(text = stringResource(R.string.general)) }
        )

        switchPreference(
            key = FOLLOW_SYSTEM_THEME.name,
            title = { Text(text = stringResource(R.string.follow_system_theme_title)) },
            summary = {
                Text(
                    text = if (it) stringResource(R.string.follow_system_theme_summary_true)
                    else stringResource(R.string.follow_system_theme_summary_false)
                )
            },
            rememberState = { followSystemTheme },
            defaultValue = followSystemTheme.value,
            icon = {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null
                )
            },
            modifier = Modifier
                .clip(PreferenceShape.Top)
                .background(backgroundColor)
        )

        switchPreference(
            key = DARK_MODE.name,
            title = { Text(text = stringResource(R.string.use_dark_mode_title)) },
            summary = {
                Text(
                    text = if (it || (followSystemTheme.value && isSystemDarkTheme))
                        stringResource(R.string.use_dark_mode_summary_enabled)
                    else stringResource(R.string.use_dark_mode_summary_disabled)
                )
            },
            rememberState = { darkMode },
            defaultValue = darkMode.value,
            enabled = { !followSystemTheme.value },
            icon = {
                Icon(
                    imageVector = Icons.Default.Brightness4,
                    contentDescription = null
                )
            },
            modifier = Modifier
                .clip(PreferenceShape.Middle)
                .background(backgroundColor)
        )

        switchPreference(
            key = AMOLED_MODE.name,
            title = { Text(text = stringResource(R.string.use_amoled_mode_title)) },
            summary = {
                Text(
                    text = if ((it && darkMode.value) || (followSystemTheme.value && isSystemDarkTheme && it))
                        stringResource(R.string.use_amoled_mode_summary_enabled)
                    else stringResource(R.string.use_amoled_mode_summary_disabled)
                )
            },
            rememberState = { amoledMode },
            defaultValue = amoledMode.value,
            enabled = { darkMode.value || (followSystemTheme.value && isSystemDarkTheme) },
            icon = {
                Icon(
                    imageVector = Icons.Default.InvertColors,
                    contentDescription = null
                )
            },
            modifier = Modifier
                .clip(PreferenceShape.Middle)
                .background(backgroundColor)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            switchPreference(
                key = DYNAMIC_COLOR.name,
                title = { Text(text = stringResource(R.string.dynamic_colors_title)) },
                summary = {
                    Text(
                        text = if (it) stringResource(R.string.dynamic_colors_summary_enabled)
                        else stringResource(R.string.dynamic_colors_summary_disabled)
                    )
                },
                rememberState = { dynamicColor },
                defaultValue = dynamicColor.value,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null
                    )
                },
                modifier = Modifier
                    .clip(PreferenceShape.Middle)
                    .background(backgroundColor)
            )
        }

        switchPreference(
            key = ENABLE_GESTURE_IN_DRAWER.name,
            title = { Text(text = stringResource(R.string.enable_gesture_in_drawer_title)) },
            summary = { Text(text = stringResource(R.string.enable_gesture_in_drawer_summary)) },
            rememberState = { enableGestureInDrawer },
            defaultValue = enableGestureInDrawer.value,
            icon = {
                Icon(Icons.Rounded.Gesture, contentDescription = null)
            },
            modifier = Modifier
                .clip(PreferenceShape.Bottom)
                .background(backgroundColor)
        )

        preferenceCategory(
            key = "ai_settings_category",
            title = { Text(text = stringResource(R.string.ai_settings_category)) }
        )

        preference(
            key = "gemini_api_key_preference",
            title = { Text(text = stringResource(R.string.gemini_api_key_title)) },
            summary = {
                Text(
                    text = if (savedApiKey.isBlank()) {
                        stringResource(R.string.gemini_api_key_summary_not_set)
                    } else {
                        stringResource(
                            R.string.gemini_api_key_summary_set,
                            maskApiKey(savedApiKey)
                        )
                    }
                )
            },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_key),
                    contentDescription = null
                )
            },
            onClick = { showApiKeyDialog = true },
            modifier = Modifier
                .clip(PreferenceShape.Alone)
                .background(backgroundColor)
        )
    }

    if (showApiKeyDialog) {
        GeminiApiKeyDialog(
            initialApiKey = savedApiKey,
            onDismiss = { showApiKeyDialog = false },
            onSave = { newKey ->
                Gemini.setApiKey(newKey)
                savedApiKey = Gemini.getApiKey()
                showApiKeyDialog = false
            },
            onClear = {
                Gemini.clearApiKey()
                savedApiKey = ""
                showApiKeyDialog = false
            }
        )
    }
}

private fun maskApiKey(apiKey: String): String {
    return if (apiKey.length > 4) "••••${apiKey.takeLast(4)}" else "••••"
}

@Composable
private fun GeminiApiKeyDialog(
    initialApiKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit
) {
    val keyState = rememberTextFieldState(initialText = initialApiKey)
    var isKeyVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.gemini_api_key_title)) },
        text = {
            Column {
                Text(text = stringResource(R.string.gemini_api_key_dialog_message))
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedSecureTextField(
                    state = keyState,
                    label = { Text(text = stringResource(R.string.gemini_api_key_label)) },
                    textObfuscationMode = if (isKeyVisible) {
                        TextObfuscationMode.Visible
                    } else {
                        TextObfuscationMode.Hidden
                    },
                    trailingIcon = {
                        TextButton(onClick = { isKeyVisible = !isKeyVisible }) {
                            Text(
                                text = stringResource(
                                    if (isKeyVisible) R.string.hide else R.string.show
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            Row {
                if (initialApiKey.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text(text = stringResource(R.string.clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(keyState.text.toString()) }) {
                Text(text = stringResource(R.string.save))
            }
        }
    )
}