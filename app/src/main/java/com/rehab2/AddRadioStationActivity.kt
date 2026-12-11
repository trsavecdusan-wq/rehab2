package com.rehab2

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.radio.RadioBrowserClient
import com.rehab2.radio.RadioBrowserClient.SearchMode
import com.rehab2.radio.RadioSearchPresetsStore
import com.rehab2.radio.RadioSearchResult

class AddRadioStationActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    companion object {
        private val GENRE_PRESETS = listOf(
            "pop",
            "rock",
            "news",
            "folk",
            "classical",
            "dance",
            "talk",
            "children",
            "ukrainian",
            "slovenian"
        )
        private val COUNTRY_GENRE_FILTERS = listOf(
            "All",
            "Pop",
            "Rock",
            "Jazz",
            "Classical",
            "News",
            "Talk",
            "Electronic"
        )
    }

    private lateinit var searchInput: EditText
    private lateinit var statusText: TextView
    private lateinit var resultsContainer: LinearLayout
    private lateinit var scrollCountryPresets: HorizontalScrollView
    private lateinit var scrollGenrePresets: HorizontalScrollView
    private lateinit var countryPresetsContainer: LinearLayout
    private lateinit var genrePresetsContainer: LinearLayout
    private val radioBrowserClient = RadioBrowserClient()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var presetsStore: RadioSearchPresetsStore
    private var lastSelectedCountryQuery: String? = null
    private var selectedCountryGenreFilter: String? = null
    private var lastCountryResults: List<RadioSearchResult> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_radio_station)

        presetsStore = RadioSearchPresetsStore(this)
        searchInput = findViewById(R.id.editSearchQuery)
        statusText = findViewById(R.id.txtSearchStatus)
        resultsContainer = findViewById(R.id.resultsContainer)
        scrollCountryPresets = findViewById(R.id.scrollCountryPresets)
        scrollGenrePresets = findViewById(R.id.scrollGenrePresets)
        countryPresetsContainer = findViewById(R.id.countryPresetsContainer)
        genrePresetsContainer = findViewById(R.id.genrePresetsContainer)

        findViewById<Button>(R.id.btnBackAddRadioStation).setOnClickListener {
            finish()
        }

        findViewById<Button>(R.id.btnClearSearch).setOnClickListener {
            clearSearchUi()
        }

        findViewById<Button>(R.id.btnSearchByCountry).setOnClickListener {
            handleCountryAction()
        }

        findViewById<Button>(R.id.btnAddCountryPreset).setOnClickListener {
            showCountryPresetMenu()
            searchInput.requestFocus()
            showKeyboard()
        }

        findViewById<Button>(R.id.btnSearchByGenre).setOnClickListener {
            handleGenreAction()
        }

        findViewById<Button>(R.id.btnSearchByName).setOnClickListener {
            hidePresetMenus()
            prepareForSearch()
            performSearch(SearchMode.NAME)
        }

        findViewById<Button>(R.id.btnLocalMusic).setOnClickListener {
            startActivity(Intent(this, LocalMusicActivity::class.java))
        }

        renderCountryPresets()
        renderGenrePresets()
    }

    private fun performSearch(mode: SearchMode) {
        val query = searchInput.text.toString().trim()
        if (query.isEmpty()) {
            Toast.makeText(this, t("screen.system.da4bba911820"), Toast.LENGTH_SHORT).show()
            return
        }

        hidePresetMenus()

        if (mode == SearchMode.COUNTRY) {
            lastSelectedCountryQuery = query
            selectedCountryGenreFilter = null
            presetsStore.addCountryIfMissing(query)
            renderCountryPresets()
        } else if (mode == SearchMode.NAME) {
            clearCountryGenreState()
        }

        statusText.text = t("screen.system.b18cad11f815")
        resultsContainer.removeAllViews()

        Thread {
            try {
                val results = radioBrowserClient.search(mode, query)
                mainHandler.post {
                    if (results.isEmpty()) {
                        if (mode == SearchMode.COUNTRY) {
                            lastCountryResults = emptyList()
                        }
                        statusText.text = t("screen.system.5ce30e2519fd")
                    } else {
                        if (mode == SearchMode.COUNTRY) {
                            lastCountryResults = results
                        }
                        renderDisplayedResults(results)
                    }
                }
            } catch (error: Exception) {
                val message = t("screen.system.0e41a0395d99")
                mainHandler.post {
                    if (mode == SearchMode.COUNTRY) {
                        lastCountryResults = emptyList()
                    }
                    statusText.text = message
                    resultsContainer.removeAllViews()
                }
            }
        }.start()
    }

    private fun renderResults(results: List<RadioSearchResult>) {
        resultsContainer.removeAllViews()
        results.forEach { result ->
            resultsContainer.addView(createResultRow(result))
        }
    }

    private fun createResultRow(result: RadioSearchResult): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1E2329.toInt())
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(12)
            layoutParams = params
            setPadding(dp(16), dp(16), dp(16), dp(16))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (result.streamUrl.isBlank()) {
                    Toast.makeText(context, t("screen.system.8a014574238e"), Toast.LENGTH_SHORT).show()
                } else {
                    val intent = Intent(context, RadioPreviewActivity::class.java).apply {
                        putExtra(RadioPreviewActivity.EXTRA_STATION_UUID, result.stationUuid)
                        putExtra(RadioPreviewActivity.EXTRA_STATION_NAME, result.name)
                        putExtra(RadioPreviewActivity.EXTRA_STREAM_URL, result.streamUrl)
                        putExtra(RadioPreviewActivity.EXTRA_COUNTRY, result.country)
                        putExtra(RadioPreviewActivity.EXTRA_TAGS, result.tags)
                        putExtra(RadioPreviewActivity.EXTRA_CODEC, result.codec ?: "")
                        putExtra(RadioPreviewActivity.EXTRA_BITRATE, result.bitrate?.toString() ?: "")
                        putExtra(RadioPreviewActivity.EXTRA_FAVICON_URL, result.faviconUrl ?: "")
                    }
                    startActivity(intent)
                }
            }
        }

        row.addView(createResultText(result.name.ifBlank { t("screen.system.cdae2ca126b8") }, 20f, true))
        row.addView(createResultText(result.country.ifBlank { t("screen.system.51a46f63db23") }, 15f, false))
        row.addView(createResultText(result.tags.ifBlank { t("screen.system.7d793e57358c") }, 14f, false))

        val extraLine = buildString {
            if (!result.codec.isNullOrBlank()) append(result.codec)
            if (result.bitrate != null && result.bitrate > 0) {
                if (isNotEmpty()) append(" \u2022 ")
                append(com.rehab2.settings.L10n.measure(result.bitrate, "kbps", com.rehab2.settings.L10n.ui(this@AddRadioStationActivity)))
            }
            if (isEmpty()) append(result.streamUrl)
        }
        row.addView(createResultText(extraLine, 13f, false))

        return row
    }

    private fun createResultText(text: String, sizeSp: Float, bold: Boolean): TextView {
        return TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            this.text = text
            textSize = sizeSp
            setTextColor(0xFFF4F7FA.toInt())
            gravity = Gravity.START
            if (bold) {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun renderCountryPresets() {
        renderPresetButtons(
            container = countryPresetsContainer,
            values = presetsStore.loadCountries(),
            label = { country ->
                val code = mapOf("Slovenija" to "SI", "Ukrajina" to "UA", "Hrvaška" to "HR", "Avstrija" to "AT", "Nemčija" to "DE")[country]
                if(code == null) country else java.util.Locale("", code).getDisplayCountry(com.rehab2.settings.L10n.locale(com.rehab2.settings.L10n.ui(this)))
            }
        ) { country ->
            runPresetSearch(country, SearchMode.COUNTRY)
        }
    }

    private fun renderGenrePresets() {
        renderPresetButtons(
            container = genrePresetsContainer,
            values = GENRE_PRESETS,
            label = ::genreLabel
        ) { genre ->
            runPresetSearch(genre, SearchMode.GENRE)
        }
    }

    private fun renderPresetButtons(
        container: LinearLayout,
        values: List<String>,
        label: (String) -> String,
        onClick: (String) -> Unit
    ) {
        container.removeAllViews()
        values.forEachIndexed { index, value ->
            val button = Button(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(48)
                ).also { params ->
                    if (index < values.lastIndex) {
                        params.marginEnd = dp(8)
                    }
                }
                text = label(value)
                textSize = 16f
                isAllCaps = false
                gravity = Gravity.CENTER
                setTextColor(0xFFF4F7FA.toInt())
                setPadding(dp(16), 0, dp(16), 0)
                backgroundTintList = ColorStateList.valueOf(0xFF3A3F45.toInt())
                setOnClickListener { onClick(value) }
            }
            container.addView(button)
        }
    }

    private fun runPresetSearch(value: String, mode: SearchMode) {
        searchInput.setText(value)
        searchInput.setSelection(value.length)
        prepareForSearch()
        performSearch(mode)
    }

    private fun handleCountryAction() {
        if (searchInput.text.toString().trim().isEmpty()) {
            showCountryPresetMenu()
        } else {
            hidePresetMenus()
            prepareForSearch()
            performSearch(SearchMode.COUNTRY)
        }
    }

    private fun handleGenreAction() {
        if (!lastSelectedCountryQuery.isNullOrBlank() && lastCountryResults.isNotEmpty()) {
            showGenreFilterChooser()
        } else if (searchInput.text.toString().trim().isEmpty()) {
            showGenrePresetMenu()
        } else {
            hidePresetMenus()
            clearCountryGenreState()
            prepareForSearch()
            performSearch(SearchMode.GENRE)
        }
    }

    private fun showGenreFilterChooser() {
        AlertDialog.Builder(this)
            .setTitle(t("screen.system.50943a6dc1e6"))
            .setItems(COUNTRY_GENRE_FILTERS.map(::genreLabel).toTypedArray()) { _, which ->
                val selected = COUNTRY_GENRE_FILTERS[which]
                if (selected == "All") {
                    selectedCountryGenreFilter = null
                    searchSelectedCountry()
                } else {
                    selectedCountryGenreFilter = selected
                    filterCurrentCountryResults(selected)
                }
            }
            .show()
    }

    private fun genreLabel(value: String) = t("screen.radio.genre.${value.lowercase(java.util.Locale.ROOT)}")

    private fun searchSelectedCountry() {
        val country = lastSelectedCountryQuery ?: return
        searchInput.setText(country)
        searchInput.setSelection(country.length)
        prepareForSearch()
        performSearch(SearchMode.COUNTRY)
    }

    private fun filterCurrentCountryResults(selectedGenre: String) {
        val normalizedGenre = selectedGenre.trim().lowercase()
        val filtered = lastCountryResults.filter { result ->
            val tags = result.tags.lowercase()
            tags.split(",", ";").any { tag ->
                tag.trim().contains(normalizedGenre)
            }
        }

        if (filtered.isEmpty()) {
            statusText.text = t("screen.system.5ce30e2519fd")
            resultsContainer.removeAllViews()
        } else {
            renderDisplayedResults(filtered)
        }
    }

    private fun renderDisplayedResults(results: List<RadioSearchResult>) {
        statusText.text = t("screen.system.9dd8671347cb", "p0" to (results.size).toString())
        renderResults(results)
    }

    private fun showCountryPresetMenu() {
        hideKeyboard()
        searchInput.clearFocus()
        renderCountryPresets()
        scrollCountryPresets.visibility = View.VISIBLE
        findViewById<Button>(R.id.btnAddCountryPreset).visibility = View.VISIBLE
        scrollGenrePresets.visibility = View.GONE
    }

    private fun showGenrePresetMenu() {
        hideKeyboard()
        searchInput.clearFocus()
        renderGenrePresets()
        scrollGenrePresets.visibility = View.VISIBLE
        scrollCountryPresets.visibility = View.GONE
        findViewById<Button>(R.id.btnAddCountryPreset).visibility = View.GONE
    }

    private fun hidePresetMenus() {
        scrollCountryPresets.visibility = View.GONE
        scrollGenrePresets.visibility = View.GONE
        findViewById<Button>(R.id.btnAddCountryPreset).visibility = View.GONE
    }

    private fun clearSearchUi() {
        hideKeyboard()
        searchInput.clearFocus()
        searchInput.setText("")
        statusText.text = ""
        resultsContainer.removeAllViews()
        hidePresetMenus()
        clearCountryGenreState()
    }

    private fun prepareForSearch() {
        hideKeyboard()
        searchInput.clearFocus()
    }

    private fun hideKeyboard() {
        val inputMethodManager = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val tokenView: View = currentFocus ?: searchInput
        inputMethodManager?.hideSoftInputFromWindow(tokenView.windowToken, 0)
    }

    private fun showKeyboard() {
        val inputMethodManager = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        searchInput.inputType = InputType.TYPE_CLASS_TEXT
        inputMethodManager?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun clearCountryGenreState() {
        lastSelectedCountryQuery = null
        selectedCountryGenreFilter = null
        lastCountryResults = emptyList()
    }
}
