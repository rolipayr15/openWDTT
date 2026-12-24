#!/usr/bin/env bash
set -euo pipefail

src=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if (( EUID != 0 )); then
  exec sudo -- bash "$src/install.sh"
fi
if [[ ! ${SUDO_UID:-} =~ ^[1-9][0-9]*$ ]] || ! getent passwd "$SUDO_UID" >/dev/null; then
  echo 'Запустите bash install.sh из обычной учётной записи с доступом к sudo.' >&2
  exit 1
fi

case "$(uname -m)" in
  x86_64) machine=3e00 ;;
  aarch64) machine=b700 ;;
  *) echo 'WinDTT требует Linux x86_64 или ARM64.' >&2; exit 1 ;;
esac
for name in WinDTT WinDTT-VPN openwdtt-transport; do
  if [[ ! -f "$src/$name" ]] ||
     [[ $(od -An -tx1 -N 6 "$src/$name" | tr -d ' \n') != 7f454c460201 ]] ||
     [[ $(od -An -tx1 -j 18 -N 2 "$src/$name" | tr -d ' \n') != "$machine" ]]; then
    echo "$name отсутствует или архив собран для другой архитектуры." >&2
    exit 1
  fi
done

if command -v pacman >/dev/null; then
  pacman -S --needed --noconfirm gtk3 webkit2gtk-4.1 ca-certificates acl libcap iproute2
elif command -v apt-get >/dev/null; then
  apt-get update
  apt-get install -y libgtk-3-0 libwebkit2gtk-4.1-0 ca-certificates acl libcap2-bin iproute2
elif command -v dnf >/dev/null; then
  dnf install -y gtk3 webkit2gtk4.1 ca-certificates acl libcap iproute
else
  echo 'Проверяем уже установленные библиотеки и сетевые инструменты.'
fi
for tool in setfacl setcap ip ldd; do
  command -v "$tool" >/dev/null || { echo "Для установки требуется $tool." >&2; exit 1; }
done
libs=$(ldd "$src/WinDTT") || { echo 'Системный загрузчик не поддерживает эту сборку.' >&2; exit 1; }
if [[ "$libs" == *"not found"* ]]; then
  echo "$libs" >&2
  exit 1
fi

if [[ ! -c /dev/net/tun ]] && command -v modprobe >/dev/null; then
  modprobe tun || true
fi
if [[ ! -c /dev/net/tun ]]; then
  echo 'Нет /dev/net/tun. Включите поддержку TUN в ядре или предоставьте устройство контейнеру.' >&2
  exit 1
fi

dest=/usr/local/lib/windtt
install -d -m 0755 "$dest" /usr/local/bin /usr/local/share/applications
stage=$(mktemp -d "$dest/.install.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT
install -m 0755 "$src/WinDTT" "$stage/WinDTT"
install -m 0700 "$src/WinDTT-VPN" "$stage/WinDTT-VPN"
setfacl -m "u:$SUDO_UID:rx" "$stage/WinDTT-VPN"
setcap cap_net_admin,cap_net_raw=ep "$stage/WinDTT-VPN"
install -m 0755 "$src/openwdtt-transport" "$stage/openwdtt-transport"
install -m 0644 "$src/transport.OWDTT" "$stage/transport.OWDTT"
mv -fT "$stage/openwdtt-transport" "$dest/openwdtt-transport"
mv -fT "$stage/transport.OWDTT" "$dest/transport.OWDTT"
mv -fT "$stage/WinDTT-VPN" "$dest/WinDTT-VPN"
mv -fT "$stage/WinDTT" "$dest/WinDTT"
ln -sfn "$dest/WinDTT" /usr/local/bin/windtt
ln -sfn "$dest/WinDTT" /usr/local/bin/openwdtt

cat > "$stage/windtt.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=openWDTT
Comment=WireGuard over VK TURN
Exec=/usr/local/bin/windtt
Icon=network-vpn
Terminal=false
Categories=Network;
DESKTOP
install -m 0644 "$stage/windtt.desktop" /usr/local/share/applications/windtt.desktop
echo 'WinDTT установлен. Запустите windtt или откройте WinDTT из меню приложений.'
