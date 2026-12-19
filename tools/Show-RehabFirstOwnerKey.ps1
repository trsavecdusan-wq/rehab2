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
    $box.ClientSize=[Drawing.Size]::new(572,496)
    $box.FormBorderStyle='FixedDialog'
    $box.MaximizeBox=$false
    $box.StartPosition='CenterScreen'
    $box.BackColor=[Drawing.Color]::White
    $box.AutoScaleMode='None'
    $box.KeyPreview=$true
    $box.Add_KeyDown({if($_.KeyCode -eq 'Escape'){$box.Close()}})
    $label=[Windows.Forms.Label]::new()
    $label.Text="Samo za lastnika. Ključa ne delite ali fotografirajte." + [Environment]::NewLine + "Vnesite samo znake v poljih, po vrsticah od zgoraj navzdol." + [Environment]::NewLine + "Brez presledkov in številk vrstic. Esc zapre okno."
    $label.Font=[Drawing.Font]::new('Segoe UI',15,[Drawing.FontStyle]::Regular,[Drawing.GraphicsUnit]::Pixel)
    $label.SetBounds(18,10,540,70)
    $box.Controls.Add($label)
    $font=[Drawing.Font]::new('Consolas',25,[Drawing.FontStyle]::Bold,[Drawing.GraphicsUnit]::Pixel)
    $small=[Drawing.Font]::new('Segoe UI',13,[Drawing.FontStyle]::Regular,[Drawing.GraphicsUnit]::Pixel)
    $cells=[Collections.Generic.List[Windows.Forms.Label]]::new()
    for($row=0;$row -lt 8;$row++){
        $line=[Windows.Forms.Label]::new()
        $line.Font=$small
        $line.ForeColor=[Drawing.Color]::DimGray
        $line.TextAlign='MiddleCenter'
        $line.SetBounds(4,(80+46*$row),54,42)
        $line.Text=('{0}/8' -f ($row+1))
        $box.Controls.Add($line)
        for($col=0;$col -lt 8;$col++){
            $b=$key[$row*8+$col]
            if($b -ge 65 -and $b -le 90){$color='#17489F';$type='velika'}
            elseif($b -ge 97 -and $b -le 122){$color='#202B36';$type='mala'}
            elseif($b -ge 48 -and $b -le 57){$color='#8A3900';$type='številka'}
            elseif($b -eq 45){$color='#4D268F';$type='vezaj'}
            elseif($b -eq 95){$color='#4D268F';$type='podčrtaj'}
            else{throw 'Invalid key format.'}
            $cell=[Windows.Forms.Label]::new()
            $cell.SetBounds((60+62*$col),(80+46*$row),59,27)
            $cell.Font=$font
            $cell.TextAlign='MiddleCenter'
            $cell.ForeColor=[Drawing.ColorTranslator]::FromHtml($color)
            $cell.BackColor=[Drawing.Color]::AliceBlue
            $cell.Text=[string][char]$b
            $box.Controls.Add($cell)
            $cells.Add($cell)
            $hint=[Windows.Forms.Label]::new()
            $hint.SetBounds((60+62*$col),(107+46*$row),59,17)
            $hint.TextAlign='MiddleCenter'
            $hint.Font=$small
            $hint.ForeColor=$cell.ForeColor
            $hint.Text=$type
            $box.Controls.Add($hint)
        }
    }
    $footer=[Windows.Forms.Label]::new()
    $footer.SetBounds(18,452,530,32)
    $footer.Font=$label.Font
    $footer.Text='Skupaj 64 znakov. Okno se samodejno zapre čez 3 minute.'
    $box.Controls.Add($footer)
    [array]::Clear($key,0,$key.Length)
    $b=0
    $timer=[Windows.Forms.Timer]::new()
    $timer.Interval=180000
    $timer.add_Tick({$box.Close()})
    $timer.Start()
    [void]$box.ShowDialog()
} finally {
    [Array]::Clear($key,0,$key.Length)
    if($timer){$timer.Dispose()}
    foreach($cell in $cells){$cell.Text=''}
    if($font){$font.Dispose()}
    if($small){$small.Dispose()}
    if($box){$box.Dispose()}
}
