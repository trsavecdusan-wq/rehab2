# Windows PowerShell 7.4+. No secret command arguments, event messages or plaintext files.
# Only the encrypted packet crosses the authenticated transport. All helpers fail closed.
function New-RehabProtectedRecoveryKey([string]$Path) {
    $random=[byte[]]::new(64)
    $alphabet=[Text.Encoding]::ASCII.GetBytes('ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_')
    try {
        $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($random) } finally { $rng.Dispose() }
        for($i=0;$i -lt 64;$i++) { $random[$i]=$alphabet[$random[$i] -band 63] }
        $encrypted=[Security.Cryptography.ProtectedData]::Protect($random,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
        $file=[IO.File]::Open($Path,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
        try { $file.Write($encrypted,0,$encrypted.Length); $file.Flush($true) } finally { $file.Dispose() }
        $check=Read-RehabProtectedRecoveryKey $Path
        try {
            if(![Security.Cryptography.CryptographicOperations]::FixedTimeEquals($random,$check)){throw 'Key persistence failed'}
        } finally { [Array]::Clear($check,0,$check.Length) }
    } finally { [Array]::Clear($random,0,$random.Length) }
}

function Read-RehabProtectedRecoveryKey([string]$Path) {
    $value=[Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($Path),$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
    if($value.Length -ne 64){[Array]::Clear($value,0,$value.Length);throw 'Invalid recovery material'}
    return ,$value
}

function Get-RehabKeyCommitment([string]$Path,[string]$Candidate) {
    if($Candidate -cnotmatch '^[a-f0-9]{64}$'){throw 'Invalid candidate digest'}
    $hash=[Security.Cryptography.IncrementalHash]::CreateHash([Security.Cryptography.HashAlgorithmName]::SHA256)
    $key=Read-RehabProtectedRecoveryKey $Path
    try {
        $hash.AppendData([Text.Encoding]::ASCII.GetBytes("RHB1.$Candidate."))
        $hash.AppendData($key)
        return [Convert]::ToHexString($hash.GetHashAndReset()).ToLowerInvariant()
    } finally { [Array]::Clear($key,0,$key.Length); $hash.Dispose() }
}

function New-RehabSealedPacket([string]$KeyPath,[string]$Challenge,[string]$Destination) {
    if($Challenge -cnotmatch '^RHB1\.([a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12})\.([A-Za-z0-9_-]{563})$'){
        throw 'Invalid handoff challenge'
    }
    $id=$Matches[1]
    $public=[Convert]::FromBase64String($Matches[2].Replace('-','+').Replace('_','/')+'=')
    $rsa=[Security.Cryptography.RSA]::Create()
    try {
        $read=0
        $rsa.ImportSubjectPublicKeyInfo($public,[ref]$read)
        if($read -ne $public.Length -or $rsa.KeySize -ne 3072 -or [Convert]::ToBase64String($rsa.ExportParameters($false).Exponent) -cne 'AQAB'){throw 'Invalid reader key'}
        $key=Read-RehabProtectedRecoveryKey $KeyPath
        try { $sealed=$rsa.Encrypt($key,[Security.Cryptography.RSAEncryptionPadding]::OaepSHA256) }
        finally { [Array]::Clear($key,0,$key.Length) }
        if($sealed.Length -ne 384){ throw 'Invalid packet' }
        $stream=[IO.File]::Open($Destination,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
        try { $stream.Write($sealed,0,$sealed.Length); $stream.Flush($true) } finally { $stream.Dispose() }
        return $id
    } finally { $rsa.Dispose() }
}

function Invoke-RehabReaderExchange([Diagnostics.ProcessStartInfo]$Start,[string]$KeyPath,[scriptblock]$Transfer,[int]$TimeoutSeconds=3600) {
    $Start.UseShellExecute=$false
    $Start.CreateNoWindow=$true
    $Start.RedirectStandardOutput=$true
    $Start.RedirectStandardError=$true
    $sent=$false
    $finished=$false
    $values=@{}
    $timer=[Diagnostics.Stopwatch]::StartNew()
    $proc=[Diagnostics.Process]::Start($Start)
    try {
        $discard=$proc.StandardError.BaseStream.CopyToAsync([IO.Stream]::Null)
        while($true){
            $deadline=if($sent){$TimeoutSeconds}else{[Math]::Min(120,$TimeoutSeconds)}
            $remaining=$deadline*1000-$timer.ElapsedMilliseconds
            if($remaining -le 0){throw 'Backup reader deadline exceeded'}
            $read=$proc.StandardOutput.ReadLineAsync()
            if(!$read.Wait([int]$remaining)){throw 'Backup reader timeout'}
            $line=$read.Result
            if($null -eq $line){break}
            if($finished -and $line.Trim().Length){throw 'Unexpected data after reader completion'}
            if($line -ceq 'INSTRUMENTATION_CODE: -1'){
                $finished=$true
                continue
            }
            if($line.Length -gt 4096){throw 'Unexpected reader output'}
            if($line -cmatch '^INSTRUMENTATION_STATUS: handoff=(.*)$'){
                if($sent -or $values.Count){throw 'Duplicate or late challenge'}
                $temp=Join-Path (Split-Path -Parent $KeyPath) ([guid]::NewGuid().ToString()+'.sealed')
                try {
                    $slot=New-RehabSealedPacket $KeyPath $Matches[1] $temp
                    & $Transfer $slot $temp | Out-Null
                    $sent=$true
                } finally { if([IO.File]::Exists($temp)){[IO.File]::Delete($temp)} }
            } elseif($line -cmatch '^INSTRUMENTATION_RESULT: (status|reason|file|sha256|files|bytes|sourceVersionCode)=(.*)$'){
                if($values.ContainsKey($Matches[1])){throw 'Duplicate reader result'}
                $values[$Matches[1]]=$Matches[2]
            } elseif($line -cmatch '^INSTRUMENTATION_(FAILED|ABORTED):'){throw 'Reader aborted'}
        }
        if(!$proc.WaitForExit(5000) -or $proc.ExitCode -ne 0 -or !$sent -or !$finished -or $values.status -cne 'VERIFIED_ENCRYPTED_BACKUP' -or
           $values.file -cnotmatch '^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}\.rhb$' -or
           $values.sha256 -cnotmatch '^[a-f0-9]{64}$' -or $values.ContainsKey('reason') -or $values.Count -ne 6){
            throw 'Backup not confirmed'
        }
        foreach($field in 'sourceVersionCode','bytes','files'){
            if($values[$field] -cnotmatch '^[1-9][0-9]{0,17}$'){throw 'Invalid backup counters'}
        }
        return $values
    } finally {
        if(!$proc.HasExited){$proc.Kill();$null=$proc.WaitForExit(5000)}
        $proc.Dispose()
    }
}
