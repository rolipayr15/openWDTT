from pathlib import Path
import sys
import shutil

source = Path(sys.argv[1])
kotlin = source / "app/src/main/java/com/wdtt/client"
activity = kotlin / "MainActivity.kt"
text = activity.read_text().replace(
    "import androidx.compose.foundation.background",
    """import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll""",
)
start = text.index("@OptIn(ExperimentalMaterial3Api::class)\n@Composable\nfun MainScreen(")
end = text.index('@SuppressLint("UnusedBoxWithConstraintsScope")', start)
activity.write_text(text[:start] + Path(__file__).with_name("OpenWDTTScreen.kt").read_text() + text[end:])

shutil.copyfile(Path(__file__).with_name("OpenWDTTPages.kt"), kotlin / "OpenWDTTPages.kt")

updater = kotlin / "update/AppUpdate.kt"
text = updater.read_text()
text = text.replace("SpaceNeuroX/proxy-turn-vk-android/releases", "rolipayr15/openWDTT/releases")
updater.write_text(text)

for relative in ("app/src/main/AndroidManifest.xml", "app/src/main/res/xml/shortcuts.xml",
                 "app/src/main/java/com/wdtt/client/TunnelWidgetProvider.kt"):
    path = source / relative
    path.write_text(path.read_text().replace("net.qwdtt.client", "net.openwdtt.connection"))

resources = source / "app/src/main/res"
drawable = resources / "drawable"
drawable.mkdir(parents=True, exist_ok=True)
shutil.copyfile(Path(__file__).with_name("openwdtt_mark.xml"), drawable / "openwdtt_mark.xml")
manifest = source / "app/src/main/AndroidManifest.xml"
manifest.write_text(manifest.read_text().replace("@mipmap/ic_launcher_round", "@drawable/openwdtt_mark")
                    .replace("@mipmap/ic_launcher", "@drawable/openwdtt_mark"))

vpn = kotlin / "tunnel/RawTunVpnService.kt"
text = vpn.read_text().replace('builder.setSession("qWDTT-raw")', 'builder.setSession("openWDTT RAW")')
text = text.replace("        applyAppFilters(builder)", """        if (android.os.Build.VERSION.SDK_INT >= 29 && isLockdownEnabled) {
            diag("Android блокирует соединения вне VPN. RAW требует прямого соединения транспорта с TURN.", isError = true)
        }
        applyAppFilters(builder)""")
vpn.write_text(text)
