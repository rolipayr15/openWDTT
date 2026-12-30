#!/usr/bin/env bash
set -euo pipefail

# The userspace WireGuard device uses the Unix IPC status constants even
# when the client configures the device in-process and opens no IPC socket.
wireguard=$(go list -m -f '{{.Dir}}' golang.zx2c4.com/wireguard)
dir=$(mktemp -d)
cp -R "$wireguard" "$dir/wireguard"
chmod u+w "$dir/wireguard/ipc" "$dir/wireguard/ipc/uapi_unix.go"
sed -i '1s/$/ || netbsd || dragonfly/' "$dir/wireguard/ipc/uapi_unix.go"
cp go.mod "$dir/ports.mod"
cp go.sum "$dir/ports.sum"
go mod edit -modfile="$dir/ports.mod" -replace="golang.zx2c4.com/wireguard=$dir/wireguard"
printf '%s\n' "$dir/ports.mod"
