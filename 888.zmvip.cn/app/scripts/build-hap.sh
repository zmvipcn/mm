#!/usr/bin/env bash
# Build a HarmonyOS/OpenHarmony HAP. Note: signing requires a HarmonyOS
# signingConfigs profile (p12 + p7b provision) in build-profile.json5; without
# it the produced HAP is unsigned.
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${APP_DIR}"

if [[ -f /etc/profile.d/arkuix.sh ]]; then
  # shellcheck disable=SC1091
  source /etc/profile.d/arkuix.sh
fi

if [[ $# -eq 0 ]]; then
  set -- --debug
fi

ace build hap "$@"

HAP="$(find "${APP_DIR}/entry/build" -name '*.hap' -newermt '-10 minutes' 2>/dev/null | head -n 1 || true)"
if [[ -n "${HAP}" ]]; then
  echo "[build] hap: ${HAP}"
fi
