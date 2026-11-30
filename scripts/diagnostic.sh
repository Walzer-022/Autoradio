#!/usr/bin/env bash
# Diagnostic complet d'un autoradio Android (chinois) via ADB.
# Usage :  ./diagnostic.sh            (USB)
#          ./diagnostic.sh 192.168.43.50   (Wi-Fi, IP de l'autoradio)
# Produit un dossier rapport_AAAAMMJJ_HHMM/ avec tout ce qu'il faut pour analyser.

set -u
command -v adb >/dev/null || { echo "ADB introuvable. Installe 'platform-tools' (Android SDK)."; exit 1; }

if [ $# -ge 1 ]; then
  adb connect "$1:5555" || adb connect "$1"
fi

adb wait-for-device
OUT="rapport_$(date +%Y%m%d_%H%M)"
mkdir -p "$OUT"
s() { adb shell "$@" 2>&1; }

echo "== Collecte en cours dans $OUT/ =="

{
  echo "### Modèle / firmware"
  for p in ro.product.manufacturer ro.product.model ro.product.board ro.board.platform \
           ro.build.version.release ro.build.version.sdk ro.build.display.id ro.build.date \
           ro.fota.version ro.build.fytmanufacturer sys.fyt.platform ro.mtc.version \
           persist.sys.mcu.version ro.product.cpu.abi; do
    printf '%-32s %s\n' "$p" "$(s getprop $p | tr -d '\r')"
  done
  echo; echo "### Uptime / charge";  s uptime
  echo; echo "### Mémoire";           s cat /proc/meminfo | head -5
  echo; echo "### Stockage";          s df -h
  echo; echo "### Températures"
  s 'for z in /sys/class/thermal/thermal_zone*; do echo "$(cat $z/type 2>/dev/null): $(cat $z/temp 2>/dev/null)"; done'
  echo; echo "### Batterie / alimentation"; s dumpsys battery
  echo; echo "### Réseau";            s ip addr; s dumpsys wifi | grep -iE "Wi-Fi is|mWifiInfo" | head
  echo; echo "### Bluetooth";         s dumpsys bluetooth_manager | head -40
  echo; echo "### Audio (sorties)";   s dumpsys audio | grep -iE "stream|device|volume" | head -40
  echo; echo "### GPS";               s dumpsys location | head -40
  echo; echo "### USB";               s ls /sys/bus/usb/devices/ ; s lsusb 2>/dev/null
  echo; echo "### Top processus";     s top -b -n 1 | head -25
} > "$OUT/resume.txt"

s pm list packages -f            > "$OUT/applis.txt"
s getprop                        > "$OUT/getprop.txt"
s dumpsys activity processes     > "$OUT/processus.txt"
adb logcat -d -v time            > "$OUT/logcat.txt" 2>&1
adb logcat -d -b crash -v time   > "$OUT/crashs.txt" 2>&1
s dmesg                          > "$OUT/dmesg.txt"
s ls /data/anr/ /data/tombstones/ > "$OUT/anr_tombstones_liste.txt"
s screencap -p /sdcard/diag.png && adb pull /sdcard/diag.png "$OUT/ecran.png" >/dev/null

echo
echo "== Problèmes détectés rapidement =="
grep -ciE "FATAL EXCEPTION|ANR in" "$OUT/logcat.txt" | xargs -I{} echo "Crashs/ANR dans logcat : {}"
grep -E "FATAL EXCEPTION|ANR in" -A2 "$OUT/logcat.txt" | grep -oE "Process: [^,]+|ANR in [^ ]+" | sort | uniq -c | sort -rn | head
echo
cat "$OUT/resume.txt" | sed -n '1,20p'
echo
echo "Terminé. Envoie-moi le dossier $OUT (ou au moins resume.txt, crashs.txt et logcat.txt)."
