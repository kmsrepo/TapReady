#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/tmp/android-sdk}; BT="$SDK/build-tools/36.0.0"; J="$SDK/platforms/android-35/android.jar"
A=${AAPT2:-$BT/aapt2}; out=../build; mkdir -p "$out/classes" "$out/dex"
"$A" compile --dir res -o "$out/res.zip"
"$A" link --java "$out/generated" -I "$J" --manifest AndroidManifest.xml "$out/res.zip" -o "$out/unsigned.apk"
javac --release 11 -encoding UTF-8 -cp "$J" -d "$out/classes" MainActivity.java Discovery.java "$out/generated/local/nfc/tapready/R.java"
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$J" --min-api 28 --output "$out/dex" "$out/classes/local/nfc/tapready/"*.class
python3 - "$out" <<'PY'
import zipfile,sys
p=sys.argv[1]
with zipfile.ZipFile(p+'/unsigned.apk','a') as z:z.write(p+'/dex/classes.dex','classes.dex',compress_type=zipfile.ZIP_DEFLATED)
PY
if [ ! -f "$out/local.p12" ]; then
  umask 077; head -c 24 /dev/urandom | base64 > "$out/keypass"
  keytool -genkeypair -keystore "$out/local.p12" -storepass:file "$out/keypass" -alias tapready -keyalg RSA -keysize 3072 -validity 3650 -dname 'CN=TapReady Local Build' -noprompt
fi
java -jar "$BT/lib/apksigner.jar" sign --ks "$out/local.p12" --ks-pass "file:$out/keypass" --out "$out/TapReady.apk" "$out/unsigned.apk"
java -jar "$BT/lib/apksigner.jar" verify --verbose "$out/TapReady.apk"
"$A" dump permissions "$out/TapReady.apk"
