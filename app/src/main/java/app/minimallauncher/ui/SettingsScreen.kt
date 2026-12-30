package app.minimallauncher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.data.Appearance
import app.minimallauncher.data.TextSize
import app.minimallauncher.data.ThemeMode
import app.minimallauncher.icons.IconLoader
import app.minimallauncher.icons.IconPack
import app.minimallauncher.panel.ModelStatus
import app.minimallauncher.panel.PanelSettings

@Composable
fun SettingsScreen(
    appearance: Appearance,
    onAppearanceChange: ((Appearance) -> Appearance) -> Unit,
    icons: IconLoader,
    gesturesOn: Boolean,
    onOpenGestureSettings: () -> Unit,
    panel: PanelSettings?,
    modelStatus: ModelStatus?,
    onPanelChange: ((PanelSettings) -> PanelSettings) -> Unit,
    onDownloadModel: () -> Unit,
    askApp: String?,
    onChooseAskApp: () -> Unit,
    hidden: List<AppEntry>,
    actions: AppActions,
) {
    val packs by produceState(emptyList<IconPack>(), icons.generation) { value = icons.installedPacks() }

    Surface(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.safeDrawingPadding()) {
            item {
                Text(
                    stringResource(R.string.settings),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(24.dp).semantics { heading() },
                )
            }

            section(R.string.gestures)
            item {
                Note(stringResource(R.string.gestures_explained))
                if (!gesturesOn) {
                    Note(stringResource(R.string.gestures_how_to, stringResource(R.string.gesture_service_label)))
                }
                Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    RowText(
                        stringResource(if (gesturesOn) R.string.gestures_status_on else R.string.gestures_status_off),
                    )
                    TextButton(onOpenGestureSettings) { Text(stringResource(R.string.gestures_manage)) }
                }
            }

            section(R.string.ask)
            item {
                Note(stringResource(R.string.ask_explained))
                Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    RowText(askApp ?: stringResource(R.string.ask_none))
                    TextButton(onChooseAskApp) { Text(stringResource(R.string.ask_change)) }
                }
            }

            section(R.string.panel)
            // Null until loaded, so the text fields start with the saved text.
            if (panel != null) item { PanelOptions(panel, modelStatus, onPanelChange, onDownloadModel) }

            section(R.string.theme)
            items(ThemeMode.entries) { mode ->
                Choice(stringResource(mode.label), appearance.theme == mode) {
                    onAppearanceChange { it.copy(theme = mode) }
                }
            }
            item {
                Toggle(stringResource(R.string.wallpaper_colours), appearance.wallpaperColours) { on ->
                    onAppearanceChange { it.copy(wallpaperColours = on) }
                }
            }

            section(R.string.text_size)
            items(TextSize.entries) { size ->
                Choice(stringResource(size.label), appearance.textSize == size) {
                    onAppearanceChange { it.copy(textSize = size) }
                }
            }

            section(R.string.icons)
            item {
                Toggle(stringResource(R.string.show_icons), appearance.showIcons) { on ->
                    onAppearanceChange { it.copy(showIcons = on) }
                }
            }
            if (appearance.showIcons && packs.isNotEmpty()) {
                item {
                    // Also the selected choice when the saved pack has been uninstalled.
                    Choice(stringResource(R.string.own_icons), packs.none { it.packageName == appearance.iconPack }) {
                        onAppearanceChange { it.copy(iconPack = null) }
                    }
                }
                items(packs) { pack ->
                    Choice(pack.label, appearance.iconPack == pack.packageName) {
                        onAppearanceChange { it.copy(iconPack = pack.packageName) }
                    }
                }
            }

            section(R.string.hidden_apps)
            if (hidden.isEmpty()) item { Note(stringResource(R.string.no_hidden_apps)) }
            items(hidden, key = { it.key.encode() }) { app ->
                Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    RowText(app.label)
                    TextButton(onClick = { actions.setHidden(app.key, false) }) {
                        Text(stringResource(R.string.unhide))
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelOptions(
    settings: PanelSettings,
    model: ModelStatus?,
    onChange: ((PanelSettings) -> PanelSettings) -> Unit,
    onDownload: () -> Unit,
) {
    Column {
        Note(stringResource(R.string.panel_explained))
        Toggle(stringResource(R.string.panel_show), settings.enabled) { on -> onChange { it.copy(enabled = on) } }
        if (!settings.enabled) return@Column
        Field(R.string.panel_place, null, settings.place) { text -> onChange { it.copy(place = text) } }
        Toggle(stringResource(R.string.panel_headlines), settings.headlines) { on -> onChange { it.copy(headlines = on) } }
        if (settings.headlines) {
            Field(R.string.panel_topics, R.string.panel_topics_hint, settings.topics) { text ->
                onChange { it.copy(topics = text) }
            }
        }
        Field(R.string.panel_request, R.string.panel_request_hint, settings.request, singleLine = false) { text ->
            onChange { it.copy(request = text) }
        }
        if (model != null) {
            Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                RowText(stringResource(model.label))
                if (model == ModelStatus.DOWNLOADABLE) {
                    TextButton(onDownload) { Text(stringResource(R.string.model_download)) }
                }
            }
        }
    }
}

private val ModelStatus.label: Int
    get() = when (this) {
        ModelStatus.READY -> R.string.model_ready
        ModelStatus.DOWNLOADABLE -> R.string.model_downloadable
        ModelStatus.DOWNLOADING -> R.string.model_downloading
        ModelStatus.UNSUPPORTED -> R.string.model_unsupported
    }

private val fieldModifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)

@Composable
private fun Field(label: Int, hint: Int?, saved: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    // Holds its own text: saving takes a moment, and typing must not wait for it.
    var text by rememberSaveable { mutableStateOf(saved) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(MAX_FIELD_LENGTH)
            onChange(text)
        },
        label = { Text(stringResource(label)) },
        supportingText = hint?.let { { Text(stringResource(it)) } },
        singleLine = singleLine,
        modifier = fieldModifier,
    )
}

private const val MAX_FIELD_LENGTH = 1000

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

private val TextSize.label: Int
    get() = when (this) {
        TextSize.SMALL -> R.string.text_small
        TextSize.NORMAL -> R.string.text_normal
        TextSize.LARGE -> R.string.text_large
    }

private val rowModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 24.dp)

private fun LazyListScope.section(title: Int) = item {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun RowScope.RowText(text: String) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Choice(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect).then(rowModifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(text)
        RadioButton(selected, onClick = null)
    }
}

@Composable
private fun Toggle(text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange).then(rowModifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(text)
        Switch(on, onCheckedChange = null)
    }
}
