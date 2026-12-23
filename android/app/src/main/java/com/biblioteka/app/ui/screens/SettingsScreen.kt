package com.biblioteka.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biblioteka.app.BuildConfig
import com.biblioteka.app.R
import com.biblioteka.app.data.AppLanguage
import com.biblioteka.app.data.ThemeMode
import com.biblioteka.app.ui.AppViewModel
import com.biblioteka.app.ui.components.BottomSheet
import com.biblioteka.app.ui.components.ChoiceRow
import com.biblioteka.app.ui.components.GroupLabel
import com.biblioteka.app.ui.components.GroupRow
import com.biblioteka.app.ui.components.OneLineText
import com.biblioteka.app.ui.components.RowGroup
import com.biblioteka.app.ui.components.ScreenFrame
import com.biblioteka.app.ui.components.SoftIconButton
import com.biblioteka.app.ui.theme.numberStyle

private enum class Part { LANGUAGE, BACKUP, ABOUT, CLEAR }

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var part by rememberSaveable { mutableStateOf<Part?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::import) }
    val language = AppLanguage.supported.firstOrNull { it.first == AppLanguage.current(context) }?.second ?: stringResource(R.string.like_phone)

    ScreenFrame(stringResource(R.string.settings), onBack) {
        GroupLabel(stringResource(R.string.look))
        RowGroup {
            Setting(stringResource(R.string.colors), true, false) {
                ChoiceRow(listOf(false to stringResource(R.string.from_wallpaper), true to stringResource(R.string.black_white)), settings.mono, { v -> vm.change { it.copy(mono = v) } })
            }
            Setting(stringResource(R.string.theme), false, true) {
                ChoiceRow(listOf(ThemeMode.SYSTEM to stringResource(R.string.like_phone), ThemeMode.LIGHT to stringResource(R.string.light), ThemeMode.DARK to stringResource(R.string.dark)), settings.theme, { v -> vm.change { it.copy(theme = v) } })
            }
        }
        GroupLabel(stringResource(R.string.goal))
        RowGroup {
            GroupRow(
                true, !settings.goalOn, Modifier.testTag("goal").semantics { role = Role.Switch; toggleableState = ToggleableState(settings.goalOn) },
                onClick = { vm.change { it.copy(goalOn = !it.goalOn) } },
            ) {
                Two(stringResource(R.string.year_goal), if (settings.goalOn) pluralStringResource(R.plurals.books_in_year_goal, settings.goal, settings.goal, today.year) else stringResource(R.string.off), Modifier.weight(1f))
                Switch(settings.goalOn, null, Modifier.clearAndSetSemantics { })
            }
            if (settings.goalOn) GroupRow(false, true) {
                Text(stringResource(R.string.how_many), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                SoftIconButton(R.drawable.ms_remove, stringResource(R.string.one_less), { vm.change { it.copy(goal = it.goal - 1) } }, enabled = settings.goal > 1, tint = scheme.onSecondaryContainer, container = scheme.secondaryContainer)
                OneLineText(settings.goal.toString(), numberStyle(28.sp), Modifier.width(48.dp), align = TextAlign.Center)
                SoftIconButton(R.drawable.ms_add, stringResource(R.string.one_more), { vm.change { it.copy(goal = it.goal + 1) } }, enabled = settings.goal < 200, tint = scheme.onSecondaryContainer, container = scheme.secondaryContainer)
            }
        }
        GroupLabel(stringResource(R.string.other))
        RowGroup {
            Link(R.drawable.ms_language, stringResource(R.string.language), language, true, false) { part = Part.LANGUAGE }
            Link(R.drawable.ms_upload, stringResource(R.string.backup), stringResource(R.string.backup_hint), false, false) { part = Part.BACKUP }
            Link(R.drawable.ms_delete_sweep, stringResource(R.string.clear_all), stringResource(R.string.clear_all_hint), false, false) { part = Part.CLEAR }
            Link(R.drawable.ms_info, stringResource(R.string.about), stringResource(R.string.version, BuildConfig.VERSION_NAME), false, true) { part = Part.ABOUT }
        }
    }
    when (part) {
        Part.LANGUAGE -> BottomSheet({ part = null }) {
            SheetTitle(stringResource(R.string.language))
            val now = AppLanguage.current(context)
            val all = listOf("" to stringResource(R.string.like_phone)) + AppLanguage.supported.sortedBy { it.second }
            RowGroup(Modifier.padding(top = 14.dp)) {
                all.forEachIndexed { i, (tag, name) ->
                    GroupRow(i == 0, i == all.lastIndex, onClick = { part = null; (context as? Activity)?.let { AppLanguage.set(it, tag) } }, color = scheme.surfaceContainerHigh) {
                        Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (tag == now) Icon(painterResource(R.drawable.ms_check), null, tint = scheme.primary)
                    }
                }
            }
        }
        Part.BACKUP -> BottomSheet({ part = null }) {
            SheetTitle(stringResource(R.string.backup))
            Text(stringResource(R.string.backup_about), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            RowGroup {
                Link(R.drawable.ms_upload, stringResource(R.string.export), stringResource(R.string.export_hint), true, false, scheme.surfaceContainerHigh) { part = null; runCatching { export.launch("biblioteka_$today.json") } }
                Link(R.drawable.ms_download, stringResource(R.string.import_), stringResource(R.string.import_hint), false, true, scheme.surfaceContainerHigh) { part = null; runCatching { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) } }
            }
        }
        Part.ABOUT -> BottomSheet({ part = null }) {
            SheetTitle(stringResource(R.string.app_name))
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME) + "\n" + stringResource(R.string.privacy), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            val mit = androidx.compose.runtime.remember { context.resources.openRawResource(R.raw.license).bufferedReader().use { it.readText() } }
            var license by rememberSaveable { mutableStateOf(false) }
            RowGroup {
                Link(R.drawable.ms_description, stringResource(R.string.license), stringResource(R.string.license_hint), true, false, scheme.surfaceContainerHigh) { license = !license }
                Link(R.drawable.ms_bug_report, stringResource(R.string.report), "biblioteka@damiankokot.eu", false, true, scheme.surfaceContainerHigh) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:biblioteka@damiankokot.eu"))) }
                }
            }
            if (license) Text(stringResource(R.string.license_text) + "\n\n" + mit, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(6.dp).padding(top = 10.dp))
        }
        Part.CLEAR -> AlertDialog(
            onDismissRequest = { part = null },
            title = { Text(stringResource(R.string.clear_all_question)) },
            text = { Text(stringResource(R.string.clear_all_text), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton({ part = null; vm.clearAll() }) { Text(stringResource(R.string.clear_all_yes)) } },
            dismissButton = { TextButton({ part = null }) { Text(stringResource(R.string.cancel)) } },
        )
        null -> Unit
    }
}

@Composable
private fun Setting(title: String, first: Boolean, last: Boolean, content: @Composable () -> Unit) = GroupRow(first, last, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun Two(title: String, under: String, modifier: Modifier) = Column(modifier) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(under, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Link(icon: Int, title: String, under: String, first: Boolean, last: Boolean, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer, onClick: () -> Unit) = GroupRow(first, last, Modifier.testTag("link:$icon"), onClick = onClick, color = color) {
    Icon(painterResource(icon), null)
    Two(title, under, Modifier.weight(1f))
    Icon(painterResource(R.drawable.ms_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
