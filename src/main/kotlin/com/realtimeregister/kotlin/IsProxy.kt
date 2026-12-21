/*
 * The IsProxy interface: domain availability over a line protocol of its own on a host of its own,
 * so it is no part of RealtimeRegisterClient. The host and the key are the caller's to supply -
 * never bake them in.
 */

package com.realtimeregister.kotlin

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException
import java.time.Duration
import java.util.Locale
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * No session with IsProxy, or no answer on it that can be read. No api error: IsProxy is no part of
 * the rest api, and this is no ApiException.
 */
public class IsProxyConnectionException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * What IsProxy answers for one domain name.
 *
 * @property extras what a function added: type, price and currency with premium, reason with reason
 */
public data class IsProxyDomain(
    val domain: String,
    val status: String,
    val extras: Map<String, String> = emptyMap(),
) {
    public val isAvailable: Boolean get() = status == STATUS_AVAILABLE
    public val isNotAvailable: Boolean get() = status == STATUS_NOT_AVAILABLE
    public val isInvalid: Boolean get() = status == STATUS_INVALID_DOMAIN
    public val isError: Boolean get() = status == STATUS_ERROR

    public companion object {
        public const val STATUS_ERROR: String = "error"
        public const val STATUS_AVAILABLE: String = "available"
        public const val STATUS_NOT_AVAILABLE: String = "not available"
        public const val STATUS_INVALID_DOMAIN: String = "invalid domain"
    }
}

/**
 * A session with IsProxy. It opens at the first call and stays open, which is what makes the
 * interface fast: [close] ends it, as does leaving a `use` block. An object can be shared between
 * threads: calls take turns on the session.
 *
 * Every session is encrypted: STARTTLS first, a certificate verified against the host, and only
 * then the key. A server that refuses is an error, and the key is never sent in the clear.
 *
 * @throws IllegalArgumentException when the key holds whitespace or a control character, which would
 *     end the command it goes in. The message never carries the key.
 */
public class IsProxy(
    private val host: String,
    private val apiKey: String,
    private val port: Int = DEFAULT_PORT,
    private val readTimeout: Duration = DEFAULT_READ_TIMEOUT,
    private val connectTimeout: Duration = DEFAULT_CONNECT_TIMEOUT,
) : Closeable {
    private val enabled = LinkedHashSet<String>()
    private val buffer = ByteArrayOutputStream()
    private var socket: Socket? = null
    private var input: InputStream? = null

    init {
        refuseInCommand(apiKey, "the api key")
    }

    /**
     * @throws IsProxyConnectionException when there is no session or no readable answer
     * @throws IllegalArgumentException when the name holds whitespace or a control character
     */
    public fun check(domain: String, tld: String): IsProxyDomain = checkMany(domain, listOf(tld)).first()

    /**
     * Checks the name under each tld at once, as the api answers them side by side. The result has
     * the order of the tlds, without a repeated one. Throws as [check] does.
     */
    public fun checkMany(domain: String, tlds: Collection<String>): List<IsProxyDomain> {
        val names = tlds.map { "$domain.$it" }.distinct()
        names.forEach { refuseInCommand(it, "the domain name") }
        return names.chunked(BURST).flatMap { burst -> onSession { checkBurst(burst) } }
    }

    /**
     * Turns on a function of the interface - premium adds a price to a premium name and reason why a
     * name is invalid, where the api gives one - for this session and the next. Returns whether the
     * api took it, and throws as [check] does.
     */
    public fun enable(function: String): Boolean {
        refuseInCommand(function, "the function")
        return onSession {
            val taken = sendEnable(function)
            if (taken) enabled.add(function)
            taken
        }
    }

    /** Ends the session, if there is one. The next call opens another. */
    @Synchronized
    override fun close() {
        val open = socket ?: return
        try {
            open.getOutputStream().write("QUIT\r\n".toByteArray())
        } catch (_: IOException) {
            // it is ending anyway
        }
        drop()
    }

    /**
     * Runs the exchange on the session, and once more on a new one if a session left open from
     * earlier fails: the api closes one it has had enough of, which shows only when it is used.
     * Nothing here changes anything at the api, so a second try is safe.
     */
    @Synchronized
    private fun <T> onSession(exchange: () -> T): T {
        val reused = socket != null
        try {
            connect()
            return exchange()
        } catch (e: IsProxyConnectionException) {
            if (!reused) throw e
        }
        connect()
        return exchange()
    }

    private fun connect() {
        if (socket != null) return
        val plain = Socket()
        try {
            plain.connect(InetSocketAddress(host, port), connectTimeout.toMillis().toInt())
            plain.soTimeout = readTimeout.toMillis().toInt()
            input = plain.getInputStream()
            socket = plain
        } catch (e: IOException) {
            runCatching { plain.close() }
            throw IsProxyConnectionException("cannot connect to IsProxy at $host:$port: ${e.message}", e)
        }
        buffer.reset()

        write("STARTTLS")
        var answer = read()
        if (!OK.containsMatchIn(answer)) fail("IsProxy refused STARTTLS, so the key was not sent: $answer")
        // what is already here came in the clear: read after the handshake, it would pass for an
        // answer from inside it
        if (buffer.size() > 0) fail("IsProxy at $host sent more before the encryption than it should, so the key was not sent")
        encrypt(plain)
        write("LOGIN $apiKey")
        answer = read()
        if (!LOGIN_OK.containsMatchIn(answer)) fail("IsProxy refused the login: $answer")
        for (function in enabled) {
            if (!sendEnable(function)) fail("IsProxy no longer takes the function $function")
        }
    }

    private fun encrypt(plain: Socket) {
        try {
            val secure = SSLContext.getDefault().socketFactory.createSocket(plain, host, port, true) as SSLSocket
            val parameters = secure.sslParameters
            // without this the jvm verifies the chain and not that the certificate is this host's
            parameters.endpointIdentificationAlgorithm = "HTTPS"
            parameters.protocols = secure.supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
            secure.sslParameters = parameters
            secure.soTimeout = readTimeout.toMillis().toInt()
            secure.startHandshake()
            socket = secure
            input = secure.inputStream
        } catch (e: IOException) {
            refuseSession(e)
        } catch (e: GeneralSecurityException) {
            refuseSession(e)
        }
    }

    private fun refuseSession(e: Exception): Nothing =
        fail("no TLS session with IsProxy at $host, so the key was not sent: is its certificate valid for this host? ${e.message}", e)

    private fun sendEnable(function: String): Boolean {
        write("ENABLE $function")
        return OK.containsMatchIn(read())
    }

    /** The checks go out together and the answers come as they are ready, in any order. */
    private fun checkBurst(names: List<String>): List<IsProxyDomain> {
        write(names.joinToString("\r\n") { "IS $it" })
        val results = names.map { parse(read()) }
        val positions = names.withIndex().associate { (position, name) -> name.lowercase(Locale.ROOT) to position }
        return results.sortedBy { positions[it.domain.lowercase(Locale.ROOT)] ?: names.size }
    }

    /**
     * `<domain> <status>`, then `(key=value,...)` when a function adds to it, with `(`, `)` and `,`
     * in a value escaped by a backslash. A status this client does not know yet is kept.
     */
    private fun parse(line: String): IsProxyDomain {
        // `400 not authenticated` has the shape of an answer, and is an error
        val match = if (CODE.containsMatchIn(line)) null else ANSWER.matchEntire(line)
        match ?: fail("an answer from IsProxy that is no check result: $line")
        val extras = LinkedHashMap<String, String>()
        val listed = match.groupValues[3]
        if (listed.isNotEmpty()) {
            for (extra in listed.split(EXTRA_SEPARATOR)) {
                val key = extra.substringBefore('=')
                val value = extra.substringAfter('=', "")
                extras[key] = value.replace(ESCAPE, "$1")
            }
        }
        return IsProxyDomain(match.groupValues[1], match.groupValues[2], extras)
    }

    private fun write(command: String) {
        try {
            val output = socket!!.getOutputStream()
            output.write("$command\r\n".toByteArray())
            output.flush()
        } catch (e: IOException) {
            fail("the connection to IsProxy at $host was lost", e)
        }
    }

    private fun read(): String {
        val chunk = ByteArray(65536)
        while (true) {
            val held = buffer.toByteArray()
            val end = held.indexOf('\n'.code.toByte())
            if (end >= 0) {
                buffer.reset()
                buffer.write(held, end + 1, held.size - end - 1)
                return String(held, 0, end, Charsets.UTF_8).trim()
            }
            val count = try {
                input!!.read(chunk)
            } catch (e: SocketTimeoutException) {
                fail("IsProxy at $host did not answer within ${readTimeout.toMillis()} ms", e)
            } catch (e: IOException) {
                fail("the connection to IsProxy at $host was lost", e)
            }
            if (count < 0) fail("the connection to IsProxy at $host was lost")
            buffer.write(chunk, 0, count)
        }
    }

    /** Ends the session, as a late answer on it would be read as the answer to the next check. */
    private fun fail(message: String, cause: Throwable? = null): Nothing {
        drop()
        throw IsProxyConnectionException(message, cause)
    }

    private fun drop() {
        runCatching { socket?.close() }
        socket = null
        input = null
    }

    public companion object {
        public const val DEFAULT_PORT: Int = 2001

        /** How long to wait for the connection itself. */
        public val DEFAULT_CONNECT_TIMEOUT: Duration = Duration.ofSeconds(10)

        /** How long to wait for the next line of an answer. */
        public val DEFAULT_READ_TIMEOUT: Duration = Duration.ofSeconds(60)

        /** How many checks go out at once: both sides stop to write once their buffers fill up. */
        private const val BURST = 100

        private val OK = Regex("^100\\s+ok\\b", RegexOption.IGNORE_CASE)
        private val LOGIN_OK = Regex("^100\\s+login ok\\b", RegexOption.IGNORE_CASE)
        private val CODE = Regex("^\\d{3}\\s")
        private val ANSWER = Regex("^(\\S+)\\s+([^()\\s][^()]*?)(?:\\s*\\((.*)\\))?$")
        private val EXTRA_SEPARATOR = Regex("(?<!\\\\),")
        private val ESCAPE = Regex("\\\\([(),])")
        private val NOT_IN_A_COMMAND = Regex("[\\s\\x00-\\x1F\\x7F]")

        /**
         * It goes into a command of words on one line, so anything else would end the word or the
         * command: a line break in a name sends a command of its own, and a space in IS makes the
         * first word an api key. The message never carries the value.
         */
        private fun refuseInCommand(value: String, what: String) {
            require(value.isNotEmpty() && !NOT_IN_A_COMMAND.containsMatchIn(value)) {
                "$what is empty or holds whitespace or a control character, so it is refused"
            }
        }
    }
}
