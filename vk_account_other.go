//go:build !windows

package main

import (
	"context"
	"errors"
)

const vkAccountSupported = false

func openVKAccountWebView(context.Context, string) (string, error) {
	return "", errors.New("вход в аккаунт VK доступен в Windows")
}
