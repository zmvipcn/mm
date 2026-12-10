#!/usr/bin/env bash
# Generate .arkui-x/android/signing.properties (gitignored) from the
# repository-level keys/android-signing.env so Gradle can sign release APKs
# without committing any secrets.
set -euo pipefail

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REPO_ROOT="$(cd "${APP_DIR}/../.." && pwd)"
ENV_FILE="${REPO_ROOT}/keys/android-signing.env"

if [[ ! -f "${ENV_FILE}" ]]; then
  echo "[signing] missing ${ENV_FILE}" >&2
  exit 1
fi

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

KEYSTORE="${ANDROID_KEYSTORE:?ANDROID_KEYSTORE not set in ${ENV_FILE}}"
if [[ "${KEYSTORE}" != /* ]]; then
  KEYSTORE="${REPO_ROOT}/${KEYSTORE}"
fi

if [[ ! -f "${KEYSTORE}" ]]; then
  echo "[signing] missing keystore: ${KEYSTORE}" >&2
  exit 1
fi

OUT_DIR="${APP_DIR}/.arkui-x/android"
OUT="${OUT_DIR}/signing.properties"

cat > "${OUT}" <<EOF
storeFile=${KEYSTORE}
storePassword=${ANDROID_STORE_PASSWORD:-}
keyAlias=${ANDROID_KEY_ALIAS:-}
keyPassword=${ANDROID_KEY_PASSWORD:-}
EOF

chmod 600 "${OUT}"
echo "[signing] wrote ${OUT}"
