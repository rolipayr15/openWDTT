@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    settingsStore: SettingsStore,
    themeMode: String = "system",
    onThemeChange: (String) -> Unit = {},
    isDynamicColor: Boolean = false,
    onDynamicColorChange: (Boolean) -> Unit = {},
    currentPalette: String = "indigo",
    onPaletteChange: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val running by TunnelManager.running.collectAsStateWithLifecycle()
    val connecting by TunnelManager.isConnecting.collectAsStateWithLifecycle()
    val stats by TunnelManager.stats.collectAsStateWithLifecycle()
    val error by TunnelManager.lastFatalError.collectAsStateWithLifecycle()
    val peer by settingsStore.peer.collectAsStateWithLifecycle(initialValue = "")
    val mode by settingsStore.connectionMode.collectAsStateWithLifecycle(initialValue = "")
    val pendingImport = MainActivity.pendingFileUri.value
    var page by rememberSaveable { mutableStateOf("connection") }
    val raw = mode == SettingsStore.CONNECTION_MODE_RAWTUN
    val busy = running || connecting
    val tabs = listOf("connection" to "Связь", "profiles" to "Профили", "logs" to "Журнал")

    LaunchedEffect(pendingImport) {
        if (pendingImport != null) page = "profiles"
    }
    LaunchedEffect(page) {
        if (page == "logs") TunnelManager.clearUnreadErrors()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.openwdtt_mark),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("openWDTT", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEach { (id, label) ->
                        FilterChip(selected = page == id, onClick = { page = id }, label = { Text(label) })
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (page) {
                "profiles" -> OpenProfiles(pendingImport, { MainActivity.pendingFileUri.value = null }, { page = "connection" })
                "logs" -> OpenLogs()
                else -> Column(
                    Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val status = when {
                                connecting -> "Устанавливаем соединение"
                                running -> "Туннель запущен"
                                else -> "Отключено"
                            }
                            Text(status, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                            Text(peer.ifBlank { "Выберите или импортируйте профиль" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (running) Text(stats, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = raw, enabled = !busy, onClick = {
                                    scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_RAWTUN) }
                                }, label = { Text("RAW") })
                                FilterChip(selected = !raw, enabled = !busy, onClick = {
                                    scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_VPN) }
                                }, label = { Text("WireGuard") })
                            }
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                                onClick = {
                                    if (busy) TunnelControl.stop(context)
                                    else if (peer.isBlank()) page = "profiles"
                                    else MainActivity.currentActivity?.prepareVpnThen {
                                        TunnelControl.startFromSavedSettings(context)
                                    }
                                },
                            ) { Text(if (busy) "Остановить" else if (peer.isBlank()) "Открыть профили" else "Подключить") }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (running) {
                        Text("Статистика транспорта не подтверждает доступ к сайтам.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OpenWorkerPower(settingsStore, busy)
                    OpenSettings(settingsStore, themeMode, onThemeChange, isDynamicColor, onDynamicColorChange)
                    OpenRoutes(settingsStore)
                }
            }
        }
    }
}

