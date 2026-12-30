package com.wdtt.client

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    FilledTonalButton(onClick = {}, enabled = false, contentPadding = PaddingValues(horizontal = 12.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun Choice(label: String, selected: String, options: List<Pair<String, String>>, change: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Column {
        options.forEach { (value, title) ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected == value, onClick = { change(value) })
                Text(title)
            }
        }
    }
}

@Composable
private fun Edit(label: String, saved: String, secret: Boolean = false, save: (String) -> Unit) {
    var value by remember(saved) { mutableStateOf(saved) }
    OutlinedTextField(
        value, { value = it }, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = secret,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    )
    if (value != saved) TextButton(onClick = { save(value) }) { Text("Сохранить") }
}

@Composable
fun OpenWorkerPower(store: SettingsStore, busy: Boolean) {
    val teams by store.vkTeamsCreds.collectAsStateWithLifecycle(initialValue = false)
    if (!teams) return

    val context = LocalContext.current
    val profiles = remember(context) { ProfilesStore(context) }
    val scope = rememberCoroutineScope()
    val profileId by store.currentProfileId.collectAsStateWithLifecycle(initialValue = "")
    val saved by store.workersPerHash.collectAsStateWithLifecycle(
        initialValue = SettingsStore.WORKERS_PER_VK_GROUP,
    )
    val groupSize = SettingsStore.WORKERS_PER_VK_GROUP
    val maxCalls = SettingsStore.TEAMS_MAX_WORKERS / groupSize
    val savedCalls = SettingsStore.teamsWorkers(saved) / groupSize
    var calls by rememberSaveable(profileId, savedCalls) { mutableIntStateOf(savedCalls) }
    var saving by remember { mutableStateOf(false) }

    Panel("Мощность VK Teams") {
        Text("Потоков: ${calls * groupSize}")
        Slider(
            value = calls.toFloat(),
            onValueChange = { calls = it.roundToInt() },
            valueRange = 1f..maxCalls.toFloat(),
            steps = maxCalls - 2,
            enabled = !busy && !saving,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Звонков: $calls. Настройка применяется при следующем подключении.")
        if (calls != savedCalls) {
            Button(
                enabled = !busy && !saving,
                onClick = {
                    val workers = calls * groupSize
                    saving = true
                    scope.launch {
                        try {
                            if (store.currentProfileId.first() == profileId) {
                                profiles.saveProfileWorkers(profileId, workers)
                                store.saveWorkersPerHash(workers)
                            }
                        } finally {
                            saving = false
                        }
                    }
                },
            ) { Text("Сохранить мощность") }
        }
    }
}

@Composable
fun OpenSettings(
    store: SettingsStore, theme: String, changeTheme: (String) -> Unit,
    dynamic: Boolean, changeDynamic: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val turn by store.turnTransport.collectAsStateWithLifecycle(initialValue = "udp")
    val turnHosts by store.turnHosts.collectAsStateWithLifecycle(initialValue = "")
    val auth by store.vkAuthMode.collectAsStateWithLifecycle(initialValue = "anonymous")
    val obfs by store.obfsMode.collectAsStateWithLifecycle(initialValue = "audio")
    val dns by store.goDnsPreset.collectAsStateWithLifecycle(initialValue = "yandex")
    val rawPort by store.serverRawPort.collectAsStateWithLifecycle(initialValue = 56003)
    val manual by store.manualPortsEnabled.collectAsStateWithLifecycle(initialValue = false)
    val password by store.connectionPassword.collectAsStateWithLifecycle(initialValue = "")
    val hashes by store.globalVkHashes.collectAsStateWithLifecycle(initialValue = "")
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel("Подключение") {
            Choice("Ретранслятор", turn, listOf("udp" to "TURN UDP", "tcp" to "TURN TCP")) { scope.launch { store.saveTurnTransport(it) } }
            Edit("Свои адреса TURN", turnHosts) { scope.launch { store.saveTurnHosts(it) } }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Свои порты", Modifier.weight(1f))
                Switch(manual, onCheckedChange = { scope.launch { store.saveManualPortsEnabled(it) } })
            }
            if (manual) {
                var value by remember(rawPort) { mutableStateOf(rawPort.toString()) }
                val port = value.toIntOrNull()?.takeIf { it in 1..65535 }
                OutlinedTextField(value, { value = it }, label = { Text("Порт RAW") }, isError = port == null, singleLine = true)
                TextButton(onClick = { port?.let { scope.launch { store.saveServerRawPort(it) } } }, enabled = port != null && port != rawPort) {
                    Text("Сохранить порт")
                }
            }
        }
        Panel("Вход и трафик") {
            Choice("Доступ к TURN", auth, listOf("teams" to "VK Teams", "anonymous" to "Ссылки VK", "account" to "Аккаунт VK")) {
                scope.launch { store.saveVkAuthMode(it) }
            }
            Edit("Ссылки VK по умолчанию", hashes) { scope.launch { store.saveGlobalVkHashes(it) } }
            Edit("Ключ подключения", password, secret = true) { scope.launch { store.saveConnectionPassword(it) } }
            Choice("Маскировка", obfs, listOf("audio" to "Аудио", "video" to "Видео", "unified" to "Микс")) {
                scope.launch { store.saveObfsMode(it) }
            }
            Choice("DNS для VK", dns, listOf("operator" to "Сеть", "yandex" to "Яндекс", "cloudflare" to "Cloudflare", "google" to "Google")) {
                scope.launch { store.saveGoDns(it) }
            }
        }
        Panel("Внешний вид") {
            Choice("Тема", theme, listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная"), changeTheme)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Цвета Android", Modifier.weight(1f))
                Switch(dynamic, onCheckedChange = changeDynamic)
            }
        }
        Panel("О приложении") { Text("openWDTT · BardOwOeSaLo/r15") }
    }
}

@Composable
fun OpenRoutes(store: SettingsStore) {
    val scope = rememberCoroutineScope()
    val apps by store.excludedApps.collectAsStateWithLifecycle(initialValue = "")
    val routes by store.bypassRoutes.collectAsStateWithLifecycle(initialValue = "")
    val whitelist by store.isWhitelist.collectAsStateWithLifecycle(initialValue = false)
    val bypassLan by store.bypassLan.collectAsStateWithLifecycle(initialValue = false)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel("Локальная сеть") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bypass LAN")
                    Text("Частные IPv4-адреса идут напрямую. Применяется при следующем подключении.",
                        style = MaterialTheme.typography.bodySmall)
                }
                Switch(bypassLan, onCheckedChange = { scope.launch { store.saveBypassLan(it) } })
            }
        }
        Panel("Маршрутизация приложений") {
            Choice("Правило VPN", if (whitelist) "include" else "exclude",
                listOf("exclude" to "Обход для указанных приложений", "include" to "VPN только для указанных приложений")) {
                scope.launch { store.saveExceptionsMode(it == "include") }
            }
            Edit("Имена пакетов через запятую", apps) { scope.launch { store.saveExcludedApps(it) } }
        }
        Panel("Адреса обхода") { Edit("Адреса и сети", routes) { scope.launch { store.saveBypassRoutes(it) } } }
    }
}

internal fun parseLegacyWdttProfile(text: String): ConnectionProfile? {
    val payload = text.trim().removePrefix("\uFEFF")
    if (!payload.startsWith("wdtt://", ignoreCase = true)) return null
    val match = Regex("""\A(\[[^\]]+\]|[^:\s]+):([0-9]+):([0-9]+):([0-9]+):([^:\s]+):([^:\s]+)\z""")
        .matchEntire(payload.substring(7)) ?: return null
    val (host, peerPort, wireGuardPort, listenPort, password, hash) = match.destructured
    val ports = listOf(peerPort, wireGuardPort, listenPort).map { it.toIntOrNull()?.takeIf { port -> port in 1..65535 } }
    val serverPort = ports[0] ?: return null
    if (ports[1] == null) return null
    val localPort = ports[2] ?: return null
    return ConnectionProfile(
        id = java.util.UUID.randomUUID().toString(),
        name = host,
        peer = "$host:$serverPort",
        vkHashes = hash,
        workersPerHash = 9,
        listenPort = localPort,
        password = password,
    )
}

@Composable
fun OpenProfiles(file: Uri?, imported: () -> Unit, applied: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { ProfilesStore(context) }
    val profiles by store.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val busy by TunnelManager.running.collectAsStateWithLifecycle()
    val connecting by TunnelManager.isConnecting.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    suspend fun add(rawText: String) {
        val text = rawText.trim().removePrefix("\uFEFF").trim()
        try {
            val parsed = if (text.startsWith("https://") || text.startsWith("http://")) {
                SubscriptionImport.fetch(text).getOrThrow()
            } else if (text.startsWith("wdtt://", ignoreCase = true)) {
                val profile = parseLegacyWdttProfile(text) ?: error("Неверная ссылка wdtt://")
                ParsedRemoteSubscription(profiles = listOf(profile))
            } else {
                SubscriptionImport.parsePayload(text) ?: error("Неверный формат профиля")
            }
            parsed.profiles.forEach { store.saveProfile(it) }
            message = "Добавлено профилей: ${parsed.profiles.size}"
            input = ""
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            message = if (text.startsWith("wdtt://", ignoreCase = true))
                "Не удалось прочитать wdtt://. Скопируйте полную ссылку из профиля."
            else "Не удалось импортировать профиль. Проверьте, что ссылка скопирована целиком."
        }
    }

    LaunchedEffect(file) {
        if (file != null) {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(file)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
            if (text != null) add(text) else message = "Не удалось прочитать файл"
            imported()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Panel("Импорт") {
                OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Ссылка или профиль") },
                    visualTransformation = PasswordVisualTransformation())
                Button(onClick = { scope.launch { add(input.trim()) } }, enabled = input.isNotBlank()) { Text("Импортировать") }
                if (message.isNotBlank()) Text(message)
            }
        }
        items(profiles, key = { it.id }) { profile ->
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                    Text(profile.peer, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { scope.launch { store.applyProfile(context, profile.id); applied() } },
                        enabled = !busy && !connecting) { Text("Выбрать") }
                }
            }
        }
    }
}

@Composable
fun OpenLogs() {
    val logs by TunnelManager.logs.collectAsStateWithLifecycle()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            if (logs.isEmpty()) Text("Журнал пуст")
            else TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(logs.joinToString("\n") { it.message })) }) {
                Text("Копировать журнал")
            }
        }
        items(logs) { line ->
            Text(line.message, color = if (line.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
