package app.minimallauncher.panel

import android.content.Context
import android.util.Log
import android.util.Xml
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.minimallauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runInterruptible
import org.json.JSONException
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.time.ZonedDateTime
import java.util.Locale

private val Context.panelStore by preferencesDataStore(
    name = "panel",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** The home screen panel: weather, headlines and a note from the on-device model. */
class InfoPanel(private val context: Context) {

    private val store = context.panelStore
    private val model = LocalModel()
    private val _loading = MutableStateFlow(false)
    private val _modelStatus = MutableStateFlow<ModelStatus?>(null)

    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Null until checked. */
    val modelStatus: StateFlow<ModelStatus?> = _modelStatus.asStateFlow()
    val settings: Flow<PanelSettings> = store.data.map { it.toSettings() }
    val state: Flow<PanelState> = store.data.map { it.toState() }

    suspend fun updateSettings(change: (PanelSettings) -> PanelSettings) {
        store.edit { prefs ->
            val new = change(prefs.toSettings())
            prefs[ENABLED] = new.enabled
            prefs[PLACE] = new.place
            prefs[SHOW_HEADLINES] = new.headlines
            prefs[TOPICS] = new.topics
            prefs[REQUEST] = new.request
        }
    }

    suspend fun checkModel() {
        _modelStatus.value = model.status()
    }

    suspend fun downloadModel() {
        _modelStatus.value = ModelStatus.DOWNLOADING
        try {
            model.download()
        } catch (e: PanelException) {
            Log.w(TAG, "Model download failed", e.cause)
        }
        checkModel()
    }

    suspend fun refreshIfDue() {
        if (settings.first().enabled && state.first().isDue(ZonedDateTime.now())) refresh()
    }

    /** Each part is independent: if one fails, its old text stays and the others are still updated. */
    suspend fun refresh() {
        if (!_loading.compareAndSet(expect = false, update = true)) return
        try {
            val settings = settings.first()
            val old = state.first()
            val locale = Locale.getDefault()
            val errors = mutableListOf<PanelError>()
            suspend fun <T> attempt(fallback: T, block: suspend () -> T): T = try {
                block()
            } catch (e: PanelException) {
                Log.w(TAG, "Panel: ${e.error}", e.cause)
                errors += e.error
                fallback
            }
            val (weather, headlines) = coroutineScope {
                val weather = async { runCatchingPanel { if (settings.place.isBlank()) "" else weather(settings.place, locale) } }
                val headlines = async { runCatchingPanel { if (settings.headlines) headlines(settings.topics, locale) else emptyList() } }
                attempt(old.weather) { weather.await().getOrThrow() } to attempt(old.headlines) { headlines.await().getOrThrow() }
            }
            // Yesterday's weather would mislead the model, so it only gets a fresh forecast.
            val freshWeather = if (errors.isEmpty()) weather else ""
            val text = attempt(old.text) {
                if (settings.request.isBlank()) "" else model.write(panelPrompt(settings.request, freshWeather, ZonedDateTime.now(), locale))
            }
            store.edit { prefs ->
                val now = System.currentTimeMillis()
                prefs[WEATHER] = weather
                prefs[HEADLINES] = headlines.joinToString("\n") { "${it.url}\t${it.title}" }
                prefs[TEXT] = text
                prefs[ATTEMPTED_AT] = now
                if (errors.none { it.retry }) prefs[UPDATED_AT] = now
                prefs[ERROR] = errors.firstOrNull()?.name.orEmpty()
            }
        } finally {
            _loading.value = false
        }
    }

    private suspend fun <T> runCatchingPanel(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: PanelException) {
        Result.failure(e)
    }

    private suspend fun weather(name: String, locale: Locale): String = online {
        val place = fetch(placeUrl(name, locale)) { parsePlace(it.reader().readText(), locale) }
            ?: throw PanelException(PanelError.PLACE_NOT_FOUND)
        val weather = fetch(weatherUrl(place, locale)) { parseWeather(it.reader().readText(), place) }
        val summary = context.getString(
            R.string.weather, weather.place, context.getString(weatherText(weather.code)), weather.low, weather.high, weather.unit,
        )
        val rain = weather.rainChance?.takeIf { it >= 10 }?.let { context.getString(R.string.weather_rain, it) }.orEmpty()
        summary + rain
    }

    private suspend fun headlines(topics: String, locale: Locale): List<Headline> = online {
        fetch(newsUrl(topics, locale)) { stream ->
            parseHeadlines(Xml.newPullParser().apply { setInput(stream, null) }, HEADLINE_COUNT)
        }
    }

    private suspend fun <T> online(block: () -> T): T = try {
        runInterruptible(Dispatchers.IO, block)
    } catch (e: IOException) {
        throw PanelException(PanelError.OFFLINE, e)
    } catch (e: JSONException) {
        throw PanelException(PanelError.OFFLINE, e)
    } catch (e: XmlPullParserException) {
        throw PanelException(PanelError.OFFLINE, e) // A Wi-Fi sign-in page, for example.
    }

    private fun Preferences.toSettings() = PanelSettings(
        enabled = this[ENABLED] ?: false,
        place = this[PLACE].orEmpty(),
        headlines = this[SHOW_HEADLINES] ?: true,
        topics = this[TOPICS].orEmpty(),
        request = this[REQUEST] ?: DEFAULT_REQUEST,
    )

    private fun Preferences.toState() = PanelState(
        weather = this[WEATHER].orEmpty(),
        headlines = this[HEADLINES].orEmpty().lines().filter { '\t' in it }
            .map { Headline(title = it.substringAfter('\t'), url = it.substringBefore('\t')) },
        text = this[TEXT].orEmpty(),
        updatedAt = this[UPDATED_AT] ?: 0,
        attemptedAt = this[ATTEMPTED_AT] ?: 0,
        error = PanelError.entries.firstOrNull { it.name == this[ERROR] },
    )

    private companion object {
        const val TAG = "InfoPanel"
        const val HEADLINE_COUNT = 3
        val ENABLED = booleanPreferencesKey("enabled")
        val PLACE = stringPreferencesKey("place")
        val SHOW_HEADLINES = booleanPreferencesKey("show_headlines")
        val TOPICS = stringPreferencesKey("topics")
        val REQUEST = stringPreferencesKey("request")
        val WEATHER = stringPreferencesKey("weather")
        val HEADLINES = stringPreferencesKey("headlines")
        val TEXT = stringPreferencesKey("text")
        val UPDATED_AT = longPreferencesKey("updated_at")
        val ATTEMPTED_AT = longPreferencesKey("attempted_at")
        val ERROR = stringPreferencesKey("error")
    }
}

/** The WMO weather codes that Open-Meteo uses. */
private fun weatherText(code: Int): Int = when (code) {
    0, 1 -> R.string.weather_clear
    2 -> R.string.weather_partly_cloudy
    3 -> R.string.weather_cloudy
    45, 48 -> R.string.weather_fog
    in 51..57 -> R.string.weather_drizzle
    in 61..67 -> R.string.weather_rainy
    in 71..77, 85, 86 -> R.string.weather_snow
    in 80..82 -> R.string.weather_showers
    in 95..99 -> R.string.weather_thunder
    else -> R.string.weather_mixed
}
