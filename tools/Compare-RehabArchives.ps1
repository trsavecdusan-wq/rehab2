# No files extracted. Keys stay in the local Windows account and anonymous process pipe.
param([Parameter(Mandatory=$true)][string]$FirstReceipt,[Parameter(Mandatory=$true)][string]$SecondReceipt)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
$root=Join-Path $PSScriptRoot '..'
$folders=@()
$archives=@()
foreach($receipt in $FirstReceipt,$SecondReceipt){
    $id=[guid]((Get-Content -LiteralPath $receipt -Raw).Trim())
    $folder=Join-Path $root "build/private-backups/$id"
    $info=Get-Content -LiteralPath (Join-Path $folder 'result.json') -Raw|ConvertFrom-Json
    if($info.status -ne 'VERIFIED_ENCRYPTED_BACKUP' -or $info.file -notmatch '^[a-f0-9-]{36}[.]rhb$'){throw 'Invalid receipt'}
    $file=Join-Path $folder $info.file
    if((Get-FileHash -LiteralPath $file).Hash -ne $info.sha256){throw 'Digest mismatch'}
    $archives+=$file
    $folders+=$folder
}
if($folders[0] -eq $folders[1]){throw 'Two different archives required'}
$classes=Join-Path $root ('build/compare-'+[guid]::NewGuid())
New-Item -ItemType Directory -Path $classes|Out-Null
$jar=Join-Path $root 'build/fg-test-libs/json.jar'
& javac -encoding UTF-8 -cp $jar -d $classes (Join-Path $root 'app/src/main/java/com/rehab2/data/ProtectedEnvelope.java') (Join-Path $PSScriptRoot 'CompareProfileArchives.java')
if($LASTEXITCODE){throw 'Cannot compile comparison tool'}
$start=[Diagnostics.ProcessStartInfo]::new()
$start.FileName=(Get-Command java.exe -CommandType Application|Select-Object -First 1).Source
$start.Arguments='-Xmx192m -cp "'+$classes+';'+$jar+'" com.rehab2.data.CompareProfileArchives "'+$archives[0]+'" "'+$archives[1]+'"'
$start.UseShellExecute=$false
$start.CreateNoWindow=$true
$start.RedirectStandardInput=$true
$process=[Diagnostics.Process]::Start($start)
try{
    foreach($folder in $folders){
        $cipher=[IO.File]::ReadAllBytes((Join-Path $folder 'recovery-key.dpapi'))
        $key=[Security.Cryptography.ProtectedData]::Unprotect($cipher,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
        try{
            if($key.Length -ne 64){throw 'Invalid key size'}
            $process.StandardInput.BaseStream.Write($key,0,$key.Length)
        }finally{[array]::Clear($key,0,$key.Length)}
    }
    $process.StandardInput.Close()
    if(!$process.WaitForExit(300000) -or $process.ExitCode -ne 0){throw 'Archive comparison did not complete'}
}finally{$process.StandardInput.Close();$process.Dispose()}
