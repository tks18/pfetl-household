package io.github.tks18.pfetl.household.platform.contract

import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import kotlinx.coroutines.CoroutineDispatcher

expect fun platformAppDispatchers(mainDispatcher: CoroutineDispatcher): AppDispatchers
