package io.github.tbltgr.lowcalc.core.data.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.CompositeDecoder

/**
 * Reads one value that has the shape of [type]: for an object the same keys, no other, and for each value its
 * JSON type. The decoder of kotlinx.serialization would take a number written as a text, and a key twice.
 */
@OptIn(ExperimentalSerializationApi::class)
internal fun JsonScanner.match(type: SerialDescriptor) {
    if (type.isNullable && takeNull()) return
    when (type.kind) {
        PrimitiveKind.STRING -> {
            string()
        }

        PrimitiveKind.INT, PrimitiveKind.LONG -> {
            require(number().none { it in ".eE" }) { "Not a whole number" }
        }

        PrimitiveKind.DOUBLE -> {
            number()
        }

        StructureKind.LIST -> {
            elements { match(type.getElementDescriptor(0)) }
        }

        StructureKind.MAP -> {
            members { match(type.getElementDescriptor(1)) }
        }

        StructureKind.CLASS -> {
            matchFields(type)
        }

        else -> {
            error("The format has no ${type.kind}")
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
private fun JsonScanner.matchFields(type: SerialDescriptor) {
    val keys =
        members { key ->
            val index = type.getElementIndex(key)
            require(index != CompositeDecoder.UNKNOWN_NAME) { "Unknown field" }
            match(type.getElementDescriptor(index))
        }
    require(keys.size == type.elementsCount) { "A field is missing" }
}
