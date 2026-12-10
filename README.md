# openWDTT

openWDTT — форк WinDTT, созданный для исправления ошибок и поддержки большего числа ОС и устройств. Проект переносит клиент WireGuard через VK TURN на разные платформы и развивает заменяемые компоненты. Автор форка — **BardOwOeSaLo/r15**. [WinDTT](https://github.com/Mi0card/proxy-turn-vk-windows) · [qWDTT](https://github.com/SpaceNeuroX/proxy-turn-vk-android)

## Тестовые сборки

Тег **v0.5.2** содержит отдельный пакет для каждой собранной ОС и архитектуры. Четыре настольных пакета содержат графический клиент и системный VPN. Остальные 15 архивов содержат консольный транспорт и манифест `transport.OWDTT`. SHA-256 опубликованных файлов приведены в `SHA256SUMS.txt`. Бинарники собраны из `cf32dd9`. Статус стабильного релиза получит версия, работа которой подтверждена на всех заявленных целях. [Пакеты тега](https://github.com/rolipayr15/openWDTT/releases/tag/v0.5.2) · [Настольный CI](https://github.com/rolipayr15/openWDTT/actions/runs/48616046001) · [CI транспорта](https://github.com/rolipayr15/openWDTT/actions/runs/48616045931)

| Система | Настольный клиент | Консольный транспорт |
| --- | --- | --- |
| Windows 10/11 | x64, ARM64 | x86, x64, ARM64 |
| Linux | x64, ARM64. CI на Ubuntu 24.04 | x86, x64, ARMv7, ARM64, RISC-V 64 |
| macOS | Отдельная цель групповой сборки | Intel x64, Apple Silicon |
| FreeBSD | В планах | x64, ARM64 |
| OpenBSD, NetBSD, DragonFly BSD | В планах | x64 |

Для консольных архивов подтверждена компиляция. Минимальные рабочие версии ОС и подключение к VK предстоит подтвердить на устройствах. Метки `386`, `amd64`, `arm` и `arm64` означают x86, x64, ARMv7 и AArch64 соответственно.

## Установка и проверка

- **Windows.** Распакуйте ZIP и запустите основной EXE из той же папки, где лежит `WinDTT-VPN.exe`. При необходимости установите Microsoft Edge WebView2 Runtime. Для системного VPN запустите клиент от администратора. [WebView2](https://developer.microsoft.com/microsoft-edge/webview2/)
- **Linux.** Распакуйте TAR.GZ, выполните `bash install.sh` и запустите `openwdtt`. Установщик использует sudo и ищет pacman, apt-get или dnf. Для ручной установки зависимостей используйте пакеты из таблицы, затем запустите установщик из распакованного архива.
- **Транспорт.** Распакуйте соответствующий архив и выполните `./openwdtt-transport -h` или `openwdtt-transport.exe -h`. Для замены транспорта в настольном клиенте задайте `OPENWDTT_TRANSPORT_MODULE` с путём к `transport.OWDTT`. Модуль должен реализовывать API 1 клиента qWDTT.

| Менеджер пакетов | Зависимости настольного клиента Linux |
| --- | --- |
| APT | `libgtk-3-0 libwebkit2gtk-4.1-0 ca-certificates acl libcap2-bin iproute2` |
| pacman | `gtk3 webkit2gtk-4.1 ca-certificates acl libcap iproute2` |
| DNF | `gtk3 webkit2gtk4.1 ca-certificates acl libcap iproute` |

Для VPN нужен доступный `/dev/net/tun`. На FurrOS и производных Arch установщик выбирает pacman, когда он доступен. Для отчёта о тесте укажите ОС и версию, архитектуру, имя архива, режим VPN или прокси и приложите журнал без секретов, токенов и приватных ключей. [Issues](https://github.com/rolipayr15/openWDTT/issues)

## Сборка из исходников

Нужны Go 1.26 и Bash. Для сборки этой альфы переключитесь на тег `v0.5.2` командой `git checkout v0.5.2`. Из корня репозитория подготовьте локальный слой и установите Wails для графической сборки.

```bash
bash .agent/local/go-client-local/apply.sh
go install github.com/wailsapp/wails/v2/cmd/wails@v2.17.1
```

**Консольный транспорт.** В `go_client` выполните `GOOS=linux GOARCH=arm64 CGO_ENABLED=0 go build -mod=readonly -o openwdtt-transport .`, подставив пару из матрицы CI. Для Windows используйте имя с `.exe`. Для NetBSD и DragonFly добавьте в команду сборки `-modfile="$(bash ../packaging/ports/wireguard-bsd.sh)"`. [Команды сборки транспорта](https://github.com/rolipayr15/openWDTT/blob/v0.5.2/.github/workflows/ports.yml)

**Linux с GUI.** На Ubuntu установите `build-essential pkg-config libgtk-3-dev libwebkit2gtk-4.1-dev`. Используйте нативную машину целевой архитектуры. Из корня репозитория выполните:

```bash
mkdir -p assets/server build/bin
(cd go_client && CGO_ENABLED=0 go build -mod=readonly -o ../wdtt-client.exe .)
(cd server_src && GOOS=linux GOARCH=amd64 CGO_ENABLED=0 go build -mod=readonly -o ../assets/server/wdtt-server .)
(cd systemvpn && CGO_ENABLED=0 go build -mod=readonly -tags with_gvisor -o ../build/bin/WinDTT-VPN .)
wails build -platform "linux/$(go env GOARCH)" -tags webkit2_41 -o WinDTT
```

Для установки собранного пакета подготовьте отдельную папку с `build/bin/WinDTT`, `build/bin/WinDTT-VPN`, файлами из `packaging/linux` и копией `wdtt-client.exe` под именем `openwdtt-transport`.

**Windows с GUI.** Используйте Go для нужной архитектуры, Git Bash, Wails и WebView2. Соберите `go_client` в `wdtt-client.exe` и Linux x64 сервер в `assets/server/wdtt-server`, как выше. Соберите приложение командой `wails build -platform windows/amd64` или `wails build -platform windows/arm64`. Соберите помощник из `systemvpn` с `CGO_ENABLED=0 go build -mod=readonly -tags with_gvisor -o ../build/bin/WinDTT-VPN.exe .`. Положите оба EXE рядом.

**macOS.** Установите Xcode Command Line Tools через `xcode-select --install`. Для универсального GUI workflow собирает транспорт под обе архитектуры, объединяет через `lipo` в `wdtt-client.exe`, встраивает Linux x64 сервер и запускает `wails build -platform darwin/universal`. В этом теге доступны два консольных пакета. [Команды настольного CI](https://github.com/rolipayr15/openWDTT/blob/v0.5.2/.github/workflows/build.yml)

## Планы портирования

| Семейство | Версии, устройства и архитектуры для исследования |
| --- | --- |
| Linux | Debian, Ubuntu, FurrOS, Arch, Fedora, openSUSE, Alpine, Gentoo, NixOS, Void, Slackware. x86, x64, ARMv6/v7, ARM64, RISC-V 64, PowerPC 64 LE, s390x, LoongArch 64, MIPS |
| Мобильный Linux | postmarketOS, Ubuntu Touch, Mobian, PureOS, Droidian, Arch Linux ARM, Sailfish OS, Tizen. ARMv7 и ARM64 |
| BSD | FreeBSD, OpenBSD, NetBSD, DragonFly BSD, MidnightBSD. x64 и ARM64 в первую очередь. x86, ARMv7, RISC-V, PowerPC, SPARC и MIPS по матрице каждой ОС |
| Windows | 95/98/Me и NT 4.0–XP на x86, Vista/7/8/8.1 на x86 и x64, Windows RT 8/8.1 на ARM32, Windows 10/11 на доступных архитектурах. Старые системы потребуют отдельного клиента |
| Android | От 1.0 до 17 с отдельными APK по версии и ABI. Для ранних систем цель — HTTP-прокси. С Android 4.0 доступен API VpnService. Целевые ABI — armeabi-v7a, arm64-v8a, x86 и x86_64 с учётом доступности ABI у конкретной версии |
| Apple | macOS Intel и Apple Silicon, исторический Mac OS X PowerPC. iPhone OS, iOS и iPadOS на ARM32/ARM64 по поколениям, отдельные неподписанные сборки при доступном SDK |
| Unix и другие настольные ОС | illumos, Solaris, AIX, Haiku, GNU Hurd, SerenityOS, Redox, QNX, OS/2 и ArcaOS, ReactOS, FreeDOS, AmigaOS, MorphOS, AROS, RISC OS, Plan 9 и 9front |
| Устройства и современный Web | OpenWrt, ChromeOS, SteamOS, Fuchsia, Raspberry Pi OS, Synology DSM. WebAssembly для интерфейса с внешним транспортом |
| Консоли | Xbox original (x86), Xbox 360 (PowerPC), PlayStation 3 (Cell/PowerPC), PS4 и PS5 (x64). Исследование доступных SDK и сетевых API для homebrew |

Официальные матрицы платформ и ABI помогают сверять доступность архитектур. [Debian Ports](https://www.debian.org/ports/) · [NetBSD Ports](https://wiki.netbsd.org/ports/) · [OpenBSD Platforms](https://www.openbsd.org/plat.html) · [Android ABI](https://developer.android.com/ndk/guides/abis) · [VpnService](https://developer.android.com/reference/android/net/VpnService)
