package main

import (
	"embed"
	"log"
	"os"
	"path/filepath"
	goruntime "runtime"

	"github.com/wailsapp/wails/v2"
	"github.com/wailsapp/wails/v2/pkg/options"
	"github.com/wailsapp/wails/v2/pkg/options/assetserver"
	"github.com/wailsapp/wails/v2/pkg/options/windows"
)

//go:embed frontend
var assets embed.FS

// wdtt-client.exe вшивается при сборке через go:embed.
// В репо лежит 64-байтная MZ-заглушка; CI перезаписывает её
// настоящим бинарником перед wails build.
//
//go:embed wdtt-client.exe
var clientExeData []byte

// wdtt-server — серверный бинарник Linux amd64.
// В репо лежит ELF-заглушка; CI собирает настоящий из server_src/.
//
//go:embed assets/server/wdtt-server
var serverBinaryData []byte

// deploy.sh — установочный скрипт для VPS, зеркалируется из upstream
// через sync.yml. Раньше качался с raw.githubusercontent.com на каждый
// клик Deploy/Удалить — теперь встроен, деплой не зависит от сети в моменте.
//
//go:embed assets/deploy.sh
var deployScriptData []byte

func main() {
	var client string
	module := os.Getenv("OPENWDTT_TRANSPORT_MODULE")
	if module == "" && goruntime.GOOS == "linux" {
		if exe, err := os.Executable(); err == nil && filepath.Dir(exe) == linuxInstallDir {
			module = filepath.Join(linuxInstallDir, "transport.OWDTT")
		}
	}
	if module != "" {
		var err error
		client, err = transportModule(module)
		if err != nil {
			log.Fatal(err)
		}
	} else {
		client, _ = extractClientExe(clientExeData)
		if client != "" {
			defer os.Remove(client)
		}
	}
	app := NewAppWithExe(client)
	app.serverBinary = serverBinaryData
	app.deployScript = deployScriptData

	// GPU-ускорение WebView2 применяется при следующем запуске (WebView2
	// фиксирует флаг при создании окна). Приоритет: конфиг (disable_gpu) →
	// env WDTT_DISABLE_GPU → дефолт (ускорение включено).
	gpuDisabled, gpuSet := gpuDisabledFromConfig()
	if !gpuSet {
		gpuDisabled = os.Getenv("WDTT_DISABLE_GPU") == "1"
	}

	wailsErr := wails.Run(&options.App{
		Title:     "openWDTT  v" + AppVersion,
		Width:     1050,
		Height:    720,
		MinWidth:  520,
		MinHeight: 500,
		AssetServer: &assetserver.Options{
			Assets: assets,
		},
		BackgroundColour: &options.RGBA{R: 26, G: 22, B: 20, A: 255},
		OnStartup:        app.startup,
		OnShutdown:       app.shutdown,
		OnBeforeClose:    app.beforeClose,
		Bind: []interface{}{
			app,
		},
		Windows: &windows.Options{
			WebviewIsTransparent: false,
			WindowIsTranslucent:  false,
			DisableWindowIcon:    false,
			WebviewGpuIsDisabled: gpuDisabled,
			Theme:                windows.SystemDefault,
		},
	})

	if wailsErr != nil {
		panic(wailsErr)
	}
}
