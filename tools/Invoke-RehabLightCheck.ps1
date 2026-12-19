# Serial, read-only workstation checks only. Android builds run on hosted runners.
[CmdletBinding()]
param([ValidateSet('Status','Git','Devices','Register','Limits','OwnerView')][string]$Task='Status')
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
. (Join-Path $PSScriptRoot 'RehabWorkstationLimits.ps1')
$gate=[Threading.Mutex]::new($false,'Local\NovaRehab-Workstation-LightCheck-v1')
$owned=$false
try {
    try { $owned=$gate.WaitOne(0) } catch [Threading.AbandonedMutexException] { $owned=$true }
    if(!$owned){throw 'Another NovaRehab check is active. Wait for it to finish.'}
    $memory=Get-CimInstance Win32_PerfFormattedData_PerfOS_Memory -Property AvailableMBytes,PercentCommittedBytesInUse
    $cpu=Get-CimInstance Win32_PerfFormattedData_PerfOS_Processor -Filter "Name='_Total'" -Property PercentProcessorTime
    $disk=Get-CimInstance Win32_PerfFormattedData_PerfDisk_LogicalDisk -Filter "Name='C:'" -Property PercentIdleTime
    $available=[IO.DriveInfo]::new('C').AvailableFreeSpace
    $heavy=@(Get-Process | Where-Object {$_.ProcessName -match '^(javaw?|qemu.*|emulator.*|gradle.*|kotlinc.*|aapt2)$'})
    $reason=@(Get-RehabBlockReasons $memory.AvailableMBytes $memory.PercentCommittedBytesInUse $available $cpu.PercentProcessorTime $disk.PercentIdleTime $heavy.Count)
    [pscustomobject]@{
        Time=(Get-Date -Format s)
        AvailableMiB=$memory.AvailableMBytes
        CommittedPercent=$memory.PercentCommittedBytesInUse
        CpuPercent=$cpu.PercentProcessorTime
        DiskActivePercent=[Math]::Max(0,100-[int]$disk.PercentIdleTime)
        DiskFreeGiB=[Math]::Round($available/1GB,2)
        RemoteOnly=Test-Path -LiteralPath (Join-Path $root '.novarehab-remote-only')
        LocalChecksBlockedBy=($reason -join ', ')
    }
    if($Task -eq 'Status'){return}
    if($reason.Count){throw 'Resource limit reached. No additional task started.'}
    if(!(Test-Path -LiteralPath (Join-Path $root '.novarehab-remote-only') -PathType Leaf)){throw 'Missing remote-only marker. No task started.'}
    switch($Task){
        'Limits' { & (Join-Path $root 'tests/beta-s0/WorkstationLimitsTest.ps1');return }
        'OwnerView' { & (Join-Path $root 'tests/beta-s0/OwnerViewerTest.ps1');return }
        'Git' { & git --no-optional-locks -C $root status --short --branch }
        'Devices' { & (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe') devices -l }
        'Register' {
            $python=Join-Path $HOME '.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe'
            if(!(Test-Path -LiteralPath $python)){$python=(Get-Command python.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source}
            & $python -B -X utf8 (Join-Path $root 'tools\check_feature_register.py')
        }
    }
    if($LASTEXITCODE){throw "Check failed ($LASTEXITCODE)"}
} finally {
    if($owned){$gate.ReleaseMutex()}
    $gate.Dispose()
}
