param([string]$JavaHome=$env:JAVA_HOME,[string]$Node='node')
$ErrorActionPreference='Stop'
if(!$JavaHome){$JavaHome='C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot'}
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
& (Join-Path $root 'tests/package-a/run.ps1') -JavaHome $JavaHome -Node $Node
$java=Join-Path $JavaHome 'bin/java.exe'
$out=Join-Path $root 'build/package-b-tests'
New-Item -ItemType Directory -Force $out | Out-Null
& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $out (Join-Path $root 'app/src/main/java/com/rehab2/calls/SpeechStartGate.java') (Join-Path $PSScriptRoot 'SpeechStartGateTest.java')
if($LASTEXITCODE){throw 'FAILED_TEST: prevajanje zvočne zapore'}
& $java -cp $out SpeechStartGateTest
if($LASTEXITCODE){throw 'FAILED_TEST: potrjevanje zvočne zapore'}
& $Node --test backend/test.mjs backend/*.test.mjs
if($LASTEXITCODE){throw 'FAILED_TEST: celotni backend paketa B'}
