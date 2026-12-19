# Windows hosted runner, synthetic material only. Never invoke a device executable.
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
. ./tools/RehabRecoveryHandoff.ps1
$errors=$null
$source=Get-Content -Raw -LiteralPath 'tools/Invoke-RehabColdBackup.ps1'
$null=[Management.Automation.Language.Parser]::ParseInput($source,[ref]$null,[ref]$errors)
if($errors.Count -or $source -match 'backupKey|\$secret' -or $source -notmatch 'Invoke-RehabReaderExchange' -or $source -notmatch 'keyCommitment'){throw 'Invalid production wrapper'}
$folder=[IO.Directory]::CreateTempSubdirectory('synthetic-hand-off-').FullName
$dataRoot='app/src/main/java/com/rehab2/data'
& javac -encoding UTF-8 -d $folder "$PSScriptRoot/RecoveryHandoff.java" "$PSScriptRoot/HandoffFixture.java" "$dataRoot/PatientArchive.java" "$dataRoot/ProtectedEnvelope.java" "$dataRoot/PlatformAtomicFiles.java"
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
    if($case -notin @('duplicate','transfer-error','hang') -and @(Get-ChildItem -LiteralPath $root -Filter 'handoff-*').Count){throw "Reader did not clean up $case"}
    Write-Output "PASS handoff $case"
}

# A separate JVM authenticates the real multi-record test archive after DPAPI readback.
$root=Join-Path $folder 'ok'
foreach($which in @('wrong','valid','modified')){
    $archive=Join-Path $root 'device.rhb'
    $dest=Join-Path $root 'restore'
    if($which -eq 'modified'){
        [IO.Directory]::Move($dest,(Join-Path $root 'intact'))
        $bytes=[IO.File]::ReadAllBytes($archive)
        $bytes[100]=$bytes[100] -bxor 8
        [IO.File]::WriteAllBytes($archive,$bytes)
    }
    $start=[Diagnostics.ProcessStartInfo]::new((Get-Command java.exe -CommandType Application | Select-Object -First 1).Source)
    $start.UseShellExecute=$false
    $start.RedirectStandardInput=$true
    $start.RedirectStandardError=$true
    foreach($arg in @('-cp',$folder,'com.novarehab.s0backup.HandoffFixture',$root,$candidate,$binding,'restore')){ $start.ArgumentList.Add($arg) }
    $proc=[Diagnostics.Process]::Start($start)
    try{
        $discard=$proc.StandardError.BaseStream.CopyToAsync([IO.Stream]::Null)
        $selected=if($which -eq 'wrong'){$other}else{$key}
        $block=Read-RehabProtectedRecoveryKey $selected
        try{$proc.StandardInput.BaseStream.Write($block,0,64)}finally{[array]::Clear($block,0,64)}
        $proc.StandardInput.Close()
        if(!$proc.WaitForExit(30000)){throw 'Restore timeout'}
        if(($proc.ExitCode -eq 0) -ne ($which -eq 'valid')){throw "Restore outcome mismatch $which"}
        if((Test-Path -LiteralPath $dest) -ne ($which -eq 'valid')){throw 'Wrong staging state'}
        Write-Output "PASS archive after DPAPI $which"
    }finally{
        if(!$proc.HasExited){$proc.Kill()}
        $proc.Dispose()
    }
}
