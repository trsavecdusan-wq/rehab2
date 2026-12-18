# Run only in the owner's interactive Windows desktop. Never pipe keys to text or clipboard.
param([Parameter(Mandatory=$true)][ValidatePattern('^[0-9a-f]{8}$')][string]$ArchivePrefix)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Security
Add-Type -AssemblyName System.Windows.Forms
$root=Join-Path $PSScriptRoot '../build/private-backups'
$files=@(Get-ChildItem -LiteralPath $root -Filter "$ArchivePrefix-*.rhb" -File -Recurse)
if($files.Count -ne 1){throw 'Expected exactly one private backup for the displayed prefix.'}
$file=$files[0]
$info=Get-Content -LiteralPath (Join-Path $file.DirectoryName 'result.json') -Raw | ConvertFrom-Json
if($info.status -ne 'VERIFIED_ENCRYPTED_BACKUP' -or $info.file -ne $file.Name -or
   (Get-FileHash -LiteralPath $file.FullName).Hash -ne $info.sha256){throw 'Archive not verified.'}
$bytes=[IO.File]::ReadAllBytes((Join-Path $file.DirectoryName 'recovery-key.dpapi'))
$key=[Security.Cryptography.ProtectedData]::Unprotect($bytes,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
try {
    if($key.Length -ne 64){throw 'Invalid key.'}
    $box=[Windows.Forms.Form]::new()
    $box.Text='REHAB · '+$ArchivePrefix
    $box.Width=580
    $box.Height=235
    $box.StartPosition='CenterScreen'
    $label=[Windows.Forms.Label]::new()
    $label.Text="Samo za prvi vnos na tej tablici. Ključa ne delite ali fotografirajte.`nVnesite brez presledkov. Okno se zapre čez 3 minute."
    $label.SetBounds(18,15,530,48)
    $box.Controls.Add($label)
    $value=[Windows.Forms.Label]::new()
    $value.Font=[Drawing.Font]::new('Consolas',17)
    $value.SetBounds(18,72,540,95)
    $value.Text=(0..7 | ForEach-Object {[Text.Encoding]::ASCII.GetString($key,8*$_,8)}) -join ' '
    $box.Controls.Add($value)
    $timer=[Windows.Forms.Timer]::new()
    $timer.Interval=180000
    $timer.add_Tick({$box.Close()})
    $timer.Start()
    [void]$box.ShowDialog()
} finally {
    [Array]::Clear($key,0,$key.Length)
    if($timer){$timer.Dispose()}
    if($value){$value.Text=''}
    if($box){$box.Dispose()}
}
