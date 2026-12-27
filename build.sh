#!/usr/bin/env bash
# Работает и в Termux, и в GitHub Actions
set -euo pipefail
cd "$(dirname "$0")"
. ./config.sh

IM=$(command -v magick || command -v convert)
FONT=""
for f in /system/fonts/Roboto-Regular.ttf /usr/share/fonts/truetype/dejavu/DejaVuSans.ttf; do
  [ -f "$f" ] && FONT="$f" && break
done
[ -n "$FONT" ] || { echo "Не найден шрифт"; exit 1; }

rm -rf out dist && mkdir -p out/anim/part0 out/module dist
# 40 кадров: название плавно загорается и гаснет
for i in $(seq 0 39); do
  d=$(( i < 20 ? i : 39 - i ))
  "$IM" -size 540x540 xc:black -font "$FONT" -pointsize 72 \
    -fill "gray($(( 30 + d * 70 / 19 ))%)" -gravity center \
    -annotate 0 "$NAME" "PNG24:out/anim/part0/$(printf %03d "$i").png"
done
printf '540 540 30\np 0 0 part0\n' > out/anim/desc.txt
# bootanimation.zip обязательно без сжатия (-0)
(cd out/anim && zip -q -r -0 ../module/bootanimation.zip desc.txt part0)

cp -r module/* out/module/
cat > out/module/module.prop <<P
id=novaos
name=$NAME
version=$VERSION
versionCode=2
author=me
description=$NAME prototype: boot animation and build name
P
cat > out/module/system.prop <<P
ro.build.display.id=$NAME $VERSION
ro.novaos.version=$VERSION
P
(cd out/module && zip -q -r "../../dist/$NAME-$VERSION.zip" .)
echo "Готово: dist/$NAME-$VERSION.zip"
