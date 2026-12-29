# State — the single source of "now".

Session: 31
Focus: Android 6 TLS trust and VPN service shutdown
Active: Android 6 beta.5 bundles current CA roots for Go and uses the API 23 foreground-service stop overload.
Next: Verify beta.5 against VK Teams on the affected Android 6 device. Desktop connectivity triage and maintenance remain pending.
Blocked: Cloud lacks /dev/net/tun and prior live VK authorization was refused by its network.

## Watch-outs
- Android uses a pinned qWDTT checkout plus packaging/android overlay.
- APK beta uses a separate package ID because previous CI signing keys were temporary.
- Desktop Windows currently has no RAW VPN. Linux RAW and Windows WireGuard require separate verification.
- Config fingerprint is the SSH host key of the deploy target.
