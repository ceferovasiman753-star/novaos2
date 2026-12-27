# Собирает overlay и Nova Island. Нужен Android SDK (есть в GitHub Actions)
set -euo pipefail
cd "$(dirname "$0")"
BT=$(ls -d $ANDROID_HOME/build-tools/* | sort -V | tail -1)
AJ=$ANDROID_HOME/platforms/android-34/android.jar
[ -f "$AJ" ] || AJ=$(ls -d $ANDROID_HOME/platforms/*/android.jar | sort -V | tail -1)
rm -rf tmp && mkdir -p tmp/classes tmp/dex dist
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass android -keypass android -alias a \
  -keyalg RSA -validity 10000 -dname CN=nova
sign(){ $BT/zipalign -f 4 "$1" tmp/a.apk; $BT/apksigner sign --ks key.jks --ks-pass pass:android --out "$2" tmp/a.apk; }
V="--min-sdk-version 31 --target-sdk-version 34"
$BT/aapt2 compile --dir overlay/res -o tmp/res.zip
$BT/aapt2 link -o tmp/o.apk --manifest overlay/AndroidManifest.xml -I $AJ $V tmp/res.zip
mkdir -p module/system/product/overlay
sign tmp/o.apk module/system/product/overlay/NovaOverlay.apk
$BT/aapt2 link -o tmp/i.apk --manifest island/AndroidManifest.xml -I $AJ $V
javac -encoding utf-8 -source 8 -target 8 -classpath $AJ -d tmp/classes island/src/app/nova/island/*.java
$BT/d8 --lib $AJ --min-api 31 --output tmp/dex $(find tmp/classes -name '*.class')
zip -q -j tmp/i.apk tmp/dex/classes.dex
sign tmp/i.apk tmp/NovaIsland.apk
bash build.sh
cp tmp/NovaIsland.apk dist/
