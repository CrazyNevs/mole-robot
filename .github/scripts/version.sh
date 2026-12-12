#!/usr/bin/env bash
# Gemeinsame Versionslogik für Build- und Auto-Tag-Workflow (nur hier pflegen).
#
# Tags: Stable "vX.Y.Z", Release Candidate "vX.Y.Z-rc.N" (SemVer 2.0.0: rc.N < Stable, rc.2 < rc.11).
#
# Aufruf:
#   version.sh bump      # Sprung anhand HEAD_REF: minor | patch | none
#   version.sh channel   # Kanal des nächsten automatischen Tags: stable | rc
#   version.sh next      # nächste Release-Version; Umgebung BUMP (major|minor|patch) und CHANNEL (auto|rc|stable)
#   version.sh test      # Test-Version eines Branch-Builds
#
# Regeln:
#   - Basis ist die höchste Stable-Version (ohne Bindestrich). Ohne Stable-Tag gilt mod_version aus gradle.properties.
#   - Vor 1.0.0 (Major 0, kein offener RC) entstehen weiterhin Stable-Tags (feature = Minor, fix = Patch).
#   - Ab dem ersten RC bzw. ab Major 1 entstehen automatisch nur noch RC-Tags. Läuft ein RC (Kern > Stable), erhöht
#     ein weiterer Merge nur die RC-Nummer, solange der Kern des RC schon den gewünschten Sprung abdeckt.
#   - Stable ("CHANNEL=stable") ist nur erlaubt, wenn HEAD genau auf dem höchsten RC-Tag liegt (kein Code seit dem RC).
#
# Eingaben ausschließlich über Umgebungsvariablen (nie Branch-Namen in Skripte einsetzen):
#   HEAD_REF   Branch-Name (Quellbranch des PRs bzw. gepushter Branch)
#   BUMP       major | minor | patch (nur für "next")
#   CHANNEL    auto (Standard) | rc | stable (nur für "next")
#   PR_NUMBER  Nummer des Pull Requests (optional, nur für "test")
#   GITHUB_SHA Commit (Rückfall für das Test-Suffix, wenn es keinen PR gibt)
# Ausgabe: genau eine Zeile auf stdout, Hinweise gehen nach stderr.
set -euo pipefail

STABLE_RE='^v[0-9]+\.[0-9]+\.[0-9]+$'
RC_RE='^v[0-9]+\.[0-9]+\.[0-9]+-rc\.[0-9]+$'

bump_for_ref() {
  case "${HEAD_REF:-}" in
    feature/*) echo minor ;;
    fix/*)     echo patch ;;
    *)         echo none ;;
  esac
}

fetch_tags() {
  # Ohne vollständige Tag-Historie (flacher Checkout) werden die Tags vorher nachgeladen.
  if [ -z "$(git tag --list 'v[0-9]*' | head -n1)" ]; then
    git fetch --tags --quiet origin 2>/dev/null || true
  fi
}

# Höchste Stable-Version ohne "v"; ohne Tag mod_version aus gradle.properties.
stable_version() {
  local last
  last=$(git tag --list 'v[0-9]*' | grep -E "$STABLE_RE" | sort -V | tail -n1 || true)
  if [ -z "$last" ]; then
    echo "Kein Stable-Tag gefunden, Basis ist mod_version aus gradle.properties" >&2
    sed -n 's/^mod_version=//p' gradle.properties | tr -d '[:space:]'
  else
    echo "${last#v}"
  fi
}

# Höchster RC-Tag als "X.Y.Z N" (leer, wenn keiner existiert).
latest_rc() {
  git tag --list 'v[0-9]*' | grep -E "$RC_RE" | sed -E 's/^v//; s/-rc\./ /' \
    | sort -k1,1V -k2,2n | tail -n1 || true
}

# a > b nach Versionsvergleich?
version_gt() { [ "$1" != "$2" ] && [ "$(printf '%s\n%s\n' "$1" "$2" | sort -V | tail -n1)" = "$1" ]; }

apply_bump() {
  local major minor patch
  IFS=. read -r major minor patch <<< "$1"
  case "$2" in
    major) major=$((major+1)); minor=0; patch=0 ;;
    minor) minor=$((minor+1)); patch=0 ;;
    patch) patch=$((patch+1)) ;;
    *) echo "$1"; return ;;
  esac
  echo "$major.$minor.$patch"
}

# Offener RC (Kern > Stable) als "X.Y.Z N", sonst leer.
pending_rc() {
  local stable rc core
  stable=$(stable_version); rc=$(latest_rc)
  [ -z "$rc" ] && return 0
  core=${rc% *}
  if version_gt "$core" "$stable"; then echo "$rc"; fi
}

auto_channel() {
  local stable; stable=$(stable_version)
  if [ -n "$(pending_rc)" ] || [ "${stable%%.*}" -ge 1 ]; then echo rc; else echo stable; fi
}

next_version() {
  local bump="${1:?BUMP fehlt}" channel="${2:-auto}" stable target pend core n
  stable=$(stable_version)
  [ "$channel" = auto ] && channel=$(auto_channel)
  case "$channel" in
    stable)
      pend=$(pending_rc)
      if [ -z "$pend" ]; then echo "Fehler: Es gibt keinen offenen Release Candidate." >&2; return 1; fi
      core=${pend% *}; n=${pend#* }
      if [ "$(git rev-parse HEAD)" != "$(git rev-list -n1 "v$core-rc.$n")" ]; then
        echo "Fehler: HEAD ist nicht der Commit von v$core-rc.$n. Stable nur ohne Änderung seit dem RC." >&2
        return 1
      fi
      echo "$core"
      ;;
    rc)
      target=$(apply_bump "$stable" "$bump")
      pend=$(pending_rc)
      if [ -n "$pend" ]; then
        core=${pend% *}; n=${pend#* }
        # Offener RC deckt den Sprung ab (Kern >= Ziel): nur RC-Nummer erhöhen.
        if [ "$core" = "$target" ] || version_gt "$core" "$target"; then
          echo "$core-rc.$((n+1))"; return
        fi
      fi
      echo "$target-rc.1"
      ;;
    *) echo "Fehler: unbekannter Kanal $channel" >&2; return 1 ;;
  esac
}

# Stable vor 1.0.0 (kein RC offen): klassischer Sprung auf Basis der Stable-Version.
next_for_auto() {
  local bump="$1" channel; channel=$(auto_channel)
  if [ "$channel" = stable ]; then apply_bump "$(stable_version)" "$bump"; else next_version "${bump/none/patch}" rc; fi
}

case "${1:-}" in bump) ;; *) fetch_tags ;; esac

case "${1:-}" in
  bump) bump_for_ref ;;
  channel) auto_channel ;;
  next)
    ch="${CHANNEL:-auto}"
    if [ "$ch" = auto ]; then next_for_auto "${BUMP:?BUMP fehlt}"; else next_version "${BUMP:-patch}" "$ch"; fi
    ;;
  test)
    next=$(next_for_auto "$(bump_for_ref)")
    if [ -n "${PR_NUMBER:-}" ]; then
      id="pr${PR_NUMBER}"
    else
      id="${GITHUB_SHA:-local}"; id="${id:0:7}"
    fi
    # SemVer: Pre-Release "-test", Build-Metadaten "+prN" (gültig für Fabric Loader und Dateinamen)
    echo "${next}-test+${id}"
    ;;
  *) echo "Aufruf: version.sh bump|channel|next|test" >&2; exit 2 ;;
esac
