package dev.kapsula.island.core.model

import kotlinx.serialization.Serializable

/** Шесть групп каталога оповещений (05 §1). */
@Serializable
enum class AlertGroup {
    BATTERY,
    NETWORK,
    BLUETOOTH_USB,
    SOUND_SCREEN,
    PRIVACY,
    APPS,
    MEDIA,
}
