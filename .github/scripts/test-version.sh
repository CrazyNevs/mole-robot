#!/usr/bin/env bash
# Prüft die Versionslogik in einem Wegwerf-Repository. Aufruf: .github/scripts/test-version.sh
set -uo pipefail
SCRIPT="$(cd "$(dirname "$0")" && pwd)/version.sh"
fail=0
check() { # Beschreibung erwartet tatsächlich
  if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1: erwartet '$2', erhalten '$3'"; fail=1; fi
}
new_repo() {
  T=$(mktemp -d); cd "$T"; git init -q .; git config user.email t@t; git config user.name t
  echo "mod_version=0.1.0" > gradle.properties; git add .; git commit -qm init
}
commit() { echo "$RANDOM" >> f; git add .; git commit -qm c; }
v() { env "$@" "$SCRIPT" next 2>/dev/null; }

new_repo
check "ohne Tag: feature = Minor" 0.2.0 "$(v BUMP=minor)"
git tag v0.9.2; commit
check "0.x feature" 0.10.0 "$(v BUMP=minor)"
check "0.x fix" 0.9.3 "$(v BUMP=patch)"
check "Kanal vor 1.0 = stable" stable "$("$SCRIPT" channel)"
check "manuell RC aus 0.x (major)" 1.0.0-rc.1 "$(v BUMP=major CHANNEL=rc)"
git tag v1.0.0-rc.1; commit
check "Kanal mit offenem RC = rc" rc "$("$SCRIPT" channel)"
check "feature bei offenem RC: rc.2" 1.0.0-rc.2 "$(v BUMP=minor)"
check "fix bei offenem RC: rc.2" 1.0.0-rc.2 "$(v BUMP=patch)"
git tag v1.0.0-rc.2; git tag v1.0.0-rc.10; git tag v1.0.0-rc.9
check "rc.10 sortiert über rc.9" 1.0.0-rc.11 "$(v BUMP=patch)"
check "Stable nur auf RC-Commit (HEAD ist rc.10 selbst)" 1.0.0 "$(v BUMP=major CHANNEL=stable)"
commit
check "Stable verweigert nach Code-Änderung" "" "$(v BUMP=major CHANNEL=stable)"
git tag v1.0.0; git tag -d v1.0.0-rc.2 v1.0.0-rc.9 v1.0.0-rc.10 v1.0.0-rc.1 >/dev/null
check "nach Stable ohne RC: feature = 1.1.0-rc.1" 1.1.0-rc.1 "$(v BUMP=minor)"
check "nach Stable ohne RC: fix = 1.0.1-rc.1" 1.0.1-rc.1 "$(v BUMP=patch)"
check "Kanal nach 1.0.0 = rc" rc "$("$SCRIPT" channel)"
check "Stable ohne offenen RC verweigert" "" "$(v BUMP=patch CHANNEL=stable)"
git tag v1.1.0-rc.1; commit
check "feature (Minor) bei offenem 1.1.0-rc.1" 1.1.0-rc.2 "$(v BUMP=minor)"
check "fix bei offenem 1.1.0-rc.1" 1.1.0-rc.2 "$(v BUMP=patch)"
check "Test-Version" 1.1.0-rc.2-test+pr7 "$(HEAD_REF=fix/x PR_NUMBER=7 "$SCRIPT" test 2>/dev/null)"
check "Test-Version docs-Branch" 1.1.0-rc.2-test+pr8 "$(HEAD_REF=docs/x PR_NUMBER=8 "$SCRIPT" test 2>/dev/null)"
exit $fail
