// The conditions a listing's `filter` takes, and the field handles that build them.
package com.realtimeregister.kotlin

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * One condition of a listing's `filter`: a field, an operator and a value. A listing takes
 * a list of them and sends each as one query parameter, in the order given, so the same
 * field may appear more than once (`domainName:not_like=a%&domainName:not_like=b%`); the
 * api ANDs them.
 *
 * Build one from a field handle of the listing's typed filter (`DomainFilter.domainName notLike
 * "a%"`), or its `field(name)` for a name only known as text. [L] is that filter, so a condition
 * fits the listing it was built for and no other (`DomainCondition` for `listDomains`):
 *
 * ```
 * client.domains.listDomains(filter = listOf(
 *     DomainFilter.domainName notLike "a%",
 *     DomainFilter.domainName notLike "b%",
 *     DomainFilter.expiryDate lt OffsetDateTime.now(),
 * ))
 * ```
 *
 * A handle refuses what the api cannot be sent with an [IllegalArgumentException], when the
 * condition is built: an empty `isIn`/`notIn`, a value of one that contains a comma (the api
 * splits the value on commas), and a `field(name)` that is not ASCII letters.
 */
public class Filter<L> private constructor(
    /** The query parameter name: the field, then `:operator` unless the operator is `eq`. */
    public val key: String,
    /** The query parameter value, formatted for the wire. */
    public val value: String,
) {
    override fun equals(other: Any?): Boolean = other is Filter<*> && other.key == key && other.value == value

    override fun hashCode(): Int = 31 * key.hashCode() + value.hashCode()

    override fun toString(): String = "$key=$value"

    internal companion object {
        private val FIELD_NAME = Regex("^[a-zA-Z]+$")

        /** A listing's `field(name)`: a name that is not ASCII letters is refused. */
        internal fun <L> named(name: String): TextField<L> {
            require(FIELD_NAME.matches(name)) { "filter field name must be ASCII letters only, got \"$name\"" }
            return TextField(name)
        }

        internal fun <L> of(field: String, operator: String, value: String): Filter<L> =
            Filter(if (operator == "eq") field else "$field:$operator", value)

        internal fun <T, L> list(field: String, operator: String, values: Iterable<T>, format: (T) -> String): Filter<L> {
            val formatted = values.map(format)
            require(formatted.isNotEmpty()) { "$operator on filter field $field needs at least one value, got an empty list" }
            formatted.firstOrNull { it.contains(',') }?.let {
                throw IllegalArgumentException("$operator on filter field $field cannot send \"$it\": the api splits the value on every comma")
            }
            return of(field, operator, formatted.joinToString(","))
        }

        /** UTC with a Z, to the second, with milliseconds only when there are any. */
        internal fun formatInstant(value: Instant): String =
            DateTimeFormatter.ISO_INSTANT.format(value.truncatedTo(ChronoUnit.MILLIS))
    }
}

/** The handle of a text field: every operator. */
public class TextField<L> internal constructor(
    /** The field's name on the wire. */
    public val field: String,
) {
    public infix fun eq(value: String): Filter<L> = Filter.of(field, "eq", value)
    public infix fun ne(value: String): Filter<L> = Filter.of(field, "ne", value)
    public infix fun like(pattern: String): Filter<L> = Filter.of(field, "like", pattern)
    public infix fun notLike(pattern: String): Filter<L> = Filter.of(field, "not_like", pattern)
    public infix fun gt(value: String): Filter<L> = Filter.of(field, "gt", value)
    public infix fun lt(value: String): Filter<L> = Filter.of(field, "lt", value)
    public infix fun gte(value: String): Filter<L> = Filter.of(field, "gte", value)
    public infix fun lte(value: String): Filter<L> = Filter.of(field, "lte", value)
    public infix fun isIn(values: Iterable<String>): Filter<L> = Filter.list(field, "in", values) { it }
    public fun isIn(vararg values: String): Filter<L> = isIn(values.asList())
    public infix fun notIn(values: Iterable<String>): Filter<L> = Filter.list(field, "not_in", values) { it }
    public fun notIn(vararg values: String): Filter<L> = notIn(values.asList())
    public fun isNull(): Filter<L> = Filter.of(field, "null", "true")
    public fun notNull(): Filter<L> = Filter.of(field, "not_null", "true")
}

/** The handle of an integer field, over [T] (the field's `Int` or `Long`). */
public class NumberField<T : Number, L> internal constructor(
    /** The field's name on the wire. */
    public val field: String,
) {
    public infix fun eq(value: T): Filter<L> = Filter.of(field, "eq", value.toString())
    public infix fun ne(value: T): Filter<L> = Filter.of(field, "ne", value.toString())
    public infix fun gt(value: T): Filter<L> = Filter.of(field, "gt", value.toString())
    public infix fun lt(value: T): Filter<L> = Filter.of(field, "lt", value.toString())
    public infix fun gte(value: T): Filter<L> = Filter.of(field, "gte", value.toString())
    public infix fun lte(value: T): Filter<L> = Filter.of(field, "lte", value.toString())
    public infix fun isIn(values: Iterable<T>): Filter<L> = Filter.list(field, "in", values) { it.toString() }
    public fun isIn(vararg values: T): Filter<L> = isIn(values.asList())
    public infix fun notIn(values: Iterable<T>): Filter<L> = Filter.list(field, "not_in", values) { it.toString() }
    public fun notIn(vararg values: T): Filter<L> = notIn(values.asList())
    public fun isNull(): Filter<L> = Filter.of(field, "null", "true")
    public fun notNull(): Filter<L> = Filter.of(field, "not_null", "true")
}

/**
 * The handle of a timestamp field. A value is sent in UTC with a Z, to the second, with
 * milliseconds only when there are any: an [OffsetDateTime] or [ZonedDateTime] is converted
 * from its offset, sub-millisecond digits are dropped.
 */
public class TimeField<L> internal constructor(
    /** The field's name on the wire. */
    public val field: String,
) {
    public infix fun eq(value: OffsetDateTime): Filter<L> = eq(value.toInstant())
    public infix fun gt(value: OffsetDateTime): Filter<L> = gt(value.toInstant())
    public infix fun lt(value: OffsetDateTime): Filter<L> = lt(value.toInstant())
    public infix fun gte(value: OffsetDateTime): Filter<L> = gte(value.toInstant())
    public infix fun lte(value: OffsetDateTime): Filter<L> = lte(value.toInstant())
    public infix fun eq(value: ZonedDateTime): Filter<L> = eq(value.toInstant())
    public infix fun gt(value: ZonedDateTime): Filter<L> = gt(value.toInstant())
    public infix fun lt(value: ZonedDateTime): Filter<L> = lt(value.toInstant())
    public infix fun gte(value: ZonedDateTime): Filter<L> = gte(value.toInstant())
    public infix fun lte(value: ZonedDateTime): Filter<L> = lte(value.toInstant())
    public infix fun eq(value: Instant): Filter<L> = Filter.of(field, "eq", Filter.formatInstant(value))
    public infix fun gt(value: Instant): Filter<L> = Filter.of(field, "gt", Filter.formatInstant(value))
    public infix fun lt(value: Instant): Filter<L> = Filter.of(field, "lt", Filter.formatInstant(value))
    public infix fun gte(value: Instant): Filter<L> = Filter.of(field, "gte", Filter.formatInstant(value))
    public infix fun lte(value: Instant): Filter<L> = Filter.of(field, "lte", Filter.formatInstant(value))
    public fun isNull(): Filter<L> = Filter.of(field, "null", "true")
    public fun notNull(): Filter<L> = Filter.of(field, "not_null", "true")
}

/** The handle of a boolean field. */
public class BooleanField<L> internal constructor(
    /** The field's name on the wire. */
    public val field: String,
) {
    public infix fun eq(value: Boolean): Filter<L> = Filter.of(field, "eq", value.toString())
    public infix fun ne(value: Boolean): Filter<L> = Filter.of(field, "ne", value.toString())
    public fun isNull(): Filter<L> = Filter.of(field, "null", "true")
    public fun notNull(): Filter<L> = Filter.of(field, "not_null", "true")
}

/**
 * The handle of an enum field, over [T]: the generated enum, sent as its wire value, or a
 * string for a field whose values have no enum of their own. [like] and [notLike] take a
 * pattern string, not a value.
 */
public class EnumField<T : Any, L> internal constructor(
    /** The field's name on the wire. */
    public val field: String,
) {
    // a generated enum's toString() is its wire value; its UNRECOGNIZED is no value the api takes
    private fun wire(value: T): String {
        require((value as? Enum<*>)?.name != "UNRECOGNIZED") {
            "filter field $field cannot send UNRECOGNIZED, the member a value this client does not know reads as"
        }
        return value.toString()
    }

    public infix fun eq(value: T): Filter<L> = Filter.of(field, "eq", wire(value))
    public infix fun ne(value: T): Filter<L> = Filter.of(field, "ne", wire(value))
    public infix fun like(pattern: String): Filter<L> = Filter.of(field, "like", pattern)
    public infix fun notLike(pattern: String): Filter<L> = Filter.of(field, "not_like", pattern)
    public infix fun isIn(values: Iterable<T>): Filter<L> = Filter.list(field, "in", values) { wire(it) }
    public fun isIn(vararg values: T): Filter<L> = isIn(values.asList())
    public infix fun notIn(values: Iterable<T>): Filter<L> = Filter.list(field, "not_in", values) { wire(it) }
    public fun notIn(vararg values: T): Filter<L> = notIn(values.asList())
    public fun isNull(): Filter<L> = Filter.of(field, "null", "true")
    public fun notNull(): Filter<L> = Filter.of(field, "not_null", "true")
}

/**
 * One value a listing sorts on: a field, ascending or descending. The listing's typed order
 * holds the values it documents (`DomainOrder.expiryDateDesc`), and its `fromText` one only
 * known as text. [L] is the listing's typed filter, as for [Filter].
 */
public class Order<L> internal constructor(
    /** The value on the wire: the field name, `-` before it for descending. */
    public val value: String,
) {
    override fun equals(other: Any?): Boolean = other is Order<*> && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value
}

/**
 * One name of a `fields` selection. An entity's generated fields hold the names it documents
 * ([L] is that object, `DomainFields` for a domain, with `fromText` for one only known as text),
 * so another's does not fit.
 */
public class Field<L> internal constructor(
    /** The name on the wire. */
    public val value: String,
) {
    override fun equals(other: Any?): Boolean = other is Field<*> && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value
}
