package dev.kapsula.island.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Мягкое чтение перечислений настроек: значение, которого нет в текущей сборке
 * (тема, добавленная в другой ветке, или удалённый вариант), откатывается к
 * дефолту вместо сбоя запуска. Запись остаётся обычной строкой имени, поэтому
 * формат документа и старые бэкапы не меняются.
 */
internal class FallbackEnumSerializer<T : Enum<T>>(
    serialName: String,
    private val entries: List<T>,
    private val fallback: T,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): T {
        val stored = decoder.decodeString()
        return entries.firstOrNull { it.name == stored } ?: fallback
    }
}
