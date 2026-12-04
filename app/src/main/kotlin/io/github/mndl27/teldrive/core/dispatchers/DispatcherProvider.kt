package io.github.mndl27.teldrive.core.dispatchers

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Abstraction over the coroutine dispatchers used across the app.
 *
 * Repositories and ViewModels depend on this interface instead of referencing [Dispatchers]
 * directly, so unit tests can substitute deterministic dispatchers without touching global
 * coroutine state.
 *
 * The interface is the DI contract locked by decision `D-21`; Phases 2-4 consume it from the
 * [io.github.mndl27.teldrive.di.AppContainer].
 */
interface DispatcherProvider {

    /** Dispatcher for blocking I/O such as disk and network calls. */
    val io: CoroutineDispatcher

    /** Dispatcher for CPU-bound work such as parsing and mapping payloads. */
    val default: CoroutineDispatcher

    /** Dispatcher bound to the Android main thread. */
    val main: CoroutineDispatcher
}

/**
 * Production [DispatcherProvider] backed by the standard [Dispatchers].
 *
 * Every dispatcher is resolved through a getter so that constructing the provider does not
 * initialize a dispatcher (and therefore does not touch the Android main looper) during application
 * startup.
 */
class DefaultDispatcherProvider : DispatcherProvider {

    override val io: CoroutineDispatcher
        get() = Dispatchers.IO

    override val default: CoroutineDispatcher
        get() = Dispatchers.Default

    override val main: CoroutineDispatcher
        get() = Dispatchers.Main
}
