#!/usr/bin/env bash
set -euo pipefail

# Build a release APK for Snikket Android, sign it if unsigned, and install it on a connected Android device.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

FLAVOR="conversationsFree"
DEVICE_SERIAL="${DEVICE_SERIAL:-}"
SKIP_BUILD=false
LAUNCH_APP=true
APP_ID="org.snikket.android"
LAUNCH_ACTIVITY="eu.siacs.conversations.ui.ConversationActivity"

KEYSTORE="${KEYSTORE:-$HOME/.android/debug.keystore}"
KEY_ALIAS="${KEY_ALIAS:-androiddebugkey}"
KS_PASS="${KS_PASS:-pass:android}"
KEY_PASS="${KEY_PASS:-pass:android}"

usage() {
    cat <<EOF
Usage: $(basename "$0") [options]

Builds a release APK, aligns & signs it if unsigned, installs it on a connected phone, and launches the app.

Options:
  -s, --serial <serial>     ADB device serial (auto-detected; prefers USB if USB + wireless both connected)
  --flavor <name>           Gradle flavor to build (default: conversationsFree)
  --skip-build              Skip Gradle build and install the latest existing release APK
  --no-launch               Install without launching the app afterwards
  --keystore <path>         Keystore for signing unsigned APKs (default: ~/.android/debug.keystore)
  --alias <name>            Key alias (default: androiddebugkey)
  --ks-pass <spec>          Keystore password spec for apksigner (default: pass:android)
  --key-pass <spec>         Key password spec for apksigner (default: pass:android)
  -h, --help                Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        -s|--serial)
            DEVICE_SERIAL="$2"
            shift 2
            ;;
        --flavor)
            FLAVOR="$2"
            shift 2
            ;;
        --skip-build)
            SKIP_BUILD=true
            shift
            ;;
        --no-launch)
            LAUNCH_APP=false
            shift
            ;;
        --keystore)
            KEYSTORE="$2"
            shift 2
            ;;
        --alias)
            KEY_ALIAS="$2"
            shift 2
            ;;
        --ks-pass)
            KS_PASS="$2"
            shift 2
            ;;
        --key-pass)
            KEY_PASS="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "Error: unknown option '$1'" >&2
            usage >&2
            exit 1
            ;;
    esac
done

# 1. Locate JDK (prefer existing JAVA_HOME, then Android Studio JBR, then PATH)
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ]]; then
    for candidate in \
        "$HOME/.local/share/JetBrains/Toolbox/apps/android-studio/jbr" \
        "/opt/android-studio/jbr" \
        "/usr/lib/jvm/java-21-openjdk" \
        "/usr/lib/jvm/default"; do
        if [[ -x "$candidate/bin/java" ]]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    export PATH="$JAVA_HOME/bin:$PATH"
elif ! command -v java >/dev/null 2>&1; then
    echo "Error: Java not found. Set JAVA_HOME to a JDK 21+ installation." >&2
    exit 1
fi

# 2. Locate Android SDK, adb, and build-tools
ANDROID_SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ADB="${ADB:-}"
if [[ -z "$ADB" ]]; then
    if command -v adb >/dev/null 2>&1; then
        ADB="$(command -v adb)"
    elif [[ -x "$ANDROID_SDK/platform-tools/adb" ]]; then
        ADB="$ANDROID_SDK/platform-tools/adb"
    else
        echo "Error: adb not found. Set ANDROID_HOME or add platform-tools to PATH." >&2
        exit 1
    fi
fi

BUILD_TOOLS_DIR=""
if [[ -d "$ANDROID_SDK/build-tools" ]]; then
    BUILD_TOOLS_DIR="$(find "$ANDROID_SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
fi

# 3. Resolve connected ADB device
if [[ -z "$DEVICE_SERIAL" ]]; then
    mapfile -t ONLINE_DEVICES < <("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')
    if [[ ${#ONLINE_DEVICES[@]} -eq 0 ]]; then
        echo "Error: no authorized Android devices connected." >&2
        echo "Connect your phone via USB or wireless ADB and accept the USB debugging prompt." >&2
        exit 1
    elif [[ ${#ONLINE_DEVICES[@]} -eq 1 ]]; then
        DEVICE_SERIAL="${ONLINE_DEVICES[0]}"
    else
        # Prefer a direct USB serial over wireless/mDNS entries (adb-* or host:port)
        mapfile -t USB_DEVICES < <(printf '%s\n' "${ONLINE_DEVICES[@]}" | grep -Ev '^(adb-|.*:[0-9]+$)' || true)
        if [[ ${#USB_DEVICES[@]} -eq 1 ]]; then
            DEVICE_SERIAL="${USB_DEVICES[0]}"
            echo "Multiple ADB connections detected; preferring USB device: $DEVICE_SERIAL"
        else
            echo "Error: multiple Android devices connected. Pass one with -s <serial>:" >&2
            printf '  %s\n' "${ONLINE_DEVICES[@]}" >&2
            exit 1
        fi
    fi
fi

DEVICE_MODEL="$("$ADB" -s "$DEVICE_SERIAL" shell getprop ro.product.model | tr -d '\r')"
DEVICE_ABI="$("$ADB" -s "$DEVICE_SERIAL" shell getprop ro.product.cpu.abi | tr -d '\r')"
echo "Target device: ${DEVICE_MODEL:-Unknown} ($DEVICE_SERIAL, ABI: ${DEVICE_ABI:-unknown})"

# 4. Build release APK
FLAVOR_CAP="$(tr '[:lower:]' '[:upper:]' <<< "${FLAVOR:0:1}")${FLAVOR:1}"
GRADLE_TASK="assemble${FLAVOR_CAP}Release"

if [[ "$SKIP_BUILD" == false ]]; then
    echo "==> Building :$GRADLE_TASK ..."
    (cd "$PROJECT_ROOT" && ./gradlew "$GRADLE_TASK" --console=plain)
fi

APK_DIR="$PROJECT_ROOT/build/outputs/apk/$FLAVOR/release"
if [[ ! -d "$APK_DIR" ]]; then
    echo "Error: APK output directory not found: $APK_DIR" >&2
    exit 1
fi

find_apk() {
    local abi="$1"
    local signed unsigned
    signed="$(find "$APK_DIR" -maxdepth 1 -type f -name "*-${abi}-release.apk" | sort | tail -n 1 || true)"
    if [[ -n "$signed" ]]; then
        echo "$signed"
        return 0
    fi
    unsigned="$(find "$APK_DIR" -maxdepth 1 -type f -name "*-${abi}-release-unsigned.apk" | sort | tail -n 1 || true)"
    if [[ -n "$unsigned" ]]; then
        echo "$unsigned"
        return 0
    fi
    return 1
}

SOURCE_APK=""
if [[ -n "$DEVICE_ABI" ]]; then
    SOURCE_APK="$(find_apk "$DEVICE_ABI" || true)"
fi
if [[ -z "$SOURCE_APK" ]]; then
    SOURCE_APK="$(find_apk "universal" || true)"
fi
if [[ -z "$SOURCE_APK" ]]; then
    echo "Error: no matching release APK found in $APK_DIR for ABI '${DEVICE_ABI}' or 'universal'." >&2
    exit 1
fi

echo "Selected APK: $(basename "$SOURCE_APK")"

# 5. Zipalign and sign if unsigned
INSTALL_APK="$SOURCE_APK"
TMP_DIR=""
cleanup() {
    if [[ -n "$TMP_DIR" && -d "$TMP_DIR" ]]; then
        rm -rf "$TMP_DIR"
    fi
}
trap cleanup EXIT

if [[ "$SOURCE_APK" == *-unsigned.apk ]]; then
    if [[ -z "$BUILD_TOOLS_DIR" || ! -x "$BUILD_TOOLS_DIR/zipalign" || ! -x "$BUILD_TOOLS_DIR/apksigner" ]]; then
        echo "Error: Android SDK build-tools (zipalign/apksigner) not found under $ANDROID_SDK/build-tools." >&2
        exit 1
    fi
    if [[ ! -f "$KEYSTORE" ]]; then
        echo "Error: keystore not found at $KEYSTORE (pass --keystore or configure signing.properties)." >&2
        exit 1
    fi

    TMP_DIR="$(mktemp -d)"
    ALIGNED_APK="$TMP_DIR/aligned.apk"
    SIGNED_APK="$APK_DIR/$(basename "${SOURCE_APK%-unsigned.apk}")-signed.apk"

    echo "==> Aligning & signing APK with $(basename "$KEYSTORE") ..."
    "$BUILD_TOOLS_DIR/zipalign" -p -f 4 "$SOURCE_APK" "$ALIGNED_APK"
    "$BUILD_TOOLS_DIR/apksigner" sign \
        --ks "$KEYSTORE" \
        --ks-key-alias "$KEY_ALIAS" \
        --ks-pass "$KS_PASS" \
        --key-pass "$KEY_PASS" \
        --out "$SIGNED_APK" \
        "$ALIGNED_APK"
    rm -f "${SIGNED_APK}.idsig"
    INSTALL_APK="$SIGNED_APK"
fi

# 6. Install on phone
echo "==> Installing $(basename "$INSTALL_APK") on $DEVICE_SERIAL ..."
"$ADB" -s "$DEVICE_SERIAL" install -r "$INSTALL_APK"

# 7. Launch app
if [[ "$LAUNCH_APP" == true ]]; then
    echo "==> Launching $APP_ID ..."
    "$ADB" -s "$DEVICE_SERIAL" shell am start -n "$APP_ID/$LAUNCH_ACTIVITY"
fi

echo "Done!"
