#!/usr/bin/env bash
# Compila meme-stickers.apk sin Gradle: aapt2 + javac + d8 + zipalign + apksigner.
# Reutiliza el toolchain de ../musse-quest/toolchain si existe; si no, descarga
# un toolchain mínimo (JDK 17 + platform 34 + build-tools 34) en ./toolchain.
# La clave de firma vive en ./signing (no la compartas ni la borres: sin ella
# no se pueden instalar actualizaciones encima).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="${OUT:-$ROOT/../your_files/meme-stickers.apk}"
mkdir -p "$(dirname "$OUT")"

if [ -x "$ROOT/../musse-quest/toolchain/jdk/bin/javac" ]; then
  TC="$ROOT/../musse-quest/toolchain"
else
  TC="$ROOT/toolchain"
  mkdir -p "$TC"
  if [ ! -x "$TC/jdk/bin/javac" ]; then
    echo "Descargando JDK 17 (Temurin)…"
    curl -fsSL -o "$TC/jdk.tar.gz" \
      "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
    mkdir -p "$TC/jdk" && tar xzf "$TC/jdk.tar.gz" -C "$TC/jdk" --strip-components=1
  fi
  SDK_TMP="$TC/android-sdk"
  if [ ! -f "$SDK_TMP/platforms/android-34/android.jar" ]; then
    echo "Descargando platform android-34…"
    curl -fsSL -o "$TC/plat.zip" \
      "https://dl.google.com/android/repository/platform-34-ext7_r03.zip"
    mkdir -p "$SDK_TMP/platforms" && unzip -qo "$TC/plat.zip" -d "$SDK_TMP/platforms"
  fi
  if [ ! -x "$SDK_TMP/build-tools/34.0.0/aapt2" ]; then
    echo "Descargando build-tools 34…"
    curl -fsSL -o "$TC/bt.zip" \
      "https://dl.google.com/android/repository/build-tools_r34-linux.zip"
    mkdir -p "$SDK_TMP/build-tools/34.0.0" "$TC/bt-tmp"
    unzip -qo "$TC/bt.zip" -d "$TC/bt-tmp"
    cp -r "$TC/bt-tmp/android-14/." "$SDK_TMP/build-tools/34.0.0/"
  fi
fi
export JAVA_HOME="$TC/jdk" PATH="$TC/jdk/bin:$PATH"
SDK="$TC/android-sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"

# --- Clave de firma (se genera una sola vez; consérvala para actualizar) ---
mkdir -p "$ROOT/signing"
if [ ! -f "$ROOT/signing/keystore.jks" ]; then
  head -c 48 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 32 > "$ROOT/signing/keystore.pass"
  echo >> "$ROOT/signing/keystore.pass"
  chmod 600 "$ROOT/signing/keystore.pass"
  keytool -genkeypair -keystore "$ROOT/signing/keystore.jks" -alias memestickers \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass:file "$ROOT/signing/keystore.pass" \
    -keypass:file "$ROOT/signing/keystore.pass" \
    -dname "CN=Z, O=Z, C=ES" >/dev/null
  chmod 600 "$ROOT/signing/keystore.jks"
  echo "Keystore nuevo creado en signing/ (no lo compartas ni lo borres)."
fi

# --- Compilación ---
rm -rf "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex"
mkdir -p "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$ROOT/build/res.zip"
"$BT/aapt2" link -o "$ROOT/build/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" --java "$ROOT/build/gen" "$ROOT/build/res.zip"
# shellcheck disable=SC2046
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$ROOT/build/classes" \
  $(find "$ROOT/src" "$ROOT/build/gen" -name '*.java')
# shellcheck disable=SC2046
"$BT/d8" --release --min-api 26 --lib "$ANDROID_JAR" --output "$ROOT/build/dex" \
  $(find "$ROOT/build/classes" -name '*.class')
(cd "$ROOT/build/dex" && zip -q "$ROOT/build/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$ROOT/build/unsigned.apk" "$ROOT/build/aligned.apk"
KS_PASS="$(cat "$ROOT/signing/keystore.pass")"
export KS_PASS
"$BT/apksigner" sign --ks "$ROOT/signing/keystore.jks" --ks-key-alias memestickers \
  --min-sdk-version 26 --v1-signing-enabled false --v2-signing-enabled true \
  --v3-signing-enabled true --ks-pass env:KS_PASS --key-pass env:KS_PASS \
  --out "$OUT" "$ROOT/build/aligned.apk"
"$BT/apksigner" verify --verbose --min-sdk-version 26 "$OUT" | head -8
echo "OK: $OUT"
sha256sum "$OUT"; ls -lh "$OUT"
