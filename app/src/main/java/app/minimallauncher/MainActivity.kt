package app.minimallauncher

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.minimallauncher.ask.AskResult
import app.minimallauncher.data.ThemeMode
import app.minimallauncher.gestures.GestureService
import app.minimallauncher.notices.Notice
import app.minimallauncher.notices.NoticeService
import app.minimallauncher.ui.AppListScreen
import app.minimallauncher.ui.AskDialog
import app.minimallauncher.ui.HomeScreen
import app.minimallauncher.ui.LauncherTheme
import app.minimallauncher.ui.LauncherViewModel
import app.minimallauncher.ui.LocalHomeLook
import app.minimallauncher.ui.NoticesView
import app.minimallauncher.ui.PanelView
import app.minimallauncher.ui.Screen
import app.minimallauncher.ui.SettingsScreen
import app.minimallauncher.ui.WidgetView
import app.minimallauncher.ui.homeLook
import app.minimallauncher.widget.SessionsWidget

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefault by mutableStateOf(true)
    private var gesturesOn by mutableStateOf(false)
    private var noticesOn by mutableStateOf(false)

    private val requestHomeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshDefault() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val appearance = viewModel.appearance.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = when (appearance.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val lists by viewModel.lists.collectAsStateWithLifecycle()
            val panelSettings by viewModel.panelSettings.collectAsStateWithLifecycle()
            val modelStatus by viewModel.panel.modelStatus.collectAsStateWithLifecycle()
            val fonts by viewModel.fonts.options.collectAsStateWithLifecycle()
            val picture by viewModel.background.picture.collectAsStateWithLifecycle()
            val look = homeLook(appearance, picture)
            val screen = viewModel.screen

            // The bars follow the text on the home screen and the theme on the others.
            LaunchedEffect(screen, dark, look.darkText) {
                val darkIcons = if (screen == Screen.HOME) look.darkText else !dark
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = darkIcons
                    isAppearanceLightNavigationBars = darkIcons
                }
            }

            LauncherTheme(dark, appearance, fonts, viewModel.icons) {
                // Home is the bottom of the stack, so Back returns to it but never closes it.
                BackHandler { viewModel.show(Screen.HOME) }
                when (screen) {
                    Screen.HOME -> CompositionLocalProvider(LocalHomeLook provides look) {
                        HomeScreen(
                            favourites = lists.favourites,
                            toolbar = lists.toolbar,
                            picture = remember(picture) { picture?.bitmap?.asImageBitmap() },
                            notices = {
                                val notices by NoticeService.notices.collectAsStateWithLifecycle()
                                NoticesView(
                                    notices = notices,
                                    onOpen = ::openNotice,
                                    onDismiss = NoticeService::dismiss,
                                    onOpenAll = { orExplain(GestureService.openNotifications()) },
                                )
                            },
                            widget = {
                                viewModel.sessionsWidget.placed?.let { WidgetView(viewModel.sessionsWidget, it) }
                            },
                            panel = {
                                if (panelSettings?.enabled == true) {
                                    val state by viewModel.panelState.collectAsStateWithLifecycle()
                                    val loading by viewModel.panel.loading.collectAsStateWithLifecycle()
                                    PanelView(state, loading, viewModel::refreshPanel) { openLink(it.url) }
                                }
                            },
                            actions = viewModel,
                            showSetDefault = !isDefault,
                            onSetDefault = {
                                requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                            },
                            onOpenApps = { viewModel.show(Screen.APPS) },
                            onOpenSettings = { viewModel.show(Screen.SETTINGS) },
                            onOpenNotifications = { orExplain(GestureService.openNotifications()) },
                            onLock = { orExplain(GestureService.lockScreen()) },
                        )
                    }
                    Screen.APPS -> AppListScreen(
                        lists = lists,
                        query = viewModel.query,
                        onQueryChange = { viewModel.query = it },
                        askApp = viewModel.askApp?.label,
                        onAsk = { report(viewModel.ask(it)) },
                        onAskOther = { viewModel.chooseAskApp(it) },
                        actions = viewModel,
                        onOpenSettings = { viewModel.show(Screen.SETTINGS) },
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        appearance = appearance,
                        onAppearanceChange = viewModel::setAppearance,
                        hasPicture = picture != null,
                        onCreatePicture = { report(viewModel.createPicture(it)) },
                        onChoosePicture = {
                            pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onRemovePicture = viewModel::removePicture,
                        fonts = fonts,
                        onAddFont = ::chooseFont,
                        onRemoveFont = viewModel::removeFont,
                        icons = viewModel.icons,
                        gesturesOn = gesturesOn,
                        onOpenGestureSettings = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        sessionsAvailable = viewModel.sessionsWidget.isAvailable,
                        sessionsOn = viewModel.sessionsWidget.placed != null,
                        onSessionsChange = ::showSessions,
                        noticesOn = noticesOn,
                        onOpenNoticeSettings = {
                            startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                                    NoticeService.component(this).flattenToString(),
                                ),
                            )
                        },
                        panel = panelSettings,
                        modelStatus = modelStatus,
                        onPanelChange = viewModel::setPanel,
                        onDownloadModel = viewModel::downloadModel,
                        askApp = viewModel.askApp?.label,
                        onChooseAskApp = { viewModel.chooseAskApp() },
                        hidden = lists.hidden,
                        actions = viewModel,
                    )
                }
                viewModel.askChoices?.let { apps ->
                    AskDialog(apps, { report(viewModel.onAskAppChosen(it)) }, viewModel::dismissAskChoices)
                }
            }
        }
    }

    private val pickFont = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.addFont(uri) { worked ->
                if (!worked) Toast.makeText(this, R.string.font_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private val pickPicture = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.setPicture(uri) { worked ->
                if (!worked) Toast.makeText(this, R.string.background_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private val allowWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.sessionsWidget.onPermission(this, it.resultCode == RESULT_OK)
    }

    /** The Home button was pressed while the launcher was already running. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.dismissAskChoices()
        viewModel.show(Screen.HOME)
    }

    override fun onResume() {
        super.onResume()
        refreshDefault()
        gesturesOn = GestureService.isRunning
        noticesOn = NoticeService.isAllowed(this)
        viewModel.onResume()
    }

    override fun onStart() {
        super.onStart()
        viewModel.sessionsWidget.start()
    }

    @Deprecated("Android's widget setup has no newer way to return its result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SessionsWidget.SET_UP_REQUEST) viewModel.sessionsWidget.onSetUp(resultCode == RESULT_OK)
    }

    override fun onStop() {
        super.onStop()
        viewModel.sessionsWidget.stop()
        // Coming back from an app should show the home screen, not the last search.
        if (viewModel.screen == Screen.APPS && !isChangingConfigurations) viewModel.show(Screen.HOME)
    }

    private fun report(result: AskResult?) {
        when (result) {
            AskResult.COPIED -> Toast.makeText(this, R.string.ask_copied, Toast.LENGTH_LONG).show()
            AskResult.FAILED -> Toast.makeText(this, R.string.ask_failed, Toast.LENGTH_SHORT).show()
            AskResult.SENT, null -> Unit
        }
    }

    private fun chooseFont() {
        try {
            // Font files are reported as many different types, so any file can be picked and is then checked.
            pickFont.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSessions(show: Boolean) {
        if (show) viewModel.sessionsWidget.add(this)?.let(allowWidget::launch) else viewModel.sessionsWidget.remove()
    }

    private fun openNotice(notice: Notice) {
        if (!NoticeService.open(this, notice)) Toast.makeText(this, R.string.notice_gone, Toast.LENGTH_SHORT).show()
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private fun orExplain(worked: Boolean) {
        if (!worked) Toast.makeText(this, R.string.gestures_off, Toast.LENGTH_SHORT).show()
    }

    private fun refreshDefault() {
        isDefault = !roleManager.isRoleAvailable(RoleManager.ROLE_HOME) ||
            roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }
}
