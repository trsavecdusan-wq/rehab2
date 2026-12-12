param([Parameter(Mandatory=$true)][string]$JsonJar)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$classes=Join-Path $repo 'app/build/tmp/kotlin-classes/debug'
if(!(Test-Path $classes)){throw 'Run compileDebugKotlin first'}
$stdlib=Get-ChildItem (Join-Path $env:USERPROFILE '.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/1.9.24') -Recurse -Filter '*.jar' | Select-Object -First 1 -ExpandProperty FullName
if(!$stdlib){throw 'Kotlin 1.9.24 standard library missing'}
$javaClasses=Join-Path $repo 'app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes'
$json=(Resolve-Path -LiteralPath $JsonJar).Path
$cp="$classes;$javaClasses;$json;$stdlib"
$out=Join-Path $repo 'build/package-fg-jvm'
New-Item -ItemType Directory -Force $out | Out-Null
$androidJar=Join-Path $env:LOCALAPPDATA 'Android/Sdk/platforms/android-34/android.jar'
& javac -encoding UTF-8 -cp "$cp;$androidJar" -d $out (Join-Path $PSScriptRoot 'LoadLanguagePacks.java') (Join-Path $PSScriptRoot 'AacCatalogMergeTest.java')
if($LASTEXITCODE -ne 0){throw 'AAC catalogue preservation compilation failed'}
& java -cp "$out;$cp;$androidJar" AacCatalogMergeTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'AAC catalogue preservation tests failed'}
& javac -encoding UTF-8 -cp "$cp;$androidJar" -d $out (Join-Path $repo 'tests/incident-938/ContactsTest.java')
if($LASTEXITCODE -ne 0){throw 'Contact test compilation failed'}
& java -cp "$out;$cp;$androidJar" ContactsTest
if($LASTEXITCODE -ne 0){throw 'Contact tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $repo 'tests/incident-938/StartupFailureTest.java')
if($LASTEXITCODE -ne 0){throw 'Startup policy test compilation failed'}
& java -cp "$out;$cp" StartupFailureTest
if($LASTEXITCODE -ne 0){throw 'Startup policy tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $repo 'tests/incident-938/SpeechPlaybackRateTest.java')
if($LASTEXITCODE -ne 0){throw 'Speech playback test compilation failed'}
& java -cp "$out;$cp" SpeechPlaybackRateTest
if($LASTEXITCODE -ne 0){throw 'Speech playback tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'GamesTest.java')
if($LASTEXITCODE -ne 0){throw 'Games test compilation failed'}
& java -cp "$out;$cp" GamesTest
if($LASTEXITCODE -ne 0){throw 'Games tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'TargetGamesTest.java')
if($LASTEXITCODE -ne 0){throw 'Target test compilation failed'}
& java -cp "$out;$cp" TargetGamesTest
if($LASTEXITCODE -ne 0){throw 'Target tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'SortingGameTest.java')
if($LASTEXITCODE -ne 0){throw 'Sorting test compilation failed'}
& java -cp "$out;$cp" SortingGameTest
if($LASTEXITCODE -ne 0){throw 'Sorting tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'GardenGameTest.java')
if($LASTEXITCODE -ne 0){throw 'Garden compilation failed'}
& java -cp "$out;$cp" GardenGameTest
if($LASTEXITCODE -ne 0){throw 'Garden tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'CoffeeGameTest.java')
if($LASTEXITCODE -ne 0){throw 'Coffee compilation failed'}
& java -cp "$out;$cp" CoffeeGameTest
if($LASTEXITCODE -ne 0){throw 'Coffee tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'MemoriesGameTest.java')
if($LASTEXITCODE -ne 0){throw 'Memories compilation failed'}
& java -cp "$out;$cp" MemoriesGameTest
if($LASTEXITCODE -ne 0){throw 'Memories tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'MusicTest.java')
if($LASTEXITCODE -ne 0){throw 'Music test compilation failed'}
& java -cp "$out;$cp" MusicTest
if($LASTEXITCODE -ne 0){throw 'Music tests failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'LoadLanguagePacks.java') (Join-Path $PSScriptRoot 'ProfileSpeechLanguageTest.java') (Join-Path $PSScriptRoot 'PatientDatesTest.java') (Join-Path $PSScriptRoot 'PatientEventValidationTest.java') (Join-Path $PSScriptRoot 'PatientEventReportsTest.java') (Join-Path $PSScriptRoot 'RehabilitationDatesTest.java') (Join-Path $PSScriptRoot 'TherapyCourseTest.java') (Join-Path $PSScriptRoot 'PatientOverviewTest.java') (Join-Path $PSScriptRoot 'PatientUsageTest.java') (Join-Path $PSScriptRoot 'SettingsCsvLanguageTest.java') (Join-Path $PSScriptRoot 'UpdateDiagnosticsTest.java') (Join-Path $PSScriptRoot 'UserErrorLanguageTest.java') (Join-Path $PSScriptRoot 'MonitoringLanguageTest.java') (Join-Path $PSScriptRoot 'DraftContentTest.java') (Join-Path $PSScriptRoot 'TranslationSourceTest.java') (Join-Path $PSScriptRoot 'CompositionLanguageTest.java') (Join-Path $PSScriptRoot 'SentenceBaselineTest.java') (Join-Path $PSScriptRoot 'SentenceLanguageTest.java') (Join-Path $PSScriptRoot 'AncillaryLanguageTest.java') (Join-Path $PSScriptRoot 'LegacyPageLanguageTest.java') (Join-Path $PSScriptRoot 'ContextLanguageTest.java') (Join-Path $PSScriptRoot 'SampleCatalogLanguageTest.java') (Join-Path $PSScriptRoot 'SuggestionLanguageTest.java') (Join-Path $PSScriptRoot 'stubs/android/util/Log.java')
if($LASTEXITCODE -ne 0){throw 'Test compilation failed'}
& javac -encoding UTF-8 -cp $cp -d $out (Join-Path $PSScriptRoot 'PhoneStartPolicyTest.java')
if($LASTEXITCODE -ne 0){throw 'Phone start test compilation failed'}
& java -cp "$out;$cp" PhoneStartPolicyTest
if($LASTEXITCODE -ne 0){throw 'Phone start tests failed'}
& java -cp "$out;$cp" ProfileSpeechLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Profile language tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'GameReportsTest.java')
if($LASTEXITCODE -ne 0){throw 'Game report test compilation failed'}
& java -cp "$out;$cp" GameReportsTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Game report tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'PhotoPuzzleTest.java')
if($LASTEXITCODE -ne 0){throw 'Puzzle test compilation failed'}
& java -cp "$out;$cp" PhotoPuzzleTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Puzzle tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'DrawingTest.java')
if($LASTEXITCODE -ne 0){throw 'Drawing test compilation failed'}
& java -cp "$out;$cp" DrawingTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Drawing tests failed'}
& java -cp "$out;$cp" UpdateDiagnosticsTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Update diagnostic tests failed'}

& java -cp "$out;$cp" UserErrorLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'User error language tests failed'}

& java -cp "$out;$cp" MonitoringLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Monitoring language tests failed'}

& java -cp "$out;$cp" DraftContentTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Draft content tests failed'}

& java -cp "$out;$cp" TranslationSourceTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Translation source tests failed'}

& java -cp "$out;$cp" CompositionLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Composition language tests failed'}

& java -cp "$out;$cp" SentenceBaselineTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Sentence baseline tests failed'}

& java -cp "$out;$cp" SentenceLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Sentence language tests failed'}

& java -cp "$out;$cp" AncillaryLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Ancillary language tests failed'}

& java -cp "$out;$cp" LegacyPageLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Legacy page language tests failed'}

& java -cp "$out;$cp" ContextLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Context language tests failed'}

& java -cp "$out;$cp" SampleCatalogLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Sample catalog language tests failed'}

& java -cp "$out;$cp" SuggestionLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Suggestion language tests failed'}

& java -cp "$out;$cp" PatientDatesTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Patient date tests failed'}

& java -cp "$out;$cp" SettingsCsvLanguageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'CSV language tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'SettingsSearchTest.java')
if($LASTEXITCODE -ne 0){throw 'Settings search compilation failed'}
& java -cp "$out;$cp" SettingsSearchTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Settings search tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'SettingsHelpTest.java')
if($LASTEXITCODE -ne 0){throw 'Settings help compilation failed'}
& java -cp "$out;$cp" SettingsHelpTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Settings help tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'SettingsReviewTest.java')
if($LASTEXITCODE -ne 0){throw 'Review test compilation failed'}
& java -cp "$out;$cp" SettingsReviewTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Review tests failed'}
& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'SettingsHistoryTest.java')
if($LASTEXITCODE -ne 0){throw 'Settings history compilation failed'}
& java -cp "$out;$cp" SettingsHistoryTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Settings history tests failed'}

& java -cp "$out;$cp" PatientEventValidationTest
if($LASTEXITCODE -ne 0){throw 'Patient event tests failed'}

& java -cp "$out;$cp" PatientEventReportsTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Patient event report tests failed'}

& java -cp "$out;$cp" RehabilitationDatesTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Rehabilitation date tests failed'}

& java -cp "$out;$cp" TherapyCourseTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Therapy course tests failed'}

& java -cp "$out;$cp" PatientOverviewTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Patient overview tests failed'}

& java -cp "$out;$cp" PatientUsageTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Patient usage tests failed'}

& javac -encoding UTF-8 -cp "$out;$cp" -d $out (Join-Path $PSScriptRoot 'CallSpeechSelectionTest.java') (Join-Path $PSScriptRoot 'CallSpeechDeliveryTest.java')
if($LASTEXITCODE -ne 0){throw 'Call speech test compilation failed'}
& java -cp "$out;$cp" CallSpeechSelectionTest (Join-Path $repo 'app/src/main/assets/localization')
if($LASTEXITCODE -ne 0){throw 'Call speech selection tests failed'}
& java -cp "$out;$cp" CallSpeechDeliveryTest
if($LASTEXITCODE -ne 0){throw 'Call speech delivery tests failed'}
