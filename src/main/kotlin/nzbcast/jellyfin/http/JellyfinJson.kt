package nzbcast.jellyfin.http

import io.ktor.http.ContentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondText
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/** The JSON field that tells the kinds of a sealed model apart. */
internal const val TYPE_DISCRIMINATOR = "Type"

/** Jellyfin's JSON: PascalCase names, unknown fields ignored, nulls left out. */
@OptIn(ExperimentalSerializationApi::class)
internal val JellyfinJson = Json {
    namingStrategy = JsonNamingStrategy { _, _, name -> name.replaceFirstChar(Char::uppercaseChar) }
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

internal suspend inline fun <reified T> ApplicationCall.respondJellyfin(value: T) = respondText(
    text = JellyfinJson.encodeToString(value),
    contentType = ContentType.Application.Json,
)

// Jellyfin's request bodies are a few hundred bytes; sign-in takes one before any password is checked.
private const val MAX_BODY_BYTES = 64 * 1024L

internal suspend inline fun <reified T> ApplicationCall.receiveJellyfin(): T =
    decodeJellyfin(receiveChannel().readSmallText())

/** The body as text, refused with 413 past [MAX_BODY_BYTES] rather than read into memory whole. */
internal suspend fun ByteReadChannel.readSmallText(): String {
    val body = readBuffer(MAX_BODY_BYTES + 1).readByteArray()
    if (body.size > MAX_BODY_BYTES) throw PayloadTooLargeException(MAX_BODY_BYTES)
    return body.decodeToString()
}

/**
 * [text] read as a [T]. A body that does not parse is answered 400, without the body in the message: the server logs
 * failed requests, and a sign-in's body holds the password.
 */
internal inline fun <reified T> decodeJellyfin(text: String): T = try {
    JellyfinJson.decodeFromString(text)
} catch (_: SerializationException) {
    throw BadRequestException("The request body is not the JSON expected")
}

/** A query parameter by name, ignoring case: clients send `parentId` where the API documents `ParentId`. */
internal fun ApplicationCall.query(name: String): String? =
    request.queryParameters.entries().firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()

/** The Limit parameter; null when missing or not a number. */
internal fun ApplicationCall.limit(): Int? = query(JellyfinQuery.LIMIT).toCountOrNull()

/** The StartIndex parameter; 0 when missing or not a number. */
internal fun ApplicationCall.startIndex(): Int = query(JellyfinQuery.START_INDEX).toCountOrNull() ?: 0

/** A count such as Limit or StartIndex: null when it is not a number, and never below zero. */
internal fun String?.toCountOrNull(): Int? = this?.toIntOrNull()?.coerceAtLeast(0)

/** Every value of a list parameter, sent repeated (`a=1&a=2`) or comma separated (`a=1,2`). */
internal fun ApplicationCall.queryValues(name: String): List<String> = request.queryParameters.entries()
    .filter { it.key.equals(name, ignoreCase = true) }
    .flatMap { it.value }
    .flatMap { it.split(',') }
    .filter { it.isNotBlank() }
