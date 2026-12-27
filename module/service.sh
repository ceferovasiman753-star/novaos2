#!/system/bin/sh
MODDIR=${0%/*}
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 5; done
rm -f "$MODDIR/boot_count"
# 0.2: включаем overlay и параллельную анимацию элементов
sleep 10
cmd overlay enable --user 0 app.nova.overlay
for s in window_animation_scale transition_animation_scale animator_duration_scale; do
  settings put global $s 1.0
done
