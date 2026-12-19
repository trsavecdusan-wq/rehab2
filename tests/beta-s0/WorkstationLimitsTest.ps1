# Called only inside the live resource gate. No JVM, build, emulator or patient data.
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$ok=@(1536,84,15GB,79,16,0)
if(@(Get-RehabBlockReasons @ok).Count){throw 'Boundary rejected'}
foreach($case in @(@(0,1535,'memory'),@(1,85,'memory'),@(2,(15GB-1),'disk space'),@(3,80,'cpu'),@(4,15,'disk activity'),@(5,1,'JVM or emulator'))){
    $sample=$ok.Clone()
    $sample[$case[0]]=$case[1]
    if((Get-RehabBlockReasons @sample) -ne $case[2]){throw "Boundary failed at $($case[0])"}
    $sample[$case[0]]=$null
    try {Get-RehabBlockReasons @sample;throw 'Accepted missing metric'}
    catch {if($_.Exception.Message -notlike 'Missing Windows performance*'){throw}}
}
# The current thread already owns the mutex. A second thread must be rejected
# before it queries counters or runs a command. No second process is needed.
$worker=[runspacefactory]::CreateRunspace()
$probe=[PowerShell]::Create()
try {
    $worker.ThreadOptions='UseNewThread'
    $worker.Open()
    $probe.Runspace=$worker
    [void]$probe.AddScript('param($file) try { & $file -Task Status } catch { $_.Exception.Message }').AddArgument((Join-Path $root 'tools/Invoke-RehabLightCheck.ps1'))
    $result=$probe.Invoke()
    if($result.Count -ne 1 -or $result[0] -notlike 'Another NovaRehab check is active*'){throw 'Concurrent check was not blocked'}
} finally {$probe.Dispose();$worker.Dispose()}
$bat=Join-Path $root 'gradlew.bat'
$batch=Get-Content $bat -Raw
if($batch.IndexOf('exit /b 75') -lt 0 -or $batch.IndexOf('exit /b 75') -gt $batch.IndexOf('JAVA_HOME')){throw 'Unsafe wrapper order'}
$previous=$env:JAVA_HOME
try {
    $env:JAVA_HOME=Join-Path $root 'absent-java-for-safety-check'
    if(Test-Path $env:JAVA_HOME){throw 'Expected absent Java home'}
    $PSNativeCommandUseErrorActionPreference=$false
    $output= & $bat --version 2>&1
    if($LASTEXITCODE -ne 75 -or "$output" -notlike '*local Gradle disabled*'){throw 'Wrapper did not refuse'}
} finally {$env:JAVA_HOME=$previous}
try {
    & (Join-Path $root 'tools/private-patient-test/build.ps1') -PackageRoot 'missing-fixture' -BaselineApk 'missing-fixture'
    throw 'Private build guard did not refuse'
} catch {if($_.Exception.Message -notlike 'Local APK builds disabled*'){throw}}
foreach($rule in @(@('gradlew','exit 75'),@('settings.gradle','throw new GradleException'),@('gradle.properties','org.gradle.workers.max=1','org.gradle.parallel=false','org.gradle.daemon=false','-Xmx1536m','-XX:ActiveProcessorCount=2','kotlin.compiler.execution.strategy=in-process'))){
    $source=Get-Content -LiteralPath (Join-Path $root $rule[0]) -Raw
    foreach($part in $rule[1..($rule.Length-1)]){if(!$source.Contains($part)){throw "Missing $part"}}
}
'PASS thresholds, missing metrics, concurrent check, Windows and private guard, POSIX and Gradle configuration'
