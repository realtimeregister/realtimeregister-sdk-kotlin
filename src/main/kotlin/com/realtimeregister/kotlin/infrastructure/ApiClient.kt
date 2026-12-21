package com.realtimeregister.kotlin.infrastructure

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.squareup.moshi.adapter

internal typealias MultiValueMap = MutableMap<String, List<String>>

internal enum class RequestMethod {
    GET, DELETE, HEAD, OPTIONS, PATCH, POST, PUT
}

/** One request of an operation, before it is sent: the generated operations build it. */
internal data class RequestConfig<T>(
    val method: RequestMethod,
    val path: String,
    val headers: MutableMap<String, String> = mutableMapOf(),
    val query: MutableMap<String, List<String>> = mutableMapOf(),
    val body: T? = null,
)

internal fun collectionDelimiter(collectionFormat: String): String = when (collectionFormat) {
    "csv" -> ","
    "tsv" -> "\t"
    "pipes" -> "|"
    "ssv" -> " "
    else -> ""
}

internal fun <T : Any?> toMultiValue(items: Iterable<T>, collectionFormat: String, map: (item: T) -> String = { "$it" }): List<String> =
    when (collectionFormat) {
        "multi" -> items.map(map)
        else -> listOf(items.joinToString(separator = collectionDelimiter(collectionFormat), transform = map))
    }

/**
 * What every tag of one client shares: where its requests go, the http stack they go out on,
 * the api key and customer handle they carry, and the cache the `*Cached` twins answer from.
 */
internal class ApiClient(
    val baseUrl: String,
    val client: Call.Factory,
    val credential: String,
    val customer: String?,
    val cache: com.realtimeregister.kotlin.CacheProvider,
) {
    /** The configured customer handle, for an operation that is scoped to one. */
    fun requireCustomer(): String =
        customer?.takeIf { it.isNotEmpty() } ?: throw IllegalArgumentException(
            "this operation is scoped to a customer, and the client was built without one" +
                " - RealtimeRegisterClient(apiKey, customer = \"...\")"
        )

    /** The value of the Authorization header every request carries. */
    val authorization: String get() = "ApiKey $credential"

    fun requestBody(content: Any?, mediaType: String?): RequestBody =
        when {
            content is ByteArray -> content.toRequestBody((mediaType ?: OCTET_MEDIA_TYPE).toMediaTypeOrNull())
            mediaType == null || mediaType.startsWith("application/") && mediaType.endsWith("json") ->
                if (content == null) {
                    EMPTY_REQUEST
                } else {
                    // the request serializer refuses an enum's UNRECOGNIZED, before anything is sent
                    Serializer.requests.adapter<Any>(content.javaClass).toJson(content)
                        .toRequestBody((mediaType ?: JSON_MEDIA_TYPE).toMediaTypeOrNull())
                }
            else -> throw UnsupportedOperationException("requestBody currently only supports JSON body and byte body.")
        }

    @OptIn(ExperimentalStdlibApi::class)
    inline fun <reified T : Any?> responseBody(response: Response, mediaType: String? = JSON_MEDIA_TYPE): T? {
        val body = response.body
        if (T::class.java == Unit::class.java) {
            // no need to parse the body when nothing reads it
            return null
        }
        return when {
            mediaType == null || (mediaType.startsWith("application/") && mediaType.endsWith("json")) -> {
                val bodyContent = body.string()
                if (bodyContent.isEmpty()) {
                    return null
                }
                Serializer.moshi.adapter<T>().fromJson(bodyContent)
            }
            mediaType == OCTET_MEDIA_TYPE -> body.bytes() as? T
            mediaType == TEXT_MEDIA_TYPE -> body.string() as? T
            else -> throw UnsupportedOperationException("responseBody currently only supports JSON body, text body and byte body.")
        }
    }

    /** The okhttp request for [requestConfig]: its url, its headers, its serialized body. */
    fun <I> httpRequest(requestConfig: RequestConfig<I>): Request {
        val httpUrl = baseUrl.toHttpUrlOrNull() ?: throw IllegalStateException("baseUrl is invalid.")

        val url = httpUrl.newBuilder()
            .addEncodedPathSegments(requestConfig.path.trimStart('/'))
            .apply {
                requestConfig.query.forEach { query ->
                    query.value.forEach { queryValue ->
                        addQueryParameter(query.key, queryValue)
                    }
                }
            }.build()

        // take content-type/accept from spec or set to default (application/json) if not defined
        if (requestConfig.body != null && requestConfig.headers[CONTENT_TYPE].isNullOrEmpty()) {
            requestConfig.headers[CONTENT_TYPE] = JSON_MEDIA_TYPE
        }
        if (requestConfig.headers[ACCEPT].isNullOrEmpty()) {
            requestConfig.headers[ACCEPT] = JSON_MEDIA_TYPE
        }
        val headers = requestConfig.headers
        val contentType = headers[CONTENT_TYPE]?.substringBefore(";")?.lowercase(Locale.US)

        return when (requestConfig.method) {
            RequestMethod.DELETE -> Request.Builder().url(url).delete(requestBody(requestConfig.body, contentType))
            RequestMethod.GET -> Request.Builder().url(url)
            RequestMethod.HEAD -> Request.Builder().url(url).head()
            RequestMethod.PATCH -> Request.Builder().url(url).patch(requestBody(requestConfig.body, contentType))
            RequestMethod.PUT -> Request.Builder().url(url).put(requestBody(requestConfig.body, contentType))
            RequestMethod.POST -> Request.Builder().url(url).post(requestBody(requestConfig.body, contentType))
            RequestMethod.OPTIONS -> Request.Builder().url(url).method("OPTIONS", null)
        }.apply {
            val headersBuilder = Headers.Builder()
            headers.forEach { header ->
                headersBuilder.add(header.key, header.value)
            }
            this.headers(headersBuilder.build())
        }.build()
    }

    /**
     * Sends [requestConfig] and reads the answer: suspends until it has arrived, and cancels the
     * call when the coroutine is cancelled. A failure to get an answer at all is a
     * [com.realtimeregister.kotlin.TransportException].
     */
    suspend inline fun <reified I, reified T : Any?> request(requestConfig: RequestConfig<I>): ApiResponse<T?> {
        val request = httpRequest(requestConfig)
        return client.newCall(request).await { response ->
            val accept = response.header(CONTENT_TYPE)?.substringBefore(";")?.lowercase(Locale.US)
            when {
                response.isRedirect -> Redirection(response.code, response.headers.toMultimap())
                response.isInformational -> Informational(response.message, response.code, response.headers.toMultimap())
                response.isSuccessful -> Success(responseBody<T>(response, accept), response.code, response.headers.toMultimap())
                response.isClientError -> ClientError(response.message, response.body.string(), response.code, response.headers.toMultimap())
                else -> ServerError(response.message, response.body.string(), response.code, response.headers.toMultimap())
            }
        }
    }

    companion object {
        const val CONTENT_TYPE: String = "Content-Type"
        const val ACCEPT: String = "Accept"
        const val JSON_MEDIA_TYPE: String = "application/json"
        const val OCTET_MEDIA_TYPE: String = "application/octet-stream"
        const val TEXT_MEDIA_TYPE: String = "text/plain"
        val EMPTY_REQUEST: RequestBody = ByteArray(0).toRequestBody()
    }
}

/**
 * Sends the call and reads its answer with [read], on okhttp's own thread as it arrives:
 * suspends until then, and cancels the call when the coroutine is cancelled. No answer, or one
 * that broke off while [read] read it, is a [com.realtimeregister.kotlin.TransportException].
 */
internal suspend fun <R> Call.await(read: (Response) -> R): R = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(com.realtimeregister.kotlin.TransportException(e))
        }

        override fun onResponse(call: Call, response: Response) {
            val result = try {
                response.use(read)
            } catch (broken: IOException) {
                continuation.resumeWithException(com.realtimeregister.kotlin.TransportException(broken))
                return
            } catch (failed: Throwable) {
                continuation.resumeWithException(failed)
                return
            }
            continuation.resume(result)
        }
    })
}

/**
 * Sends the call and hands back its response unread, for a body read as a stream: the caller
 * closes it. Suspends until the response has arrived and cancels the call when the coroutine
 * is cancelled; one that arrives after that is closed.
 */
internal suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(com.realtimeregister.kotlin.TransportException(e))
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, value, _ -> value.close() }
        }
    })
}

internal val Response.isInformational: Boolean get() = this.code in 100..199

@Suppress("EXTENSION_SHADOWED_BY_MEMBER")
internal val Response.isRedirect: Boolean get() = this.code in 300..399

internal val Response.isClientError: Boolean get() = this.code in 400..499

/**
 * Runs [block], which blocks on the call's answer, on the IO dispatcher: cancelling the
 * coroutine cancels the call, which is what stops a read blocked on the wire. A read that
 * breaks off is a [com.realtimeregister.kotlin.TransportException] - but not the one the cancellation
 * itself broke off, which ends as any cancelled coroutine does.
 */
internal suspend fun <T> Call.blockingRead(block: () -> T): T = coroutineScope {
    val reading = async(Dispatchers.IO) {
        try {
            block()
        } catch (broken: IOException) {
            // the socket closed under a cancelled coroutine is the cancellation, not a lost call
            ensureActive()
            throw com.realtimeregister.kotlin.TransportException(broken)
        }
    }
    try {
        reading.await()
    } catch (cancelled: CancellationException) {
        cancel()
        throw cancelled
    }
}

/**
 * An export's rows as they arrive: one request when the flow is collected, its answer read off
 * the wire one element of `entities` at a time and handed over as [type]. The answer is never
 * held whole, and a collector that stops early closes it.
 */
internal fun <T : Any> ApiClient.exportRows(request: Request, type: Class<T>): Flow<T> = flow {
    val adapter = Serializer.moshi.adapter(type)
    val call = client.newCall(request)
    call.awaitResponse().use { response ->
        if (!response.isSuccessful) throw call.blockingRead { com.realtimeregister.kotlin.failedExport(response) }
        val rows = ArrayDeque<String>()
        val scanner = com.realtimeregister.kotlin.EntityScanner { row -> rows.addLast(row) }
        val source = response.body.source()
        val buffer = okio.Buffer()
        while (true) {
            if (call.blockingRead { source.read(buffer, 65536L) } < 0L) break
            // hold back a trailing incomplete utf-8 sequence so a multibyte character split
            // across transport chunks is never mis-decoded
            var complete = buffer.size
            var back = 0L
            while (back < 3L && back < buffer.size) {
                val byte = buffer[buffer.size - 1L - back].toInt() and 0xff
                if (byte < 0x80) break
                if (byte >= 0xc0) {
                    val expected = if (byte >= 0xf0) 4L else if (byte >= 0xe0) 3L else 2L
                    if (expected > back + 1L) complete = buffer.size - (back + 1L)
                    break
                }
                back++
            }
            scanner.feed(buffer.readUtf8(complete))
            while (rows.isNotEmpty()) adapter.fromJson(rows.removeFirst())?.let { emit(it) }
        }
        if (buffer.size > 0L) scanner.feed(buffer.readUtf8())
        while (rows.isNotEmpty()) adapter.fromJson(rows.removeFirst())?.let { emit(it) }
        // a body that ended before the `]` closing `entities` was cut short: the rows that
        // came are handed over, and the export fails as one whose answer broke off
        if (!scanner.complete) {
            throw com.realtimeregister.kotlin.TransportException(java.io.EOFException("the export's answer ended before its last row"))
        }
    }
}

/**
 * An export's answer copied into [sink] as it arrives, unparsed: suspends until the copy is done,
 * and stops it, closing the answer, when the coroutine is cancelled. A body that ends before
 * the export does fails as the row-yielding export does; the bytes that came stay written.
 */
internal suspend fun ApiClient.exportTo(request: Request, sink: java.io.OutputStream): Long {
    val call = client.newCall(request)
    return call.awaitResponse().use { response ->
        call.blockingRead {
            if (!response.isSuccessful) throw com.realtimeregister.kotlin.failedExport(response)
            // the scanner reads only ascii structure, which latin-1 decodes byte for byte, so
            // a utf-8 character split across reads is harmless
            val scanner = com.realtimeregister.kotlin.EntityScanner()
            val source = response.body.byteStream()
            val buffer = ByteArray(65536)
            var written = 0L
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                sink.write(buffer, 0, read)
                scanner.feed(String(buffer, 0, read, Charsets.ISO_8859_1))
                written += read
            }
            // read by blockingRead as a broken answer, the row-yielding export's failure
            if (!scanner.complete) throw java.io.EOFException("the export's answer ended before its last row")
            written
        }
    }
}
