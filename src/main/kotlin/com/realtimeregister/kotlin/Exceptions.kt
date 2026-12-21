package com.realtimeregister.kotlin

import com.squareup.moshi.Types
import com.realtimeregister.kotlin.infrastructure.Response
import com.realtimeregister.kotlin.infrastructure.Serializer
import com.realtimeregister.kotlin.models.SrsError

/**
 * What a call of this client throws when it did not get the answer it asked for: an answer that
 * is an error, [ClientException] (4xx) or [ServerException] (5xx), or no answer at all,
 * [TransportException]. Catch it for "the call failed"; catch a subclass for one way of
 * failing.
 *
 * An error the api sends throws as its type, on any status - `ObjectExistsException`,
 * `ValidationException`, `ProviderUnavailableException`, ... - whose [model] is the error's
 * own body. A type this client does not know yet is a plain [ClientException] or
 * [ServerException] whose [model] is the [SrsError] with its type and message.
 */
public abstract class ApiException internal constructor(message: String?, cause: Throwable? = null) :
    RuntimeException(message, cause) {
    /** The status of the api's answer, null when there was none. */
    public abstract val statusCode: Int?

    /**
     * The `X-Process-Id` header of the failed answer, null when it carried none. Whether it
     * does depends on how far into the api the request got before it failed - a process the
     * api had already created - not on the status, so it is read on every error. It is the id
     * to quote to support and to look the process up by.
     */
    public abstract val processId: Long?

    /**
     * The error body the api sent, read as its [SrsError] - null when the answer carried none
     * (a 401, 403, 404 or 429), one that is not json, or when there was no answer.
     */
    public abstract val model: SrsError?
}

/**
 * A 4xx answer from the api: the request was refused, and sending it again as it is will be
 * refused again. Also the 3xx a command was answered with, which the client does not follow. [response] is the answer as it came, status, headers and body.
 */
public open class ClientException(
    message: String?,
    override val statusCode: Int,
    public val response: Response? = null,
    override val processId: Long? = null,
    override val model: SrsError? = null,
) : ApiException(message)

/**
 * A 5xx answer from the api: it failed to handle the request, or a registry behind it did.
 * `ProviderUnavailableException` and the other types the api answers on a 5xx extend this
 * class, so a retry around [ServerException] catches them. [response] is the answer as it
 * came.
 */
public open class ServerException(
    message: String?,
    override val statusCode: Int,
    public val response: Response? = null,
    override val processId: Long? = null,
    override val model: SrsError? = null,
) : ApiException(message)

/**
 * No answer: the connection failed, broke off, or a deadline passed before the api answered.
 * [cause] is the `IOException` behind it. A command that fails this way may still have run -
 * the client does not send it again; see the README, "When a command's answer is lost".
 */
public class TransportException(cause: java.io.IOException) :
    ApiException("no answer from the api: ${cause.message ?: cause.javaClass.simpleName}", cause) {
    override val statusCode: Int? get() = null
    override val processId: Long? get() = null
    override val model: SrsError? get() = null
}

/**
 * HTTP 429: the command was not run, because the customer's concurrent command limit was
 * reached - as many of its commands were already running as the limit allows, and the queue
 * that waits for one of them to finish was full too.
 *
 * Nothing was done ([processId] is null: no process was created), so it is safe to send the
 * same call again once a running command finishes. The api sends no body and no `Retry-After`
 * with it, and the client does not resend on its own. Thrown for the status alone, on any
 * method and whatever the body.
 */
public class TooManyRequestsException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    model: SrsError? = null,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `AuthcodeInvalidError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.AuthcodeInvalidDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class AuthcodeInvalidException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.AuthcodeInvalidDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `BillableAcknowledgmentNeededException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.BillableAcknowledgmentNeededDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class BillableAcknowledgmentNeededException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.BillableAcknowledgmentNeededDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ConstraintViolationException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ConstraintViolationDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ConstraintViolationException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ConstraintViolationDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ContactUpdateValidationError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ContactUpdateValidationDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ContactUpdateValidationException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ContactUpdateValidationDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `DepositTooSmallException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.DepositTooSmallDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class DepositTooSmallException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.DepositTooSmallDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `DnsConfigurationException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.DnsConfigurationDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class DnsConfigurationException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.DnsConfigurationDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `InsufficientCreditException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.InsufficientCreditDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class InsufficientCreditException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.InsufficientCreditDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `InternalSRSError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.InternalSRSDetails]
 * the api sent. A [ServerException]: the api answers this type with a 5xx.
 */
public class InternalSRSException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.InternalSRSDetails,
    response: Response? = null,
) : ServerException(message, statusCode, response, processId, model)

/**
 * A `InvalidCSRException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.InvalidCSRDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class InvalidCSRException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.InvalidCSRDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `InvalidMessage` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.InvalidMessage]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class InvalidMessageException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.InvalidMessage,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `NoContractException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.NoContractDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class NoContractException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.NoContractDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ObjectDoesNotExist` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ObjectDoesNotExist]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ObjectDoesNotExistException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ObjectDoesNotExist,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ObjectExists` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ObjectExists]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ObjectExistsException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ObjectExists,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ObjectStatusProhibitsOperation` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ObjectStatusProhibitsOperation]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ObjectStatusProhibitsOperationException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ObjectStatusProhibitsOperation,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ProcessError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ProcessDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ProcessException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ProcessDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ProcessStatusProhibitsResume` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ProcessStatusProhibitsResume]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ProcessStatusProhibitsResumeException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ProcessStatusProhibitsResume,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ProviderConnectionError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ProviderConnectionDetails]
 * the api sent. A [ServerException]: the api answers this type with a 5xx.
 */
public class ProviderConnectionException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ProviderConnectionDetails,
    response: Response? = null,
) : ServerException(message, statusCode, response, processId, model)

/**
 * A `ProviderUnavailable` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ProviderUnavailable]
 * the api sent. A [ServerException]: the api answers this type with a 5xx.
 */
public class ProviderUnavailableException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ProviderUnavailable,
    response: Response? = null,
) : ServerException(message, statusCode, response, processId, model)

/**
 * A `UnrecognizedPropertyException` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.UnrecognizedPropertyDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class UnrecognizedPropertyException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.UnrecognizedPropertyDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `UnsupportedTld` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.UnsupportedTld]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class UnsupportedTldException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.UnsupportedTld,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

/**
 * A `ValidationError` error, on whatever status it came: [model] is the [com.realtimeregister.kotlin.models.ValidationDetails]
 * the api sent. A [ClientException]: the api answers this type with a 4xx.
 */
public class ValidationException(
    message: String?,
    statusCode: Int,
    processId: Long?,
    override val model: com.realtimeregister.kotlin.models.ValidationDetails,
    response: Response? = null,
) : ClientException(message, statusCode, response, processId, model)

private val typedErrors: Map<String, (Map<String, Any?>, String?, Int, Long?, Response?) -> ApiException> = mapOf(
    "AuthcodeInvalidError" to { error, message, statusCode, processId, response ->
        AuthcodeInvalidException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.AuthcodeInvalidDetails>(error), response)
    },
    "BillableAcknowledgmentNeededException" to { error, message, statusCode, processId, response ->
        BillableAcknowledgmentNeededException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.BillableAcknowledgmentNeededDetails>(error), response)
    },
    "ConstraintViolationException" to { error, message, statusCode, processId, response ->
        ConstraintViolationException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ConstraintViolationDetails>(error), response)
    },
    "ContactUpdateValidationError" to { error, message, statusCode, processId, response ->
        ContactUpdateValidationException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ContactUpdateValidationDetails>(error), response)
    },
    "DepositTooSmallException" to { error, message, statusCode, processId, response ->
        DepositTooSmallException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.DepositTooSmallDetails>(error), response)
    },
    "DnsConfigurationException" to { error, message, statusCode, processId, response ->
        DnsConfigurationException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.DnsConfigurationDetails>(error), response)
    },
    "InsufficientCreditException" to { error, message, statusCode, processId, response ->
        InsufficientCreditException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.InsufficientCreditDetails>(error), response)
    },
    "InternalSRSError" to { error, message, statusCode, processId, response ->
        InternalSRSException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.InternalSRSDetails>(error), response)
    },
    "InvalidCSRException" to { error, message, statusCode, processId, response ->
        InvalidCSRException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.InvalidCSRDetails>(error), response)
    },
    "InvalidMessage" to { error, message, statusCode, processId, response ->
        InvalidMessageException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.InvalidMessage>(error), response)
    },
    "NoContractException" to { error, message, statusCode, processId, response ->
        NoContractException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.NoContractDetails>(error), response)
    },
    "ObjectDoesNotExist" to { error, message, statusCode, processId, response ->
        ObjectDoesNotExistException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ObjectDoesNotExist>(error), response)
    },
    "ObjectExists" to { error, message, statusCode, processId, response ->
        ObjectExistsException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ObjectExists>(error), response)
    },
    "ObjectStatusProhibitsOperation" to { error, message, statusCode, processId, response ->
        ObjectStatusProhibitsOperationException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ObjectStatusProhibitsOperation>(error), response)
    },
    "ProcessError" to { error, message, statusCode, processId, response ->
        ProcessException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ProcessDetails>(error), response)
    },
    "ProcessStatusProhibitsResume" to { error, message, statusCode, processId, response ->
        ProcessStatusProhibitsResumeException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ProcessStatusProhibitsResume>(error), response)
    },
    "ProviderConnectionError" to { error, message, statusCode, processId, response ->
        ProviderConnectionException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ProviderConnectionDetails>(error), response)
    },
    "ProviderUnavailable" to { error, message, statusCode, processId, response ->
        ProviderUnavailableException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ProviderUnavailable>(error), response)
    },
    "UnrecognizedPropertyException" to { error, message, statusCode, processId, response ->
        UnrecognizedPropertyException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.UnrecognizedPropertyDetails>(error), response)
    },
    "UnsupportedTld" to { error, message, statusCode, processId, response ->
        UnsupportedTldException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.UnsupportedTld>(error), response)
    },
    "ValidationError" to { error, message, statusCode, processId, response ->
        ValidationException(message, statusCode, processId, errorModel<com.realtimeregister.kotlin.models.ValidationDetails>(error), response)
    },
)

private inline fun <reified T> errorModel(error: Map<String, Any?>): T =
    Serializer.moshi.adapter(T::class.java).lenient().fromJsonValue(error)!!

/**
 * The exception for a failed answer. A body that reads as an `SrsError` - a json object with a
 * string `type` and `message` - is read on any status, declared or not: a type this client
 * knows throws as its own class carrying its model, any other as a plain [ClientException]
 * (4xx) or [ServerException] (5xx) carrying the base `SrsError`. A type whose body lacks a
 * field its model requires is read as the base too, so no typed class carries a model it
 * could not read. Anything else - no body, not json, not an error body - is the plain
 * exception with no model. [message] is the exception's text: the body on a 4xx, and the
 * "Server error" line on a 5xx. A 429 is a [TooManyRequestsException] whatever its body.
 */
internal fun typedApiException(
    statusCode: Int,
    body: String?,
    processId: Long?,
    message: String? = body,
    response: Response? = null,
): ApiException {
    val failure = discriminatedApiException(statusCode, body, processId, message, response)
    if (statusCode == 429) {
        // the concurrency limit, whatever a proxy put in the body (still read onto model)
        return TooManyRequestsException(message, statusCode, processId, failure.model, response)
    }
    return failure
}

private fun discriminatedApiException(
    statusCode: Int,
    body: String?,
    processId: Long?,
    message: String?,
    response: Response?,
): ApiException {
    val error = try {
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        body?.let { Serializer.moshi.adapter<Map<String, Any?>>(mapType).lenient().fromJson(it) }
    } catch (notJson: Exception) {
        null
    }
    val type = error?.get("type") as? String
    val text = error?.get("message") as? String
    if (error == null || type == null || text == null) {
        return if (statusCode >= 500) ServerException(message, statusCode, response, processId)
            else ClientException(message, statusCode, response, processId)
    }
    try {
        typedErrors[type]?.let { typed -> return typed(error, message, statusCode, processId, response) }
    } catch (notItsShape: Exception) {
        // the body names a type it does not have the shape of: read as the base below
    }
    val base = SrsError(type = type, message = text)
    return if (statusCode >= 500) ServerException(message, statusCode, response, processId, base)
        else ClientException(message, statusCode, response, processId, base)
}

/**
 * The result of an answer the generated operations read, or the exception it stands for: an
 * error status throws as [typedApiException] makes it. A redirection is not an answer of
 * this api: the client follows one for a read and never for a command, so the 3xx a command
 * got is its answer, thrown as a [ClientException] with that status - the request is refused
 * as it is. An informational status is an [UnsupportedOperationException].
 */
internal fun <T> com.realtimeregister.kotlin.infrastructure.ApiResponse<T>.success(): com.realtimeregister.kotlin.infrastructure.Success<T> = when (this) {
    is com.realtimeregister.kotlin.infrastructure.Success<T> -> this
    is com.realtimeregister.kotlin.infrastructure.ClientError<T> ->
        throw typedApiException(statusCode, body as? String, processIdOf(headers), body as? String, this)
    is com.realtimeregister.kotlin.infrastructure.ServerError<T> ->
        throw typedApiException(statusCode, body as? String, processIdOf(headers), "Server error : $statusCode ${message.orEmpty()} $body", this)
    is com.realtimeregister.kotlin.infrastructure.Redirection<T> ->
        throw ClientException("the api answered $statusCode, a redirect, which is not followed for a command", statusCode, this, processIdOf(headers))
    else -> throw UnsupportedOperationException("the api answered $statusCode, which this client does not read")
}

/** The exception for an export the api answered with an error status. */
internal fun failedExport(response: okhttp3.Response): ApiException {
    val failure = try {
        response.body.string()
    } catch (broken: java.io.IOException) {
        null
    }
    // the same split as the plain call: a 5xx is a ServerException, which a retry around an
    // export catches, and an error body throws as its type
    return typedApiException(response.code, failure, processIdOf(response.headers.toMultimap()),
        if (response.code >= 500) "Server error : ${response.code} $failure" else failure)
}
