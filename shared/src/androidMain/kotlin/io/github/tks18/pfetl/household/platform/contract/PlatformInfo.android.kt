package io.github.tks18.pfetl.household.platform.contract

import android.os.Build

actual fun currentPlatformInfo(): PlatformInfo =
    PlatformInfo(
        kind = PlatformKind.ANDROID,
        runtimeLabel = "Android API ${Build.VERSION.SDK_INT}",
        isAuthoritativeWriter = true,
    )
