#requires -Version 7.4
# Interactive owner session only. No PIN, clear key or patient data in arguments.
param(
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9]{6,32}$')][string]$Serial,
    [Parameter(Mandatory)][ValidatePattern('^[a-fA-F0-9]{64}$')][string]$ApprovedApkSha256
)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
Add-Type -AssemblyName System.Windows.Forms
. (Join-Path $PSScriptRoot 'RehabRecoveryHandoff.ps1')
$adb=Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$root='/sdcard/Android/data/com.rehab2/files'
function Read-RehabOwnerRequest {
    $devices=& (Join-Path $PSScriptRoot 'Invoke-RehabLightCheck.ps1') -Task Devices
    if(@($devices | Where-Object {$_ -cmatch "^$Serial\s+device .*model:SM_T575\b"}).Count -ne 1){throw 'Tablet unavailable'}
    if((& $adb -s $Serial shell getprop ro.serialno) -cne $Serial -or
       (& $adb -s $Serial shell getprop ro.product.model) -cne 'SM-T575'){throw 'Device changed'}
    $path=& $adb -s $Serial shell pm path com.rehab2
    if($LASTEXITCODE -or @($path).Count -ne 1 -or $path -cnotmatch '^package:(/data/app/[A-Za-z0-9_=/~+.-]+/base\.apk)$'){throw 'Unexpected package'}
    $apk=$Matches[1]
    $sum=& $adb -s $Serial shell sha256sum $apk
    if($LASTEXITCODE -or $sum -notmatch "^$ApprovedApkSha256\s"){throw 'Unapproved APK'}
    $window=& $adb -s $Serial shell dumpsys window | Select-String 'mCurrentFocus=.* com\.rehab2/'
    if($LASTEXITCODE -or !$window){throw 'REHAB is not in the foreground'}
    $request=& $adb -s $Serial exec-out head -c 768 "$root/first-owner-v1.txt"
    if($LASTEXITCODE -or @($request).Count -ne 1 -or $request.Length -gt 760){throw 'No request'}
    return $request
}
$request=Read-RehabOwnerRequest
if($request -cnotmatch '^RHO1\.([a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}\.rhb)\.([a-f0-9]{64})\.(RHB1\.[a-f0-9-]{36}\.[a-zA-Z0-9_-]{563})$'){throw 'Invalid request'}
$name=$Matches[1]
$digest=$Matches[2]
$challenge=$Matches[3]
$backups=Join-Path $PSScriptRoot '../build/private-backups'
$files=@(Get-ChildItem -LiteralPath $backups -Recurse -File -Filter $name)
if($files.Count -ne 1){throw 'Ambiguous or missing archive'}
$archive=$files[0]
$receipt=Get-Content -LiteralPath (Join-Path $archive.DirectoryName 'result.json') -Raw | ConvertFrom-Json
if($receipt.status -cne 'VERIFIED_ENCRYPTED_BACKUP' -or $receipt.file -cne $name -or
   $receipt.sha256 -ne $digest -or (Get-FileHash -LiteralPath $archive.FullName).Hash -ne $digest){
    throw 'The complete private archive differs from the verified export'
}
$bytes=[Text.Encoding]::ASCII.GetBytes($request)
$code=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes)).Substring(0,16).ToLowerInvariant()
$code=($code -replace '(.{4})(?!$)','$1 ')
$answer=[Windows.Forms.MessageBox]::Show("SM-T575   $Serial"+[Environment]::NewLine+$code+[Environment]::NewLine+
    'Ali je na tablici v oknu REHAB popolnoma enaka oznaka in želite omogočiti prvo nastavitev PIN-a?',
    'REHAB · Prvi dostop','YesNo','Question','Button2')
if($answer -ne [Windows.Forms.DialogResult]::Yes){return}
if((Read-RehabOwnerRequest) -cne $request){throw 'Request changed'}
$keyPath=Join-Path $archive.DirectoryName 'recovery-key.dpapi'
$packet=Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString()+'.sealed')
try {
    $id=New-RehabSealedPacket $keyPath $challenge $packet
    & $adb -s $Serial push $packet "$root/owner-$id.sealed" | Out-Null
    if($LASTEXITCODE){throw 'Transfer failed'}
    'Šifrirani odgovor je poslan. Počakajte na preverjanje in PIN nastavite samo na tablici.'
} finally {
    if(Test-Path -LiteralPath $packet){Remove-Item -LiteralPath $packet}
}
