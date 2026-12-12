param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$OutputDirectory = 'build/adb-stability/watch',
    [ValidateRange(1,48)][int]$Hours = 24,
    [ValidateRange(10,300)][int]$IntervalSeconds = 30
)
$ErrorActionPreference = 'Stop'
if ($Serial -notmatch '^[A-Za-z0-9]+$') { throw 'USB serial required' }
if (!(Test-Path -LiteralPath $Adb)) { throw 'ADB missing' }
$directory = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Force -Path $directory | Out-Null
# Exclusive lock prevents duplicate watchers. Only read-only ADB/PnP operations below.
$lock = [IO.File]::Open((Join-Path $directory 'watch.lock'),'OpenOrCreate','ReadWrite','None')
function Write-JsonSnapshot([string]$Name, $Value) {
    $target=Join-Path $directory $Name
    $pending=$target+'.pending'
    [IO.File]::WriteAllText($pending,($Value | ConvertTo-Json -Depth 6),(New-Object Text.UTF8Encoding($false)))
    # A reader or antivirus may temporarily hold the destination without Delete sharing.
    # Keep sampling even then; immutable samples remain the authoritative evidence.
    for($attempt=0;$attempt -lt 10;$attempt++) {
        try {
            if([IO.File]::Exists($target)){[IO.File]::Replace($pending,$target,$target+'.previous')}
            else{[IO.File]::Move($pending,$target)}
            return
        } catch [IO.IOException] { Start-Sleep -Milliseconds 100 }
    }
}
function Stop-WatchedClient($Process) {
    # A timeout and natural exit can race. Only this owned client is terminated.
    try { $Process.Kill() } catch [System.InvalidOperationException] { }
    catch [System.ComponentModel.Win32Exception] { return $false }
    try { return $Process.WaitForExit(1000) } catch [System.InvalidOperationException] { return $true }
}
function Invoke-BoundedAdb([string]$Arguments) {
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName=$Adb; $start.Arguments="-s $Serial $Arguments"
    $start.UseShellExecute=$false; $start.CreateNoWindow=$true
    $start.RedirectStandardOutput=$true; $start.RedirectStandardError=$true
    $process = New-Object Diagnostics.Process
    $process.StartInfo=$start
    try {
        [void]$process.Start()
        $stdout=$process.StandardOutput.ReadToEndAsync(); $stderr=$process.StandardError.ReadToEndAsync()
        if (!$process.WaitForExit(6000)) {
            # Kill this read-only client, never the shared adb server.
            $stopped=Stop-WatchedClient $process
            return @{code=-1; output='client_timeout'; stopped=$stopped}
        }
        return @{code=$process.ExitCode; output=$stdout.Result.Trim(); error=$stderr.Result.Trim()}
    } catch { return @{code=-2; output='client_error'; errorType=$_.Exception.GetType().Name} }
    finally { $process.Dispose() }
}
$started=[DateTimeOffset]::UtcNow; $clock=[Diagnostics.Stopwatch]::StartNew()
$previous='initial'; $lastTick=0.0; $samples=0; $online=0; $losses=0; $recoveries=0; $gaps=0; $twoHour=$false
$previousSampleTime=Get-Date
Set-Content -LiteralPath (Join-Path $directory 'pid.txt') -Value $PID
try {
    while ($clock.Elapsed.TotalHours -lt $Hours -and !(Test-Path -LiteralPath (Join-Path $directory 'stop'))) {
        $tick=$clock.Elapsed.TotalSeconds; $now=[DateTimeOffset]::UtcNow
        if($samples -gt 0 -and $tick-$lastTick -gt $IntervalSeconds*2) { $gaps++ }
        $lastTick=$tick
        $adbState=Invoke-BoundedAdb 'get-state'
        $state=if($adbState.code -eq 0){$adbState.output}else{'unavailable'}
        $entry=[ordered]@{utc=$now.ToString('o'); elapsedSeconds=[Math]::Round($tick,1); adb=$state; adbExit=$adbState.code}
        if($state -eq 'device') {
            $online++
            # Whitelisted properties only. No app data, conversations, identifiers or credentials.
            $probe=Invoke-BoundedAdb 'shell "settings get global adb_enabled; settings get global adb_wifi_enabled; settings get global stay_on_while_plugged_in; settings get secure rampart_main_switch_enabled; settings get secure rampart_auto_enabled_switch_enabled; getprop sys.usb.state; dumpsys power | grep -E mWakefulness=\|mIsPowered=\|mPlugType=\|mStayOn="'
            $entry.powerAndDebug=$probe.output
            $entry.probeExit=$probe.code
        }
        $composite="USB\VID_04E8&PID_6860\$Serial"
        $entry.usb=@(Get-PnpDevice -PresentOnly -ErrorAction SilentlyContinue | Where-Object {
            if($_.InstanceId -eq $composite){$true}
            elseif($_.InstanceId -like 'USB\VID_04E8*') {
                (Get-PnpDeviceProperty -InstanceId $_.InstanceId -KeyName 'DEVPKEY_Device_Parent' -ErrorAction SilentlyContinue).Data -eq $composite
            } else {$false}
        } | Select-Object Status,Class,FriendlyName,InstanceId)
        if($state -ne $previous) {
            $entry.transition="$previous -> $state"
            if($previous -eq 'device' -and $state -ne 'device'){$losses++}
            if($previous -ne 'initial' -and $previous -ne 'device' -and $state -eq 'device'){$recoveries++}
            $entry.windowsEvents=@(Get-WinEvent -FilterHashtable @{LogName='System';StartTime=$previousSampleTime.AddSeconds(-1)} -MaxEvents 150 -ErrorAction SilentlyContinue |
                Where-Object {$_.ProviderName -match 'Kernel-PnP|UserPnp|USB|DriverFrameworks|Kernel-Power'} |
                Select-Object TimeCreated,Id,LevelDisplayName,ProviderName)
            $previous=$state
        }
        $previousSampleTime=Get-Date; $samples++
        Write-JsonSnapshot ('sample-{0:D5}.json' -f $samples) $entry
        $status=[ordered]@{startedUtc=$started.ToString('o'); updatedUtc=$now.ToString('o'); hours=[Math]::Round($clock.Elapsed.TotalHours,3); samples=$samples; onlineSamples=$online; losses=$losses; recoveries=$recoveries; samplingGaps=$gaps; lastState=$state; complete=$false; intervalSeconds=$IntervalSeconds; targetHours=$Hours; readOnly=$true}
        Write-JsonSnapshot 'status.json' $status
        if(!$twoHour -and $clock.Elapsed.TotalHours -ge 2){$twoHour=$true; Write-JsonSnapshot 'checkpoint-2h.json' $status}
        $delay=[Math]::Max(0,$IntervalSeconds-($clock.Elapsed.TotalSeconds-$tick))
        Start-Sleep -Milliseconds ([int]($delay*1000))
    }
    $status.complete=$clock.Elapsed.TotalHours -ge $Hours
    $status.updatedUtc=[DateTimeOffset]::UtcNow.ToString('o')
    Write-JsonSnapshot 'final.json' $status
} catch {
    # Avoid dumping arbitrary command output to a persistent report.
    @{utc=[DateTimeOffset]::UtcNow.ToString('o'); errorType=$_.Exception.GetType().Name; line=$_.InvocationInfo.ScriptLineNumber} |
        ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath (Join-Path $directory 'watch-error.json')
    throw
} finally { $lock.Dispose() }
