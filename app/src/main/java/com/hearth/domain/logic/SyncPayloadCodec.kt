package com.hearth.domain.logic

import com.hearth.domain.model.HouseholdSnapshot
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Lossless JSON envelopes used by the Firestore sync transport. */
@Singleton
class SyncPayloadCodec @Inject constructor() {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeSnapshot(snapshot: HouseholdSnapshot): String =
        json.encodeToString(HouseholdSnapshot.serializer(), snapshot)

    fun decodeSnapshot(value: String): HouseholdSnapshot =
        json.decodeFromString(HouseholdSnapshot.serializer(), value)

    fun <T> encode(value: T, serializer: SerializationStrategy<T>): String =
        json.encodeToString(serializer, value)

    fun <T> decode(value: String, deserializer: DeserializationStrategy<T>): T =
        json.decodeFromString(deserializer, value)
}
