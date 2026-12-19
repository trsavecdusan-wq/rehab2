# Only an explicitly selected disposable emulator may run this overlay.
param([ValidatePattern('^emulator-[0-9]+$')][string]$Serial="emulator-5580")
$ErrorActionPreference="Stop"
$root=Resolve-Path "$PSScriptRoot\..\.."
$sdk="$env:LOCALAPPDATA\Android\Sdk"
$adb="$sdk\platform-tools\adb.exe"
$apk=Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
$tool="$sdk\build-tools\35.0.0\aapt.exe"
$pkg='com.rehab2.profilecheck'
$devices=& $adb devices -l
if(!($devices|Select-String "^$Serial\s+device\s")){throw "Test emulator not connected"}
if((& $adb -s $Serial shell getprop ro.kernel.qemu) -ne "1"){throw "Not an emulator"}
if((& $adb -s $Serial shell getprop sys.boot_completed) -ne "1"){throw "Emulator still starting"}
$manifest=& $tool dump badging $apk
if($LASTEXITCODE -or !($manifest -match "^package: name='com\.rehab2\.profilecheck' ") -or
    ($manifest -match "name='android.permission.INTERNET'")) {throw "Refusing unexpected application or internet access"}
& $adb -s $Serial install -r $apk
if($LASTEXITCODE){throw "Lab installation failed"}
foreach($stage in 1,2){
    & $adb -s $Serial shell am force-stop $pkg
    if($LASTEXITCODE){throw "Did not stop test application"}
    $before=@(& $adb -s $Serial logcat -d -v epoch -s 'RehabProfileCheck:I' |Where-Object {$_ -match 'RehabProfileCheck.*(PASS|FAIL)'})
    $result=& $adb -s $Serial shell am start -W -n "$pkg/com.rehab2.ProfileCheckActivity" --ei phase $stage
    if($LASTEXITCODE -or !($result -match 'Status: ok')){throw 'Test launch failed'}
    $deadline=(Get-Date).AddSeconds(75)
    do{
        Start-Sleep -Milliseconds 700
        $events=@(& $adb -s $Serial logcat -d -v epoch -s 'RehabProfileCheck:I' | Where-Object {$_ -match "RehabProfileCheck.*(PASS|FAIL) phase $stage" -and $_ -notin $before})
    }while(!$events -and (Get-Date) -lt $deadline)
    if($events.Count -ne 1 -or $events[0] -notmatch "PASS phase $stage"){
        $events|Select-Object -Last 2
        throw "Profile lab phase $stage failed"
    }
    "Profile lab PASS phase $stage"
}
