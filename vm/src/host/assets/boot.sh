#!/data/data/com.termux/files/usr/bin/bash
set -eu
umask 077
if [ "$(id -u)" = 0 ]; then echo "Please use regular Termux, not root."; exit 1; fi
mkdir -p "$HOME/lp1vm/inbox"
cd "$HOME/lp1vm"
test -r android.iso || { echo "Missing ~/lp1vm/android.iso"; exit 1; }
command -v termux-x11 >/dev/null
command -v qemu-system-x86_64 >/dev/null
if [ ! -e data.raw ]; then truncate -s 16G data.raw; fi
export DISPLAY=:7
if [ ! -S "$TMPDIR/.X11-unix/X7" ]; then
    termux-x11 :7 -nolisten tcp &
    sleep 3
fi
am start -n com.termux.x11/com.termux.x11.MainActivity || true
args=()
if [ -n "$(ls -A inbox)" ]; then
    args+=(-drive "file=fat:./inbox,format=raw,if=none,id=inbox,readonly=on" -device usb-storage,drive=inbox)
fi
exec qemu-system-x86_64 -name LP1-VM -machine pc -accel tcg,thread=multi -cpu max -smp 2 -m 2048 \
    -drive file=data.raw,format=raw,if=ide,index=0 -cdrom android.iso -boot order=cd,menu=on \
    -nic none -monitor none -serial none -vga std -device usb-ehci -device usb-tablet \
    -display sdl,gl=off -rtc base=utc "${args[@]}"
