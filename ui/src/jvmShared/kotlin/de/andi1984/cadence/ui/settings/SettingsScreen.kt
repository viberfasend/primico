package de.andi1984.cadence.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.data.sync.SyncStatus
import de.andi1984.cadence.ui.CadenceUiState
import de.andi1984.cadence.ui.components.AppIcons
import de.andi1984.cadence.ui.components.CadenceChip
import de.andi1984.cadence.ui.components.HintedAction
import de.andi1984.cadence.ui.components.LabelTooltip
import de.andi1984.cadence.ui.components.ShortcutTooltip
import de.andi1984.cadence.ui.components.shortcutLabel
import de.andi1984.cadence.ui.format.currentLocale
import de.andi1984.cadence.ui.gifts.GiftSearchSites
import de.andi1984.cadence.ui.gifts.defaultGiftSites
import de.andi1984.cadence.ui.gifts.toggledGiftSites
import de.andi1984.cadence.ui.format.backupOutcomeText
import de.andi1984.cadence.ui.format.formatFileSize
import de.andi1984.cadence.ui.format.icsOutcomeText
import de.andi1984.cadence.ui.format.relativeTime
import de.andi1984.cadence.ui.format.syncFailureText
import de.andi1984.cadence.ui.platform.AppInfo
import de.andi1984.cadence.ui.platform.BackupFilePicker
import de.andi1984.cadence.ui.platform.BackupTarget
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import de.andi1984.cadence.ui.stats.stepWeeklyGoal
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: CadenceUiState,
    appInfo: AppInfo,
    filePicker: BackupFilePicker,
    onBack: () -> Unit,
    onThemeChange: (ThemeChoice) -> Unit,
    onDensityChange: (Density) -> Unit,
    onShowCompletedChange: (Boolean) -> Unit,
    onRepeatFromCompletionChange: (Boolean) -> Unit,
    onRemindersChange: (Boolean) -> Unit,
    onReminderLeadMinutesChange: (List<Int>) -> Unit,
    onWeatherEnabledChange: (Boolean) -> Unit,
    onWeatherLocationChange: (String) -> Unit,
    onWeeklyGoalEnabledChange: (Boolean) -> Unit,
    onWeeklyGoalPointsChange: (Int) -> Unit,
    /** Null goes back to the app language's defaults (#263). */
    onGiftSearchSitesChange: (Set<String>?) -> Unit,
    onExport: (BackupTarget) -> Unit,
    onExportIcs: (BackupTarget) -> Unit,
    onImport: (List<BackupTarget>) -> Unit,
    onClearBackupOutcome: () -> Unit,
    onClearIcsOutcome: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onWipe: () -> Unit,
    /**
     * The language to draw in, as a language tag (`en`, `de`) — the desktop's answer to Android's
     * per-app language picker (#236).
     *
     * Null on Android, where the picker is the system's and there is nothing for a row here to
     * set; a shell that passes no callback gets no language section at all.
     */
    onLanguageChange: ((String) -> Unit)? = null,
) {
    val settings = state.settings

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShortcutTooltip(stringResource(Res.string.action_back), HintedAction.Back) {
                IconButton(onClick = onBack) {
                    Icon(AppIcons.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                }
            }
            Text(
                text = stringResource(Res.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingSection(stringResource(Res.string.settings_theme))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CadenceChip(
                    label = stringResource(Res.string.settings_theme_system),
                    selected = settings.theme == ThemeChoice.SYSTEM,
                    onClick = { onThemeChange(ThemeChoice.SYSTEM) },
                )
                CadenceChip(
                    label = stringResource(Res.string.settings_theme_light),
                    selected = settings.theme == ThemeChoice.LIGHT,
                    onClick = { onThemeChange(ThemeChoice.LIGHT) },
                )
                CadenceChip(
                    label = stringResource(Res.string.settings_theme_dark),
                    selected = settings.theme == ThemeChoice.DARK,
                    onClick = { onThemeChange(ThemeChoice.DARK) },
                )
            }

            SettingSection(stringResource(Res.string.settings_density))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CadenceChip(
                    label = stringResource(Res.string.settings_density_comfortable),
                    selected = settings.density == Density.COMFORTABLE,
                    onClick = { onDensityChange(Density.COMFORTABLE) },
                )
                CadenceChip(
                    label = stringResource(Res.string.settings_density_compact),
                    selected = settings.density == Density.COMPACT,
                    onClick = { onDensityChange(Density.COMPACT) },
                )
            }
            Text(
                text = stringResource(Res.string.settings_density_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (onLanguageChange != null) {
                LanguageSettings(selected = currentLocale().language, onChange = onLanguageChange)
            }

            SettingSection(stringResource(Res.string.settings_lists))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Switch(
                    checked = settings.showCompleted,
                    onCheckedChange = onShowCompletedChange,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.settings_show_completed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.settings_show_completed_supporting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SettingSection(stringResource(Res.string.settings_repeating))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Switch(
                    checked = settings.repeatFromCompletion,
                    onCheckedChange = onRepeatFromCompletionChange,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.settings_repeat_from_completion),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.settings_repeat_from_completion_supporting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SettingSection(stringResource(Res.string.settings_reminders))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Switch(
                    checked = settings.remindersEnabled,
                    onCheckedChange = onRemindersChange,
                )
                Text(
                    text = stringResource(Res.string.settings_reminders_supporting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            SettingSection(stringResource(Res.string.settings_reminder_lead))
            ReminderLeadMinutesEditor(
                leadMinutes = settings.reminderLeadMinutes,
                onChange = onReminderLeadMinutesChange,
            )
            Text(
                text = stringResource(Res.string.settings_reminder_lead_supporting),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SettingSection(stringResource(Res.string.settings_weather))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Switch(
                    checked = settings.weatherEnabled,
                    onCheckedChange = onWeatherEnabledChange,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.settings_weather_outdoor),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(Res.string.settings_weather_outdoor_supporting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = settings.weatherLocation,
                onValueChange = onWeatherLocationChange,
                label = { Text(stringResource(Res.string.settings_weather_location)) },
                supportingText = {
                    Text(stringResource(Res.string.settings_weather_location_supporting))
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SettingSection(stringResource(Res.string.settings_goals))
            WeeklyGoalSettings(
                enabled = settings.weeklyGoalEnabled,
                points = settings.weeklyGoalPoints,
                onEnabledChange = onWeeklyGoalEnabledChange,
                onPointsChange = onWeeklyGoalPointsChange,
            )

            SettingSection(stringResource(Res.string.settings_gift_search))
            GiftSearchSettings(
                selection = settings.giftSearchSites,
                onChange = onGiftSearchSitesChange,
            )

            SettingSection(stringResource(Res.string.settings_sync))
            SyncSection(
                sync = state.sync,
                onSignIn = onSignIn,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
            )

            SettingSection(stringResource(Res.string.settings_data))
            BackupControls(
                state = state,
                filePicker = filePicker,
                onExport = onExport,
                onExportIcs = onExportIcs,
                onImport = onImport,
                onClearBackupOutcome = onClearBackupOutcome,
                onClearIcsOutcome = onClearIcsOutcome,
            )

            SettingSection(stringResource(Res.string.settings_danger_zone))
            DangerZone(state = state, onWipe = onWipe)

            SettingSection(stringResource(Res.string.settings_about))
            Text(
                text = stringResource(Res.string.settings_about_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppMetadata(state = state, appInfo = appInfo)
        }
    }
}

/** Version, record counts and database size — diagnostic, not domain state, and none of it
 *  something `:core` knows, so the shell measures it and this only words it. */
@Composable
private fun AppMetadata(state: CadenceUiState, appInfo: AppInfo) {
    val databaseSize = formatFileSize(appInfo.databaseSizeBytes)

    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(Res.string.settings_metadata_version, appInfo.version),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(
                Res.string.settings_metadata_counts,
                pluralStringResource(Res.plurals.task_count, state.tasks.size, state.tasks.size),
                pluralStringResource(Res.plurals.project_count, state.projects.size, state.projects.size),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(Res.string.settings_metadata_database_size, databaseSize),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Export and import go through the platform's file picker, so the user names the file and the app
 * needs no storage permission.
 *
 * Import used to replace both tables and therefore needed a warning; since ADR 0002 phase 1 it is
 * a merge, so the dialog now says what actually happens — nothing here is deleted, and the newer
 * version of a task wins. The dialog stays, because folding somebody else's file into your own
 * data is still not something to do by a stray tap.
 */
@Composable
private fun BackupControls(
    state: CadenceUiState,
    filePicker: BackupFilePicker,
    onExport: (BackupTarget) -> Unit,
    onExportIcs: (BackupTarget) -> Unit,
    onImport: (List<BackupTarget>) -> Unit,
    onClearBackupOutcome: () -> Unit,
    onClearIcsOutcome: () -> Unit,
) {
    var pendingImport by remember { mutableStateOf<List<BackupTarget>>(emptyList()) }
    val backupSuggestedName = stringResource(Res.string.backup_file_name, LocalDate.now().toString())
    val icsSuggestedName = stringResource(Res.string.ics_file_name, LocalDate.now().toString())

    // The result line belongs to this visit to Settings, not to the app.
    DisposableEffect(Unit) { onDispose({ onClearBackupOutcome(); onClearIcsOutcome() }) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = { filePicker.pickExportTarget(backupSuggestedName, onExport) }) {
            Icon(AppIcons.Download, contentDescription = null)
            Text(
                text = stringResource(Res.string.settings_export),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            text = stringResource(Res.string.settings_export_supporting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
            onClick = { filePicker.pickIcsExportTarget(icsSuggestedName, onExportIcs) },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Icon(AppIcons.Download, contentDescription = null)
            Text(
                text = stringResource(Res.string.settings_export_ics),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            text = stringResource(Res.string.settings_export_ics_supporting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
            onClick = { filePicker.pickImportSource { pendingImport = it } },
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Icon(AppIcons.Upload, contentDescription = null)
            Text(
                text = stringResource(Res.string.settings_import),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            text = stringResource(Res.string.settings_import_supporting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        state.backupOutcome?.let { outcome ->
            Text(
                text = backupOutcomeText(outcome),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        state.icsOutcome?.let { outcome ->
            Text(
                text = icsOutcomeText(outcome),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    pendingImport.takeIf { it.isNotEmpty() }?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingImport = emptyList() },
            title = { Text(stringResource(Res.string.backup_import_confirm_title)) },
            // One file says what it does; several say how many first, because "the file" is not
            // what the user picked.
            text = {
                Text(
                    if (targets.size == 1) {
                        stringResource(Res.string.backup_import_confirm_text)
                    } else {
                        stringResource(
                            Res.string.backup_import_confirm_text_many,
                            pluralStringResource(Res.plurals.file_count, targets.size, targets.size),
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = emptyList()
                        onImport(targets)
                    },
                ) {
                    Text(stringResource(Res.string.backup_import_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = emptyList() }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }
}

/**
 * The one control in the app that empties it.
 *
 * Two steps on purpose — the button opens a dialog that names what will go — and a third net
 * behind them: the write itself is deferred like every other delete, so the snackbar's **Undo**
 * still catches a confirmed mistake for a few seconds. Both counts are spelled out rather than
 * left as "everything", because a wipe of 3 tasks and a wipe of 900 are not the same decision.
 *
 * Disabled while there is nothing to delete: an empty app has no danger zone.
 */
@Composable
private fun DangerZone(state: CadenceUiState, onWipe: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    val empty = state.tasks.isEmpty() && state.projects.isEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(
            onClick = { confirming = true },
            enabled = !empty,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        ) {
            Icon(AppIcons.Delete, contentDescription = null)
            Text(
                text = stringResource(Res.string.settings_wipe),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            text = stringResource(Res.string.settings_wipe_supporting),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(Res.string.settings_wipe_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.settings_wipe_confirm_text,
                        pluralStringResource(Res.plurals.task_count, state.tasks.size, state.tasks.size),
                        pluralStringResource(Res.plurals.project_count, state.projects.size, state.projects.size),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onWipe()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(Res.string.settings_wipe_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }
}

/**
 * Sign in, sync now, sign out — and, since phase 3, the place that says in words what the
 * header's indicator only tints.
 *
 * There is a form and no "create account" link because accounts are created by whoever runs
 * the Neon project, never in the app (ADR 0002, decision 2): a registration form here could only
 * ever produce an error. A build compiled without endpoints shows no form either — see
 * `SyncStatus.Unconfigured` and docs/self-hosting.md. Sync itself no longer waits to be asked — it runs on start, on foreground,
 * two seconds after a write, on the way out and on a desktop timer (decision 11) — but **Sync
 * now** stays for the case where someone came looking for it.
 */
@Composable
private fun SyncSection(
    sync: SyncUiState,
    onSignIn: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(
                if (sync.status is SyncStatus.Unconfigured) Res.string.settings_sync_unconfigured
                else Res.string.settings_sync_supporting,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (val status = sync.status) {
            // A build without endpoints (NeonConfig.fromBuild == null): the paragraph above
            // already says so and where to look, and a form would only ever produce an error.
            is SyncStatus.Unconfigured -> Unit
            is SyncStatus.SignedOut -> SignInForm(sync = sync, onSignIn = onSignIn)
            is SyncStatus.Syncing -> SignedIn(
                email = status.email,
                busy = true,
                line = stringResource(Res.string.settings_sync_running),
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
            )
            is SyncStatus.Idle -> SignedIn(
                email = status.email,
                busy = false,
                line = status.lastSyncedAt
                    ?.let { stringResource(Res.string.settings_sync_last_synced, relativeTime(it)) }
                    ?: stringResource(Res.string.settings_sync_never),
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
            )
            is SyncStatus.Failed -> SignedIn(
                email = status.email,
                busy = false,
                line = syncFailureText(status.reason),
                isError = true,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun SignInForm(sync: SyncUiState, onSignIn: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text(stringResource(Res.string.settings_sync_email)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(stringResource(Res.string.settings_sync_password)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = { onSignIn(email, password) },
        enabled = !sync.signingIn && email.isNotBlank() && password.isNotBlank(),
    ) {
        Text(
            text = if (sync.signingIn) {
                stringResource(Res.string.settings_sync_signing_in)
            } else {
                stringResource(Res.string.settings_sync_sign_in)
            },
        )
    }
    sync.error?.let { error ->
        Text(
            text = signInErrorText(error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun SignedIn(
    email: String?,
    busy: Boolean,
    line: String,
    isError: Boolean = false,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    email?.let {
        Text(
            text = stringResource(Res.string.settings_sync_signed_in_as, it),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Text(
        text = line,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onSyncNow, enabled = !busy) {
            Text(shortcutLabel(stringResource(Res.string.settings_sync_now), HintedAction.SyncNow))
        }
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.padding(start = 4.dp))
        }
        TextButton(onClick = onSignOut, enabled = !busy) {
            Text(stringResource(Res.string.settings_sync_sign_out))
        }
    }
}

@Composable
private fun signInErrorText(error: SignInError): String = when (error) {
    SignInError.WRONG_CREDENTIALS -> stringResource(Res.string.settings_sync_error_credentials)
    SignInError.OFFLINE -> stringResource(Res.string.settings_sync_error_offline)
    SignInError.SERVER -> stringResource(Res.string.settings_sync_error_server)
}

/** Common choices shown up front; a value the user types goes in [ReminderLeadMinutesEditor]'s
 *  own chip alongside them, in whatever order [reminderLeadMinutes][CadenceSettings] holds it. */
private val PRESET_LEAD_MINUTES = listOf(5, 10, 15, 30, 60)

/**
 * The chip row behind [CadenceSettings.reminderLeadMinutes]: presets toggle like the theme and
 * density chips above them, a custom value typed once earns its own chip next to them, and both
 * kinds remove the same way — tap it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderLeadMinutesEditor(leadMinutes: List<Int>, onChange: (List<Int>) -> Unit) {
    var addingCustom by remember { mutableStateOf(false) }
    val customLeads = leadMinutes.filter { it !in PRESET_LEAD_MINUTES }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PRESET_LEAD_MINUTES.forEach { minutes ->
            CadenceChip(
                label = stringResource(Res.string.settings_reminder_lead_chip, minutes),
                selected = minutes in leadMinutes,
                onClick = {
                    onChange(
                        if (minutes in leadMinutes) leadMinutes - minutes else leadMinutes + minutes,
                    )
                },
            )
        }
        customLeads.forEach { minutes ->
            CadenceChip(
                label = stringResource(Res.string.settings_reminder_lead_chip, minutes),
                selected = true,
                onClick = { onChange(leadMinutes - minutes) },
            )
        }
        CadenceChip(
            label = stringResource(Res.string.settings_reminder_lead_add),
            selected = false,
            leadingIcon = AppIcons.Add,
            onClick = { addingCustom = true },
        )
    }

    if (addingCustom) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingCustom = false },
            title = { Text(stringResource(Res.string.settings_reminder_lead_add_title)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text(stringResource(Res.string.settings_reminder_lead_add_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        text.toIntOrNull()?.takeIf { it > 0 }?.let { minutes ->
                            if (minutes !in leadMinutes) onChange(leadMinutes + minutes)
                        }
                        addingCustom = false
                    },
                    enabled = text.toIntOrNull()?.let { it > 0 } == true,
                ) {
                    Text(stringResource(Res.string.action_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { addingCustom = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }
}

/**
 * The weekly goal (#254): a switch, and the points it asks for. Per device and off by default —
 * nothing here syncs, and the stepper is only offered once the ring is on.
 */
@Composable
private fun WeeklyGoalSettings(
    enabled: Boolean,
    points: Int,
    onEnabledChange: (Boolean) -> Unit,
    onPointsChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Switch(checked = enabled, onCheckedChange = onEnabledChange)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.settings_weekly_goal),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.settings_weekly_goal_supporting),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (!enabled) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.settings_weekly_goal_points),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.settings_weekly_goal_points_supporting),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val range = CadenceSettings.WEEKLY_GOAL_RANGE
        val valueDescription = pluralStringResource(Res.plurals.settings_weekly_goal_value, points, points)
        Surface(
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelTooltip(stringResource(Res.string.settings_weekly_goal_decrease)) {
                    IconButton(
                        onClick = { onPointsChange(stepWeeklyGoal(points, up = false)) },
                        enabled = points > range.first,
                    ) {
                        Icon(AppIcons.Remove, contentDescription = stringResource(Res.string.settings_weekly_goal_decrease))
                    }
                }
                Text(
                    text = points.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = 32.dp)
                        .semantics { contentDescription = valueDescription },
                )
                LabelTooltip(stringResource(Res.string.settings_weekly_goal_increase)) {
                    IconButton(
                        onClick = { onPointsChange(stepWeeklyGoal(points, up = true)) },
                        enabled = points < range.last,
                    ) {
                        Icon(AppIcons.Add, contentDescription = stringResource(Res.string.settings_weekly_goal_increase))
                    }
                }
            }
        }
    }
}

/**
 * A chip per catalog site for "Find online" (#263), the app language's own sites first. Until the
 * first tap the selection is null and the chips show the language's defaults; the reset button
 * puts it back to null, so a later language switch picks the new language's sites again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiftSearchSettings(
    selection: Set<String>?,
    onChange: (Set<String>?) -> Unit,
) {
    val locale = currentLocale()
    val enabled = selection ?: defaultGiftSites(locale)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GiftSearchSites.catalog(locale).forEach { site ->
            CadenceChip(
                label = site.name,
                selected = site.id in enabled,
                onClick = { onChange(toggledGiftSites(selection, site.id, locale)) },
            )
        }
    }
    Text(
        text = stringResource(Res.string.settings_gift_search_supporting),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (selection != null) {
        TextButton(onClick = { onChange(null) }) {
            Text(stringResource(Res.string.settings_gift_search_reset))
        }
    }
}

@Composable
private fun SettingSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
    )
}

/**
 * The app language on a shell that has no system picker (#236) — a chip per language this build
 * carries strings for, and no "follow the system" chip: the two are the whole choice, and an
 * unset value already reads as the system language.
 *
 * [selected] is the language on screen right now, which for an untouched install is the system
 * locale, so the row always says what the app is doing rather than what was stored.
 */
@Composable
private fun LanguageSettings(selected: String, onChange: (String) -> Unit) {
    SettingSection(stringResource(Res.string.settings_language))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CadenceChip(
            label = stringResource(Res.string.settings_language_english),
            selected = selected == Locale.ENGLISH.language,
            onClick = { onChange(Locale.ENGLISH.language) },
        )
        CadenceChip(
            label = stringResource(Res.string.settings_language_german),
            selected = selected == Locale.GERMAN.language,
            onClick = { onChange(Locale.GERMAN.language) },
        )
    }
}
