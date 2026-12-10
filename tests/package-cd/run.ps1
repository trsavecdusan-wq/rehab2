param([string]$JavaHome='C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$out=Join-Path $root 'build/package-cd-tests'
New-Item -ItemType Directory -Force $out | Out-Null
$java=Join-Path $JavaHome 'bin/java.exe'
$sources=@('app/src/main/java/com/rehab2/camera/CameraArbiter.java','app/src/main/java/com/rehab2/camera/MirrorPolicy.java','tests/package-cd/CameraPolicyTest.java') | ForEach-Object {Join-Path $root $_}
& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $out @sources
if($LASTEXITCODE){throw 'FAILED_TEST: prevajanje politike kamere'}
& $java -cp $out CameraPolicyTest
if($LASTEXITCODE){throw 'FAILED_TEST: lastništvo kamere in časovniki'}

& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $out (Join-Path $root 'app/src/main/java/com/rehab2/data/ProtectedEnvelope.java') (Join-Path $PSScriptRoot 'ProtectedEnvelopeTest.java')
if($LASTEXITCODE){throw 'FAILED_TEST: prevajanje šifriranja'}
& $java -cp $out ProtectedEnvelopeTest
if($LASTEXITCODE){throw 'FAILED_TEST: šifriranje in obnova'}
& node --test backend/patient-devices.test.mjs
if($LASTEXITCODE){throw 'FAILED_TEST: več naprav in vloge'}

& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $out (Join-Path $root 'app/src/main/java/com/rehab2/content/ContentPackageStage.java') (Join-Path $root 'app/src/main/java/com/rehab2/rehabilitation/ActivitySession.java') (Join-Path $PSScriptRoot 'ContentActivityTest.java')
if($LASTEXITCODE){throw 'FAILED_TEST: prevajanje vsebinskih paketov'}
& $java -cp $out ContentActivityTest
if($LASTEXITCODE){throw 'FAILED_TEST: vsebina in prostovoljna aktivnost'}
