#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
if [ -e .novarehab-remote-only ]; then exit 75; fi
src=app/src/main/java/com/rehab2
out=build/owner-and-catalog
mkdir -p "$out"
javac -encoding UTF-8 -d "$out" "$src/data/ProtectedEnvelope.java" "$src/security/FirstOwnerArchive.java" tests/beta-s0/FirstOwnerArchiveTest.java
java -cp "$out" FirstOwnerArchiveTest
javac -encoding UTF-8 -cp "$out" -d "$out" "$src/security/FirstOwnerTransfer.java" tests/beta-s0/FirstOwnerTransferTest.java
java -cp "$out" FirstOwnerTransferTest
bash tests/package-fg/download-json.sh
cp="$out:build/fg-test-libs/json.jar"
javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/data/ProfileDelta.java" "$src/data/ReviewedCatalog.java" tests/package-fg/ReviewedCatalogTest.java
java -cp "$cp" ReviewedCatalogTest

javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/data/ReviewManifest.java" "$src/data/CatalogParcel.java" "$src/security/ProfileKeyEnvelope.java" tools/ProfileGrantIssuer.java tests/beta-s0/ProfileGrantIssuerTest.java
java -cp "$cp" ProfileGrantIssuerTest

javac -encoding UTF-8 -cp "$cp" -d "$out" tools/CompareProfileArchives.java tests/beta-s0/CompareProfileArchivesTest.java
java -Xmx192m -cp "$cp" com.rehab2.data.CompareProfileArchivesTest

python3 tests/beta-s0/test_beta_evidence.py
python3 tests/beta-s0/SigningRestorationTest.py
node --test tests/beta-s0/private-distribution.test.mjs tests/beta-s0/isolated-workspace.test.mjs
# The normal server suite already includes these. Exercise the isolated host
# and every affected workspace contract on the smaller, no-APK path as well.
if [[ "${GITHUB_JOB:-}" == focused-synthetic ]]; then
  node --test backend/module-boundaries.test.mjs backend/profile-access.test.mjs \
    backend/workspace-host.test.mjs backend/workspace.test.mjs
fi

javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/data/PlatformAtomicFiles.java" "$src/data/RecoverableFileStore.java" "$src/patient/PatientImageStore.java" "$src/patient/PatientProfileSwitcher.java" tests/patient-images/PatientProfileSwitcherTest.java
java -cp "$cp" PatientProfileSwitcherTest

javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/aac/IconPathBoundary.java" "$src/aac/ProfilePaths.java" tests/patient-images/ProfilePathsTest.java
java -cp "$cp" ProfilePathsTest

javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/workspace/InvitationFormat.java" tests/video-calls/InvitationFormatTest.java
java -cp "$cp" InvitationFormatTest
javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/workspace/WorkspaceOrigin.java" tests/video-calls/WorkspaceOriginTest.java
java -cp "$cp" WorkspaceOriginTest

javac -encoding UTF-8 -cp "$cp" -d "$out" "$src/patient/SetupCommit.java" tests/patient-images/SetupCommitTest.java
java -cp "$cp" SetupCommitTest
