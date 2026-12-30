package app.minimallauncher.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey
import app.minimallauncher.data.TOOLBAR_SIZE

/** What the user can do with an app from the home screen or the app list. */
interface AppActions {
    fun launch(app: AppEntry)
    fun openInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun setFavourite(key: AppKey, favourite: Boolean)
    fun moveFavourite(key: AppKey, up: Boolean)
    fun setInToolbar(key: AppKey, inToolbar: Boolean)
    fun moveInToolbar(key: AppKey, left: Boolean)
    fun setHidden(key: AppKey, hidden: Boolean)
    fun rename(key: AppKey, name: String)
}

/** One app name. Tap opens the app; long-press opens its menu. */
@Composable
fun AppItem(
    app: AppEntry,
    isFavourite: Boolean,
    actions: AppActions,
    style: TextStyle,
    color: Color,
    toolbar: List<AppEntry>,
    modifier: Modifier = Modifier,
    showMove: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.app_options),
                onLongClick = { menuOpen = true },
                onClick = { actions.launch(app) },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.alpha(if (app.isSuspended) 0.4f else 1f),
        ) {
            AppIcon(app.key)
            Text(
                text = app.name(),
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppMenu(app, menuOpen, { menuOpen = false }, actions) {
            if (showMove) {
                Item(R.string.move_up) { actions.moveFavourite(app.key, up = true) }
                Item(R.string.move_down) { actions.moveFavourite(app.key, up = false) }
            }
            Item(if (isFavourite) R.string.remove_from_home else R.string.add_to_home) {
                actions.setFavourite(app.key, !isFavourite)
            }
            val inToolbar = toolbar.any { it.key == app.key }
            when {
                inToolbar -> Item(R.string.remove_from_toolbar) { actions.setInToolbar(app.key, false) }
                toolbar.size < TOOLBAR_SIZE -> Item(R.string.add_to_toolbar) { actions.setInToolbar(app.key, true) }
                else -> Item(R.string.toolbar_full, enabled = false) {}
            }
        }
    }
}

/** The row of icons at the bottom of the home screen. Tap opens the app; long-press opens its menu. */
@Composable
fun Toolbar(apps: List<AppEntry>, actions: AppActions, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceEvenly) {
        apps.forEach { app ->
            key(app.key) {
                var menuOpen by remember { mutableStateOf(false) }
                val name = app.name()
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(
                            onLongClickLabel = stringResource(R.string.app_options),
                            onLongClick = { menuOpen = true },
                            onClick = { actions.launch(app) },
                        )
                        .semantics { contentDescription = name }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                ) {
                    AppIcon(app.key, ToolbarIcon, Modifier.alpha(if (app.isSuspended) 0.4f else 1f))
                    AppMenu(app, menuOpen, { menuOpen = false }, actions) {
                        if (app != apps.first()) Item(R.string.move_left) { actions.moveInToolbar(app.key, left = true) }
                        if (app != apps.last()) Item(R.string.move_right) { actions.moveInToolbar(app.key, left = false) }
                        Item(R.string.remove_from_toolbar) { actions.setInToolbar(app.key, false) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppEntry.name() = if (isWork) stringResource(R.string.work_app, label) else label

private class MenuScope(private val close: () -> Unit) {
    @Composable
    fun Item(text: Int, enabled: Boolean = true, onClick: () -> Unit) = DropdownMenuItem(
        text = { Text(stringResource(text)) },
        enabled = enabled,
        onClick = {
            close()
            onClick()
        },
    )
}

/** [placing] adds the choices that depend on where the app is shown. */
@Composable
private fun AppMenu(
    app: AppEntry,
    open: Boolean,
    onClose: () -> Unit,
    actions: AppActions,
    placing: @Composable MenuScope.() -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    DropdownMenu(expanded = open, onDismissRequest = onClose) {
        with(MenuScope(onClose)) {
            placing()
            Item(R.string.rename) { renaming = true }
            Item(R.string.hide) { actions.setHidden(app.key, true) }
            Item(R.string.app_info) { actions.openInfo(app) }
            if (app.canUninstall) Item(R.string.uninstall) { actions.uninstall(app) }
        }
    }
    if (renaming) {
        RenameDialog(app, onDismiss = { renaming = false }, onRename = { actions.rename(app.key, it) })
    }
}

@Composable
private fun RenameDialog(app: AppEntry, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    // Starts with the whole name selected, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(app.label, TextRange(0, app.label.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.focusRequester(focus),
                placeholder = { Text(app.originalLabel) },
                supportingText = { Text(stringResource(R.string.rename_hint, app.originalLabel)) },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onRename(if (name.text.trim() == app.originalLabel) "" else name.text)
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
