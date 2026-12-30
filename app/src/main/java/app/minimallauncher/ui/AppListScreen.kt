package app.minimallauncher.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.apps.AppKey
import app.minimallauncher.apps.search
import app.minimallauncher.data.AppLists

@Composable
fun AppListScreen(
    lists: AppLists,
    query: String,
    onQueryChange: (String) -> Unit,
    actions: AppActions,
    askApp: String?,
    onAsk: (String) -> Unit,
    onAskOther: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val results = remember(lists.visible, query) { lists.visible.search(query) }
    val favourites: Set<AppKey> = remember(lists.favourites) { lists.favourites.map { it.key }.toSet() }
    val searchFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) { searchFocus.requestFocus() }
    LaunchedEffect(query) { listState.scrollToItem(0) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 24.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_apps)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (query.isNotBlank()) results.firstOrNull()?.let(actions::launch) ?: onAsk(query.trim())
                        },
                    ),
                    modifier = Modifier.weight(1f).focusRequester(searchFocus),
                )
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings)) }
            }
            if (results.isEmpty() && query.isNotBlank()) {
                Text(stringResource(R.string.no_matches), Modifier.padding(24.dp))
            }
            if (query.isNotBlank()) {
                val question = query.trim()
                Text(
                    text = if (askApp != null) {
                        stringResource(R.string.ask_app, askApp, question)
                    } else {
                        stringResource(R.string.ask_any, question)
                    },
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onLongClickLabel = stringResource(R.string.ask_choose),
                            onLongClick = { onAskOther(question) },
                            onClick = { onAsk(question) },
                        )
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(results, key = { it.key.encode() }) { app ->
                    AppItem(
                        app = app,
                        isFavourite = app.key in favourites,
                        actions = actions,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        toolbar = lists.toolbar,
                    )
                }
            }
        }
    }
}
