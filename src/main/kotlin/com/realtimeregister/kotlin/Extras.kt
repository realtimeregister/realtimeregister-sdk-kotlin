package com.realtimeregister.kotlin

import com.realtimeregister.kotlin.apis.*
import com.realtimeregister.kotlin.infrastructure.ApiClient
import com.realtimeregister.kotlin.models.BillableAction
import com.realtimeregister.kotlin.models.CommandBillable
import com.realtimeregister.kotlin.models.Quote

/** Where a client sends its requests. [OTE] is the test environment, with keys of its own. */
public enum class ApiEnvironment(internal val baseUrl: String) {
    PRODUCTION("https://api.yoursrs.com/v2"),
    OTE("https://api.yoursrs-ote.com/v2"),
}

/**
 * The Realtime Register api: one property per group of operations (`client.domains`,
 * `client.contacts`, ...). Every operation suspends until the api has answered, and cancelling
 * the coroutine that waits cancels the request.
 *
 * @param apiKey the plain api key; the client sends it as `Authorization: ApiKey <key>`. It is
 *   the caller's to supply - never bake it in. A key holding a control character (the newline
 *   a key read from a file keeps, say) is refused with an [IllegalArgumentException] that
 *   leaves the key out.
 * @param customer the customer handle the operations under `/customers/{customer}` and the
 *   commands that carry one act for. A client speaks for one customer: build a second one to
 *   act for another.
 * @param environment production, or [ApiEnvironment.OTE], the test environment.
 * @param readTimeout the deadline of a read - any GET that is not an export. okhttp's read
 *   timeout is an idle deadline between bytes, not a ceiling on the whole transfer, so an
 *   answer that is still arriving is never cut off.
 * @param commandTimeout the deadline of a command - POST, PUT, PATCH, DELETE - waiting on the
 *   api's answer, which can be real work at a registry; applied as okhttp's read timeout of
 *   that call. okhttp's own write timeout is left at its default; set it through [configureHttp].
 * @param exportTimeout the deadline of an export: every matching record in one answer, which
 *   takes as long as the estate is large.
 * @param connectTimeout how long to wait for the connection itself.
 * @param cache where the `*Cached` reads keep their answers; an [InMemoryCache] of this
 *   client's own unless given one to share.
 * @param configureHttp adds to the okhttp builder, for a logger, a proxy or a test double. The
 *   client's own interceptor runs after yours and has the last word on the deadline, and a
 *   command still goes out on a client that does not retry.
 * @param baseUrl where the requests go instead of [environment]'s address: a local server in a
 *   test.
 */
public class RealtimeRegisterClient(
    apiKey: String,
    customer: String? = null,
    environment: ApiEnvironment = ApiEnvironment.PRODUCTION,
    readTimeout: java.time.Duration = DEFAULT_READ_TIMEOUT,
    commandTimeout: java.time.Duration = DEFAULT_COMMAND_TIMEOUT,
    exportTimeout: java.time.Duration = DEFAULT_EXPORT_TIMEOUT,
    connectTimeout: java.time.Duration = DEFAULT_CONNECT_TIMEOUT,
    cache: CacheProvider = InMemoryCache(),
    configureHttp: (okhttp3.OkHttpClient.Builder) -> Unit = {},
    baseUrl: String? = null,
) {
    public companion object {
        /** The deadline of a read - any GET that is not an export: one minute. */
        @JvmField
        public val DEFAULT_READ_TIMEOUT: java.time.Duration = java.time.Duration.ofMinutes(1)

        /** The deadline of a command - POST, PUT, PATCH, DELETE: five minutes. */
        @JvmField
        public val DEFAULT_COMMAND_TIMEOUT: java.time.Duration = java.time.Duration.ofMinutes(5)

        /** The deadline of an export: one hour. */
        @JvmField
        public val DEFAULT_EXPORT_TIMEOUT: java.time.Duration = java.time.Duration.ofHours(1)

        /** How long to wait for the connection itself: ten seconds. */
        @JvmField
        public val DEFAULT_CONNECT_TIMEOUT: java.time.Duration = java.time.Duration.ofSeconds(10)
    }

    init {
        require(apiKey.isNotEmpty()) { "an api key is required" }
        checkApiKey(apiKey)
    }

    /** Where this client sends its requests. */
    public val baseUrl: String = baseUrl ?: environment.baseUrl

    // okhttp keeps a deadline as int milliseconds: one longer than that (about 24.8 days) is
    // capped there, which is as good as none
    private fun millis(deadline: java.time.Duration): Int {
        require(!deadline.isNegative) { "a deadline cannot be negative: $deadline" }
        return if (deadline > java.time.Duration.ofMillis(Int.MAX_VALUE.toLong())) Int.MAX_VALUE else deadline.toMillis().toInt()
    }

    private val readMillis = millis(readTimeout)
    private val commandMillis = millis(commandTimeout)
    private val exportMillis = millis(exportTimeout)

    // The deadline is chosen per call by an interceptor, which okhttp lets set the read timeout
    // of the call it is handling: an export's request carries the [Export] tag. The
    // dispatcher's threads are daemons, so a program whose work is done is not kept alive by an
    // idle one.
    private val httpClient: okhttp3.OkHttpClient = okhttp3.OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher(java.util.concurrent.ThreadPoolExecutor(
            0, Int.MAX_VALUE, 60, java.util.concurrent.TimeUnit.SECONDS, java.util.concurrent.SynchronousQueue(),
        ) { runnable -> Thread(runnable, "realtimeregister-http").apply { isDaemon = true } }))
        .connectTimeout(millis(connectTimeout).toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
        .readTimeout(readMillis.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
        .apply(configureHttp)
        // added after the caller's, so it runs after them and has the last word on the deadline
        .addInterceptor { chain ->
            val request = chain.request()
            val deadline = when {
                !request.method.equals("GET", ignoreCase = true) -> commandMillis
                request.tag(Export::class.java) != null -> exportMillis
                else -> readMillis
            }
            chain.withReadTimeout(deadline, java.util.concurrent.TimeUnit.MILLISECONDS)
                .proceed(request)
        }
        .build()

    private val http = ApiClient(this.baseUrl, CommandSafeCallFactory(httpClient), apiKey, customer, cache)

    public val acme: AcmeApi = AcmeApi(http)
    public val brands: BrandsApi = BrandsApi(http)
    public val contacts: ContactsApi = ContactsApi(http)
    public val dns: DnsApi = DnsApi(http)
    public val domains: DomainsApi = DomainsApi(http)
    public val financial: FinancialApi = FinancialApi(http)
    public val hosts: HostsApi = HostsApi(http)
    public val notifications: NotificationsApi = NotificationsApi(http)
    public val processes: ProcessesApi = ProcessesApi(http)
    public val providers: ProvidersApi = ProvidersApi(http)
    public val sitelock: SitelockApi = SitelockApi(http)
    public val ssl: SslApi = SslApi(http)
}

/**
 * A notification as the api sends it - the body of a webhook call - read as its type: a
 * [com.realtimeregister.kotlin.models.TransferDomainNotification] for a transfer, and so on, the base type for one this
 * version of the client does not know. A property this version does not know is left out.
 *
 * @throws IllegalArgumentException when [json] is no notification: empty, not json, or json
 * that lacks a property every notification has or holds a value of the wrong type. Its cause
 * is the reader's own error.
 */
public fun parseNotification(json: String): com.realtimeregister.kotlin.models.Notification {
    val notification = try {
        com.realtimeregister.kotlin.infrastructure.Serializer.moshi.adapter(com.realtimeregister.kotlin.models.Notification::class.java).fromJson(json)
    } catch (notJson: java.io.IOException) {
        // the json ends early (EOFException) or is no json (JsonEncodingException)
        throw IllegalArgumentException("the body is no notification: ${notJson.message}", notJson)
    } catch (notNotification: com.squareup.moshi.JsonDataException) {
        // json, but not a notification's: a required property missing, a value of the wrong type
        throw IllegalArgumentException("the body is no notification: ${notNotification.message}", notNotification)
    }
    return notification ?: throw IllegalArgumentException("the body is null, not a notification")
}

/**
 * A quote's lines as a command's `billables`, in the quote's order, to consent to its
 * charges. Only product, action and quantity: the api refuses a command's billable with
 * anything else. A line whose action is unknown to this client cannot be sent back and is
 * left out; the api then asks again, it never charges more.
 */
public fun commandBillables(quote: Quote): Set<CommandBillable> =
    quote.billables.orEmpty().filter { it.action != BillableAction.UNRECOGNIZED }
        .mapTo(LinkedHashSet()) { CommandBillable(it.product, it.action, it.quantity) }

/**
 * Refuses a request whose path or query carries an enum's `UNRECOGNIZED`: the member a value
 * this client does not know reads as is no value the api accepts. (Its body is refused by the
 * serializer that writes it.)
 */
internal fun refuseUnrecognized(vararg values: Any?) {
    for (value in values) {
        when (value) {
            is Enum<*> -> require(value.name != "UNRECOGNIZED") {
                com.realtimeregister.kotlin.infrastructure.unrecognizedRefusal(value.javaClass.simpleName)
            }
            is Iterable<*> -> value.forEach { refuseUnrecognized(it) }
        }
    }
}

/** The tag an export's request carries: the client gives that call the export's deadline. */
internal object Export

/**
 * A path parameter as one url segment, every byte outside RFC 3986's unreserved set
 * (`A-Z a-z 0-9 - . _ ~`) percent-encoded: a server reads `;` as the start of path parameters
 * and may read `+` as a space, so nothing but the unreserved set goes out raw. "", "." and ".."
 * are refused: in the url they are no segment at all, okhttp resolves dot segments, and the
 * call would reach another endpoint.
 */
internal fun pathSegment(name: String, value: String): String {
    require(value != "" && value != "." && value != "..") {
        "path parameter $name is \"$value\": a path parameter cannot be empty, \".\" or \"..\""
    }
    val hex = "0123456789ABCDEF"
    return buildString {
        for (byte in value.encodeToByteArray()) {
            val octet = byte.toInt() and 0xff
            val char = octet.toChar()
            if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char in "-._~") {
                append(char)
            } else {
                append('%').append(hex[octet shr 4]).append(hex[octet and 0xf])
            }
        }
    }
}

/**
 * The push-fed scanner behind the streamed export: a character-level state machine that
 * tracks strings and escapes, finds the "entities" key at object depth 1, and hands the json
 * text of one element to the handler per complete array element. Characters retained for the
 * final slice of an in-flight element are never re-scanned (the resume offset). [complete]
 * says whether the body fed so far is a whole one. Without a handler it only watches for the
 * end of the body: no element is retained.
 */
internal class EntityScanner(private val handler: ((String) -> Unit)? = null) {
    private val key = "entities"
    private val builder = StringBuilder()
    private var found = false
    private var inString = false
    private var escaped = false
    private var done = false
    private var depth = 0
    private var scanFrom = 0
    private var elementStart = -1
    // Locating the array is its own state machine, because `entities` is only the key
    // when it is a key, at the top level. Searching the body for the quoted text - which
    // is what this used to do - matches it wherever it appears, and then streams whatever
    // array comes next: {"note": "entities", "tags": [..], "entities": [..]} and
    // {"meta": {"entities": [..]}, "entities": [..]} both yielded the decoy.
    private var prePos = 0
    private var preInString = false
    private var preEscaped = false
    private var preDepth = 0
    private var preStringStart = -1
    private var preState = 0 // 0 scanning, 1 read the key (want ':'), 2 read ':' (want '[')
    private var closed = false // the top-level value ended without an `entities` array

    /**
     * Whether the body is whole: the `]` closing `entities` arrived, or the top-level value
     * closed without one. A body that ends before either was cut short, whatever the
     * transport said of its end.
     */
    val complete: Boolean get() = done || closed

    private fun emit(from: Int, to: Int) {
        handler?.invoke(builder.substring(from, to))
    }

    fun feed(chunk: String) {
        if (done || closed) return
        builder.append(chunk)
        if (!found) {
            while (prePos < builder.length) {
                val char = builder[prePos]
                if (preInString) {
                    when {
                        preEscaped -> preEscaped = false
                        char == '\\' -> preEscaped = true
                        char == '"' -> {
                            preInString = false
                            if (preDepth == 1 && preState == 0 &&
                                builder.substring(preStringStart + 1, prePos) == key
                            ) {
                                preState = 1
                            }
                        }
                    }
                    prePos++
                    continue
                }
                if (preState != 0 && (char == ' ' || char == '\t' || char == '\r' || char == '\n')) {
                    prePos++
                    continue
                }
                if (preState == 1) {
                    preState = if (char == ':') 2 else 0
                    if (preState == 2) {
                        prePos++
                        continue
                    }
                } else if (preState == 2) {
                    if (char == '[') {
                        found = true
                        prePos++
                        break
                    }
                    preState = 0
                }
                when (char) {
                    '"' -> {
                        preInString = true
                        preStringStart = prePos
                    }
                    '{', '[' -> preDepth++
                    '}', ']' -> if (--preDepth == 0) {
                        closed = true
                        return
                    }
                }
                prePos++
            }
            if (!found) {
                // nothing behind the scan is needed again, except a string it is still
                // inside - that one has to stay whole to be compared
                val keep = if (preInString) preStringStart else prePos
                if (keep > 0) {
                    builder.delete(0, keep)
                    prePos -= keep
                    if (preInString) preStringStart -= keep
                }
                return
            }
            builder.delete(0, prePos)
            prePos = 0
            scanFrom = 0
        }
        var position = scanFrom
        while (position < builder.length) {
            val char = builder[position]
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
            } else if (char == '"') {
                inString = true
                if (depth == 0 && elementStart < 0) elementStart = position
            } else if (char == '{' || char == '[') {
                if (depth == 0 && elementStart < 0) elementStart = position
                depth++
            } else if (char == '}' || char == ']') {
                if (depth == 0) {
                    if (elementStart >= 0) emit(elementStart, position)
                    done = true
                    return
                }
                depth--
                if (depth == 0) {
                    emit(elementStart, position + 1)
                    elementStart = -1
                }
            } else if (depth == 0 && char == ',') {
                if (elementStart >= 0) {
                    emit(elementStart, position)
                    elementStart = -1
                }
            } else if (depth == 0 && elementStart < 0 && char !in " \t\r\n") {
                elementStart = position // a bare scalar element (number, true, null)
            }
            position++
        }
        // retain an element in flight for the final slice, never re-scan it; without a handler
        // there is no slice to take, so nothing is retained
        if (elementStart >= 0 && handler != null) {
            builder.delete(0, elementStart)
        } else {
            builder.setLength(0)
        }
        if (elementStart >= 0) elementStart = 0
        scanFrom = builder.length
    }
}

/**
 * Refuses an api key holding a control character (U+0000-U+001F, U+007F). The key goes out
 * in the Authorization header, where CR or LF ends the header: a key of `"k\r\nX-Evil: 1"`
 * would arrive as a header of its own, and the newline a key read from a file keeps would
 * end the headers there. okhttp refuses one too, but only at send time. The
 * message names the character and where it is, never the key: an exception message ends
 * up in a log.
 *
 * @throws IllegalArgumentException when the key holds a control character
 */
internal fun checkApiKey(apiKey: String?) {
    val at = apiKey?.indexOfFirst { it < '\u0020' || it == '\u007f' } ?: -1
    if (at < 0) return
    val character = apiKey!![at]
    val name = when (character) {
        '\r' -> "a carriage return, "
        '\n' -> "a line feed, "
        '\t' -> "a tab, "
        '\u0000' -> "a NUL, "
        else -> ""
    }
    throw IllegalArgumentException(
        "the api key contains a control character ($name" +
            String.format(java.util.Locale.ROOT, "U+%04X at position %d of %d", character.code, at, apiKey.length) +
            "): it goes out in the Authorization header, where a line break ends the header and starts another, " +
            "so it is refused and nothing was sent. A key read from a file or an environment variable often " +
            "ends in a newline - trim it"
    )
}

/**
 * Decodes the base64 of a `format: byte` value into the bytes it encodes. Strict: standard
 * base64 with its padding, whitespace and line breaks anywhere ignored, anything else
 * refused with IllegalArgumentException. Byte for byte, never through a text decoding, so a
 * zip or any other binary content arrives intact.
 */
internal fun decodeBase64(encoded: ByteArray): ByteArray {
    val compact = encoded.filter { it != ' '.code.toByte() && it != '\t'.code.toByte() && it != '\r'.code.toByte() && it != '\n'.code.toByte() }.toByteArray()
    require(compact.size % 4 == 0) { "not base64: ${compact.size} characters, not a multiple of 4" }
    // the basic decoder refuses every character outside the standard alphabet
    return java.util.Base64.getDecoder().decode(compact)
}

/**
 * For the generated plain method of an operation that answers `format: byte` (the
 * certificate download), not for callers: the decoded body, where the raw `*WithHttpInfo`
 * keeps the wire's base64. A body that is not base64 is an IllegalStateException, not
 * garbage bytes.
 */
internal fun decodeBase64Body(body: ByteArray): ByteArray =
    try {
        decodeBase64(body)
    } catch (notBase64: IllegalArgumentException) {
        throw IllegalStateException("the response body is not the base64 the api declares (${notBase64.message})", notBase64)
    }


/**
 * Sends a read (GET, HEAD) on [reads], and a command (POST, PUT, PATCH, DELETE) on a client
 * derived from it - the same interceptors, deadlines and dispatcher - that never sends a
 * command twice.
 *
 * The api may have read a command and started a process before its answer was lost, and
 * nothing tells a second createDomain or renewDomain from the first (the api takes no
 * idempotency key). okhttp re-sends a request whose connection failed - a pooled one the api
 * closed, or one dropped while the api worked on it - so the command client has that retry
 * off, and sends on a fresh connection: its own pool keeps no idle connection, so a command
 * never picks up a pooled one the api may have closed, and a fresh one that fails is a real
 * failure. The cost is one connect per command. A command whose answer is lost fails after
 * exactly one request, and the caller looks the process up (README, "When a command's answer
 * is lost").
 *
 * okhttp also sends a request again, once, when the answer is a 503 with `Retry-After: 0`
 * ("try again now") - whatever the method, and turning the retry above off does not stop
 * it. A 503 can come after the api acted on the command, so the command client drops a
 * `Retry-After` that okhttp would read as 0 from a 503 before okhttp sees it
 * ([NoImmediateRetryOn503]): the 503 reaches the caller as its error, after one request.
 */
internal class CommandSafeCallFactory(
    /** The client a read goes out on, with the pool reads share. */
    val reads: okhttp3.OkHttpClient,
) : okhttp3.Call.Factory {

    private val commands: okhttp3.OkHttpClient = reads.newBuilder()
        .retryOnConnectionFailure(false)
        // nor redirected: okhttp would follow a 301 or a 302 as a GET, the command never run,
        // and send it again on a 307. The 3xx is the answer, and the error the call throws
        .followRedirects(false)
        .followSslRedirects(false)
        .connectionPool(okhttp3.ConnectionPool(0, 1, java.util.concurrent.TimeUnit.SECONDS))
        // first, so the caller's own network interceptors (a logger) still see the header
        .apply { networkInterceptors().add(0, NoImmediateRetryOn503) }
        .build()

    override fun newCall(request: okhttp3.Request): okhttp3.Call = when (request.method.uppercase()) {
        "GET", "HEAD" -> reads.newCall(request)
        else -> commands.newCall(request)
    }
}

/**
 * The network interceptor of the command client that keeps okhttp from sending a command
 * twice on a 503. okhttp's follow-up step re-sends the request once when a 503 carries a
 * `Retry-After` it reads as 0: the last value of the header, all digits, and zero. Removing
 * the header from that one response (and only that one: any other value means no re-send
 * to okhttp already) leaves okhttp nothing to follow up, and a network interceptor is the
 * one place that runs before that step reads the response.
 */
internal object NoImmediateRetryOn503 : okhttp3.Interceptor {
    private val zero = Regex("0+")

    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        val response = chain.proceed(chain.request())
        val retryAfter = response.header("Retry-After")
        return if (response.code == 503 && retryAfter != null && zero.matches(retryAfter)) {
            response.newBuilder().removeHeader("Retry-After").build()
        } else {
            response
        }
    }
}
