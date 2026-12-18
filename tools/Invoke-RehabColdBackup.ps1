<# One-time authorized USB backup, no REHAB install/clear/restore.
   Preconditions: signed candidate synthetic restore tests on two devices and emulator
   reader acceptance. The temporary reader requires the target app's signature.
   Recovery key stays DPAPI-protected in the current Windows user's private output folder.
#>
param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [Parameter(Mandatory=$true)][string]$ReaderApk,
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-f0-9]{64}$')][string]$CandidateHash,
    [switch]$ResumeReader,
    [string]$Adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)
$ErrorActionPreference='Stop'
if($Serial -notmatch '^[A-Za-z0-9_.:-]+$'){throw 'Invalid device identifier'}
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$out=Join-Path $root ('build/private-backups/'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Force $out | Out-Null
# Remove inherited broad access before writing the recovery key or encrypted archive.
$identity=[Security.Principal.WindowsIdentity]::GetCurrent().User
$acl=[Security.AccessControl.DirectorySecurity]::new()
$acl.SetAccessRuleProtection($true,$false)
$acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($identity,'FullControl','ContainerInherit,ObjectInherit','None','Allow'))
Set-Acl -LiteralPath $out -AclObject $acl
Add-Type -AssemblyName System.Security
$random=New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($random)
$secret=[Convert]::ToBase64String($random).Replace('+','-').Replace('/','_')
$plain=[Text.Encoding]::UTF8.GetBytes($secret)
$protected=[Security.Cryptography.ProtectedData]::Protect($plain,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
[IO.File]::WriteAllBytes((Join-Path $out 'recovery-key.dpapi'),$protected)
[Array]::Clear($plain,0,$plain.Length)
[Array]::Clear($random,0,$random.Length)
$installed=$false
try {
    if($ResumeReader){
        # A USB interruption can leave this exact temporary helper installed.
        # Reject any unrelated package, split APK or active reader.
        $path=@(& $Adb -s $Serial shell pm path com.novarehab.s0backup)
        if($LASTEXITCODE -or $path.Count -ne 1 -or $path[0] -notmatch '^package:(/data/app/[A-Za-z0-9_~./=-]+/base[.]apk)$'){throw 'No single installed reader'}
        $remoteFile=$Matches[1]
        $sum=& $Adb -s $Serial shell sha256sum $remoteFile
        if($LASTEXITCODE -or !$sum -or $sum.Split(' ')[0] -ne (Get-FileHash -LiteralPath $ReaderApk).Hash){throw 'Reader digest mismatch'}
        $running=& $Adb -s $Serial shell dumpsys activity instrumentation
        if($LASTEXITCODE -or ($running -match 'com.novarehab.s0backup')){throw 'Reader busy or unavailable'}
    }else{
        & $Adb -s $Serial install -r $ReaderApk | Out-Null
        if($LASTEXITCODE -ne 0){throw 'Backup reader install failed'}
    }
    $installed=$true
    # Do not echo this invocation, raw arguments or unfiltered instrumentation output.
    $raw=& $Adb -s $Serial shell am instrument -w -e mode backup -e candidateHash $CandidateHash -e backupKey $secret com.novarehab.s0backup/com.novarehab.s0backup.BackupReader 2>&1
    $exit=$LASTEXITCODE
    $values=@{}
    foreach($line in $raw){if($line -match '^INSTRUMENTATION_RESULT: (status|reason|file|sha256|files|bytes|sourceVersionCode)=(.*)$'){$values[$matches[1]]=$matches[2]}}
    $raw=$null
    if($exit -ne 0 -or $values.status -ne 'VERIFIED_ENCRYPTED_BACKUP'){
        $reason=$values.reason
        if($reason -notmatch '^[A-Za-z_]{1,130}$'){$reason='BACKUP_READER_FAILED'}
        @{status='FAILED';reason=$reason} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $out 'result.json') -Encoding utf8
        throw "Backup not confirmed: $reason"
    }
    if($values.file -notmatch '^[a-f0-9-]{36}\.rhb$' -or $values.sha256 -notmatch '^[a-f0-9]{64}$'){throw 'Invalid backup response'}
    $archive=Join-Path $out $values.file
    & $Adb -s $Serial pull ('/sdcard/Android/data/com.rehab2/files/backup-exports/'+$values.file) $archive | Out-Null
    if($LASTEXITCODE -ne 0){throw 'Encrypted archive download failed'}
    if((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne $values.sha256){throw 'Downloaded archive hash mismatch'}
    $values | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $out 'result.json') -Encoding utf8
    Write-Output "Verified encrypted backup retained in: $out"
    Write-Output "Source version code: $($values.sourceVersionCode); files: $($values.files); bytes: $($values.bytes)"
}finally {
    $secret=$null;$plain=$null;$protected=$null
    if($installed){
        & $Adb -s $Serial uninstall com.novarehab.s0backup | Out-Null
        if($LASTEXITCODE){Write-Warning 'Verify temporary reader cleanup after USB reconnect.'}
    }
}
