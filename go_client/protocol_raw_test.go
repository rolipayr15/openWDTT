package main

import (
	"net"
	"testing"
	"time"
)

func TestRawConfigSkipsUnrelatedPackets(t *testing.T) {
	client, server := net.Pipe()
	defer client.Close()
	defer server.Close()
	go func() {
		defer server.Close()
		_, _ = server.Write([]byte{keepaliveByte})
		_, _ = server.Write([]byte("RAWCONF:10.1.0.2|1.1.1.1|1280"))
	}()
	result, err := readRawConfigResponse(client, time.Second)
	if err != nil || result != "RAWCONF:10.1.0.2|1.1.1.1|1280" {
		t.Fatalf("reply = %q, err = %v", result, err)
	}
}
