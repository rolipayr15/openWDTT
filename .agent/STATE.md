# State — the single source of "now".

Session: 33
Focus: openWDTT Android beta.7 publication
Active: Standard and Lite Android APKs share beta.7 metadata, built and verified from one workflow.
Next: Verify beta.7 against VK Teams on the affected Android 6 device. Desktop connectivity triage and maintenance remain pending.
Blocked: Cloud lacks /dev/net/tun and prior live VK authorization was refused by its network.

## Watch-outs
- Android uses a pinned qWDTT checkout plus packaging/android overlay.
- APK beta uses a separate package ID because previous CI signing keys were temporary.
- Desktop Windows currently has no RAW VPN. Linux RAW and Windows WireGuard require separate verification.
- Config fingerprint is the SSH host key of the deploy target.
