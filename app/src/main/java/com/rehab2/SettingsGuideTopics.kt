package com.rehab2

import com.rehab2.SettingsGuide.Step
import com.rehab2.SettingsGuide.Topic

/** Instructions describe existing controls; an unvisited step is never marked completed. */
object SettingsGuideTopics {
    val hub = Topic("guide.hub.title", listOf(
        Step("guide.hub.1.title", "guide.hub.1.help", "btnSettingsHubPatient"),
        Step("guide.hub.2.title", "guide.hub.2.help", "btnSettingsHubCommunicator"),
        Step("guide.hub.3.title", "guide.hub.3.help", "btnSettingsHubSpeech"),
        Step("guide.hub.4.title", "guide.hub.4.help", "btnSettingsHubVideoMessages"),
        Step("guide.hub.5.title", "guide.hub.5.help", "btnSettingsHubBackup"),
        Step("guide.hub.6.title", "guide.hub.6.help", "btnExitSettingsToMain")
    ))
    val patient = Topic("guide.patient.title", listOf(
        Step("guide.patient.1.title", "guide.patient.1.help", "editPatientFirstName"),
        Step("guide.patient.2.title", "guide.patient.2.help", "editPatientMainLanguage"),
        Step("guide.patient.3.title", "guide.patient.3.help", "editPatientCaregiverContact"),
        Step("guide.patient.4.title", "guide.patient.4.help", "btnSavePatientProfile")
    ))
    val communicator = Topic("guide.communicator.title", listOf(
        Step("guide.communicator.1.title", "guide.communicator.1.help", "txtAacPatientAuditStatus"),
        Step("guide.communicator.2.title", "guide.communicator.2.help", "btnAacYesDisplay"),
        Step("guide.communicator.3.title", "guide.communicator.3.help", "subgroupCommunicatorGridSize"),
        Step("guide.communicator.4.title", "guide.communicator.4.help", "subgroupCommunicatorTopRow"),
        Step("guide.communicator.5.title", "guide.communicator.5.help", "subgroupCommunicatorGuided"),
        Step("guide.communicator.6.title", "guide.communicator.6.help", "subgroupCommunicatorProfile")
    ))
    val speech = Topic("guide.speech.title", listOf(
        Step("guide.speech.1.title", "guide.speech.1.help", "editSpeechApiVoice"),
        Step("guide.speech.2.title", "guide.speech.2.help", "subgroupSpeechIconTiming"),
        Step("guide.speech.3.title", "guide.speech.3.help", "subgroupSpeechAutoSentence"),
        Step("guide.speech.4.title", "guide.speech.4.help", "subgroupSpeechVolume"),
        Step("guide.speech.5.title", "guide.speech.5.help", "btnSaveSpeechApiSettings")
    ))
    val orientation = Topic("guide.orientation.title", listOf(
        Step("guide.orientation.1.title", "guide.orientation.1.help", "switchStatusOrientationEnabled"),
        Step("guide.orientation.2.title", "guide.orientation.2.help", "subgroupOrientationWeather"),
        Step("guide.orientation.3.title", "guide.orientation.3.help", "btnExitSettingsToMain")
    ))
    val advanced = Topic("guide.advanced.title", listOf(
        Step("guide.advanced.1.title", "guide.advanced.1.help", "subgroupAdvancedTools"),
        Step("guide.advanced.2.title", "guide.advanced.2.help", "btnRadioSettings"),
        Step("guide.advanced.3.title", "guide.advanced.3.help", "subgroupAdvancedAi"),
        Step("guide.advanced.4.title", "guide.advanced.4.help", "btnLiveTestSettings"),
        Step("guide.advanced.5.title", "guide.advanced.5.help", "btnKeepScreenOnWhileCharging"),
        Step("guide.advanced.6.title", "guide.advanced.6.help", "btnChangeAdminPin")
    ))
    val calls = Topic("guide.calls.title", listOf(
        Step("guide.calls.1.title", "guide.calls.1.help", "call.addContact"),
        Step("guide.calls.2.title", "guide.calls.2.help", "call.addContact"),
        Step("guide.calls.3.title", "guide.calls.3.help", "call.invitePrefix"),
        Step("guide.calls.4.title", "guide.calls.4.help"),
        Step("guide.calls.5.title", "guide.calls.5.help", "call.connectedPhones"),
        Step("guide.calls.6.title", "guide.calls.6.help", "call.automaticTranscript"),
        Step("guide.calls.7.title", "guide.calls.7.help", "call.previewContacts")
    ))
    val backup = Topic("guide.backup.title", listOf(
        Step("guide.backup.1.title", "guide.backup.1.help", "txtCurrentVersion"),
        Step("guide.backup.2.title", "guide.backup.2.help", "btnCheckUpdate"),
        Step("guide.backup.3.title", "guide.backup.3.help", "btnCheckUpdate"),
        Step("guide.backup.4.title", "guide.backup.4.help", "btnRestorePreviousVersion")
    ))
    val radio = Topic("guide.radio.title", listOf(
        Step("guide.radio.1.title", "guide.radio.1.help", "btnNextPage"),
        Step("guide.radio.2.title", "guide.radio.2.help", "btnEditStation1"),
        Step("guide.radio.3.title", "guide.radio.3.help", "btnAddStation"),
        Step("guide.radio.4.title", "guide.radio.4.help", "btnOpenLocalMusicSettings")
    ))
    val power = Topic("guide.power.title", listOf(
        Step("guide.power.1.title", "guide.power.1.help", "spinnerPowerMode"),
        Step("guide.power.2.title", "guide.power.2.help", "spinnerAllowedUnplug"),
        Step("guide.power.3.title", "guide.power.3.help", "btnSavePowerSettings")
    ))
    val icons = Topic("guide.icons.title", listOf(
        Step("guide.icons.1.title", "guide.icons.1.help", "aacEditorPageButtons"),
        Step("guide.icons.2.title", "guide.icons.2.help", "recyclerAacEditorTiles"),
        Step("guide.icons.3.title", "guide.icons.3.help", "btnAacEditorBack")
    ))
    val pack = Topic("guide.pack.title", listOf(
        Step("guide.pack.1.title", "guide.pack.1.help", "txtAacGridSizeStatus"),
        Step("guide.pack.2.title", "guide.pack.2.help"),
        Step("guide.pack.3.title", "guide.pack.3.help"),
        Step("guide.pack.4.title", "guide.pack.4.help", "btnBackAacPackSettings")
    ))
    val kiosk = Topic("guide.kiosk.title", listOf(
        Step("guide.kiosk.1.title", "guide.kiosk.1.help", "SHRANI DOVOLJENE APLIKACIJE"),
        Step("guide.kiosk.2.title", "guide.kiosk.2.help", "IZBERI NOVAREHAB KOT DOMAČO APLIKACIJO"),
        Step("guide.kiosk.3.title", "guide.kiosk.3.help", "OMOGOČI PRAVICO ZA SPANJE"),
        Step("guide.kiosk.4.title", "guide.kiosk.4.help", "call.back")
    ))
    val live = Topic("guide.live.title", listOf(
        Step("guide.live.1.title", "guide.live.1.help"),
        Step("guide.live.2.title", "guide.live.2.help", "MIKROFON, KAMERA IN INDIVIDUALNI PROFIL"),
        Step("guide.live.3.title", "guide.live.3.help", "OSEBNE SLIKE IN FOTOGRAFIJE"),
        Step("guide.live.4.title", "guide.live.4.help", "call.back")
    ))
    val capture = Topic("guide.capture.title", listOf(
        Step("guide.capture.1.title", "guide.capture.1.help"),
        Step("guide.capture.2.title", "guide.capture.2.help", "POŠLJI TESTNO E-POŠTO"),
        Step("guide.capture.3.title", "guide.capture.3.help", "TRAJNI OSNUTKI"),
        Step("guide.capture.4.title", "guide.capture.4.help"),
        Step("guide.capture.5.title", "guide.capture.5.help", "btnLiveTestStop")
    ))
    val personal = Topic("guide.personal.title", listOf(
        Step("guide.personal.1.title", "guide.personal.1.help", "IZBERI ALI DODAJ PACIENTA"),
        Step("guide.personal.2.title", "guide.personal.2.help"),
        Step("guide.personal.3.title", "guide.personal.3.help"),
        Step("guide.personal.4.title", "guide.personal.4.help", "call.back")
    ))
    val drafts = Topic("guide.drafts.title", listOf(
        Step("guide.drafts.1.title", "guide.drafts.1.help", "NOV ROČNI PREDLOG"),
        Step("guide.drafts.2.title", "guide.drafts.2.help"),
        Step("guide.drafts.3.title", "guide.drafts.3.help"),
        Step("guide.drafts.4.title", "guide.drafts.4.help", "PREIZKUS AI-OSNUTKA IN E-POŠTE")
    ))
    val repair = Topic("guide.repair.title", listOf(
        Step("guide.repair.1.title", "guide.repair.1.help", "IZBERI BESEDILO IZ KATALOGA"),
        Step("guide.repair.2.title", "guide.repair.2.help", "POSLUŠAJ IZBRANO BESEDILO"),
        Step("guide.repair.3.title", "guide.repair.3.help", "PRIPRAVI NOV POSNETEK ZA PREDOGLED"),
        Step("guide.repair.4.title", "guide.repair.4.help", "POSLUŠAJ PRIPRAVLJENI PREDOGLED")
    ))
    val music = Topic("guide.music.title", listOf(
        Step("guide.music.1.title", "guide.music.1.help", "btnImportLocalMusic"),
        Step("guide.music.2.title", "guide.music.2.help", "btnPickLocalMusicFolder"),
        Step("guide.music.3.title", "guide.music.3.help", "btnBackLocalMusic")
    ))
}
