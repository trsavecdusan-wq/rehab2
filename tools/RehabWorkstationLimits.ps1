# Pure policy shared by the Windows preflight and its synthetic tests.
function Get-RehabBlockReasons($MemoryMiB,$CommitPercent,$FreeBytes,$CpuPercent,$IdlePercent,$HeavyCount) {
    foreach($value in @($MemoryMiB,$CommitPercent,$FreeBytes,$CpuPercent,$IdlePercent,$HeavyCount)){
        if($null -eq $value -or $value -lt 0){throw 'Missing Windows performance counters. No work started.'}
    }
    if($MemoryMiB -lt 1536 -or $CommitPercent -ge 85){'memory'}
    if($FreeBytes -lt 15GB){'disk space'}
    if($CpuPercent -ge 80){'cpu'}
    if($IdlePercent -le 15){'disk activity'}
    if($HeavyCount -gt 0){'JVM or emulator'}
}
