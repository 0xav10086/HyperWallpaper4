#!/system/bin/sh
# Run as root on the phone:
#   su -c sh /sdcard/Download/wallpaper4/apply.sh
# Expects pre-sized files in /sdcard/Download/wallpaper4/.
set -e
SRC=/sdcard/Download/wallpaper4
DST=/data/system/theme_magic/users/0/wallpaper/image
cp "$SRC/inner_home.jpg" "$DST/wallpaper4_inner_home.jpg"
cp "$SRC/inner_lock.jpg" "$DST/wallpaper4_inner_lock.jpg"
cp "$SRC/outer_home.jpg" "$DST/wallpaper4_outer_home.jpg"
cp "$SRC/outer_lock.jpg" "$DST/wallpaper4_outer_lock.jpg"
chown system:system "$DST"/wallpaper4_*.jpg
chmod 644 "$DST"/wallpaper4_*.jpg
am force-stop com.miui.miwallpaper
echo "applied"
