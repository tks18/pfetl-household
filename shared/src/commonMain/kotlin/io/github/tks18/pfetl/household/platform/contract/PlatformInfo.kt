package io.github.tks18.pfetl.household.platform.contract

enum class PlatformKind {
    ANDROID,
    DESKTOP_JVM,
}

data class PlatformInfo(
    val kind: PlatformKind,
    val runtimeLabel: String,
    val isAuthoritativeWriter: Boolean,
) {
    init {
        require(runtimeLabel.isNotBlank()) { "runtimeLabel must not be blank" }
    }
}

expect fun currentPlatformInfo(): PlatformInfo
