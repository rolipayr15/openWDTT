package main

import (
	"context"
	"net"
	"os"
	"path/filepath"
	"testing"
	"time"

	"golang.org/x/sys/unix"
)

func TestRawPacketDescriptor(t *testing.T) {
	path := filepath.Join(t.TempDir(), "raw.sock")
	listener, err := net.ListenUnix("unix", &net.UnixAddr{Name: path, Net: "unix"})
	if err != nil {
		t.Fatal(err)
	}
	defer listener.Close()
	_ = listener.SetDeadline(time.Now().Add(time.Second))

	packet, err := connectRaw(context.Background(), path)
	if err != nil {
		t.Fatal(err)
	}
	defer packet.Close()
	conn, err := listener.AcceptUnix()
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close()
	_ = conn.SetDeadline(time.Now().Add(time.Second))
	data := make([]byte, 1)
	control := make([]byte, unix.CmsgSpace(4))
	_, n, _, _, err := conn.ReadMsgUnix(data, control)
	if err != nil {
		t.Fatal(err)
	}
	messages, err := unix.ParseSocketControlMessage(control[:n])
	if err != nil || len(messages) != 1 {
		t.Fatalf("control messages: %v, %v", messages, err)
	}
	fd, err := unix.ParseUnixRights(&messages[0])
	if err != nil || len(fd) != 1 {
		t.Fatalf("received descriptors: %v, %v", fd, err)
	}
	peer := os.NewFile(uintptr(fd[0]), "transport")
	defer peer.Close()
	_ = packet.SetReadDeadline(time.Now().Add(time.Second))
	for _, payload := range []string{"first IP packet", "second IP packet"} {
		if _, err := peer.Write([]byte(payload)); err != nil {
			t.Fatal(err)
		}
	}
	buf := make([]byte, 64)
	for _, want := range []string{"first IP packet", "second IP packet"} {
		n, err := packet.Read(buf)
		if err != nil || string(buf[:n]) != want {
			t.Fatalf("packet %q, want %q (%v)", buf[:n], want, err)
		}
	}
}
