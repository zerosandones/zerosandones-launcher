package app.minimallauncher.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey

/** What the user can do with an app from the home screen or the app list. */
interface AppActions {
    fun launch(app: AppEntry)
    fun openInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
    fun setFavourite(key: AppKey, favourite: Boolean)
    fun moveFavourite(key: AppKey, up: Boolean)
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
    modifier: Modifier = Modifier,
    showMove: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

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
                text = if (app.isWork) stringResource(R.string.work_app, app.label) else app.label,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            @Composable
            fun item(text: Int, onClick: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(text)) },
                onClick = {
                    menuOpen = false
                    onClick()
                },
            )
            if (showMove) {
                item(R.string.move_up) { actions.moveFavourite(app.key, up = true) }
                item(R.string.move_down) { actions.moveFavourite(app.key, up = false) }
            }
            item(if (isFavourite) R.string.remove_from_home else R.string.add_to_home) {
                actions.setFavourite(app.key, !isFavourite)
            }
            item(R.string.rename) { renaming = true }
            item(R.string.hide) { actions.setHidden(app.key, true) }
            item(R.string.app_info) { actions.openInfo(app) }
            if (app.canUninstall) item(R.string.uninstall) { actions.uninstall(app) }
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
