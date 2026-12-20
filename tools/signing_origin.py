"""Hosted, read-only provenance check. No signing material, ref changes or output files."""
import os
from pathlib import Path
import subprocess as sp
import tempfile

from verify_private_candidate import HISTORICAL, inspect, require

REPO = "trsavecdusan-wq/rehab2"
ORIGIN = "https://github.com/" + REPO
FIRST_DIGEST = "115f5c041fa2fc566e15b73e225589e6a61aefe48b7a03c40705193ee454e1f0"
FIRST_COMMIT = "203947de9d278ab36810abd651e8484fdd51a7e3"


def history(root):
    # Public, unauthenticated, no working tree or submodules. Never request blob content.
    dest = root/"metadata.git"
    env = dict(PATH=os.environ["PATH"], HOME=str(root), GIT_CONFIG_NOSYSTEM="1",
               GIT_TERMINAL_PROMPT="0", GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="https")
    def git(*args):
        return sp.check_output(["git",*args], env=env, stderr=sp.PIPE, timeout=90)
    git("clone","--quiet","--bare","--filter=blob:none",ORIGIN+".git",str(dest))
    def read(*args):
        return git("-C",str(dest),*args)
    require(read("config","--get","remote.origin.partialclonefilter").strip()==b"blob:none",
            "require history metadata only")
    count = int(read("rev-list","--all","--count"))
    require(count>0 and read("rev-parse","refs/tags/v1.0.0^{commit}").decode().strip()==FIRST_COMMIT,
            "unexpected historical reference")
    paths = read("log","--all","-m","--no-renames","--no-ext-diff","--no-textconv","--format=",
                 "--name-only","-z")
    names = {p for p in paths.split(b"\0") if p}
    require(b"docs/RELEASE_SIGNING.md" in names and b".github/workflows/android.yml" in names,
            "missing known historical paths")
    possible = sum(name.lower().endswith((b".keystore",b".jks",b".p12",b".pfx",b".jceks"))
                   for name in names)
    print("HISTORY commits",count,"distinct paths",len(names),"store suffixes",possible,flush=True)
    require(not possible, "private review required before proceeding")


def first_release(root):
    archive = root/"first.apk"
    sp.run(["curl","-q","--proto","=https","--proto-redir","=https","--fail","--silent",
            "--location","--max-redirs","4","--max-time","60","--max-filesize","5000000",
            "--output",str(archive),ORIGIN+"/releases/download/v1.0.0/rehab-release.apk"],
           check=True,stdout=sp.DEVNULL,stderr=sp.DEVNULL)
    # Pinned digest checked before parsing. No APK installation or execution.
    sdk = Path(os.environ["ANDROID_HOME"])/"build-tools"/"34.0.0"
    require(inspect(archive,sdk,HISTORICAL,FIRST_DIGEST)==("com.rehab2","1.0.0",1),
            "first artifact does not match release policy")
    print("FIRST_RELEASE public package, version, digest and certificate match. Private key location unknown.")


if __name__=="__main__":
    require(os.getenv("GITHUB_REPOSITORY")==REPO and os.getenv("GITHUB_ACTIONS")=="true" and
            os.getenv("GITHUB_REF")=="refs/heads/codex/development-package-f-g" and
            os.getenv("RUNNER_ENVIRONMENT")=="github-hosted", "hosted development use only")
    require(not any(k.startswith(("ANDROID_KEY","NOVAREHAB_FIREBASE")) for k in os.environ),
            "unexpected credentials")
    with tempfile.TemporaryDirectory(dir=os.environ["RUNNER_TEMP"]) as folder:
        try:
            history(Path(folder))
            first_release(Path(folder))
        except sp.SubprocessError:
            raise SystemExit("HOLD: public provenance probe could not finish") from None
