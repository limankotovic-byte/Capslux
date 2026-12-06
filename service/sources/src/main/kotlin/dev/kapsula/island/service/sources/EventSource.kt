package dev.kapsula.island.service.sources

/** Источник событий острова: стартует и останавливается вместе с оверлей-ядром (06 §3.6). */
interface EventSource {
    val id: String

    fun start()

    fun stop()
}
