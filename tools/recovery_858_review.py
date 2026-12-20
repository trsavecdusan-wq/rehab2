"""Read-only change receipt for a prospective 858 or 868 rescue. Never grants signing."""
import hashlib
import json
import re
from restore_858 import origin_for
from verify_private_candidate import (HISTORICAL, PROFILE, RESERVED, SOURCE_1100, contents,
                                      inspect, require, rollback_check, sha)
from remote_868_art import compare


def delta(original, rescue, analyze):
    require(original.keys()==rescue.keys() and
            all(original[k][0]==rescue[k][0] for k in original),"inventory changed")
    changes = {k for k in original if original[k]!=rescue[k]}
    mandatory = {"AndroidManifest.xml", PROFILE, PROFILE+"m"}
    require(mandatory < changes and
            all(re.fullmatch(r"classes(?:[2-9]|[1-9][0-9]+)?\.dex",k)
                for k in changes-mandatory),"unexpected recovery delta")
    analyze(changes)
    return [[k,original[k][1].hex(),rescue[k][1].hex()] for k in sorted(changes)]


def review(original, rescue, sdk, staging_cert, expected_digest, *, version="858"):
    base, archive, installed, recovery = origin_for(version)
    require(not original.samefile(rescue) and staging_cert!=HISTORICAL, "separate staged recovery")
    require(inspect(original,sdk,HISTORICAL,archive)==installed and
            inspect(rescue,sdk,staging_cert,expected_digest)==recovery, "unverified package")
    rollback_check(installed,recovery,RESERVED)
    changes = delta(contents(original),contents(rescue),lambda names: compare(original,rescue,names))
    require((sha(original),sha(rescue))==(archive,expected_digest),"files changed")
    receipt = dict(scope=f"review-only-{version}-11289",original=archive,staged=expected_digest,
                   base=base,reader=SOURCE_1100,stageCertificate=staging_cert,
                   changedEntries=changes,releaseAuthorized=False,installationAuthorized=False)
    return receipt,hashlib.sha256(json.dumps(receipt,sort_keys=True,separators=(",",":")).encode()).hexdigest()
