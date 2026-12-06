package dev.kapsula.island.core.common.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Провайдер диспетчеров: сервисы и репозитории не обращаются к Dispatchers напрямую,
 * чтобы тесты подменяли диспетчеры (06 §2: core/testing).
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val unconfined: CoroutineDispatcher
}

/** Продакшн-реализация на стандартных диспетчерах kotlinx.coroutines. */
class DefaultDispatcherProvider : DispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val unconfined: CoroutineDispatcher = Dispatchers.Unconfined
}
