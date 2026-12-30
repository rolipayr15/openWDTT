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
    path.write_text(path.read_text().replace("net.qwdtt.client", "net.openwdtt.lanbeta"))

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

# Keep the LAN switch separate from rules the user entered manually.
settings = kotlin / "settings/SettingsStore.kt"
text = settings.read_text()
key = '        private val BYPASS_ROUTES = stringPreferencesKey("bypass_routes")'
assert text.count(key) == 1
text = text.replace(key, key + '\n        private val BYPASS_LAN = booleanPreferencesKey("openwdtt_bypass_lan")')
flow = '    val bypassRoutes: Flow<String> = dataStore.data.map { it[BYPASS_ROUTES] ?: "" }'
assert text.count(flow) == 1
settings.write_text(text.replace(flow, flow + """

    val bypassLan: Flow<Boolean> = dataStore.data.map { it[BYPASS_LAN] ?: false }

    val effectiveBypassRoutes: Flow<String> = dataStore.data.map {
        withLanBypassRoutes(it[BYPASS_ROUTES].orEmpty(), it[BYPASS_LAN] ?: false)
    }

    suspend fun saveBypassLan(enabled: Boolean) {
        dataStore.edit { it[BYPASS_LAN] = enabled }
    }
"""))

settings_text = settings.read_text()
workers = '    val workersPerHash: Flow<Int> = dataStore.data.map { it[WORKERS_PER_HASH] ?: 9 }'
assert settings_text.count(workers) == 1
settings.write_text(settings_text.replace(workers, workers + """

    suspend fun saveWorkersPerHash(value: Int) {
        dataStore.edit { it[WORKERS_PER_HASH] = teamsWorkers(value) }
    }
"""))

profiles = kotlin / "profiles/ProfilesStore.kt"
profiles_text = profiles.read_text()
marker = "    // Apply profile: save to SettingsStore"
assert profiles_text.count(marker) == 1
profiles.write_text(profiles_text.replace(marker, """    suspend fun saveProfileWorkers(id: String, value: Int) {
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            if (prefs[nameKey(id)] != null) {
                prefs[workersKey(id)] = SettingsStore.teamsWorkers(value)
            }
        }
    }

""" + marker))

for relative in ("tunnel/RawTunVpnService.kt", "tunnel/WireGuardHelper.kt", "settings/BypassRoutes.kt"):
    path = kotlin / relative
    text = path.read_text()
    assert text.count(".bypassRoutes.first()") == 1, relative
    path.write_text(text.replace(".bypassRoutes.first()", ".effectiveBypassRoutes.first()"))

# The upstream URL cleanup also strips the slash from IPv4 CIDRs.
bypass = kotlin / "settings/BypassRoutes.kt"
text = bypass.read_text()
old = "} else if ('/' in s) {"
assert text.count(old) == 1
bypass.write_text(text.replace(old, "} else if ('/' in s && parseCidr(s) == null) {"))
shutil.copyfile(Path(__file__).with_name("LanBypass.kt"), kotlin / "LanBypass.kt")
tests = source / "app/src/test/java/com/wdtt/client"
tests.mkdir(parents=True, exist_ok=True)
shutil.copyfile(Path(__file__).with_name("LanBypassTest.kt"), tests / "LanBypassTest.kt")
