# One-time pre-upgrade backup reader

This development artifact solves the bootstrap problem: the installed old app does not
yet expose a complete backup, but an upgrade must not precede its verified backup.
It is **not part of REHAB, OTA, a public release, or the ordinary inspector**.

Android permits this instrumentation only with the same signing certificate as the
installed target. The manifest has no activity, service, receiver, provider, or
exported entry point. Execution requires the existing authorized development connection.
It cannot reset a PIN, restore a profile, select arbitrary paths, or make network requests.
Remove the temporary reader package after use; do not remove/clear REHAB.

The framework stops the old target process for instrumentation. A plain Application
replaces its normal initialization, so old patient modules, migrations and background
capture are not started. The signed embedded candidate is hash/certificate checked and
loaded with the boot class loader as parent, preventing installed old classes from
shadowing the reader. Source settings use the strict **read-only** credential API.
Snapshot checksums/preferences/database are compared before and after preparation;
unreviewed storage, corruption or concurrent changes fail closed. No failure denotes a
completed backup. The source version and reader version are recorded separately.

Only `PatientBackups.create` is invoked. It creates a new encrypted archive, authenticates
and extracts it to a new private verification tree, compares the full tree, and removes
plaintext staging. A hash-verified encrypted copy goes to the fixed app-owned
`backup-exports` folder. This derived folder is excluded from future backups; the primary
archive stays in private `backup-v1/archives`. Neither credentials nor source content
appear in instrumentation results. The random backup key is provided only for the run;
the host must keep it protected, not in command transcripts or repository files.

Before use on real profiles: candidate native synthetic backup + restoration/publication
tests must pass on both physical test devices; verify the reader first on an isolated
emulator profile. A successful reader backup is not proof of the complete S0 package.
The caregiver backup UI, scheduled/pre-edit backups and guarded live restoration remain
separate implementation/acceptance obligations.

## RHB1 handoff

The trusted Windows host (PowerShell 7.4+ with span support) requires a separately approved
reader SHA-256 and checks both the source and installed helper. Verify the release
signer and candidate hash separately. No plaintext fallback is supported.
Before starting, the host saves 64 random URL-safe characters with CurrentUser
DPAPI and checks a readback. A public commitment binds those high-entropy bytes
to the candidate. Never substitute a PIN or human password for this random key.

After signature and digest checks the instrumented reader announces an ephemeral
RSA-3072 public key and fresh UUID over its authenticated status channel. The host
pushes only a 384-byte OAEP envelope (SHA-256, MGF1-SHA256) into that slot. The
private key lives in the reader process only. An incomplete packet times out.
The reader compares the commitment and removes the packet before snapshot.
A link failure may leave unusable ciphertext. Never reuse that slot or trust a
partial receipt. The host requires exactly one challenge, all typed results,
normal instrumentation completion, unchanged DPAPI material and a matching
archive digest before publishing the local receipt.

The exchange assumes a trusted computer, signed reader and authorized device.
It cannot secure a compromised endpoint. The synthetic Windows/JVM test does
not prove Android storage access, OEM compatibility or a successful restore.
Do not use the reader on a real profile before the acceptance gates above.
