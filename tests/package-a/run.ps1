param([string]$JavaHome = $env:JAVA_HOME, [string]$Node = 'node')
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (!$JavaHome) { $JavaHome = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot' }
$java = Join-Path $JavaHome 'bin/java.exe'
$out = Join-Path $root 'build/package-a-tests'
New-Item -ItemType Directory -Force $out | Out-Null
$sources = @('app/src/main/java/com/rehab2/aac/LatestSelectionRequests.java','app/src/main/java/com/rehab2/aac/TechnicalAudioEvent.java','app/src/main/java/com/rehab2/aac/AacSpeechRequestPolicy.java','app/src/main/java/com/rehab2/patient/PatientSpeechGrammar.java','app/src/main/java/com/rehab2/calls/MissedCallPolicy.java','tests/package-a/PackageARegressionTest.java','tests/status-speech/SpeechRequestPolicyTest.java','tests/personalization/PatientSpeechGrammarTest.java','tests/video-calls/MissedCallPolicyTest.java') | ForEach-Object { Join-Path $root $_ }
& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $out @sources
if ($LASTEXITCODE) { throw 'FAILED_TEST: prevajanje testov' }
foreach ($test in @('PackageARegressionTest','SpeechRequestPolicyTest','PatientSpeechGrammarTest','MissedCallPolicyTest')) {
    & $java -cp $out $test
    if ($LASTEXITCODE) { throw "FAILED_TEST: $test" }
}
Push-Location $root
try {
    & $Node --test backend/test.mjs backend/calls.test.mjs backend/call-display.test.mjs backend/call-push.test.mjs backend/call-transcript.test.mjs backend/call-media.test.mjs
    if ($LASTEXITCODE) { throw 'FAILED_TEST: backend/WebRTC policy' }
} finally { Pop-Location }
'VERIFIED: programski testi; zaznana glasnost in latence na napravah niso izmerjene.'
