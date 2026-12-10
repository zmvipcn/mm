#!/usr/bin/env bash
# Build a production-signed Android release APK (or pass extra ace args,
# e.g. `scripts/build-android.sh --debug`).
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${APP_DIR}"

if [[ -f /etc/profile.d/arkuix.sh ]]; then
  # shellcheck disable=SC1091
  source /etc/profile.d/arkuix.sh
fi

bash "${APP_DIR}/scripts/prepare-signing.sh"

if [[ $# -eq 0 ]]; then
  set -- --release --target-platform arm64
fi

ace build apk "$@"

APK="$(find "${APP_DIR}/.arkui-x/android/app/build/outputs/apk" -name '*.apk' -newermt '-10 minutes' 2>/dev/null | head -n 1 || true)"
if [[ -n "${APK}" ]]; then
  echo "[build] apk: ${APK}"
fi
