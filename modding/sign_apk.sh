#!/usr/bin/env bash
# sign_apk.sh <unsigned.apk> <signed_out.apk>
# Signs with the AOSP testkey (same cert as the original BL.apk).
# Strategy (each failure is reported as a ::error:: annotation so it is
# readable from the Actions API even when raw logs are unreachable):
#   1. PKCS#12 keystore built from the PEM pair  (classic, stable apksigner flags)
#   2. Raw PEM key + cert                        (--key/--cert)
#   3. Same as 1 but with build-tools 34.0.0 freshly installed via sdkmanager
set -uo pipefail

IN="$1"; OUT="$2"
HERE="$(cd "$(dirname "$0")" && pwd)"
KEY="$HERE/signing/testkey_pkcs8.pem"
CERT="$HERE/signing/testkey.x509.pem"
BT="${BUILD_TOOLS:-}"
SDKROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"

ann() { echo "::warning file=modding/sign_apk.sh::$1"; }
err() { echo "::error file=modding/sign_apk.sh::$1"; }

if [ -z "$BT" ] || [ ! -x "$BT/apksigner" ]; then
  err "BUILD_TOOLS='$BT' has no executable apksigner"
  exit 2
fi
ann "apksigner path: $BT/apksigner"
"$BT/apksigner" version 2>&1 | head -3 | while IFS= read -r l; do ann "apksigner version: $l"; done
java -version 2>&1 | head -1 | while IFS= read -r l; do ann "java: $l"; done
ls -la "$IN" 2>&1 | while IFS= read -r l; do ann "input: $l"; done

P12=/tmp/bl_testkey.p12
if ! openssl pkcs12 -export -inkey "$KEY" -in "$CERT" -out "$P12" -passout pass:android -name bltestkey 2>/tmp/p12err; then
  err "openssl pkcs12 export failed:"; head -5 /tmp/p12err | while IFS= read -r l; do err "p12err: $l"; done
  exit 2
fi
ann "pkcs12 keystore created at $P12"

try_sign() {
  local desc="$1"; shift
  local out rc=0
  out="$("$BT/apksigner" sign "$@" --out "$OUT" "$IN" 2>&1)" || rc=$?
  if [ "$rc" -eq 0 ] && [ -s "$OUT" ]; then
    ann "SIGN OK via $desc"
    return 0
  fi
  err "SIGN FAIL via $desc (rc=$rc)"
  printf '%s\n' "$out" | head -30 | while IFS= read -r l; do err "apksigner: $l"; done
  rm -f "$OUT"
  return 1
}

if try_sign "pkcs12 keystore" --ks "$P12" --ks-pass pass:android --ks-key-alias bltestkey --key-pass pass:android; then
  exit 0
fi

if try_sign "pem key+cert" --key "$KEY" --cert "$CERT"; then
  exit 0
fi

SDKM="$(find "$SDKROOT/cmdline-tools" -name sdkmanager -type f 2>/dev/null | head -1)"
if [ -n "$SDKM" ]; then
  ann "last resort: installing build-tools;34.0.0 via $SDKM"
  yes 2>/dev/null | "$SDKM" --install "build-tools;34.0.0" >/dev/null 2>&1
  BT34="$SDKROOT/build-tools/34.0.0"
  if [ -x "$BT34/apksigner" ]; then
    BT="$BT34"
    ann "now using $BT/apksigner"
    if try_sign "build-tools 34 + pkcs12" --ks "$P12" --ks-pass pass:android --ks-key-alias bltestkey --key-pass pass:android; then
      exit 0
    fi
  else
    err "sdkmanager ran but $BT34/apksigner missing"
  fi
else
  err "no sdkmanager found under $SDKROOT/cmdline-tools"
fi

err "all signing attempts failed"
exit 1
