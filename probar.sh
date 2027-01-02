#!/bin/bash
# Comprueba la firma e instala el APK en un Android de prueba
set -uo pipefail
A=firmado/nubalia.apk; BT=$(ls -d "$ANDROID_HOME"/build-tools/3[4-6].*.* | grep -v rc | sort -V | tail -1); S=salida
{ "$BT/apksigner" verify --verbose --print-certs $A 2>&1; "$BT/zipalign" -c -p 4 $A && echo "alineado bien"; } | tee $S/prueba.txt
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules >/dev/null; sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
M="$ANDROID_HOME/cmdline-tools/latest/bin"; I="system-images;android-34;google_apis;x86_64"; yes | timeout 400 "$M/sdkmanager" "$I" emulator platform-tools >/dev/null 2>&1
export ANDROID_AVD_HOME="$HOME/.android/avd"; mkdir -p "$ANDROID_AVD_HOME"
echo no | "$M/avdmanager" create avd -n t -k "$I" -d pixel_6 --force 2>&1 | tail -3 >> $S/prueba.txt; ls "$ANDROID_AVD_HOME" >> $S/prueba.txt; export PATH="$ANDROID_HOME/platform-tools:$PATH"
"$ANDROID_HOME/emulator/emulator" -avd t -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -memory 3072 >/tmp/emu.log 2>&1 &
timeout 240 adb wait-for-device; for i in $(seq 90); do [ "$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 15
foto(){ timeout 40 adb exec-out screencap -p > "$S/$1.png"; }
{ echo "--- instalar"; timeout 120 adb install -r $A 2>&1; timeout 20 adb logcat -c; timeout 90 adb shell am start -W -n com.nubalia.juego/.Principal; } | tee -a $S/prueba.txt
sleep 45; foto 1-inicio; timeout 20 adb shell input tap 540 1900; sleep 2; foto 2-toque; timeout 20 adb shell input keyevent 4; sleep 3; foto 3-atras; timeout 20 adb shell input keyevent 3; sleep 2; timeout 20 adb shell input swipe 540 1900 540 500; sleep 4; foto 4-icono
{ echo "--- avisos"; timeout 20 adb shell pm grant com.nubalia.juego android.permission.POST_NOTIFICATIONS; timeout 20 adb shell dumpsys package com.nubalia.juego | grep -E "POST_NOTIF|Vigia" ; } >> $S/prueba.txt
{ echo "--- registro"; timeout 40 adb logcat -d | grep -iE "AndroidRuntime|chromium.*(CONSOLE|ERR)|FATAL|com.nubalia" | tail -40; timeout 30 adb shell dumpsys package com.nubalia.juego | grep -E "versionName|targetSdk|minSdk"; timeout 20 adb shell dumpsys jobscheduler com.nubalia.juego | grep -iE "Vigia|PERIODIC" | head -4; } >> $S/prueba.txt
timeout 20 adb emu kill; pkill -f qemu; echo fin >> $S/prueba.txt; tail -15 /tmp/emu.log >> $S/prueba.txt; exit 0
