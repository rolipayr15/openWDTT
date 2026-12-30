package main

import (
	"bufio"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/netip"
	"os"
	"strconv"
	"strings"
	"time"

	"github.com/sagernet/sing-tun"
	"github.com/sagernet/sing/common/control"
	"github.com/sagernet/sing/common/logger"
	"golang.org/x/sys/unix"
)

func runRaw() error {
	input := bufio.NewReader(os.Stdin)
	line, err := input.ReadBytes('\n')
	if err != nil {
		return err
	}
	var request struct {
		Config string
		Socket string
		Relays []netip.Addr
	}
	if err := json.Unmarshal(line, &request); err != nil {
		return err
	}
	parts := strings.Split(request.Config, "|")
	if len(parts) != 3 || len(request.Relays) == 0 {
		return fmt.Errorf("invalid RAW settings")
	}
	address, err := netip.ParseAddr(parts[0])
	if err != nil || !address.Is4() {
		return fmt.Errorf("invalid RAW IPv4 address")
	}
	mtu, err := strconv.ParseUint(parts[2], 10, 32)
	if err != nil || mtu < 576 || mtu > 9000 {
		return fmt.Errorf("invalid RAW MTU")
	}

	finder := control.NewDefaultInterfaceFinder()
	if err := finder.Update(); err != nil {
		return err
	}
	network, err := tun.NewNetworkUpdateMonitor(logger.NOP())
	if err != nil {
		return err
	}
	defer network.Close()
	if err := network.Start(); err != nil {
		return err
	}
	monitor, err := tun.NewDefaultInterfaceMonitor(network, logger.NOP(), tun.DefaultInterfaceMonitorOptions{InterfaceFinder: finder})
	if err != nil {
		return err
	}
	defer monitor.Close()
	if err := monitor.Start(); err != nil {
		return err
	}

	options := tun.Options{
		Name: "WinDTT", MTU: uint32(mtu),
		Inet4Address: []netip.Prefix{netip.PrefixFrom(address, 32)},
		AutoRoute:    true, StrictRoute: true, IPRoute2TableIndex: 21617, IPRoute2RuleIndex: 21650,
		InterfaceFinder: finder, InterfaceMonitor: monitor,
	}
	for _, relay := range request.Relays {
		if relay.Is4() {
			options.Inet4RouteExcludeAddress = append(options.Inet4RouteExcludeAddress, netip.PrefixFrom(relay, 32))
		}
	}
	for _, value := range strings.Split(parts[1], ",") {
		if dns, err := netip.ParseAddr(strings.TrimSpace(value)); err == nil && dns.Is4() {
			options.DNSAddress = append(options.DNSAddress, dns)
		}
	}
	if len(options.DNSAddress) == 0 {
		options.DNSMode = "disabled"
	}
	device, err := tun.New(options)
	if err != nil {
		return err
	}
	defer device.Close()

	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()
	go func() { _, _ = io.Copy(io.Discard, input); cancel() }()
	if err := device.Start(); err != nil {
		return err
	}
	packet, err := connectRaw(ctx, request.Socket)
	if err != nil {
		return err
	}
	defer packet.Close()
	go func() { _, _ = io.CopyBuffer(device, packet, make([]byte, mtu)); cancel() }()
	go func() { _, _ = io.CopyBuffer(packet, device, make([]byte, mtu)); cancel() }()
	fmt.Println("VPN_READY")
	go func() {
		if result := probeWindowsInternet(ctx); ctx.Err() == nil {
			fmt.Println(result)
		}
	}()
	<-ctx.Done()
	return nil
}

// Send one end of a packet socket to the existing qWDTT TUN descriptor receiver.
func connectRaw(ctx context.Context, path string) (*os.File, error) {
	pair, err := unix.Socketpair(unix.AF_UNIX, unix.SOCK_SEQPACKET|unix.SOCK_CLOEXEC, 0)
	if err != nil {
		return nil, err
	}
	defer unix.Close(pair[1])
	if err := unix.SetNonblock(pair[0], true); err != nil {
		unix.Close(pair[0])
		return nil, err
	}
	ctx, cancel := context.WithTimeout(ctx, 10*time.Second)
	defer cancel()
	for {
		conn, err := (&net.Dialer{}).DialContext(ctx, "unix", path)
		if err == nil {
			uc := conn.(*net.UnixConn)
			_ = uc.SetWriteDeadline(time.Now().Add(time.Second))
			_, _, err = uc.WriteMsgUnix([]byte{0}, unix.UnixRights(pair[1]), nil)
			_ = uc.Close()
			if err == nil {
				return os.NewFile(uintptr(pair[0]), "raw-packets"), nil
			}
			unix.Close(pair[0])
			return nil, err
		}
		select {
		case <-ctx.Done():
			unix.Close(pair[0])
			return nil, ctx.Err()
		case <-time.After(100 * time.Millisecond):
		}
	}
}
