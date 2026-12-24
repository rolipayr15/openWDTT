package com.wdtt.client

internal fun withLanBypassRoutes(customRoutes: String, enabled: Boolean): String {
    if (!enabled) return customRoutes
    return "10.0.0.0/8\n172.16.0.0/12\n192.168.0.0/16\n169.254.0.0/16\n" + customRoutes
}
