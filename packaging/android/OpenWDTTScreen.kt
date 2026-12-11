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
        containerColor = Color(0xFF101A20),
        topBar = {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("openWDTT", Modifier.weight(1f), color = Color(0xFFE8F5F1),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { page = "settings" }) { Text("Настройки", color = Color(0xFF87DFCC)) }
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
                "profiles" -> ProfilesTab(
                    onProfileApplied = { page = "connection" },
                    importFileUri = pendingImport,
                    onImportHandled = { MainActivity.pendingFileUri.value = null },
                    requestCreateProfile = false,
                    onCreateProfileHandled = {},
                )
                "logs" -> LogsTab()
                "servers" -> ServersTab()
                "exceptions" -> ExceptionsTab()
                "settings" -> Column {
                    Row {
                        TextButton(onClick = { page = "servers" }) { Text("Серверы") }
                        TextButton(onClick = { page = "exceptions" }) { Text("Исключения") }
                    }
                    SettingsTab(
                        themeMode = themeMode,
                        onThemeChange = onThemeChange,
                        isDynamicColor = isDynamicColor,
                        onDynamicColorChange = onDynamicColorChange,
                        currentPalette = currentPalette,
                        onPaletteChange = onPaletteChange,
                        onConnectRequested = { page = "connection" },
                        onOpenProfiles = { page = "profiles" },
                    )
                }
                else -> Column(
                    Modifier.fillMaxSize().navigationBarsPadding().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(color = Color(0xFF1E3238), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val status = when {
                                connecting -> "Устанавливаем соединение"
                                running -> "Туннель запущен"
                                else -> "Отключено"
                            }
                            Text(status, color = Color(0xFFE8F5F1), style = MaterialTheme.typography.titleLarge)
                            Text(peer.ifBlank { "Выберите или импортируйте профиль" }, color = Color(0xFFB4C9CA))
                            if (running) Text(stats, color = Color(0xFFB4C9CA))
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF87DFCC), contentColor = Color(0xFF102522)),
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
                    error?.let { Text(it, color = Color(0xFFFFB4AB)) }
                    if (running) {
                        Text("Статистика транспорта не подтверждает доступ к сайтам.", color = Color(0xFFB4C9CA))
                    }
                }
            }
        }
    }
}

