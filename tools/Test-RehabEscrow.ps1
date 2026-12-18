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
$classes=Join-Path $root ('build/escrow-'+[guid]::NewGuid())
New-Item -ItemType Directory -Path $classes | Out-Null
& javac -encoding UTF-8 -d $classes (Join-Path $root 'app/src/main/java/com/rehab2/data/ProtectedEnvelope.java') (Join-Path $root 'tests/beta-s0/VerifyEscrowStream.java')
if($LASTEXITCODE){throw 'Cannot compile verifier'}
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
