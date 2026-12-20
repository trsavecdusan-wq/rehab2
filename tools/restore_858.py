"""Build-time recipe for the dedicated 858 recovery tree only. No signing.
Both inputs must be clean, pinned temporary checkouts. Never run on a live app.
"""
from pathlib import Path
from verify_private_candidate import run, require, SOURCE_1100

BASE = "8c8e3fe055cda6800208c66dac8f6783771daa93"
ORIGIN = "4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595"
LIVE = ("com.rehab2","1.2.858",11046)
UNDO = (*LIVE[:2],11289)


def prepare(previous, candidate):
    for root, pin in [(previous,BASE),(candidate,SOURCE_1100)]:
        require(run("git","-C",root,"rev-parse","HEAD").strip()==pin and
                not run("git","-C",root,"status","--porcelain","--untracked-files=no").strip() and
                not run("git","-C",root,"ls-files","--others","--","app/src").strip(),"unreviewed inputs")
    path=Path("app/src/main/java/com/rehab2")
    backend=previous/path/"aac/LiveBackend.kt"
    config=previous/"app/build.gradle"
    data=backend.read_text()
    old=config.read_text()
    require(old.count("versionCode 11046")==1 and 'versionName "1.2.858"' in old,
            "wrong recovery base")
    # 1100 migrates live-backend.json on first read. Use the same non-migrating
    # snapshot reader, keeping the installation's existing Keystore keys.
    start=data.index("    private fun key(): SecretKey")
    end=data.index("    fun url(",start)
    data=data[:start]+'''    private fun key(): SecretKey =
        com.rehab2.security.DeviceKey.get(ALIAS,false)
    private fun configuration(c: Context): JSONObject =
        com.rehab2.security.EncryptedSettingsStore(c, "rehab-live-config-v1",
            "live-backend-v1", file(c)).readSnapshot() ?: throw java.io.FileNotFoundException()
'''+data[end:]
    start=data.index("    fun save(")
    end=data.index("    fun deviceToken(",start)
    # This package is for rollback only. Never let a new pairing overwrite
    # a migrated device credential or its profile grants.
    data=data[:start]+'''    fun save(c: Context, url: String, token: String) {
        throw IllegalStateException("RECOVERY_READ_ONLY")
    }
'''+data[end:]
    for name in ("security/DeviceKey.kt","security/EncryptedSettingsStore.kt",
                 "data/RecoverableFileStore.java","data/PlatformAtomicFiles.java",
                 "data/ProtectedEnvelope.java"):
        source, target=candidate/path/name,previous/path/name
        require(source.is_file() and not source.is_symlink() and not target.exists() and
                not target.is_symlink() and target.resolve().is_relative_to((previous/path).resolve()),
                "unexpected recovery source")
        target.parent.mkdir(parents=True,exist_ok=True)
        with target.open("xb") as dst:
            dst.write(source.read_bytes())
    # Reject claims locally before the old client could contact the pairing service.
    calls=previous/path/"calls/CallNetwork.kt"
    source=calls.read_text()
    guard='require(action in setOf("claim","status"))'
    require(source.count(guard)==1,"unknown pairing code")
    calls.write_text(source.replace(guard,'error("RECOVERY_READ_ONLY")'))
    backend.write_text(data)
    config.write_text(old.replace("versionCode 11046","versionCode 11289"))
