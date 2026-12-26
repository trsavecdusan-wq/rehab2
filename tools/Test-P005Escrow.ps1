# Read only. Verifies the actual archive against its Windows DPAPI key, without extraction.
param([Parameter(Mandatory=$true)][guid]$BackupId)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
$root=Join-Path $PSScriptRoot '..'
$folder=Join-Path $root "build/private-backups/$BackupId"
$info=Get-Content -LiteralPath (Join-Path $folder 'result.json') -Raw | ConvertFrom-Json
if($info.status -ne 'VERIFIED_ENCRYPTED_BACKUP' -or $info.file -notmatch '^[a-f0-9-]{36}[.]rhb$'){throw 'Invalid receipt'}
$archive=Join-Path $folder $info.file
if((Get-FileHash -LiteralPath $archive).Hash -ne $info.sha256){throw 'Digest mismatch'}
if($env:JAVA_TOOL_OPTIONS -or $env:_JAVA_OPTIONS -or $env:JDK_JAVA_OPTIONS){throw 'Custom JVM options'}
$cache=Join-Path $HOME '.codex/worktrees/novarehab-820/rehab2-118/build'
$classes=(Get-ChildItem "$cache/escrow-*/VerifyEscrowStream.class" | Sort-Object LastWriteTime | Select-Object -First 1).DirectoryName
$expected=@('0C7D36C86432404C867E1D881F994879E8B96DA58028DC5DA66AA7D18CDFFF51','5B67C15FC3D1662D879EE0EEA8EA08A49C812B0839A664B8B312B91AE36EC275','6789AD80C6DF746F44A77B5318902A5ED96A69BCDDBA60A67B2C430295A61235')
if(!$classes){throw 'Missing precompiled verifier'}
$files=@('VerifyEscrowStream.class','com/rehab2/data/ProtectedEnvelope.class','com/rehab2/data/ProtectedEnvelope$1.class')
$hashes=foreach($item in $files){(Get-FileHash -LiteralPath (Join-Path $classes $item)).Hash}
if(Compare-Object $expected $hashes){throw 'Verifier mismatch'}
if(@(Get-ChildItem -LiteralPath $classes -File -Recurse -Filter *.class).Count -ne 3){throw 'Unexpected classes'}
$start=[Diagnostics.ProcessStartInfo]::new()
$start.FileName=(Get-Command java.exe -CommandType Application | Select-Object -First 1).Source
$start.Arguments='-Xmx64m -cp "'+$classes+'" VerifyEscrowStream "'+$archive+'"'
$start.UseShellExecute=$false
$start.CreateNoWindow=$true
$start.RedirectStandardInput=$true
$process=[Diagnostics.Process]::Start($start)
try {
    $cipher=[IO.File]::ReadAllBytes((Join-Path $folder 'recovery-key.dpapi'))
    $key=[Security.Cryptography.ProtectedData]::Unprotect($cipher,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
    try{
        if($key.Length -ne 64){throw 'Wrong key size'}
        $process.StandardInput.BaseStream.Write($key,0,$key.Length)
    }finally{[array]::Clear($key,0,$key.Length)}
    $process.StandardInput.Close()
    if(!$process.WaitForExit(300000) -or $process.ExitCode -ne 0){throw 'Backup authentication failed or timed out'}
    Write-Output "VERIFIED complete authenticated stream. Source $($info.sourceVersionCode), files $($info.files)"
} finally {
    $process.StandardInput.Close()
    $process.Dispose()
}
