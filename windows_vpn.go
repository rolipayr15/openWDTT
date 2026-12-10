package main

import (
	"bufio"
	"encoding/json"
	"errors"
	"io"
	"net/netip"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"
)

type windowsVPNProcess struct {
	owner *exec.Cmd
	cmd   *exec.Cmd
	stdin io.WriteCloser
	done  chan struct{}
}

const linuxInstallDir = "/usr/local/lib/windtt"

func (a *App) WindowsVPNSupported() bool {
	return runtime.GOOS == "windows" || runtime.GOOS == "linux"
}

func (a *App) VPNEnabledByDefault() bool { return runtime.GOOS == "linux" }

func (a *App) vpnExecutable() string {
	if runtime.GOOS == "linux" {
		return filepath.Join(linuxInstallDir, "WinDTT-VPN")
	}
	return filepath.Join(a.baseDir, "WinDTT-VPN.exe")
}

func (a *App) vpnPrerequisite() string {
	switch runtime.GOOS {
	case "linux":
		if _, err := exec.LookPath(a.vpnExecutable()); err != nil {
			return "Системный VPN требует установки WinDTT. Запустите bash install.sh из архива релиза."
		}
		if _, err := os.Stat("/dev/net/tun"); err != nil {
			return "Устройство /dev/net/tun недоступно. Проверьте поддержку TUN в Linux."
		}
	case "windows":
		if _, err := os.Stat(a.vpnExecutable()); err != nil {
			return "WinDTT-VPN.exe не найден. Распакуйте оба EXE из ZIP релиза в одну папку."
		}
		if !vpnHasAdministrator() {
			return "Для системного VPN запустите WinDTT от имени администратора."
		}
	default:
		return "Системный VPN доступен в Windows и Linux."
	}
	return ""
}

func (a *App) startWindowsVPN(owner *exec.Cmd, conf string, relayIPs []netip.Addr) error {
	// A single WireGuard peer identity must not be used by both engines.
	StopWGTunnel()
	cfg := a.getCfg()
	if a.ruleset != nil && needsDownloadedRulesets(cfg.Rulesets) {
		if err := a.ruleset.EnsureLoaded(); err != nil {
			return errors.New("не удалось загрузить правила маршрутизации VPN")
		}
	}
	appExe, err := os.Executable()
	if err != nil {
		return errors.New("не удалось определить путь WinDTT")
	}
	options, err := buildWindowsVPN(conf, cfg, a.ruleset, a.clientExe, appExe, relayIPs)
	if err != nil {
		return err
	}
	return a.startVPNHelper(owner, "probe", options)
}

func (a *App) startRawVPN(owner *exec.Cmd, config, socket string, relays []netip.Addr) error {
	if len(relays) == 0 {
		return errors.New("не удалось определить физический адрес TURN")
	}
	StopWGTunnel()
	return a.startVPNHelper(owner, "raw", vpnObject{"config": config, "socket": socket, "relays": relays})
}

func (a *App) startVPNHelper(owner *exec.Cmd, mode string, options vpnObject) error {
	a.vpnMu.Lock()
	defer a.vpnMu.Unlock()
	a.tunnelMu.Lock()
	current := a.tunnelProc == owner && a.tunnelRunning && a.vpnStopping != owner
	a.tunnelMu.Unlock()
	if !current {
		return errors.New("подключение уже остановлено")
	}
	if a.windowsVPN != nil {
		return errors.New("предыдущий сеанс VPN ещё работает")
	}

	cmd := exec.Command(a.vpnExecutable(), mode)
	cmd.SysProcAttr = sysProcAttr()
	stdout, err := cmd.StdoutPipe()
	if err != nil {
		return err
	}
	stdin, err := cmd.StdinPipe()
	if err != nil {
		_ = stdout.Close()
		return err
	}
	if err := cmd.Start(); err != nil {
		_ = stdin.Close()
		_ = stdout.Close()
		return err
	}
	p := &windowsVPNProcess{owner: owner, cmd: cmd, stdin: stdin, done: make(chan struct{})}
	ready := make(chan struct{}, 1)
	go func() {
		scan := bufio.NewScanner(stdout)
		for scan.Scan() {
			switch scan.Text() {
			case "VPN_READY":
				select {
				case ready <- struct{}{}:
				default:
				}
			case "VPN_PROBE_OK":
				a.log("Системный VPN: контрольный сайт отвечает по HTTPS.", "success")
			case "VPN_PROBE_DNS":
				a.log("Системный VPN: контрольный DNS-запрос не прошёл.", "warn")
			case "VPN_PROBE_TLS":
				a.log("Системный VPN: не удалось установить защищённое HTTPS-соединение.", "warn")
			case "VPN_PROBE_TCP":
				a.log("Системный VPN: контрольный сервер недоступен по TCP.", "warn")
			case "VPN_PROBE_HTTP":
				a.log("Системный VPN: HTTPS-сервер вернул неожиданный ответ.", "warn")
			}
		}
	}()
	go func() {
		_ = cmd.Wait()
		close(p.done)
	}()
	sent := make(chan error, 1)
	go func() { sent <- json.NewEncoder(stdin).Encode(options) }()
	timer := time.NewTimer(20 * time.Second)
	defer timer.Stop()
	select {
	case err := <-sent:
		if err != nil {
			p.stop()
			return errors.New("не удалось передать настройки сетевому адаптеру")
		}
	case <-timer.C:
		p.stop()
		return errors.New("VPN-адаптер не принял настройки за 20 секунд")
	}
	select {
	case <-p.done:
		return errors.New("сетевой модуль не смог запустить системный адаптер")
	case <-timer.C:
		p.stop()
		return errors.New("VPN-адаптер не запустился за 20 секунд")
	case <-ready:
	}
	a.windowsVPN = p
	go func() {
		<-p.done
		a.vpnMu.Lock()
		unexpected := a.windowsVPN == p
		if unexpected {
			a.windowsVPN = nil
		}
		a.vpnMu.Unlock()
		if unexpected {
			a.log("Системный VPN завершился. Системные маршруты возвращаются в обычный режим.", "error")
			_ = p.owner.Process.Kill()
		}
	}()
	return nil
}

func (p *windowsVPNProcess) stop() {
	_ = p.stdin.Close()
	select {
	case <-p.done:
	case <-time.After(5 * time.Second):
		_ = p.cmd.Process.Kill()
		<-p.done
	}
}

func (a *App) stopWindowsVPN(owner *exec.Cmd) {
	a.vpnMu.Lock()
	defer a.vpnMu.Unlock()
	if p := a.windowsVPN; p != nil && p.owner == owner {
		a.windowsVPN = nil
		p.stop()
	}
}

func relayAddressFromLog(line string) (netip.Addr, bool) {
	for _, prefix := range []string{"TURN UDP (", "TURN TCP ("} {
		if _, rest, ok := strings.Cut(line, prefix); ok {
			address, _, _ := strings.Cut(rest, ")")
			endpoint, err := netip.ParseAddrPort(address)
			return endpoint.Addr().Unmap(), err == nil
		}
	}
	return netip.Addr{}, false
}
