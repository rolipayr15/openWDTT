package main

import (
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
)

// Transport modules implement the existing qWDTT subprocess flags and pipe protocol.
func transportModule(path string) (string, error) {
	raw, err := os.ReadFile(path)
	if err != nil {
		return "", err
	}
	var spec struct {
		API        int
		Kind       string
		Executable string
	}
	if err = json.Unmarshal(raw, &spec); err != nil {
		return "", err
	}
	if spec.API != 1 || spec.Kind != "transport" || !filepath.IsLocal(spec.Executable) {
		return "", fmt.Errorf("invalid openWDTT transport module")
	}
	return filepath.Abs(filepath.Join(filepath.Dir(path), spec.Executable))
}
