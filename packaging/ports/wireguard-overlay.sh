#!/usr/bin/env bash
set -euo pipefail

# The userspace WireGuard device uses the Unix IPC status constants even
# when the client configures the device in-process and opens no IPC socket.
wireguard=$(go list -m -f '{{.Dir}}' golang.zx2c4.com/wireguard)
dir=$(mktemp -d)
source_file="$wireguard/ipc/uapi_unix.go"
sed '1s/$/ || netbsd || dragonfly/' "$source_file" > "$dir/uapi_unix.go"
printf '{"Replace":{"%s":"%s"}}\n' "$source_file" "$dir/uapi_unix.go" > "$dir/overlay.json"
printf '%s\n' "$dir/overlay.json"
