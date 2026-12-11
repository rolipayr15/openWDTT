package main

import "testing"

func TestResolveTunnelTransport(t *testing.T) {
	tests := []struct {
		peer, selected, want string
	}{
		{"example.test:56002", "", "direct"},
		{"[2001:db8::1]:56002", "auto", "direct"},
		{"example.test:56000", "auto", "dtls"},
		{"example.test:56002", "dtls", "dtls"},
		{"example.test:57002", "direct", "direct"},
		{"example.test", "auto", "dtls"},
		{"example.test:56003", "raw", "raw"},
		{"example.test:56003", "unknown", ""},
	}
	for _, tc := range tests {
		mode, ok := resolveTunnelTransport(tc.peer, tc.selected)
		if mode != tc.want || ok != (tc.want != "") {
			t.Errorf("resolveTunnelTransport(%q, %q) = %q, %t; want %q", tc.peer, tc.selected, mode, ok, tc.want)
		}
	}
}

func TestStartupLogsDoNotMarkTunnelReady(t *testing.T) {
	app := &App{}
	for _, line := range []string{
		"[КЛИЕНТ] ═══════════════════════════════════════",
		"[КЛИЕНТ] Слушаю: 127.0.0.1:9000 | Пир: example.test:56002",
		"[ДИАГ] ═══ Проверка соединения (автоматически) ═══",
	} {
		if _, level := app.classifyLine(line); level == "success" {
			t.Errorf("pre-connection log marked as a success: %q", line)
		}
	}
}

func TestRawServerAddress(t *testing.T) {
	for input, want := range map[string]string{
		"example.test":        "example.test:56003",
		"example.test:56000":  "example.test:56003",
		"example.test:56002":  "example.test:56003",
		"example.test:56003":  "example.test:56003",
		"example.test:57003":  "example.test:57003",
		"[2001:db8::1]:56002": "[2001:db8::1]:56003",
		"2001:db8::1":         "[2001:db8::1]:56003",
	} {
		got, err := rawServerAddress(input)
		if got != want || err != nil {
			t.Errorf("rawServerAddress(%q) = %q, %v; want %q", input, got, err, want)
		}
	}
	for _, input := range []string{"", "example.test:0", "example.test:bogus", "[::1]:65536"} {
		if _, err := rawServerAddress(input); err == nil {
			t.Errorf("rawServerAddress(%q) accepted invalid address", input)
		}
	}
}
