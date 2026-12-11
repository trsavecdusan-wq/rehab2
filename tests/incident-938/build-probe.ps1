param([string]$Sdk = "$env:LOCALAPPDATA/Android/Sdk")
$ErrorActionPreference='Stop'
$out=Join-Path (Get-Location) 'build/incident-938-probe'
$bt=Join-Path $Sdk 'build-tools/34.0.0'
$jar=Join-Path $Sdk 'platforms/android-34/android.jar'
New-Item -ItemType Directory -Force "$out/classes","$out/dex" | Out-Null
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $jar -d "$out/classes" tests/incident-938/IncidentInstrumentation.java
if($LASTEXITCODE){throw 'javac failed'}
$classes=Get-ChildItem "$out/classes" -Recurse -Filter *.class | ForEach-Object FullName
& "$bt/d8.bat" --lib $jar --output "$out/dex" $classes
if($LASTEXITCODE){throw 'd8 failed'}
& "$bt/aapt.exe" package -f -M tests/incident-938/AndroidManifest.xml -I $jar -F "$out/unsigned.apk"
if($LASTEXITCODE){throw 'aapt failed'}
& jar uf "$out/unsigned.apk" -C "$out/dex" classes.dex
if($LASTEXITCODE){throw 'jar failed'}
& "$bt/zipalign.exe" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
if($LASTEXITCODE){throw 'zipalign failed'}
if(!(Test-Path "$out/test.jks")) { & keytool -genkeypair -keystore "$out/test.jks" -storepass android -keypass android -alias test -dname CN=IsolatedRegression -keyalg RSA -validity 3650; if($LASTEXITCODE){throw 'test key failed'} }
& "$bt/apksigner.bat" sign --ks "$out/test.jks" --ks-pass pass:android --key-pass pass:android --out "$out/probe.apk" "$out/aligned.apk"
if($LASTEXITCODE){throw 'test signing failed'}
