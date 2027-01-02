#!/bin/bash
# Arma el APK sin firmar. La firma se pone aparte: la llave nunca se sube a este repositorio, que es público.
set -euo pipefail
BT=$(ls -d "$ANDROID_HOME"/build-tools/3[4-6].*.* | grep -v rc | sort -V | tail -1); AJ=$(ls "$ANDROID_HOME"/platforms/android-3[4-6]/android.jar | sort -V | tail -1)
echo "$BT $AJ"; mkdir -p obra/clases obra/dex obra/gen obra/prueba salida
"$BT/aapt2" compile --dir res -o obra/res.zip
"$BT/aapt2" link -o obra/base.apk -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 24 --target-sdk-version 34 --version-code "$(cut -d' ' -f1 VERSION)" --version-name "$(cut -d' ' -f2 VERSION)" --java obra/gen obra/res.zip
javac -source 11 -target 11 -Xlint:-options -encoding UTF-8 -cp "$AJ" -d obra/clases $(find src obra/gen -name '*.java')
"$BT/d8" --release --min-api 24 --lib "$AJ" --output obra/dex $(find obra/clases -name '*.class')
(cd obra/dex && zip -q -j ../base.apk classes.dex)
"$BT/zipalign" -f -p 4 obra/base.apk salida/nubalia-sin-firmar.apk
"$BT/aapt2" dump badging salida/nubalia-sin-firmar.apk | sed -n 1,8p
# prueba de la consulta contra un servidor de mentira
curl -fsSL -o obra/json.jar https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
javac -encoding UTF-8 -cp obra/json.jar -d obra/prueba src/com/nubalia/juego/Consulta.java prueba/Prueba.java && java -cp obra/json.jar:obra/prueba Prueba
