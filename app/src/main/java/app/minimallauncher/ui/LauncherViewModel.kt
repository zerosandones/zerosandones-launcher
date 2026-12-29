package app.minimallauncher.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey
import app.minimallauncher.apps.AppRepository
import app.minimallauncher.data.AppLists
import app.minimallauncher.data.Appearance
import app.minimallauncher.data.LauncherSettings
import app.minimallauncher.data.SettingsStore
import app.minimallauncher.data.applySettings
import app.minimallauncher.icons.IconLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen { HOME, APPS, SETTINGS }

class LauncherViewModel(application: Application) : AndroidViewModel(application), AppActions {

    private val repository = AppRepository(application)
    private val store = SettingsStore(application)

    val icons = IconLoader(application)

    /** Null until the saved choices have been read, so the screen never flashes the defaults. */
    val appearance: StateFlow<Appearance?> = store.settings.map { it.appearance }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val lists: StateFlow<AppLists> = combine(repository.apps.onEach { icons.invalidate() }, store.settings) { apps, settings ->
        apps.applySettings(settings)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, AppLists())

    var screen by mutableStateOf(Screen.HOME)
        private set
    var query by mutableStateOf("")

    fun show(target: Screen) {
        query = ""
        screen = target
    }

    override fun launch(app: AppEntry) {
        repository.launch(app.key)
    }

    override fun openInfo(app: AppEntry) {
        repository.openAppInfo(app.key)
    }

    override fun uninstall(app: AppEntry) {
        repository.requestUninstall(app.key)
    }

    override fun setFavourite(key: AppKey, favourite: Boolean) = update { it.withFavourite(key, favourite) }

    override fun moveFavourite(key: AppKey, up: Boolean) {
        val shown = lists.value.favourites.map { it.key }.toSet()
        update { it.withFavouriteMoved(key, up, shown) }
    }

    override fun setHidden(key: AppKey, hidden: Boolean) = update { it.withHidden(key, hidden) }

    override fun rename(key: AppKey, name: String) = update { it.withName(key, name) }

    fun setAppearance(change: (Appearance) -> Appearance) =
        update { it.copy(appearance = change(it.appearance)) }

    private fun update(change: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { store.update(change) }
    }
}
