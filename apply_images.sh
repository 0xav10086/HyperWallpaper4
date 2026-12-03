#!/usr/bin/env bash
# Prepare four screen-sized images and push them to the wallpaper service.
# Usage:
#   ./apply_images.sh inner_home.jpg inner_lock.jpg outer_home.jpg outer_lock.jpg
# Sizes:
#   inner: 1916x2160
#   outer: 1080x2520
set -euo pipefail

if [ "$#" -ne 4 ]; then
    echo "usage: $0 inner_home inner_lock outer_home outer_lock" >&2
    exit 1
fi

INNER_HOME="$1"
INNER_LOCK="$2"
OUTER_HOME="$3"
OUTER_LOCK="$4"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/images"

mkdir -p "$OUT"
magick "$INNER_HOME" -auto-orient -resize 1916x2160^ -gravity center -extent 1916x2160 -quality 92 "$OUT/inner_home.jpg"
magick "$INNER_LOCK" -auto-orient -resize 1916x2160^ -gravity center -extent 1916x2160 -quality 92 "$OUT/inner_lock.jpg"
magick "$OUTER_HOME" -auto-orient -resize 1080x2520^ -gravity center -extent 1080x2520 -quality 92 "$OUT/outer_home.jpg"
magick "$OUTER_LOCK" -auto-orient -resize 1080x2520^ -gravity center -extent 1080x2520 -quality 92 "$OUT/outer_lock.jpg"

adb shell mkdir -p /sdcard/Download/wallpaper4
adb push "$OUT/inner_home.jpg" "$OUT/inner_lock.jpg" "$OUT/outer_home.jpg" "$OUT/outer_lock.jpg" /sdcard/Download/wallpaper4/ >/dev/null

adb shell su -c '
DST=/data/system/theme_magic/users/0/wallpaper/image
cp /sdcard/Download/wallpaper4/inner_home.jpg $DST/wallpaper4_inner_home.jpg
cp /sdcard/Download/wallpaper4/inner_lock.jpg $DST/wallpaper4_inner_lock.jpg
cp /sdcard/Download/wallpaper4/outer_home.jpg $DST/wallpaper4_outer_home.jpg
cp /sdcard/Download/wallpaper4/outer_lock.jpg $DST/wallpaper4_outer_lock.jpg
chown system:system $DST/wallpaper4_*.jpg
chmod 644 $DST/wallpaper4_*.jpg
'

adb shell am force-stop com.miui.miwallpaper
echo "done; wallpaper service restarted"
