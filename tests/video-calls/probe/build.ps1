param([switch]$WithAudioSettings)
$ErrorActionPreference='Stop'
$sdk=Join-Path $env:LOCALAPPDATA 'Android/Sdk'
$bt=Join-Path $sdk 'build-tools/35.0.0'
$jar=Join-Path $sdk 'platforms/android-34/android.jar'
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot'
$variant=if($WithAudioSettings){'with-audio-settings'}else{'without-audio-settings'}
$out=Join-Path $PWD ('build/media872-probe/'+$variant)
New-Item -ItemType Directory -Force "$out/classes","$out/dex" | Out-Null
$permission=if($WithAudioSettings){'<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>'}else{''}
$manifest='<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.novarehab.media872probe" android:versionCode="1"><uses-sdk android:minSdkVersion="23" android:targetSdkVersion="34"/><uses-permission android:name="android.permission.INTERNET"/><uses-permission android:name="android.permission.CAMERA"/><uses-permission android:name="android.permission.RECORD_AUDIO"/>'+$permission+'<application android:label="NovaRehab local media probe" android:theme="@android:style/Theme.Material.Light.NoActionBar"><activity android:name=".Probe" android:exported="true"/></application></manifest>'
[IO.File]::WriteAllText("$out/AndroidManifest.xml",$manifest)
& "$env:JAVA_HOME/bin/javac.exe" -source 8 -target 8 -bootclasspath $jar -d "$out/classes" tests/video-calls/probe/Probe.java
if($LASTEXITCODE){throw 'javac failed'}
$classes=@(Get-ChildItem "$out/classes" -Recurse -Filter '*.class' | ForEach-Object FullName)
& "$bt/d8.bat" --lib $jar --output "$out/dex" @classes
if($LASTEXITCODE){throw 'd8 failed'}
& "$bt/aapt.exe" package -f -M "$out/AndroidManifest.xml" -I $jar -F "$out/unsigned.apk"
& "$env:JAVA_HOME/bin/jar.exe" uf "$out/unsigned.apk" -C "$out/dex" classes.dex
& "$bt/zipalign.exe" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
$key=Join-Path $PWD 'build/media872-probe/test.jks'
if(-not(Test-Path $key)){& "$env:JAVA_HOME/bin/keytool.exe" -genkeypair -keystore $key -storepass android -keypass android -alias test -dname CN=LocalMediaProbe -keyalg RSA -validity 2}
& "$bt/apksigner.bat" sign --ks $key --ks-pass pass:android --key-pass pass:android --out "$out/probe.apk" "$out/aligned.apk"
if($LASTEXITCODE){throw 'sign failed'}
Write-Output "$out/probe.apk"
