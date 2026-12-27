#!/system/bin/sh
# Защита от bootloop: 2 неудачные загрузки -> модуль отключается
MODDIR=${0%/*}
n=$(cat "$MODDIR/boot_count" 2>/dev/null || echo 0)
n=$((n + 1))
if [ "$n" -ge 3 ]; then
  touch "$MODDIR/disable"
  rm -f "$MODDIR/boot_count"
  sync
  reboot
fi
echo "$n" > "$MODDIR/boot_count"
sync
