package com.rehab2

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.music.LocalMusicImporter

class LocalMusicActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, key, *arguments)
    companion object {
        private const val REQUEST_PICK_FOLDER = 1001
        private const val PREFS_NAME = "local_music_prefs"
        private const val PREF_SELECTED_TREE_URI = "selected_tree_uri"
    }

    private lateinit var statusText: TextView
    private lateinit var resultsContainer: LinearLayout
    private val mainHandler = Handler(Looper.getMainLooper())
    private var selectedTreeUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_local_music)
        SettingsGuide.install(this, SettingsGuideTopics.music)

        statusText = findViewById(R.id.txtLocalMusicStatus)
        resultsContainer = findViewById(R.id.localMusicResultsContainer)

        selectedTreeUri = restoreTreeUri()
        selectedTreeUri?.let {
            statusText.text = t("screen.system.56cf5fb8e443")
        }

        findViewById<Button>(R.id.btnBackLocalMusic).setOnClickListener {
            finish()
        }

        findViewById<Button>(R.id.btnPickLocalMusicFolder).setOnClickListener {
            openFolderPicker()
        }

        findViewById<Button>(R.id.btnImportLocalMusic).setOnClickListener {
            val importButton=findViewById<Button>(R.id.btnImportLocalMusic)
            if(!importButton.isEnabled)return@setOnClickListener
            val treeUri = selectedTreeUri
            if (treeUri == null) {
                Toast.makeText(this, t("screen.system.00663c1c236c"), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            resultsContainer.removeAllViews()
            importButton.isEnabled=false
            Thread {
                val importer = LocalMusicImporter(this)
                val imported = runCatching { importer.importFromTree(treeUri) { message ->
                    mainHandler.post {
                        if(!isFinishing&&!isDestroyed)statusText.text = message
                    }
                } }

                mainHandler.post {
                    if(isFinishing||isDestroyed)return@post
                    importButton.isEnabled=true
                    val result=imported.getOrElse{statusText.text=com.rehab2.settings.L10n.uiText(this,"music.storageError");return@post}
                    statusText.text = buildString {
                        append(t("screen.system.22837426a4c2"))
                        append(t("screen.system.6b14fd138bdb", "p0" to (result.importedTracks.size).toString()))
                        append(t("screen.system.f215731c2cba", "p0" to (result.skippedTracks.size).toString()))
                        if (result.failedTracks.isNotEmpty()) {
                            append(t("screen.system.0bc92d22c317"))
                        }
                    }
                    renderResults(result)
                }
            }.start()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK_FOLDER || resultCode != RESULT_OK) {
            return
        }

        val treeUri = data?.data ?: return
        val flags = data.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if(runCatching{contentResolver.takePersistableUriPermission(treeUri, flags)}.isFailure){
            statusText.text=com.rehab2.settings.L10n.uiText(this,"music.storageError");return
        }
        selectedTreeUri = treeUri
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putString(PREF_SELECTED_TREE_URI, treeUri.toString())
            .apply()
        statusText.text = t("screen.system.56cf5fb8e443")
    }

    @Suppress("DEPRECATION")
    private fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_PICK_FOLDER)
    }

    private fun restoreTreeUri(): Uri? {
        val uriString = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(PREF_SELECTED_TREE_URI, null)
        return uriString?.let(Uri::parse)
    }

    private fun renderResults(result: LocalMusicImporter.ImportResult) {
        resultsContainer.removeAllViews()

        result.importedTracks.forEach { name ->
            resultsContainer.addView(createResultText(t("screen.system.971d142d8e9e", "p0" to (name).toString())))
        }
        result.skippedTracks.forEach { name ->
            resultsContainer.addView(createResultText(t("screen.system.393a83eede59", "p0" to (name).toString())))
        }
        result.failedTracks.forEach { name ->
            resultsContainer.addView(createResultText(t("screen.system.46e424910ac6", "p0" to (name).toString())))
        }
    }

    private fun createResultText(text: String): TextView {
        return TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).also { it.bottomMargin = dp(8) }
            this.text = text
            textSize = 16f
            setTextColor(0xFFF4F7FA.toInt())
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
