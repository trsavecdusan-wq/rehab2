$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$JsonJar = Join-Path $repoRoot 'build/fg-test-libs/json.jar'
$testOutput = Join-Path ([IO.Path]::GetTempPath()) ('NovaRehab-patient-tests-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $testOutput | Out-Null
& java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp $JsonJar -d $testOutput (Join-Path $repoRoot 'app/src/main/java/com/rehab2/data/RecoverableFileStore.java') (Join-Path $repoRoot 'app/src/main/java/com/rehab2/data/PlatformAtomicFiles.java') (Join-Path $repoRoot 'app/src/main/java/com/rehab2/patient/PatientImageStore.java') (Join-Path $repoRoot 'app/src/main/java/com/rehab2/patient/PatientProfileSwitcher.java') (Join-Path $PSScriptRoot 'PatientProfileSwitcherTest.java') (Join-Path $repoRoot 'app/src/main/java/com/rehab2/aac/SystemIconUpgrade.java') (Join-Path $PSScriptRoot 'PatientImageStoreTest.java') (Join-Path $PSScriptRoot 'SeedImportTest.java') (Join-Path $PSScriptRoot 'MigrationBackupTest.java') (Join-Path $PSScriptRoot 'SystemIconUpgradeTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
& java -cp "$testOutput;$JsonJar" PatientImageStoreTest
if ($LASTEXITCODE -ne 0) { throw 'Patient image tests failed' }
& java -cp "$testOutput;$JsonJar" SeedImportTest
if ($LASTEXITCODE -ne 0) { throw 'Seed import tests failed' }
& java -cp "$testOutput;$JsonJar" MigrationBackupTest
if ($LASTEXITCODE -ne 0) { throw 'Migration backup tests failed' }
& java -cp "$testOutput;$JsonJar" SystemIconUpgradeTest
if ($LASTEXITCODE -ne 0) { throw 'System icon upgrade tests failed' }
& java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$testOutput;$JsonJar" -d $testOutput (Join-Path $repoRoot 'app/src/main/java/com/rehab2/aac/VerifiedSystemIconRecovery.java') (Join-Path $PSScriptRoot 'VerifiedSystemIconRecoveryTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Verified image recovery compilation failed' }
& java -cp "$testOutput;$JsonJar" VerifiedSystemIconRecoveryTest
if ($LASTEXITCODE -ne 0) { throw 'Verified image recovery tests failed' }

& java -cp "$testOutput;$JsonJar" PatientProfileSwitcherTest
if ($LASTEXITCODE -ne 0) { throw 'Patient profile switch tests failed' }
