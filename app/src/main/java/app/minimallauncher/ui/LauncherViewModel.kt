package app.minimallauncher.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey
import app.minimallauncher.apps.AppRepository
import app.minimallauncher.ask.AskApp
import app.minimallauncher.ask.AskApps
import app.minimallauncher.ask.AskResult
import app.minimallauncher.background.Background
import app.minimallauncher.background.picturePrompt
import app.minimallauncher.data.AppLists
import app.minimallauncher.data.Appearance
import app.minimallauncher.data.LauncherSettings
import app.minimallauncher.data.SettingsStore
import app.minimallauncher.data.applySettings
import app.minimallauncher.fonts.FontOption
import app.minimallauncher.fonts.Fonts
import app.minimallauncher.icons.IconLoader
import app.minimallauncher.panel.InfoPanel
import app.minimallauncher.panel.PanelSettings
import app.minimallauncher.panel.PanelState
import app.minimallauncher.widget.SessionsWidget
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
    val fonts = Fonts(application)
    val sessionsWidget = SessionsWidget(application)
    val background = Background.get(application)
    val panel = InfoPanel(application)
    val panelSettings: StateFlow<PanelSettings?> = panel.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val panelState: StateFlow<PanelState> = panel.state.stateIn(viewModelScope, SharingStarted.Eagerly, PanelState())

    private val askApps = AskApps(application)
    var askApp by mutableStateOf<AskApp?>(null)
        private set

    /** The apps to choose from while the user is choosing, otherwise null. */
    var askChoices by mutableStateOf<List<AskApp>?>(null)
        private set
    private var pendingQuestion: String? = null

    /** Null until the saved choices have been read, so the screen never flashes the defaults. */
    val appearance: StateFlow<Appearance?> = store.settings.map { it.appearance }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val lists: StateFlow<AppLists> = combine(repository.apps.onEach { icons.invalidate() }, store.settings) { apps, settings ->
        apps.applySettings(settings)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, AppLists())

    init {
        // Claude may have been installed or removed.
        viewModelScope.launch { repository.apps.collect { sessionsWidget.refresh() } }
    }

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

    override fun setInToolbar(key: AppKey, inToolbar: Boolean) {
        val shown = lists.value.toolbar.map { it.key }.toSet()
        update { it.withInToolbar(key, inToolbar, shown) }
    }

    override fun moveInToolbar(key: AppKey, left: Boolean) {
        val shown = lists.value.toolbar.map { it.key }.toSet()
        update { it.withToolbarMoved(key, left, shown) }
    }

    override fun setHidden(key: AppKey, hidden: Boolean) = update { it.withHidden(key, hidden) }

    override fun rename(key: AppKey, name: String) = update { it.withName(key, name) }

    fun setAppearance(change: (Appearance) -> Appearance) =
        update { it.copy(appearance = change(it.appearance)) }

    /** Adds a font file and switches to it. [onResult] is told whether it worked. */
    fun addFont(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val id = fonts.import(uri)
            if (id != null) store.update { it.copy(appearance = it.appearance.copy(font = id)) }
            onResult(id != null)
        }
    }

    fun removeFont(font: FontOption) {
        viewModelScope.launch {
            store.update { if (it.appearance.font == font.id) it.copy(appearance = it.appearance.copy(font = "")) else it }
            fonts.remove(font)
        }
    }

    fun setPicture(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(background.read(uri)?.let { background.set(it) } ?: false) }
    }

    fun removePicture() {
        viewModelScope.launch { background.remove() }
    }

    /** Sends the description to an app that can make pictures, or asks which app to use. */
    fun createPicture(description: String): AskResult? {
        val prompt = picturePrompt(description)
        val app = askApps.pictureApp() ?: return null.also { chooseAskApp(prompt) }
        return askApps.ask(app, prompt)
    }

    fun setPanel(change: (PanelSettings) -> PanelSettings) {
        viewModelScope.launch { panel.updateSettings(change) }
    }

    fun refreshPanel() {
        viewModelScope.launch { panel.refresh() }
    }

    fun downloadModel() {
        viewModelScope.launch { panel.downloadModel() }
    }

    /** Called whenever the launcher comes to the front, the only time the on-device model may run. */
    fun onResume() {
        askApp = askApps.default()
        viewModelScope.launch { panel.refreshIfDue() }
        viewModelScope.launch { panel.checkModel() }
    }

    /** Sends [question] to the default app, or asks which app to use if there is none. */
    fun ask(question: String): AskResult? {
        val app = askApp ?: return null.also { chooseAskApp(question) }
        return askApps.ask(app, question)
    }

    /** With a [question], sends it to the chosen app. Without one, just changes the default. */
    fun chooseAskApp(question: String? = null) {
        pendingQuestion = question
        askChoices = askApps.list()
    }

    fun onAskAppChosen(app: AskApp): AskResult? {
        val question = pendingQuestion
        // Picking another app for one question leaves the default alone.
        if (question == null || askApp == null) {
            askApps.setDefault(app)
            askApp = app
        }
        dismissAskChoices()
        return question?.let { askApps.ask(app, it) }
    }

    fun dismissAskChoices() {
        pendingQuestion = null
        askChoices = null
    }

    private fun update(change: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { store.update(change) }
    }
}
