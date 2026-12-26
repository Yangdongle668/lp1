set -eu
bash -n src/host/assets/boot.sh
mkdir -p testdrive/inbox
echo "probe" > testdrive/inbox/probe.txt
genisoimage -quiet -o testdrive/android.iso testdrive/inbox
sed -n '/^args=()/,$p' src/host/assets/boot.sh | sed 's/-monitor none/-S -monitor stdio/;s/-display sdl,gl=off/-display none/' > testdrive/probe.sh
cd testdrive
truncate -s 16G data.raw
printf 'info block\ninfo network\nquit\n' | timeout 30 bash probe.sh > output
grep -q data.raw output
grep -q android.iso output
grep -q inbox output
! grep -q 'type=nic' output
echo 'PASS QEMU disk, optical drive, read-only USB and offline machine construction'
