param([string]$Sdk="$env:LOCALAPPDATA/Android/Sdk")
$ErrorActionPreference='Stop'
# Windows equivalent of build-inspector.sh; test signing is separate from the app.
$repo=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$out=Join-Path $repo 'build/ui850/inspector-local'
$bt=Join-Path $Sdk 'build-tools/34.0.0'
$androidJar=Join-Path $Sdk 'platforms/android-34/android.jar'
if(!(Test-Path -LiteralPath $androidJar)){throw 'Android SDK platform 34 is required'}
$classesDir=Join-Path $out ("classes-"+[guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Force $classesDir,"$out/dex","$out/assets" | Out-Null
Copy-Item -LiteralPath (Join-Path $repo 'tests/aac-recovery/legacy-route-fixture.json') -Destination "$out/assets/legacy-route-fixture.json"
Copy-Item -LiteralPath (Join-Path $repo 'tests/beta-s0/foreign-signer.apk') -Destination "$out/assets/foreign-signer.apk"
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $androidJar -d $classesDir (Join-Path $PSScriptRoot 'DumpInstrumentation.java') (Join-Path $PSScriptRoot 'DesignPreviewActivity.java') (Join-Path $repo 'tests/content/SocaAndroidTest.java') (Join-Path $repo 'tests/content/SocaPreviewActivity.java') (Join-Path $repo 'tests/content/SocaPreviewUiTest.java') (Join-Path $repo 'tests/beta-s0/LegacyImportAndroidTest.java') (Join-Path $repo 'tests/beta-s0/S0AndroidTest.java') (Join-Path $repo 'tests/beta-s0/SnapshotAndroidTest.java') (Join-Path $repo 'tests/beta-s0/PublicationAndroidTest.java') (Join-Path $repo 'tests/beta-s0/IconPathsAndroidTest.java') (Join-Path $repo 'tests/beta-s0/BackendCredentialsAndroidTest.java') (Join-Path $repo 'tests/beta-s0/VerifiedCandidate.java') (Join-Path $repo 'tests/beta-s0/OtaAndroidTest.java')
if($LASTEXITCODE){throw 'Inspector javac failed'}
& jar cf "$out/classes.jar" -C $classesDir .
if($LASTEXITCODE){throw 'Inspector class packaging failed'}
& "$bt/d8.bat" --lib $androidJar --output "$out/dex" "$out/classes.jar"
if($LASTEXITCODE){throw 'Inspector d8 failed'}
& "$bt/aapt.exe" package -f -M (Join-Path $PSScriptRoot 'AndroidManifest.xml') -A "$out/assets" -I $androidJar -F "$out/unsigned.apk"
if($LASTEXITCODE){throw 'Inspector aapt failed'}
& jar uf "$out/unsigned.apk" -C "$out/dex" classes.dex
if($LASTEXITCODE){throw 'Inspector jar failed'}
& "$bt/zipalign.exe" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
if($LASTEXITCODE){throw 'Inspector zipalign failed'}
if(!(Test-Path "$out/test.jks")){
    & keytool -genkeypair -keystore "$out/test.jks" -storepass android -keypass android -alias test -dname CN=IsolatedRegression -keyalg RSA -validity 3650
    if($LASTEXITCODE){throw 'Inspector test key failed'}
}
& "$bt/apksigner.bat" sign --ks "$out/test.jks" --ks-pass pass:android --key-pass pass:android --out "$out/inspector.apk" "$out/aligned.apk"
if($LASTEXITCODE){throw 'Inspector signing failed'}
Write-Output "$out/inspector.apk"
