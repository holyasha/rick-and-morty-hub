package com.example.rick_and_morty_hub


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.rick_and_morty_hub.ui.theme.RickAndMortyTheme


@Composable
fun SettingsScreen(
    initialDarkTheme: Boolean,
    initialFontScale: Float,
    initialLanguage: String,
    initialNotifications: Boolean,
    initialShowOrigin: Boolean,
    initialExternalBackupExists: Boolean,
    initialInternalBackupExists: Boolean,
    backupInfo: String,
    onDarkThemeChanged: (Boolean) -> Unit,
    onFontScaleChanged: (Float) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onNotificationsChanged: (Boolean) -> Unit,
    onShowOriginChanged: (Boolean) -> Unit,
    onCreateExternalBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onMoveBackupToInternal: () -> Unit,
    onClearCache: () -> Unit
) {
    var darkTheme by remember(initialDarkTheme) { mutableStateOf(initialDarkTheme) }
    var fontScale by remember(initialFontScale) { mutableFloatStateOf(initialFontScale) }
    var language by remember(initialLanguage) { mutableStateOf(initialLanguage) }
    var notifications by remember(initialNotifications) { mutableStateOf(initialNotifications) }
    var showOrigin by remember(initialShowOrigin) { mutableStateOf(initialShowOrigin) }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 32.dp)
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.appearance),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.dark_theme), color = MaterialTheme.colorScheme.onBackground)
            Switch(checked = darkTheme, onCheckedChange = {
                darkTheme = it
                onDarkThemeChanged(it)
            })
        }

        Spacer(Modifier.height(16.dp))
        Text(androidx.compose.ui.res.stringResource(R.string.font_size), color = MaterialTheme.colorScheme.onBackground)
        Slider(value = fontScale, onValueChange = {
            fontScale = it
            onFontScaleChanged(it)
        }, valueRange = 0.8f..1.3f)
        Text(
            androidx.compose.ui.res.stringResource(R.string.font_size_value, "${(fontScale * 100).toInt()}%"),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(24.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.language),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = language == "Русский", onClick = {
                language = "Русский"
                onLanguageChanged("Русский")
            })
            Text(androidx.compose.ui.res.stringResource(R.string.russian), color = MaterialTheme.colorScheme.onBackground)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = language == "English", onClick = {
                language = "English"
                onLanguageChanged("English")
            })
            Text(androidx.compose.ui.res.stringResource(R.string.english), color = MaterialTheme.colorScheme.onBackground)
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.local_preferences),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.notifications), color = MaterialTheme.colorScheme.onBackground)
            Switch(checked = notifications, onCheckedChange = {
                notifications = it
                onNotificationsChanged(it)
            })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.show_character_origin), color = MaterialTheme.colorScheme.onBackground)
            Switch(checked = showOrigin, onCheckedChange = {
                showOrigin = it
                onShowOriginChanged(it)
            })
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.backup),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(backupInfo, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onCreateExternalBackup,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.create_backup))
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onRestoreBackup,
            enabled = initialInternalBackupExists || initialExternalBackupExists,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.restore_backup))
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onMoveBackupToInternal,
            enabled = initialExternalBackupExists,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(androidx.compose.ui.res.stringResource(R.string.move_backup_to_internal))
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
            Text(androidx.compose.ui.res.stringResource(R.string.clear_local_cache))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (initialExternalBackupExists) {
                androidx.compose.ui.res.stringResource(R.string.backup_exists)
            } else if (initialInternalBackupExists) {
                androidx.compose.ui.res.stringResource(R.string.internal_backup_exists)
            } else {
                androidx.compose.ui.res.stringResource(R.string.backup_not_exists)
            },
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    RickAndMortyTheme(darkTheme = true) {
        SettingsScreen(
            initialDarkTheme = true,
            initialFontScale = 1.0f,
            initialLanguage = "Русский",
            initialNotifications = true,
            initialShowOrigin = true,
            initialExternalBackupExists = true,
            initialInternalBackupExists = false,
            backupInfo = "Файл: RickAndMortyHub_characters.txt",
            onDarkThemeChanged = {},
            onFontScaleChanged = {},
            onLanguageChanged = {},
            onNotificationsChanged = {},
            onShowOriginChanged = {},
            onCreateExternalBackup = {},
            onRestoreBackup = {},
            onMoveBackupToInternal = {},
            onClearCache = {}
        )
    }
}
