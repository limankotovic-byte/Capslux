package dev.kapsula.island.core.common.log

/**
 * Уровни журнала. Журнал питает «Центр надёжности» (06 §3.5):
 * уровни используются при фильтрации неожиданных смертей процесса.
 */
enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}
