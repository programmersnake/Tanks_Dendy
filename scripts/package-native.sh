#!/usr/bin/env bash
set -euo pipefail

# Builds a portable standalone desktop application (jpackage --type app-image)
# with a custom bundled Java 25 runtime and packages it into a ready-to-run .zip archive:
#   - macOS : target/dist/TanksDendy-macOS-<version>.zip  (extract -> TanksDendy-macOS.app)
#   - Linux : target/dist/TanksDendy-Linux-<version>.zip  (extract -> TanksDendy-Linux/bin/TanksDendy)
#
# Usage:
#   ./scripts/package-native.sh [version]
# Environment overrides:
#   MVN_BIN - path to mvn executable (defaults to "mvn")

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "${PROJECT_ROOT}"

MVN_CMD="${MVN_BIN:-mvn}"
RAW_VERSION="${1:-${APP_VERSION:-1.0.0}}"
# Strip leading 'v' and any '-SNAPSHOT' suffix so jpackage receives clean numeric version (e.g. 1.0 -> 1.0.0)
CLEAN_VERSION="$(echo "${RAW_VERSION#v}" | sed -E 's/-.*$//')"
if [[ "${CLEAN_VERSION}" =~ ^[0-9]+$ ]]; then
    CLEAN_VERSION="${CLEAN_VERSION}.0.0"
elif [[ "${CLEAN_VERSION}" =~ ^[0-9]+\.[0-9]+$ ]]; then
    CLEAN_VERSION="${CLEAN_VERSION}.0"
fi

if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/jpackage" ]]; then
    JPACKAGE_BIN="${JAVA_HOME}/bin/jpackage"
else
    JPACKAGE_BIN="jpackage"
fi

OS_NAME="$(uname -s)"
APP_NAME="TanksDendy"
EXTRA_ARGS=()

case "${OS_NAME}" in
    Darwin*)
        ICON_PATH="${PROJECT_ROOT}/packaging/icons/icon.icns"
        OUTPUT_NAME="TanksDendy-macOS"
        EXTRA_ARGS+=(--mac-package-identifier "com.dkostin.tanksdendy")
        ;;
    *)
        ICON_PATH="${PROJECT_ROOT}/packaging/icons/icon.png"
        OUTPUT_NAME="TanksDendy-Linux"
        ;;
esac

echo "==> [1/4] Building modular JAR & staging runtime modules (version ${CLEAN_VERSION})..."
"${MVN_CMD}" -B clean package -Pjpackage-prep -DskipTests

MODS_DIR="${PROJECT_ROOT}/target/jpackage-mods"
DIST_DIR="${PROJECT_ROOT}/target/dist"
rm -rf "${DIST_DIR}"
mkdir -p "${DIST_DIR}"

# Remove empty (<2 KB) classifier-less OpenJFX parent stub JARs so jlink sees only platform modules
find "${MODS_DIR}" -name 'javafx-*.jar' -size -2k -delete

# Copy the compiled modular application JAR into the module path
cp "${PROJECT_ROOT}"/target/Tanks_Dendi-*.jar "${MODS_DIR}/"

echo "==> [2/4] Running jpackage (--type app-image)..."
"${JPACKAGE_BIN}" \
    --type "app-image" \
    --name "${APP_NAME}" \
    --app-version "${CLEAN_VERSION}" \
    --vendor "Tanks Dendy" \
    --description "Retro 8-bit Battle City / Tanks 1990 Arcade Game (1P, 2P Co-op, 30 Stages & Editor)" \
    --dest "${DIST_DIR}" \
    --module-path "${MODS_DIR}" \
    --module "com.dkostin.dendy/com.dkostin.dendy.TanksApplication" \
    --add-modules "ch.qos.logback.classic" \
    --java-options "--enable-native-access=javafx.graphics" \
    --icon "${ICON_PATH}" \
    ${EXTRA_ARGS[@]+"${EXTRA_ARGS[@]}"}

echo "==> [3/4] Smoke-checking generated native launcher & creating portable .zip archive..."
cd "${DIST_DIR}"
ZIP_NAME="${OUTPUT_NAME}-${CLEAN_VERSION}.zip"

if [[ "${OS_NAME}" == "Darwin"* ]]; then
    mv "${APP_NAME}.app" "${OUTPUT_NAME}.app"
    test -x "${OUTPUT_NAME}.app/Contents/MacOS/${APP_NAME}"
    # ditto preserves macOS .app bundle symlinks inside Contents/runtime cleanly
    ditto -c -k --keepParent "${OUTPUT_NAME}.app" "${ZIP_NAME}"
else
    mv "${APP_NAME}" "${OUTPUT_NAME}"
    test -x "${OUTPUT_NAME}/bin/${APP_NAME}"
    zip -ryq "${ZIP_NAME}" "${OUTPUT_NAME}"
fi

echo "==> [4/4] Portable release archive ready: ${DIST_DIR}/${ZIP_NAME}"
ls -lh "${DIST_DIR}/${ZIP_NAME}"
