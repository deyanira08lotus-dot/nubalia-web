#!/bin/bash
# Comprueba la firma e instala el APK en un Android de prueba
set -uo pipefail
A=firmado/nubalia.apk; BT=$(ls -d "$ANDROID_HOME"/build-tools/3[4-6].*.* | grep -v rc | sort -V | tail -1); S=salida
{ "$BT/apksigner" verify --verbose --print-certs $A 2>&1; "$BT/zipalign" -c -p 4 $A && echo "alineado bien"; } | tee $S/prueba.txt
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules >/dev/null; sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
M="$ANDROID_HOME/cmdline-tools/latest/bin"; I="system-images;android-34;google_apis;x86_64"; yes | "$M/sdkmanager" "$I" emulator platform-tools >/dev/null 2>&1
echo no | "$M/avdmanager" create avd -n t -k "$I" -d pixel_6 --force >/dev/null; export PATH="$ANDROID_HOME/platform-tools:$PATH"
"$ANDROID_HOME/emulator/emulator" -avd t -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -memory 3072 >/tmp/emu.log 2>&1 &
timeout 240 adb wait-for-device; for i in $(seq 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 15
foto(){ adb exec-out screencap -p > "$S/$1.png"; }
{ echo "--- instalar"; adb install -r $A 2>&1; adb logcat -c; adb shell am start -W -n com.nubalia.juego/.Principal; } | tee -a $S/prueba.txt
sleep 45; foto 1-inicio; adb shell input tap 540 1900; sleep 2; foto 2-toque; adb shell input keyevent 4; sleep 3; foto 3-atras; adb shell input keyevent 3; sleep 2; foto 4-icono
{ echo "--- registro"; adb logcat -d | grep -iE "AndroidRuntime|chromium.*(CONSOLE|ERR)|FATAL|com.nubalia" | tail -40; adb shell dumpsys package com.nubalia.juego | grep -E "versionName|targetSdk|minSdk" ; } >> $S/prueba.txt
adb emu kill || true
