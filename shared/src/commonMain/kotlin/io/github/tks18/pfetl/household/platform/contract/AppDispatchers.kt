package io.github.tks18.pfetl.household.platform.contract

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Injected coroutine dispatcher contract for application and UI work.
 * Domain/application services accept [AppDispatchers] instead of hard-coding global dispatchers.
 */
interface AppDispatchers {
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
    val io: CoroutineDispatcher
}

data class StandardAppDispatchers(
    override val main: CoroutineDispatcher,
    override val default: CoroutineDispatcher,
    override val io: CoroutineDispatcher,
) : AppDispatchers

expect fun platformAppDispatchers(mainDispatcher: CoroutineDispatcher): AppDispatchers
