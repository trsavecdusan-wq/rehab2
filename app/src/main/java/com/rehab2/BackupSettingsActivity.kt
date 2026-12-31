package com.rehab2

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.rehab2.update.ApkTrust
import com.rehab2.update.ApkDownloadManager
import com.rehab2.update.GitHubUpdateClient
import com.rehab2.settings.L10n
import java.io.File
import java.io.IOException
import java.util.Locale

class BackupSettingsActivity : com.rehab2.settings.LocalizedActivity() {
    private fun t(key: String, vararg arguments: Pair<String, String>) = com.rehab2.settings.L10n.uiText(this, "screen.backup.$key", *arguments)
    data class BackupApkInfo(
        val exists: Boolean,
        val sizeBytes: Long,
        val packageName: String?,
        val versionName: String?,
        val versionCode: Long?,
        val canRestore: Boolean,
        val downgradeBlocked: Boolean
    )

    data class ApkDiagnosticInfo(
        val exists: Boolean,
        val sizeBytes: Long,
        val packageName: String?,
        val versionName: String?,
        val versionCode: Long?,
        val readable: Boolean
    )

    companion object {
        // One-use capability held only in this process, never in an Intent or saved state.
        private data class Entry(val task:Int,val expires:Long,val recovery:Boolean,val publicRelease:Boolean)
        private var entry:Entry?=null
        fun open(host:android.app.Activity){
            com.rehab2.security.AdminAccess.require(host){afterAdmin(host)}
        }
        internal fun openPublicNotice(host:android.app.Activity){
            com.rehab2.security.AdminAccess.require(host){
                if(com.rehab2.calls.CallNetwork.peer(host))afterAdmin(host,publicRelease=true)
            }
        }
        internal fun afterAdmin(host:android.app.Activity,recovery:Boolean=false,publicRelease:Boolean=false){
            if(host.isFinishing || host.isDestroyed || com.rehab2.calls.CallNetwork.active!=null)return
            entry=Entry(host.taskId,android.os.SystemClock.elapsedRealtime()+10000L,recovery,publicRelease)
            host.startActivity(Intent(host,BackupSettingsActivity::class.java))
        }
        private const val CHECK_BUTTON_COLOR = 0xFF214A78.toInt()
        private const val DOWNLOAD_BUTTON_COLOR = 0xFF3E7C4A.toInt()
        private const val RESTORE_BUTTON_COLOR = 0xFF7A5A2A.toInt()
        private const val BUSY_BUTTON_COLOR = 0xFF5B6672.toInt()
        private const val RESTORE_RESULT_HINT_DELAY_MS = 3000L
        private const val CURRENT_INSTALLED_RELEASE_FILE_NAME = "NovaRehab_current_installed_release.apk"
        private const val PREVIOUS_RESTORABLE_RELEASE_FILE_NAME = "NovaRehab_previous_restorable_release.apk"
        private const val DOWNLOADED_RELEASE_FILE_NAME = "rehab-release.apk"
    }

    private lateinit var txtCurrentVersion: TextView
    private lateinit var txtLatestVersion: TextView
    private lateinit var txtUpdateStatus: TextView
    private lateinit var txtReleaseNotes: TextView
    private lateinit var btnCheckUpdate: Button
    private lateinit var btnDownloadApk: Button
    private lateinit var btnRestorePreviousVersion: Button
    private lateinit var currentVersionName: String
    private var currentVersionCode: Long = 0L
    private var latestReleaseBody: String = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private val updateClient = GitHubUpdateClient()
    private lateinit var downloadManager: ApkDownloadManager
    private var latestRelease: GitHubUpdateClient.ReleaseInfo? = null
    private var pendingInstallApkPath: String? = null
    private var pendingInstallExpected: ApkTrust.Expected? = null
    private var installValidationRunning = false

    private var privateEntry=true
    private var authorizedOffer:(()->Boolean)?=null
    private var recoveryEntry=false
    private var checkingPrivate=false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        run {
            val pass=entry
            entry=null
            if(pass==null || pass.task!=taskId || android.os.SystemClock.elapsedRealtime()>pass.expires){
                finish()
                return
            }
            privateEntry=!pass.publicRelease
            recoveryEntry=pass.recovery
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContentView(R.layout.activity_backup_settings)
        SettingsGuide.install(this, SettingsGuideTopics.backup)

        downloadManager = ApkDownloadManager(this)
        txtCurrentVersion = findViewById(R.id.txtCurrentVersion)
        txtLatestVersion = findViewById(R.id.txtLatestVersion)
        txtUpdateStatus = findViewById(R.id.txtUpdateStatus)
        txtReleaseNotes = findViewById(R.id.txtReleaseNotes)
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate)
        btnDownloadApk = findViewById(R.id.btnDownloadApk)
        btnDownloadApk.visibility = View.VISIBLE
        btnDownloadApk.text = L10n.uiText(this,"workspace.ota.open")
        btnDownloadApk.isEnabled = true
        btnRestorePreviousVersion = findViewById(R.id.btnRestorePreviousVersion)

        @Suppress("DEPRECATION")
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        currentVersionName = packageInfo.versionName ?: "unknown"
        currentVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        txtCurrentVersion.text = t("currentVersion", "name" to currentVersionName, "code" to currentVersionCode.toString())
        txtLatestVersion.text = t("latestUnknown")
        txtUpdateStatus.text = ""
        syncCurrentInstalledReleaseIfNeeded()
        updateReleaseNotes()

        findViewById<Button>(R.id.btnBackBackupSettings).setOnClickListener {
            finish()
        }

        if(!privateEntry)btnCheckUpdate.setOnClickListener {
            val release = latestRelease
            if (release != null && canDownloadLatestRelease()) {
                txtUpdateStatus.text = t("starting")
                Toast.makeText(this, t("starting"), Toast.LENGTH_SHORT).show()
                downloadLatestApk(release)
            } else {
                checkForUpdate()
            }
        }

        val recoveryButton = Button(this).apply {
            text=L10n.uiText(this@BackupSettingsActivity,"workspace.ota.recover")
            textSize=17f
        }
        (btnDownloadApk.parent as android.widget.LinearLayout).apply {
            addView(recoveryButton,indexOfChild(btnDownloadApk)+1,android.widget.LinearLayout.LayoutParams(-1,-2))
        }
        val privatePanel = com.rehab2.update.PrivateUpdatePanel(this,if(privateEntry)btnCheckUpdate else btnDownloadApk,txtUpdateStatus,
            busy = { working ->
                checkingPrivate=working
                recoveryButton.isEnabled = !working
                btnDownloadApk.isEnabled = !working
                btnCheckUpdate.isEnabled = !working
                if (working) btnRestorePreviousVersion.isEnabled = false else refreshRestoreButtonState()
            },
            install = { file, expected, authorized ->
                authorizedOffer=authorized
                installValidationRunning = true
                btnCheckUpdate.isEnabled = false
                btnDownloadApk.isEnabled = false
                btnRestorePreviousVersion.isEnabled = false
                Thread {
                    val prepared=runCatching {
                        if (expected.rollback) {
                            // Never replace the pre-upgrade backup with the build being rolled back.
                            val current=File(applicationInfo.sourceDir)
                            ApkTrust.verify(this,file,expected)
                            check(expected.versionCode==currentVersionCode+1)
                            copyFileAtomically(current,File(getBackupDirectory(),"private-before-return.apk"),"Before private return")
                        } else preparePreviousRestorableFromCurrentInstalled(file, fromPackageManager=true)
                    }.getOrDefault(false)
                    mainHandler.post {
                        installValidationRunning = false
                        if (isFinishing || isDestroyed) return@post
                        refreshRestoreButtonState()
                        refreshPrimaryActionButtonState()
                        if (!prepared) {
                            txtUpdateStatus.text = L10n.uiText(this,"workspace.ota.failed")
                        } else openInstallHandoff(file,expected)
                    }
                }.start()
            })
        if(privateEntry){
            listOf(btnDownloadApk,btnRestorePreviousVersion,recoveryButton,txtLatestVersion,txtReleaseNotes)
                .forEach { it.visibility=View.GONE }
            btnCheckUpdate.setOnClickListener {
                if(!checkingPrivate && !installValidationRunning && pendingInstallApkPath==null)
                    privatePanel.checkNow(currentVersionCode,currentVersionName,recoveryEntry)
            }
        } else btnDownloadApk.setOnClickListener {
            if (!installValidationRunning && pendingInstallApkPath == null) {
                privatePanel.checkNow(currentVersionCode,currentVersionName)
            }
        }
        recoveryButton.setOnClickListener {
            if(btnDownloadApk.isEnabled && !installValidationRunning && pendingInstallApkPath==null)
                privatePanel.checkNow(currentVersionCode,currentVersionName,true)
        }
        btnRestorePreviousVersion.setOnClickListener {
            showRestoreConfirmationDialog()
        }

        refreshRestoreButtonState()
        refreshPrimaryActionButtonState()
        if(!privateEntry && com.rehab2.calls.CallNetwork.peer(this))checkForUpdate()
    }

    override fun onResume() {
        super.onResume()
        if(isFinishing || !::btnCheckUpdate.isInitialized)return
        if(privateEntry && pendingInstallApkPath!=null){
            if(Build.VERSION.SDK_INT>=26 && !packageManager.canRequestPackageInstalls()){
                finish()
                return
            }
            com.rehab2.security.AdminAccess.require(this){
                findViewById<View>(android.R.id.content).visibility=View.VISIBLE
                resumePendingInstallIfAllowed()
            }
            return
        }
        syncCurrentInstalledReleaseIfNeeded()
        resumePendingInstallIfAllowed()
        refreshRestoreButtonState()
    }

    override fun onStop(){
        super.onStop()
        if(privateEntry){
            if(pendingInstallApkPath==null)finish()
            else findViewById<View>(android.R.id.content).visibility=View.INVISIBLE
        }
    }

    private fun resumePendingInstallIfAllowed() {
        val pendingPath = pendingInstallApkPath ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            return
        }

        val pendingFile = File(pendingPath)
        if (!pendingFile.exists() || pendingFile.length() <= 0L) {
            diagnosticToast(t("missingFile"))
            txtUpdateStatus.text = t("notReady")
            pendingInstallApkPath = null
            return
        }

        pendingInstallApkPath = null
        txtUpdateStatus.text = t("permitted")
        openInstallHandoff(pendingFile, pendingInstallExpected)
    }
    private fun checkForUpdate() {
        if(privateEntry)return
        setPrimaryButtonChecking()
        txtUpdateStatus.text = t("checking")
        txtReleaseNotes.text = ""

        Thread {
            try {
                val release = updateClient.fetchLatestRelease()
                val remoteVersion = release.tagName.removePrefix("v")
                val latestVersionCode = release.versionCode
                val installedVersionCode = getInstalledVersionCodeLong()
                val updateAvailable = latestVersionCode != null &&
                    latestVersionCode > installedVersionCode &&
                    !release.apkUrl.isNullOrBlank()
                val comparisonStatus = buildUpdateComparisonStatus(
                    installedVersionCode = installedVersionCode,
                    remoteVersionName = remoteVersion,
                    release = release,
                    remoteVersionCode = latestVersionCode,
                    updateAvailable = updateAvailable
                )

                mainHandler.post {
                    latestRelease = release
                    latestReleaseBody = release.body
                    txtLatestVersion.text = t("latestVersion", "tag" to release.tagName, "code" to (latestVersionCode?.toString() ?: "-"))
                    updateReleaseNotes()

                    if (updateAvailable) {
                        txtUpdateStatus.text = buildString {
                            append(t("available"))
                            if (release.versionCodeFromBody == null) {
                                appendLine()
                                append(t("missingVersionCode"))
                            }
                            appendLine()
                            append(comparisonStatus)
                        }
                        setPrimaryButtonReadyForDownload()
                    } else if (latestVersionCode != null &&
                        latestVersionCode <= installedVersionCode &&
                        installedVersionCode % 2L == 1L
                    ) {
                        txtUpdateStatus.text = t("rollbackWait") + "\n" + comparisonStatus
                        setPrimaryButtonReadyForCheck()
                    } else if (release.versionCodeFromBody == null) {
                        txtUpdateStatus.text = t("missingVersionCode") + "\n" + comparisonStatus
                        setPrimaryButtonReadyForCheck()
                    } else {
                        txtUpdateStatus.text = t("upToDate") + "\n" + comparisonStatus
                        setPrimaryButtonReadyForCheck()
                    }
                }
            } catch (error: GitHubUpdateClient.UpdateCheckException) {
                Log.e("NovaRehabUpdater", "Update check failed: ${error.reason.name}")
                mainHandler.post {
                    latestRelease = null
                    latestReleaseBody = ""
                    val language = L10n.ui(this)
                    txtUpdateStatus.text = L10n.text(error.reason.messageKey, language) + "\n" + error.diagnosticText(language)
                    updateReleaseNotes()
                    setPrimaryButtonReadyForCheck()
                }
            } catch (error: Exception) {
                Log.e("NovaRehabUpdater", "Update check failed: ${error.javaClass.simpleName}")
                mainHandler.post {
                    latestRelease = null
                    latestReleaseBody = ""
                    txtUpdateStatus.text = t("checkError")
                    updateReleaseNotes()
                    setPrimaryButtonReadyForCheck()
                }
            }
        }.start()
    }

    private fun downloadLatestApk(release: GitHubUpdateClient.ReleaseInfo) {
        diagnosticToast(t("downloadStarted"))
        val apkUrl = release.apkUrl ?: run {
            txtUpdateStatus.text = t("assetMissing")
            refreshPrimaryActionButtonState()
            return
        }
        setPrimaryButtonDownloading()
        txtUpdateStatus.text = t("downloading")

        Thread {
            val result = downloadManager.downloadLatestApk(release) { status ->
                mainHandler.post {
                    diagnosticToast(status.render(this@BackupSettingsActivity))
                    if (status.key == "update.download.downloading") {
                        txtUpdateStatus.text = t("downloading")
                    }
                }
            }

            mainHandler.post {
                val downloadedFile = result.file
                if (result.success && downloadedFile != null) {
                    diagnosticToast(t("downloadComplete"))
                    val backupPrepared = preparePreviousRestorableFromCurrentInstalled(downloadedFile)
                    txtUpdateStatus.text = if (backupPrepared) {
                        t("downloadBackedUp")
                    } else {
                        t("downloadNotBackedUp")
                    }
                    refreshRestoreButtonState()
                    openInstallHandoff(downloadedFile, release.expectedApk)
                } else {
                    diagnosticToast(t("downloadFailed"))
                    txtUpdateStatus.text = result.message.render(this@BackupSettingsActivity)
                    refreshPrimaryActionButtonState()
                }
            }
        }.start()
    }

    private fun showRestoreConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle(t("restoreTitle"))
            .setMessage(t("restoreConfirm"))
            .setNegativeButton(t("cancel")) { dialog, _ ->
                txtUpdateStatus.text = t("cancelled")
                dialog.dismiss()
            }
            .setPositiveButton(t("restore")) { _, _ ->
                restorePreviousVersion()
            }
            .show()
    }

    private fun restorePreviousVersion() {
        val backupFile = getBackupApkFile()
        val backupInfo = readBackupApkInfo()
        if (!backupFile.exists() || backupFile.length() <= 0L) {
            txtUpdateStatus.text = t("previousUnavailable")
            refreshRestoreButtonState()
            return
        }
        if (backupInfo.downgradeBlocked) {
            downloadRollbackRelease(backupInfo)
            return
        }

        txtUpdateStatus.text = t("restoreOpening")
        openInstallHandoff(backupFile)
        mainHandler.postDelayed({
            if (txtUpdateStatus.text.toString() == t("restoreOpening")) {
                txtUpdateStatus.text =
                    t("restoreFailed")
            }
        }, RESTORE_RESULT_HINT_DELAY_MS)
    }

    private fun downloadRollbackRelease(backupInfo: BackupApkInfo) {
        if (!backupInfo.downgradeBlocked) {
            txtUpdateStatus.text = t("rollbackUnavailable")
            refreshRestoreButtonState()
            return
        }

        txtUpdateStatus.text = t("rollbackSearch")
        setPrimaryButtonDownloading()

        Thread {
            try {
                val rollbackRelease =
                    updateClient.fetchRollbackRelease(currentVersionCode)
                val rollbackUrl = rollbackRelease.apkUrl
                    ?: throw IllegalStateException("Rollback APK manjka")
                val result = downloadManager.downloadLatestApk(rollbackRelease) { status ->
                    mainHandler.post {
                        if (status.key == "update.download.downloading") {
                            txtUpdateStatus.text = t("rollbackDownload")
                        }
                    }
                }

                mainHandler.post {
                    val rollbackFile = result.file
                    if (result.success && rollbackFile != null) {
                        if (isValidRollbackApk(rollbackFile)) {
                            txtUpdateStatus.text = t("rollbackOpen")
                            openInstallHandoff(rollbackFile, rollbackRelease.expectedApk)
                        } else {
                            txtUpdateStatus.text = t("rollbackInvalid")
                            refreshPrimaryActionButtonState()
                        }
                    } else {
                        txtUpdateStatus.text = t("rollbackUnavailable")
                        refreshPrimaryActionButtonState()
                    }
                }
            } catch (error: Exception) {
                Log.e("NovaRehabUpdater", "Rollback release lookup failed", error)
                mainHandler.post {
                    txtUpdateStatus.text = t("rollbackUnavailable")
                    refreshPrimaryActionButtonState()
                }
            }
        }.start()
    }

    private fun isValidRollbackApk(apkFile: File): Boolean {
        val rollbackInfo = readApkArchiveInfo(apkFile)
        val rollbackVersionCode = rollbackInfo?.versionCode
        return rollbackInfo?.packageName == packageName &&
            rollbackVersionCode != null &&
            rollbackVersionCode > currentVersionCode &&
            rollbackVersionCode % 2L == 1L
    }

    private fun syncCurrentInstalledReleaseIfNeeded() {
        try {
            val downloadedReleaseFile = getDownloadedReleaseApkFile()
            if (!downloadedReleaseFile.exists() || downloadedReleaseFile.length() <= 0L) {
                return
            }

            ApkTrust.verify(this, downloadedReleaseFile, installing = false)
            val downloadedReleaseInfo = readApkArchiveInfo(downloadedReleaseFile) ?: return
            if (downloadedReleaseInfo.packageName != packageName ||
                downloadedReleaseInfo.versionCode != currentVersionCode
            ) {
                return
            }

            val currentInstalledFile = getCurrentInstalledReleaseApkFile()
            val currentInstalledInfo = readApkArchiveInfo(currentInstalledFile)
            val currentInstalledVersionCode = currentInstalledInfo?.versionCode
            if (currentInstalledInfo?.packageName == packageName &&
                currentInstalledVersionCode == currentVersionCode
            ) {
                return
            }

            copyFileAtomically(
                sourceFile = downloadedReleaseFile,
                targetFile = currentInstalledFile,
                copyLabel = "Current installed release"
            )
        } catch (error: IOException) {
            Log.e("NovaRehabUpdater", "Current installed release sync failed", error)
        } catch (_: Exception) {
            Log.w("NovaRehabUpdater", "Current installed release sync rejected")
        }
    }

    private fun preparePreviousRestorableFromCurrentInstalled(downloadedFile: File, fromPackageManager: Boolean = false): Boolean {
        return try {
            val downloadedReleaseInfo = readApkArchiveInfo(downloadedFile)
            val downloadedReleaseVersionCode = downloadedReleaseInfo?.versionCode
            if (downloadedReleaseInfo?.packageName != packageName ||
                downloadedReleaseVersionCode == null ||
                downloadedReleaseVersionCode <= currentVersionCode ||
                !isNormalReleaseVersion(downloadedReleaseVersionCode, downloadedReleaseInfo.versionName)
            ) {
                Log.e("NovaRehabUpdater", "Downloaded APK is not a valid newer normal release for backup rotation")
                return false
            }

            // A private browser installation has no public OTA cache. Use the exact running
            // APK as input to the same mandatory signature, version and atomic copy checks.
            val currentInstalledFile = if (fromPackageManager) {
                if (!applicationInfo.splitSourceDirs.isNullOrEmpty()) return false
                File(applicationInfo.sourceDir)
            } else getCurrentInstalledReleaseApkFile()
            if (!currentInstalledFile.exists() || currentInstalledFile.length() <= 0L) {
                Log.e("NovaRehabUpdater", "Current installed cache APK missing or empty")
                return false
            }

            val currentInstalledInfo = readApkArchiveInfo(currentInstalledFile)
            val currentInstalledVersionCode = currentInstalledInfo?.versionCode
            if (currentInstalledInfo?.packageName != packageName ||
                currentInstalledVersionCode == null ||
                currentInstalledVersionCode != currentVersionCode ||
                !isNormalReleaseVersion(currentInstalledVersionCode, currentInstalledInfo.versionName)
            ) {
                Log.e("NovaRehabUpdater", "Current installed cache APK is not a valid normal restore source")
                return false
            }

            val previousRestorableFile = getPreviousRestorableReleaseApkFile()
            val success = copyFileAtomically(
                sourceFile = currentInstalledFile,
                targetFile = previousRestorableFile,
                copyLabel = "Previous restorable release"
            )
            if (success) {
                Log.i(
                    "NovaRehabUpdater",
                    "Prepared previous restorable release, size=${previousRestorableFile.length()}"
                )
            } else {
                Log.e("NovaRehabUpdater", "Preparing previous restorable release failed")
            }
            success
        } catch (error: IOException) {
            Log.e("NovaRehabUpdater", "Backup copy failed", error)
            false
        } catch (error: SecurityException) {
            Log.e("NovaRehabUpdater", "Backup copy blocked", error)
            false
        }
    }

    private fun isNormalReleaseVersion(versionCode: Long, versionName: String?): Boolean {
        return versionCode % 2L == 0L && !versionName.orEmpty().contains("-rollback", ignoreCase = true)
    }

    private fun getBackupDirectory(): File {
        return File(filesDir, "backups")
    }

    private fun getCurrentInstalledReleaseApkFile(): File {
        return File(getBackupDirectory(), CURRENT_INSTALLED_RELEASE_FILE_NAME)
    }

    private fun getPreviousRestorableReleaseApkFile(): File {
        return File(getBackupDirectory(), PREVIOUS_RESTORABLE_RELEASE_FILE_NAME)
    }

    private fun getBackupApkFile(): File {
        return getPreviousRestorableReleaseApkFile()
    }

    private fun getDownloadedReleaseApkFile(): File {
        return File(File(filesDir, "updates"), DOWNLOADED_RELEASE_FILE_NAME)
    }

    private fun refreshRestoreButtonState() {
        if(privateEntry)return
        val backupInfo = readBackupApkInfo()
        val canTriggerRestore = backupInfo.canRestore || backupInfo.downgradeBlocked
        btnRestorePreviousVersion.isEnabled = canTriggerRestore
        btnRestorePreviousVersion.backgroundTintList = ColorStateList.valueOf(
            if (canTriggerRestore) RESTORE_BUTTON_COLOR else BUSY_BUTTON_COLOR
        )
        if (canTriggerRestore) {
            val currentStatus = txtUpdateStatus.text.toString()
            if (currentStatus.isBlank() ||
                currentStatus == t("previousUnavailable") ||
                currentStatus == t("cancelled") ||
                currentStatus == t("restoreReady")) {
                txtUpdateStatus.text = t("restoreReady")
            }
        }
        updateReleaseNotes()
    }

    private fun compareVersions(remote: String, local: String): Int {
        val remoteParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val localParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxSize = maxOf(remoteParts.size, localParts.size)

        for (index in 0 until maxSize) {
            val remoteValue = remoteParts.getOrElse(index) { 0 }
            val localValue = localParts.getOrElse(index) { 0 }
            if (remoteValue != localValue) {
                return remoteValue.compareTo(localValue)
            }
        }
        return 0
    }

    private fun extractReleaseVersionCode(versionName: String): Long? {
        val parts = versionName.split('.').filter { it.isNotBlank() }
        if (parts.size >= 2) {
            return (parts.first() + parts.last()).toLongOrNull()
        }
        return parts.lastOrNull()?.toLongOrNull()
    }

    private fun openInstallHandoff(apkFile: File, expected: ApkTrust.Expected? = null) {
        if (installValidationRunning) return
        installValidationRunning = true
        Thread {
            val verified = runCatching {
                ApkTrust.verify(this, apkFile, expected)
                if(apkFile.name.startsWith("private-"))check(authorizedOffer?.invoke()==true)
            }.isSuccess
            mainHandler.post {
                installValidationRunning = false
                if (isFinishing || isDestroyed) return@post
                if (apkFile.name.startsWith("private-") && (expected==null || expected.rollback!=(apkFile.name=="private-recovery.apk") ||
                    com.rehab2.calls.CallNetwork.active!=null ||
                    !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))) {
                    txtUpdateStatus.text=L10n.uiText(this,"workspace.ota.blocked")
                    return@post
                }
                if (!verified) {
                    txtUpdateStatus.text = L10n.uiText(this, "update.download.verification")
                    refreshPrimaryActionButtonState()
                } else openVerifiedInstallHandoff(apkFile, expected)
            }
        }.start()
    }

    private fun openVerifiedInstallHandoff(apkFile: File, expected: ApkTrust.Expected?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            pendingInstallApkPath = apkFile.absolutePath
            pendingInstallExpected = expected
            diagnosticToast(t("allowInstall"))
            txtUpdateStatus.text = t("allowInstall")
            refreshPrimaryActionButtonState()
            openUnknownAppsSettings()
            return
        }

        if (!apkFile.exists() || apkFile.length() <= 0L) {
            Log.e("NovaRehabUpdater", "Installer handoff aborted, APK missing or empty")
            diagnosticToast(t("missingFile"))
            txtUpdateStatus.text = t("notReady")
            refreshPrimaryActionButtonState()
            return
        }

        try {
            val apkUri: Uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = apkUri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            }

            diagnosticToast(t("installOpening"))
            startActivity(installIntent)
            refreshPrimaryActionButtonState()
        } catch (error: ActivityNotFoundException) {
            Log.e("NovaRehabUpdater", "Installer handoff failed", error)
            txtUpdateStatus.text = t("installFailed")
            refreshPrimaryActionButtonState()
        } catch (error: SecurityException) {
            Log.e("NovaRehabUpdater", "Installer handoff blocked by security policy", error)
            txtUpdateStatus.text = t("installFailed")
            refreshPrimaryActionButtonState()
        } catch (error: Exception) {
            Log.e("NovaRehabUpdater", "Installer handoff failed with unexpected error", error)
            txtUpdateStatus.text = t("installFailed")
            refreshPrimaryActionButtonState()
        }
    }

    private fun openUnknownAppsSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (error: ActivityNotFoundException) {
            Log.e("NovaRehabUpdater", "Unknown app sources settings unavailable", error)
        }
    }

    private fun setPrimaryButtonChecking() {
        btnDownloadApk.isEnabled = false
        btnCheckUpdate.isEnabled = false
        btnCheckUpdate.text = t("checkingButton")
        btnCheckUpdate.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
    }

    private fun setPrimaryButtonDownloading() {
        btnDownloadApk.isEnabled = false
        btnCheckUpdate.isEnabled = false
        btnCheckUpdate.text = t("downloadingButton")
        btnCheckUpdate.backgroundTintList = ColorStateList.valueOf(BUSY_BUTTON_COLOR)
    }

    private fun setPrimaryButtonReadyForCheck() {
        btnDownloadApk.isEnabled = true
        btnCheckUpdate.isEnabled = true
        btnCheckUpdate.text = t("checkButton")
        btnCheckUpdate.backgroundTintList = ColorStateList.valueOf(CHECK_BUTTON_COLOR)
    }

    private fun setPrimaryButtonReadyForDownload() {
        btnDownloadApk.isEnabled = true
        btnCheckUpdate.isEnabled = true
        btnCheckUpdate.text = t("downloadButton")
        btnCheckUpdate.backgroundTintList = ColorStateList.valueOf(DOWNLOAD_BUTTON_COLOR)
    }

    private fun refreshPrimaryActionButtonState() {
        if(privateEntry){
            btnCheckUpdate.text=L10n.uiText(this,if(recoveryEntry)"workspace.ota.recover" else "workspace.ota.check")
            btnCheckUpdate.isEnabled=!checkingPrivate && !installValidationRunning
            return
        }
        if (canDownloadLatestRelease()) {
            setPrimaryButtonReadyForDownload()
        } else {
            setPrimaryButtonReadyForCheck()
        }
    }

    private fun canDownloadLatestRelease(): Boolean {
        val release = latestRelease ?: return false
        val latestVersionCode = release.versionCode ?: return false
        return latestVersionCode > getInstalledVersionCodeLong() && !release.apkUrl.isNullOrBlank()
    }

    private fun getInstalledVersionCodeLong(): Long {
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
    }

    private fun buildUpdateComparisonStatus(
        installedVersionCode: Long,
        remoteVersionName: String,
        release: GitHubUpdateClient.ReleaseInfo,
        remoteVersionCode: Long?,
        updateAvailable: Boolean
    ): String {
        val latestCodeText = remoteVersionCode?.toString() ?: "-"
        val updateText = if (updateAvailable) t("yes") else t("no")
        return buildString {
            appendLine(t("currentVersion", "name" to currentVersionName, "code" to installedVersionCode.toString()))
            appendLine(t("latestVersion", "tag" to release.tagName, "code" to latestCodeText))
            appendLine(t("remoteVersion", "value" to remoteVersionName))
            appendLine(t("bodyCode", "value" to (release.versionCodeFromBody?.toString() ?: "-")))
            appendLine(t("selectedCode", "value" to latestCodeText))
            appendLine(t("codeSource", "value" to release.versionCodeSource))
            append(t("comparison", "latest" to latestCodeText, "installed" to installedVersionCode.toString(), "available" to updateText))
        }
    }

    private fun updateReleaseNotes() {
        val currentCacheInfo = readApkDiagnosticInfo(getCurrentInstalledReleaseApkFile())
        val downloadedApkInfo = readApkDiagnosticInfo(getDownloadedReleaseApkFile())
        val backupInfo = readBackupApkInfo()
        val restoreTargetInfo = readApkDiagnosticInfo(getBackupApkFile())
        val backupSummary = buildString {
            appendLine(t("currentCache"))
            appendLine(t("exists", "value" to yesNo(currentCacheInfo.exists)))
            appendLine(t("size", "value" to formatSizeInMb(currentCacheInfo.sizeBytes)))
            appendLine(t("version", "value" to formatVersionLabel(currentCacheInfo)))
            appendLine()
            appendLine(t("downloaded"))
            appendLine(t("exists", "value" to yesNo(downloadedApkInfo.exists)))
            appendLine(t("size", "value" to formatSizeInMb(downloadedApkInfo.sizeBytes)))
            appendLine(t("version", "value" to formatVersionLabel(downloadedApkInfo)))
            appendLine()
            appendLine(t("restoreTarget"))
            appendLine(t("exists", "value" to yesNo(restoreTargetInfo.exists)))
            appendLine(t("version", "value" to formatVersionLabel(restoreTargetInfo)))
            if (backupInfo.exists) {
                appendLine()
                if (backupInfo.packageName == null) {
                    append(t("backupUnreadable"))
                } else if (backupInfo.packageName != packageName) {
                    append(t("backupWrongApp"))
                } else if (backupInfo.downgradeBlocked) {
                    append(
                        t("downgradeBlocked")
                    )
                } else if (backupInfo.versionCode != null &&
                    backupInfo.versionCode >= currentVersionCode
                ) {
                    append(t("backupNotOlder"))
                }
            }
        }.trim()

        txtReleaseNotes.text = if (latestReleaseBody.isNotBlank()) {
            t("releaseNotesOriginal") + "\n" + latestReleaseBody + "\n\n" + backupSummary
        } else {
            backupSummary
        }
    }

    private fun readBackupApkInfo(): BackupApkInfo {
        val backupFile = getBackupApkFile()
        val archiveInfo = readApkArchiveInfo(backupFile)
        val backupVersionCode = archiveInfo?.versionCode
        val samePackage = archiveInfo?.packageName == packageName
        val downgradeBlocked = samePackage &&
            backupVersionCode != null &&
            backupVersionCode < currentVersionCode
        return BackupApkInfo(
            exists = backupFile.exists() && backupFile.length() > 0L,
            sizeBytes = if (backupFile.exists()) backupFile.length() else 0L,
            packageName = archiveInfo?.packageName,
            versionName = archiveInfo?.versionName,
            versionCode = backupVersionCode,
            canRestore = samePackage &&
                backupVersionCode != null &&
                backupVersionCode == currentVersionCode,
            downgradeBlocked = downgradeBlocked
        )
    }

    private fun readApkDiagnosticInfo(apkFile: File): ApkDiagnosticInfo {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkDiagnosticInfo(
                exists = false,
                sizeBytes = 0L,
                packageName = null,
                versionName = null,
                versionCode = null,
                readable = false
            )
        }

        val archiveInfo = readApkArchiveInfo(apkFile)
        return ApkDiagnosticInfo(
            exists = true,
            sizeBytes = apkFile.length(),
            packageName = archiveInfo?.packageName,
            versionName = archiveInfo?.versionName,
            versionCode = archiveInfo?.versionCode,
            readable = archiveInfo != null
        )
    }

    private fun readApkArchiveInfo(apkFile: File): BackupApkInfo? {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return null
        }

        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }

        val backupPackageName = packageInfo?.packageName
        val backupVersionName = packageInfo?.versionName
        val backupVersionCode = if (packageInfo == null) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        return BackupApkInfo(
            exists = apkFile.exists() && apkFile.length() > 0L,
            sizeBytes = apkFile.length(),
            packageName = backupPackageName,
            versionName = backupVersionName,
            versionCode = backupVersionCode,
            canRestore = false,
            downgradeBlocked = false
        )
    }

    private fun copyFileAtomically(sourceFile: File, targetFile: File, copyLabel: String): Boolean {
        val parentDir = targetFile.parentFile?.apply { mkdirs() } ?: return false
        if (!parentDir.exists()) {
            Log.e("NovaRehabUpdater", "$copyLabel directory could not be created")
            return false
        }

        if (runCatching { ApkTrust.verify(this, sourceFile, installing = false) }.isFailure) return false
        val tempFile = File.createTempFile("rehab-backup-", ".pending", parentDir)
        if (tempFile.exists()) {
            tempFile.delete()
        }

        return try {
            sourceFile.inputStream().use { input -> java.io.FileOutputStream(tempFile).use { output ->
                input.copyTo(output); output.fd.sync()
            } }
            check(ApkTrust.sha256(sourceFile) == ApkTrust.sha256(tempFile))
            ApkTrust.verify(this, tempFile, installing = false)
            android.system.Os.rename(tempFile.absolutePath, targetFile.absolutePath)
            true
        } catch (_: Exception) { false } finally { tempFile.delete() }
    }

    private fun formatVersionLabel(info: ApkDiagnosticInfo): String {
        return when {
            !info.exists -> t("unknown")
            !info.readable -> t("unreadable")
            !info.versionName.isNullOrBlank() && info.versionCode != null ->
                "${info.versionName} (${info.versionCode})"
            else -> t("unknown")
        }
    }

    private fun formatSizeInMb(sizeBytes: Long): String {
        val sizeMb = sizeBytes.toDouble() / (1024.0 * 1024.0)
        return String.format(com.rehab2.settings.L10n.locale(com.rehab2.settings.L10n.ui(this)), "%.1f", sizeMb)
    }

    private fun yesNo(value: Boolean): String {
        return if (value) t("yesLower") else t("noLower")
    }

    private fun diagnosticToast(message: String) {
        Log.i("NovaRehabUpdater", message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

}
