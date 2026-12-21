package com.realtimeregister.kotlin

import java.util.concurrent.ConcurrentHashMap

/**
 * Where a client's `*Cached` reads keep their answers: strings in, strings out, each for as
 * long as the api says the answer stays good. A client takes one at construction
 * (`RealtimeRegisterClient(apiKey, cache = ...)`) and has an [InMemoryCache] of its own when
 * it is given none. Implement it over a shared store - redis, say - to share answers between
 * clients or processes: the functions suspend, so a store with a client of its own can be
 * asked without blocking a thread.
 *
 * A key starts with the api's base url and the client's customer handle, so one store keeps
 * one environment's and one customer's answers apart from another's. The handle is an
 * identifier, not a secret: anyone who knows it can derive the key, and every api key of one
 * customer shares its entries. That separates tenants in a store you control; it is not a
 * boundary against someone who can already read the store.
 */
public interface CacheProvider {
    /** The value stored under [key], or null when there is none or it has expired. */
    public suspend fun get(key: String): String?

    /** Stores [value] under [key] for [ttl]. */
    public suspend fun put(key: String, value: String, ttl: java.time.Duration)

    /** Forgets every value. */
    public suspend fun clear()
}

/**
 * A [CacheProvider] in this process's memory, a map whose entries expire when read. It does
 * not bound its size: the cached reads have few distinct keys, and a store that needs a bound
 * belongs in a provider of your own.
 */
public class InMemoryCache : CacheProvider {
    private class Entry(val expiresAtNanos: Long, val value: String)

    private val entries = ConcurrentHashMap<String, Entry>()

    override suspend fun get(key: String): String? {
        val entry = entries[key] ?: return null
        if (System.nanoTime() - entry.expiresAtNanos >= 0) {
            entries.remove(key, entry)
            return null
        }
        return entry.value
    }

    override suspend fun put(key: String, value: String, ttl: java.time.Duration) {
        entries[key] = Entry(System.nanoTime() + ttl.toNanos(), value)
    }

    override suspend fun clear() {
        entries.clear()
    }
}

/**
 * `server|customer|operation|<the arguments as one json array>`: an absent argument is null,
 * a map an object with its keys sorted, a list an array, anything else (an enum, a filter
 * condition, an order value) the string it is sent as. The array keeps every argument apart
 * whatever it holds, so `("a|b", "c")` and `("a", "b|c")` are two keys. Keys are stable
 * within this client.
 */
internal fun cacheKey(server: String, customer: String?, operation: String, vararg arguments: Any?): String =
    listOf(server, customer ?: "", operation, arguments.toList().map(::spell).let(json::toJson)).joinToString("|")

private val json = com.realtimeregister.kotlin.infrastructure.Serializer.moshi.adapter(Any::class.java).serializeNulls()

private fun spell(argument: Any?): Any? = when (argument) {
    null, is Boolean, is Number, is String -> argument
    is Map<*, *> -> argument.entries.associate { "${it.key}" to spell(it.value) }.toSortedMap()
    is Iterable<*> -> argument.map(::spell)
    else -> argument.toString()
}
