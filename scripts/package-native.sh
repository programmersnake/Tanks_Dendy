#!/usr/bin/env bash
set -euo pipefail

# Builds a standalone native desktop installer (.dmg on macOS, .deb on Linux, or app-image)
# with a custom stripped JRE via JDK 25 jlink + jpackage.
#
# Usage:
#   ./scripts/package-native.sh [version]
# Environment overrides:
#   MVN_BIN       - path to mvn executable (defaults to "mvn")
#   PACKAGE_TYPE  - dmg | pkg | deb | rpm | app-image (auto-detected by OS if unset)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "${PROJECT_ROOT}"

MVN_CMD="${MVN_BIN:-mvn}"
RAW_VERSION="${1:-${APP_VERSION:-1.0.0}}"
# Strip leading 'v' and any '-SNAPSHOT' suffix so macOS/Linux jpackage accepts MAJOR.MINOR.PATCH
CLEAN_VERSION="$(echo "${RAW_VERSION#v}" | sed -E 's/-.*$//')"
if [[ ! "${CLEAN_VERSION}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    CLEAN_VERSION="${CLEAN_VERSION}.0"
fi

if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/jpackage" ]]; then
    JPACKAGE_BIN="${JAVA_HOME}/bin/jpackage"
else
    JPACKAGE_BIN="jpackage"
fi

OS_NAME="$(uname -s)"
if [[ -z "${PACKAGE_TYPE:-}" ]]; then
    case "${OS_NAME}" in
        Darwin*) PACKAGE_TYPE="dmg" ;;
        Linux*)  PACKAGE_TYPE="deb" ;;
        *)       PACKAGE_TYPE="app-image" ;;
    esac
fi

echo "==> [1/3] Building modular JAR & staging runtime modules (version ${CLEAN_VERSION})..."
"${MVN_CMD}" -B clean package -Pjpackage-prep -DskipTests

MODS_DIR="${PROJECT_ROOT}/target/jpackage-mods"
DIST_DIR="${PROJECT_ROOT}/target/dist"
rm -rf "${DIST_DIR}"
mkdir -p "${DIST_DIR}"

# Remove empty (<2 KB) classifier-less OpenJFX parent stub JARs so jlink sees only platform modules
find "${MODS_DIR}" -name 'javafx-*.jar' -size -2k -delete

# Copy the compiled modular application JAR into the module path
cp "${PROJECT_ROOT}"/target/Tanks_Dendi-*.jar "${MODS_DIR}/"

EXTRA_ARGS=()
if [[ "${OS_NAME}" == "Linux"* && "${PACKAGE_TYPE}" == "deb" ]]; then
    EXTRA_ARGS+=(--linux-package-name "tanks-dendy" --linux-shortcut)
fi

echo "==> [2/3] Running jpackage (--type ${PACKAGE_TYPE})..."
"${JPACKAGE_BIN}" \
    --type "${PACKAGE_TYPE}" \
    --name "Tanks Dendy" \
    --app-version "${CLEAN_VERSION}" \
    --vendor "Tanks Dendy" \
    --description "Retro 8-bit Battle City / Tanks 1990 Arcade Game (1P, 2P Co-op, 30 Stages & Editor)" \
    --dest "${DIST_DIR}" \
    --module-path "${MODS_DIR}" \
    --module "com.dkostin.dendy/com.dkostin.dendy.TanksApplication" \
    --add-modules "ch.qos.logback.classic" \
    --java-options "--enable-native-access=javafx.graphics" \
    ${EXTRA_ARGS[@]+"${EXTRA_ARGS[@]}"}

echo "==> [3/3] Native package created in ${DIST_DIR}:"
ls -lh "${DIST_DIR}"
