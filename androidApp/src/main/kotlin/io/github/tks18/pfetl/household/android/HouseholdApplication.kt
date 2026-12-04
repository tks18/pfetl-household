package io.github.tks18.pfetl.household.android

import android.app.Application
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph

class HouseholdApplication : Application() {
    val appGraph: AndroidAppGraph by lazy {
        AndroidAppGraph.create(
            versionName = BuildConfig.VERSION_NAME,
            applicationContext = applicationContext,
        )
    }
}
