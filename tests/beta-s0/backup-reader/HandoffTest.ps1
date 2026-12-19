# Windows hosted runner, synthetic material only. Never invoke a device executable.
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
. ./tools/RehabRecoveryHandoff.ps1
$errors=$null
$source=Get-Content -Raw -LiteralPath 'tools/Invoke-RehabColdBackup.ps1'
$null=[Management.Automation.Language.Parser]::ParseInput($source,[ref]$null,[ref]$errors)
if($errors.Count -or $source -match 'backupKey|\$secret' -or $source -notmatch 'Invoke-RehabReaderExchange' -or $source -notmatch 'keyCommitment'){throw 'Invalid production wrapper'}
$folder=[IO.Directory]::CreateTempSubdirectory('synthetic-hand-off-').FullName
& javac -encoding UTF-8 -d $folder "$PSScriptRoot/RecoveryHandoff.java" "$PSScriptRoot/HandoffFixture.java"
if($LASTEXITCODE){throw 'Compile bridge failed'}
$key=Join-Path $folder 'test.dpapi'
$other=Join-Path $folder 'different.dpapi'
New-RehabProtectedRecoveryKey $key
New-RehabProtectedRecoveryKey $other
$candidate='b'*64
$binding=Get-RehabKeyCommitment $key $candidate
if($binding -eq (Get-RehabKeyCommitment $other $candidate)){throw 'Key reuse'}
if($binding -eq (Get-RehabKeyCommitment $key ('d'*64))){throw 'Missing candidate binding'}
$fixture=Join-Path $folder 'saved.sealed'
foreach($case in @('ok','replay','wrong','modified','truncated','different-build','disconnect','forged','tampered-result','duplicate','hang','transfer-error','missing-end','extra','ok-again')){
    $root=Join-Path $folder $case
    $null=New-Item -ItemType Directory -Path $root
    $start=[Diagnostics.ProcessStartInfo]::new((Get-Command java.exe -CommandType Application | Select-Object -First 1).Source)
    $hash=if($case -eq 'different-build'){'c'*64}else{$candidate}
    foreach($arg in @('-cp',$folder,'com.novarehab.s0backup.HandoffFixture',$root,$hash,$binding,$case)){ $start.ArgumentList.Add($arg) }
    $selected=if($case -eq 'wrong'){$other}else{$key}
    $seconds=if($case -eq 'hang'){1}else{25}
    $accepted=$false
    try {
        $v=Invoke-RehabReaderExchange $start $selected {
            param($id,$packet)
            if($case -eq 'transfer-error'){ throw 'Transport interrupted' }
            $data=[IO.File]::ReadAllBytes($packet)
            if($case -eq 'ok'){[IO.File]::WriteAllBytes($fixture,$data)}
            if($case -eq 'replay'){$data=[IO.File]::ReadAllBytes($fixture)}
            if($case -eq 'modified'){$data[50]=$data[50] -bxor 8}
            if($case -eq 'truncated'){$data=[byte[]]$data[0..17]}
            [IO.File]::WriteAllBytes((Join-Path $root "handoff-$id/sealed.bin"),$data)
        } $seconds
        $accepted=$v.status -eq 'VERIFIED_ENCRYPTED_BACKUP'
    } catch {
        if($case -like 'ok*'){throw}
    }
    if($accepted -ne ($case -like 'ok*')){throw "Incorrect result for $case"}
    if(@(Get-ChildItem -LiteralPath $folder -Filter '*.sealed' | Where-Object Name -ne 'saved.sealed').Count){throw 'Local packet retained'}
    if($case -notin @('duplicate','transfer-error','hang') -and @(Get-ChildItem -LiteralPath $root).Count){throw "Reader did not clean up $case"}
    Write-Output "PASS handoff $case"
}
