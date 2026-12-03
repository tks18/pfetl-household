package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

actual fun platformAppDispatchers(mainDispatcher: CoroutineDispatcher): AppDispatchers =
    StandardAppDispatchers(
        main = mainDispatcher,
        default = Dispatchers.Default,
        io = Dispatchers.IO,
    )
