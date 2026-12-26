# Windows hosted runner only. Synthetic password and archive. No Android device.
if($env:GITHUB_ACTIONS -cne 'true' -or $env:RUNNER_ENVIRONMENT -ne 'github-hosted' -or
   $env:RUNNER_OS -ne 'Windows'){throw 'Hosted Windows runner required'}
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
. ./tools/RehabRecoveryHandoff.ps1
$dir=[IO.Directory]::CreateTempSubdirectory('test-owner-').FullName
$src='app/src/main/java/com/rehab2'
& javac -encoding UTF-8 -d $dir "$src/security/FirstOwnerTransfer.java" "$src/security/FirstOwnerArchive.java" "$src/data/ProtectedEnvelope.java" "$PSScriptRoot/FirstOwnerWindowsFixture.java"
if($LASTEXITCODE){throw 'Compile failed'}
$path=Join-Path $dir 'synthetic.dpapi'
$raw=[Text.Encoding]::ASCII.GetBytes(('Az09_a-B'*8))
try {
    [IO.File]::WriteAllBytes($path,[Security.Cryptography.ProtectedData]::Protect($raw,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser))
} finally { [Array]::Clear($raw,0,$raw.Length) }
$start=[Diagnostics.ProcessStartInfo]::new((Get-Command java.exe -CommandType Application | Select-Object -First 1).Source)
foreach($arg in @('-cp',$dir,'FirstOwnerWindowsFixture',$dir)){$start.ArgumentList.Add($arg)}
$start.UseShellExecute=$false
$start.RedirectStandardOutput=$true
$p=[Diagnostics.Process]::Start($start)
try {
    $expected=$p.StandardOutput.ReadLine()
    $request=[IO.File]::ReadAllText((Join-Path $dir 'first-owner-v1.txt'))
    $actual=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::ASCII.GetBytes($request))).Substring(0,16).ToLowerInvariant()
    if($actual -cne $expected){throw 'Display comparison mismatch'}
    $challenge=$request.Substring($request.IndexOf('RHB1.'))
    $id=$challenge.Split('.')[1]
    # Publish only after the exclusive writer is closed.
    $pending=Join-Path $dir 'pending.bin'
    $null=New-RehabSealedPacket $path $challenge $pending
    [IO.File]::Move($pending,(Join-Path $dir "owner-$id.sealed"))
    if(!$p.WaitForExit(55000) -or $p.ExitCode){throw 'Interop failed'}
    'PASS first owner Windows DPAPI to Java private archive'
} finally {$p.Dispose()}
