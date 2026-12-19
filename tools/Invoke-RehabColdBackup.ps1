<# One-time authorized USB backup, no REHAB install/clear/restore.
   Preconditions: signed candidate synthetic restore tests on two devices and emulator
   reader acceptance. The temporary reader requires the target app's signature.
   Recovery key stays DPAPI-protected in the current Windows user's private output folder.
#>
param(
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-f0-9]{64}$')][string]$ReaderHash,
    [Parameter(Mandatory=$true)][string]$Serial,
    [Parameter(Mandatory=$true)][string]$ReaderApk,
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-f0-9]{64}$')][string]$CandidateHash,
    [switch]$ResumeReader,
    [string]$Adb="$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)
$ErrorActionPreference='Stop'
if(!$IsWindows -or $PSVersionTable.PSVersion -lt [version]'7.4'){throw 'Requires Windows and PowerShell 7.4+'}
. (Join-Path $PSScriptRoot 'RehabRecoveryHandoff.ps1')
if((Get-FileHash -LiteralPath $ReaderApk -Algorithm SHA256).Hash -ne $ReaderHash){throw 'Unapproved backup reader'}
$CandidateHash=$CandidateHash.ToLowerInvariant()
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
$keyPath=Join-Path $out 'recovery-key.dpapi'
New-RehabProtectedRecoveryKey $keyPath
$commitment=Get-RehabKeyCommitment $keyPath $CandidateHash
$installed=$false
try {
    if(!$ResumeReader){
        $existing=@(& $Adb -s $Serial shell pm list packages com.novarehab.s0backup)
        if($LASTEXITCODE -or $existing.Count){throw 'Check existing temporary reader before proceeding'}
        & $Adb -s $Serial install $ReaderApk | Out-Null
        if($LASTEXITCODE -ne 0){throw 'Backup reader install failed'}
    }
    $path=@(& $Adb -s $Serial shell pm path com.novarehab.s0backup)
    if($LASTEXITCODE -or $path.Count -ne 1 -or $path[0] -cnotmatch '^package:(/data/app/[A-Za-z0-9_~./=-]+/base[.]apk)$'){throw 'No single installed reader'}
    $remoteFile=$Matches[1]
    $sum=& $Adb -s $Serial shell sha256sum $remoteFile
    if($LASTEXITCODE -or !$sum -or $sum.Split(' ')[0] -ne $ReaderHash){throw 'Reader digest mismatch'}
    $running=& $Adb -s $Serial shell dumpsys activity instrumentation
    if($LASTEXITCODE -or ($running -match 'com.novarehab.s0backup')){throw 'Reader busy or unavailable'}
    $installed=$true
    $start=[Diagnostics.ProcessStartInfo]::new($Adb)
    foreach($item in @('-s',$Serial,'shell','am','instrument','-w','-r','-e','mode','backup','-e','candidateHash',$CandidateHash,
                       '-e','keyCommitment',$commitment,'com.novarehab.s0backup/com.novarehab.s0backup.BackupReader')){
        $start.ArgumentList.Add($item)
    }
    $values=Invoke-RehabReaderExchange $start $keyPath {
        param($id,$packet)
        $send=[Diagnostics.ProcessStartInfo]::new($Adb)
        $send.CreateNoWindow=$true
        $send.UseShellExecute=$false
        foreach($item in @('-s',$Serial,'push',$packet,"/sdcard/Android/data/com.rehab2/files/backup-exports/handoff-$id/sealed.bin")){
            $send.ArgumentList.Add($item)
        }
        $worker=[Diagnostics.Process]::Start($send)
        try {
            if(!$worker.WaitForExit(30000)){ $worker.Kill();throw 'Sealed packet timeout' }
            if($worker.ExitCode -ne 0){throw 'Sealed packet transfer failed'}
        } finally { $worker.Dispose() }
    }
    if((Get-RehabKeyCommitment $keyPath $CandidateHash) -cne $commitment){throw 'Recovery key changed'}
    $archive=Join-Path $out $values.file
    & $Adb -s $Serial pull ('/sdcard/Android/data/com.rehab2/files/backup-exports/'+$values.file) $archive | Out-Null
    if($LASTEXITCODE -ne 0){throw 'Encrypted archive download failed'}
    if((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant() -ne $values.sha256){throw 'Downloaded archive hash mismatch'}
    $values.candidateHash=$CandidateHash
    $values.readerHash=$ReaderHash.ToLowerInvariant()
    $receipt=Join-Path $out 'pending.json'
    $values | ConvertTo-Json | Set-Content -LiteralPath $receipt -Encoding utf8
    [IO.File]::Move($receipt,(Join-Path $out 'result.json'))
    Write-Output "Verified encrypted backup retained in: $out"
    Write-Output "Source version code: $($values.sourceVersionCode); files: $($values.files); bytes: $($values.bytes)"
}finally {
    if($installed){
        & $Adb -s $Serial uninstall com.novarehab.s0backup | Out-Null
        if($LASTEXITCODE){Write-Warning 'Verify temporary reader cleanup after USB reconnect.'}
    }
}
