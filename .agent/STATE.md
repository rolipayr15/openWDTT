# State — the single source of "now".

Session: 30
Focus: openWDTT Android Bypass LAN and desktop connectivity triage
Active: Android overlay adds an independent IPv4 LAN switch to RAW and WireGuard route calculation.
Next: Verify Bypass LAN on GrapheneOS and reproduce Linux/Windows connection failures with fresh platform logs. Maintenance due.
Blocked: Cloud lacks /dev/net/tun and prior live VK authorization was refused by its network.

## Watch-outs
- Android uses a pinned qWDTT checkout plus packaging/android overlay.
- APK beta uses a separate package ID because previous CI signing keys were temporary.
- Desktop Windows currently has no RAW VPN. Linux RAW and Windows WireGuard require separate verification.
- Config fingerprint is the SSH host key of the deploy target.
