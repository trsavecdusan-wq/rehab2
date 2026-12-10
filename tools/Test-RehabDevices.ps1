<# Local, non-destructive test runner. Output is PRIVATE, under ignored build/.
   No AI service calls. Device interaction is opt-in. Never clear data/uninstall/downgrade.
   Two-device media/network tests still require a human to confirm audio/video.
#>
param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$TabletSerial, [string]$PhoneSerial, [string]$Apk,
    [string]$BuildTools = "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0",
    [switch]$Launch, [switch]$OfflineRapidTaps
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$out = Join-Path $root ('build/device-tests/' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Force $out | Out-Null
$report = [Collections.Generic.List[string]]::new()
$report.Add('# REHAB – lokalni preizkus naprav')
$report.Add('Zasebno poročilo. Ne pošiljajte celotne mape na GitHub. Brez meritev ni potrditve zvoka/slike.')
function Run-Adb([string]$Serial, [string[]]$Arguments) {
    $result = & $Adb -s $Serial @Arguments 2>&1
    if ($LASTEXITCODE) { throw "ADB ukaz ni uspel za izbrano napravo: $($Arguments[0])" }
    return ($result -join "`n")
}
function Ui([string]$serial) {
    $remote='/sdcard/Download/rehab-test-ui.xml'
    Run-Adb $serial @('shell','uiautomator','dump',$remote) | Out-Null
    [xml](Run-Adb $serial @('shell','cat',$remote))
}
try {
    $devices = @(& $Adb devices -l | Where-Object { $_ -match '^\S+\s+device\s' })
    $report.Add("Zaznanih dovoljenih naprav: $($devices.Count)")
    foreach ($line in $devices) { $report.Add($line) }
    if (!$devices.Count) { $report.Add('WAITING_FOR_DEVICE: priklopite odklenjeni napravi in potrdite razhroščevanje USB.'); return }
    if (!$TabletSerial -and !$PhoneSerial) {
        $tablets=@(); $phones=@()
        foreach ($line in $devices) {
            $id=($line -split '\s+')[0]
            $kind=Run-Adb $id @('shell','getprop','ro.build.characteristics')
            if ($kind -match 'tablet') { $tablets+= $id }
            elseif ($kind -match 'phone|default|nosdcard') { $phones+= $id }
        }
        if ($tablets.Count -eq 1 -and $phones.Count -eq 1) { $TabletSerial=$tablets[0]; $PhoneSerial=$phones[0] }
        else { $report.Add('WAITING_FOR_DEVICE: vlog ni mogoče enolično določiti; podajte TabletSerial in PhoneSerial iz zgornjega seznama.'); return }
    }
    if ($TabletSerial -and $TabletSerial -eq $PhoneSerial) { throw 'Telefon in tablica morata imeti različna identifikatorja.' }
    foreach ($serial in @($TabletSerial,$PhoneSerial) | Where-Object { $_ }) {
        if (!($devices | Where-Object { ($_ -split '\s+')[0] -eq $serial })) { throw 'Izbrana naprava ni dovoljena/dosegljiva.' }
        $role=if($serial -eq $TabletSerial){'Tablica'}else{'Telefon'}
        $package=Run-Adb $serial @('shell','dumpsys','package','com.rehab2')
        $report.Add("## $role")
        $report.Add((Run-Adb $serial @('shell','getprop','ro.product.model')))
        $report.Add(($package -split "`n" | Where-Object { $_ -match 'versionCode=|versionName=|android.permission.(CAMERA|RECORD_AUDIO|POST_NOTIFICATIONS|MODIFY_AUDIO_SETTINGS):' }) -join "`n")
        if ($Apk) {
            $candidate=(Resolve-Path -LiteralPath $Apk).Path
            $aapt=Join-Path $BuildTools 'aapt.exe'; $signer=Join-Path $BuildTools 'apksigner.bat'
            $info=& $aapt dump badging $candidate
            if ($LASTEXITCODE -or !($info -match "package: name='com.rehab2'")) { throw 'APK nima pričakovanega paketa.' }
            $newCert=& $signer verify --print-certs $candidate
            if ($LASTEXITCODE) { throw 'Podpis novega APK ni veljaven.' }
            $installed=Run-Adb $serial @('shell','pm','path','com.rehab2')
            $base=@($installed -split "`n" | Where-Object { $_ -match 'base.apk' })[0] -replace '^package:',''
            if (!$base) { throw 'Za varno nadgradnjo potrebujem obstoječi APK; svežo namestitev izvedite posebej.' }
            $old=Join-Path $out "$role-installed.apk"
            Run-Adb $serial @('pull',$base.Trim(),$old) | Out-Null
            $oldCert=& $signer verify --print-certs $old
            if ($LASTEXITCODE -or (($newCert | Select-String 'certificate SHA-256 digest:') -join '') -ne (($oldCert | Select-String 'certificate SHA-256 digest:') -join '')) { throw 'Podpisa se razlikujeta. Namestitev zavrnjena.' }
            $install=Run-Adb $serial @('install','-r',$candidate)
            if ($install -notmatch 'Success') { throw 'Namestitev ni potrjena.' }
            $report.Add('VERIFIED: nadgradnja z istim podpisom; podatki niso brisani. Vsebino preverite ločeno.')
        }
        if ($Launch) {
            Run-Adb $serial @('shell','am','start','-n','com.rehab2/.MainActivity') | Out-Null
            $foreground=Run-Adb $serial @('shell','dumpsys','activity','activities')
            $report.Add(($foreground -split "`n" | Where-Object { $_ -match 'mResumedActivity.*com.rehab2' }) -join "`n")
            if ($foreground -notmatch 'mResumedActivity.*com.rehab2') { $report.Add('FAILED_TEST: aplikacija ni potrjena v ospredju (preverite zaklep).') }
        }
        if ($OfflineRapidTaps -and $serial -eq $TabletSerial) {
            $net=Run-Adb $serial @('shell','dumpsys','connectivity')
            if ($net -notmatch 'Active default network: (none|null)' ) { throw 'Hitri dotiki zahtevajo napravo brez aktivnega omrežja, da test ne sproži plačljivega AI.' }
            $ui=Ui $serial
            foreach ($label in @('DA','HVALA','NE RAZUMEM')) {
                $node=$ui.SelectSingleNode("//node[@text='$label']")
                if (!$node -or $node.bounds -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw 'Pričakovane glavne mreže ni; brez slepih dotikov.' }
                $x=[int]( ([int]$Matches[1]+[int]$Matches[3])/2 ); $y=[int]( ([int]$Matches[2]+[int]$Matches[4])/2 )
                Run-Adb $serial @('shell','input','tap',"$x","$y") | Out-Null
            }
            $report.Add('Izvedeni zaporedni dotiki. WAITING_FOR_DEVICE: poslušanje in časovne meritve mora potrditi preizkuševalec.')
        }
        # Only known technical lines; never save unrestricted logcat/conversation content.
        $pidText=(& $Adb -s $serial shell pidof com.rehab2 2>$null) -join ''
        if ($pidText.Trim() -match '^\d+$') {
            $log=Run-Adb $serial @('logcat','-d',"--pid=$($pidText.Trim())",'-t','300')
            $log -split "`n" | Where-Object { $_ -match '(SPEECH_TIMING|SPEECH_STARTED|SPEECH_COMPLETED|FATAL EXCEPTION)' -and $_ -notmatch "text=|label=|itemId=|token|Bearer" } | Set-Content (Join-Path $out "$role-technical.log")
        }
    }
    $report.Add('Klicni načrt: oba Wi-Fi; Wi-Fi/mobilni; mobilni/Wi-Fi; oba mobilni; obe smeri; zavrnitev; prekinitev; ponovni klic; izguba omrežja; ozadje; prepis vklop/izklop; AAC brez odmeva.')
    $report.Add('WAITING_FOR_DEVICE: rezultate medijskih testov vpišite po dejanskem preizkusu. DIAGNOSTIKA KLICEV → IZVOZI na obeh napravah; izvoz kopirajte v to zasebno mapo.')
} catch { $report.Add('FAILED_TEST: ' + $_.Exception.Message); throw }
finally { $report | Set-Content -Encoding utf8 (Join-Path $out 'POROCILO.md'); Write-Output "Poročilo: $out\POROCILO.md" }
