param([string]$Sdk="$env:LOCALAPPDATA\Android\Sdk",[string]$JavaHome='C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$out=Join-Path $root 'build/cd-inspector'
$bt=Join-Path $Sdk 'build-tools/35.0.0'
$android=Join-Path $Sdk 'platforms/android-34/android.jar'
$env:JAVA_HOME=$JavaHome
New-Item -ItemType Directory -Force (Join-Path $out 'classes'),(Join-Path $out 'dex') | Out-Null
# Separate test-only package; cannot access REHAB's private data or replace its APK.
$manifest='<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.rehab2.cdprobe"><uses-sdk android:minSdkVersion="23" android:targetSdkVersion="30"/><queries><package android:name="com.rehab2"/></queries><application android:label="REHAB test C D"/><instrumentation android:name="com.novarehab.ui850.DumpInstrumentation" android:targetPackage="com.rehab2.cdprobe"/></manifest>'
[IO.File]::WriteAllText((Join-Path $out 'AndroidManifest.xml'),$manifest)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -source 8 -target 8 -bootclasspath $android -d (Join-Path $out 'classes') (Join-Path $root 'tests/release-850/DumpInstrumentation.java')
if($LASTEXITCODE){throw 'Inspector compilation failed'}
& (Join-Path $bt 'd8.bat') --lib $android --output (Join-Path $out 'dex') (Join-Path $out 'classes/com/novarehab/ui850/DumpInstrumentation.class')
if($LASTEXITCODE){throw 'Inspector dex failed'}
& (Join-Path $bt 'aapt.exe') package -f -M (Join-Path $out 'AndroidManifest.xml') -I $android -F (Join-Path $out 'unsigned.apk')
if($LASTEXITCODE){throw 'Inspector packaging failed'}
& (Join-Path $JavaHome 'bin/jar.exe') uf (Join-Path $out 'unsigned.apk') -C (Join-Path $out 'dex') classes.dex
if($LASTEXITCODE){throw 'Inspector jar failed'}
& (Join-Path $bt 'zipalign.exe') -f 4 (Join-Path $out 'unsigned.apk') (Join-Path $out 'aligned.apk')
if($LASTEXITCODE){throw 'Inspector alignment failed'}
$key=Join-Path $out 'test.jks'
if(!(Test-Path -LiteralPath $key)) {
    & (Join-Path $JavaHome 'bin/keytool.exe') -genkeypair -keystore $key -storepass android -keypass android -alias test -dname CN=REHAB-CD-TEST -keyalg RSA -validity 30
    if($LASTEXITCODE){throw 'Test-only certificate failed'}
}
& (Join-Path $bt 'apksigner.bat') sign --ks $key --ks-pass pass:android --key-pass pass:android --out (Join-Path $out 'inspector.apk') (Join-Path $out 'aligned.apk')
if($LASTEXITCODE){throw 'Inspector signing failed'}
Write-Output (Join-Path $out 'inspector.apk')
