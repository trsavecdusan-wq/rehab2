# Isolate only the rendering code. No archive access, window, clipboard or device.
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Windows.Forms
$src=Get-Content -LiteralPath (Join-Path $PSScriptRoot '../../tools/Show-RehabFirstOwnerKey.ps1') -Raw
$errors=$null
[void][System.Management.Automation.Language.Parser]::ParseInput($src,[ref]$null,[ref]$errors)
if($errors.Count){throw 'Syntax check failed'}
$begin=$src.IndexOf('    $box=[Windows.Forms.Form]::new()')
$end=$src.IndexOf('    $timer=[Windows.Forms.Timer]::new()')
if($begin -le 0 -or $end -le $begin){throw 'Cannot isolate dialog'}
$sample='IlO0_1-A' * 8
$key=[Text.Encoding]::ASCII.GetBytes($sample)
$ArchivePrefix='00000000'
try {
    . ([ScriptBlock]::Create($src.Substring($begin,$end-$begin)))
    if($cells.Count -ne 64 -or ($cells.Text -join '') -cne $sample){throw 'Order changed'}
    if(@($key | Where-Object {$_ -ne 0}).Count){throw 'Buffer retained'}
    foreach($cell in $cells){
        if(!$box.ClientRectangle.Contains($cell.Bounds)){throw 'Clipped cell'}
        if(($cells|Where-Object {$cell.Bounds.IntersectsWith($_.Bounds)}).Count -gt 1){throw 'Overlap'}
    }
    'PASS synthetic owner view, all 64 characters, no overlap, buffer cleared'
} finally {
    if($box){$box.Dispose()}
    if($font){$font.Dispose()}
    if($small){$small.Dispose()}
}

$ownerTool=Get-Content -LiteralPath (Join-Path $PSScriptRoot '../../tools/Confirm-RehabFirstOwner.ps1') -Raw
[void][System.Management.Automation.Language.Parser]::ParseInput($ownerTool,[ref]$null,[ref]$errors)
if($errors.Count){throw 'First owner USB syntax failed'}
if($env:GITHUB_ACTIONS -ceq 'true' -and $env:RUNNER_ENVIRONMENT -eq 'github-hosted' -and $env:RUNNER_OS -eq 'Windows'){
    & (Join-Path $PSScriptRoot 'FirstOwnerWindowsTest.ps1')
}
