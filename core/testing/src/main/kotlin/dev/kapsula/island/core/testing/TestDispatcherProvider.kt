package dev.kapsula.island.core.testing

import dev.kapsula.island.core.common.coroutines.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher

/**
 * Тестовый провайдер диспетчеров: всё выполняется на [StandardTestDispatcher]
 * и управляется планировщиком теста.
 */
class TestDispatcherProvider(
    private val dispatcher: CoroutineDispatcher = StandardTestDispatcher(),
) : DispatcherProvider {
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
    override val unconfined: CoroutineDispatcher = dispatcher
}
