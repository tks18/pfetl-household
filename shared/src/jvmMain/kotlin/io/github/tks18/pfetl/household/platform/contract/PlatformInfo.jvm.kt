package io.github.tks18.pfetl.household.platform.contract

actual fun currentPlatformInfo(): PlatformInfo {
    val osName = System.getProperty("os.name").orEmpty().ifBlank { "JVM" }
    val javaVersion = System.getProperty("java.version").orEmpty().ifBlank { "unknown" }
    return PlatformInfo(
        kind = PlatformKind.DESKTOP_JVM,
        runtimeLabel = "$osName / JVM $javaVersion",
        isAuthoritativeWriter = false,
    )
}
