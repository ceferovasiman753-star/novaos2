# Выполняется Magisk при установке
found=0
for p in /product/media /system/media; do
  if [ -f "$p/bootanimation.zip" ]; then
    case $p in
      /product/media) d=$MODPATH/system/product/media ;;
      *) d=$MODPATH/system/media ;;
    esac
    mkdir -p "$d"
    cp "$MODPATH/bootanimation.zip" "$d/bootanimation.zip"
    ui_print "- Boot animation -> $p"
    found=1
    break
  fi
done
if [ $found = 0 ]; then
  mkdir -p "$MODPATH/system/product/media"
  cp "$MODPATH/bootanimation.zip" "$MODPATH/system/product/media/"
  ui_print "- Стандартная анимация не найдена, ставлю в /product/media"
fi
rm -f "$MODPATH/bootanimation.zip"
set_perm_recursive "$MODPATH" 0 0 0755 0644
