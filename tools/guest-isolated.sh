#!/usr/bin/env bash
# Only inside this job. No network interfaces from the runner enter the guest namespace.
set -euo pipefail
test "$LAB_HOST" = github-hosted
test "$GITHUB_REPOSITORY" = trsavecdusan-wq/rehab2
test "$GITHUB_REF" = refs/heads/codex/development-package-f-g
test "$GITHUB_ACTIONS" = true
test "$(id -u)" != 0
sudo unshare --net -- /bin/sh -ec '
  /usr/sbin/ip link set lo up
  user="$1"
  shift
  exec /usr/sbin/runuser -u "$user" -- /usr/bin/env -i "$@"
' lab "$(id -un)" HOME="$HOME" USER="$(id -un)" PATH="/usr/local/bin:/usr/bin:/bin" \
  GITHUB_REF="$GITHUB_REF" GITHUB_REPOSITORY="$GITHUB_REPOSITORY" GITHUB_ACTIONS="$GITHUB_ACTIONS" \
  ANDROID_HOME="$ANDROID_HOME" ANDROID_AVD_HOME="$ANDROID_AVD_HOME" LAB_HOST="$LAB_HOST" \
  RUNNER_TEMP="$RUNNER_TEMP" /usr/bin/python3 -u lab/tools/remote_868_guest.py "$@"
