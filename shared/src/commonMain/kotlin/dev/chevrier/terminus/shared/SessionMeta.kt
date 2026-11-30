package dev.chevrier.terminus.shared

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive

const val SCHEMA_VERSION = 3

@Serializable
data class DeviceInfo(
    val model: String,
    val system: String,
)

/**
 * Contents of meta.json. Properties are declared in alphabetical order
 * to reproduce the prototype's sorted keys. `end` is absent until the
 * recording is finished. A file without `schemaVersion` is version 1.
 */
@Serializable
data class SessionMeta(
    val device: DeviceInfo,
    @Serializable(with = UnixSecondsSerializer::class) val end: Double? = null,
    val locations: Int,
    val markers: Int,
    /** [TransportMode] code; absent in version 1 files. */
    val mode: String? = null,
    val note: String,
    val schemaVersion: Int = 1,
    @Serializable(with = UnixSecondsSerializer::class) val start: Double,
) {
    val transportMode: TransportMode? get() = mode?.let { TransportMode.fromCode(it) }

    fun toJson(): String = json.encodeToString(serializer(), this) + "\n"

    companion object {
        const val FILE_NAME = "meta.json"

        @OptIn(ExperimentalSerializationApi::class)
        private val json = Json {
            prettyPrint = true
            prettyPrintIndent = "  "
            encodeDefaults = true
            explicitNulls = false
            ignoreUnknownKeys = true
        }

        fun fromJson(text: String): SessionMeta = json.decodeFromString(serializer(), text)

        /** Convenience constructor for Swift (Kotlin default values are not exported there). */
        fun of(
            device: DeviceInfo,
            start: Double,
            end: Double?,
            locations: Int,
            markers: Int,
            mode: TransportMode,
            note: String,
        ): SessionMeta = SessionMeta(device, end, locations, markers, mode.code, note, SCHEMA_VERSION, start)
    }
}

/** Unix seconds written as a JSON number with 3 decimals, without scientific notation. */
object UnixSecondsSerializer : KSerializer<Double> {
    override val descriptor = PrimitiveSerialDescriptor("UnixSeconds", PrimitiveKind.DOUBLE)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Double) {
        if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(JsonUnquotedLiteral(Fmt.time(value)))
        } else {
            encoder.encodeDouble(value)
        }
    }

    override fun deserialize(decoder: Decoder): Double =
        if (decoder is JsonDecoder) decoder.decodeJsonElement().jsonPrimitive.double else decoder.decodeDouble()
}
