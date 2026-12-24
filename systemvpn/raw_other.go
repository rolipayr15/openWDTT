//go:build !linux

package main

import "errors"

func runRaw() error { return errors.New("RAW VPN requires Linux") }
