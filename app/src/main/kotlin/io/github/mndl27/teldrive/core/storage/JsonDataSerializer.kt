package io.github.mndl27.teldrive.core.storage

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

internal class JsonDataSerializer<T>(
    private val json: Json,
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) throw CorruptionException("Empty DataStore payload")
        return try {
            json.decodeFromString(serializer, bytes.decodeToString(throwOnInvalidSequence = true))
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("Invalid DataStore JSON payload", e)
        } catch (e: java.nio.charset.CharacterCodingException) {
            throw CorruptionException("Invalid DataStore encoding", e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(json.encodeToString(serializer, t).encodeToByteArray())
    }
}
