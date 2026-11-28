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

const val SCHEMA_VERSION = 2

@Serializable
data class DeviceInfo(
    val model: String,
    val system: String,
)

/**
 * Contenu de meta.json. Les propriétés sont déclarées dans l'ordre alphabétique
 * pour reproduire les clés triées du prototype. `end` est absent tant que
 * l'enregistrement n'est pas terminé. Un fichier sans `schemaVersion` est en version 1.
 */
@Serializable
data class SessionMeta(
    val device: DeviceInfo,
    @Serializable(with = UnixSecondsSerializer::class) val end: Double? = null,
    val locations: Int,
    val markers: Int,
    /** Code de [TransportMode] ; absent dans les fichiers en version 1. */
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

        /** Constructeur pratique pour Swift (les valeurs par défaut Kotlin n'y sont pas exportées). */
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

/** Secondes Unix écrites en nombre JSON à 3 décimales, sans notation scientifique. */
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
