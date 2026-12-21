package com.realtimeregister.kotlin

/**
 * The answer to a command that starts a process at the api - createDomain, renewDomain,
 * updateContact and the other operations whose success responses carry `X-Process-Id`.
 * The plain method returns this instead of the bare body, so the two things the body
 * cannot say are not lost to a caller who never reaches for `*WithHttpInfo`:
 *
 * - [processId]: the `X-Process-Id` header, parsed. It ties the call to the process the
 *   api created for it - the notification that reports its outcome, and
 *   `GET /processes/{processId}` (`client.processes.getProcess(processId)`). Null when the
 *   response did not carry the header.
 * - [isAsync]: true when the api answered 202: it accepted the command and a notification
 *   follows. False on any other 2xx - which does not promise that the process has
 *   completed: some commands answer 200 while their process still runs.
 * - [result]: the decoded body. [Unit] for a command that answers without one; null where
 *   the spec lets a status of the command carry no body although others do, which is why
 *   such a result type would be nullable (none is today).
 *
 * A data class, in this order, so it destructures:
 *
 * ```
 * val (processId, isAsync, domain) = client.domains.createDomain("example.com", command)
 * ```
 *
 * A failed command throws an [ApiException], which carries the process id on `processId`
 * when the api had created one.
 *
 * The header is read by one rule, here and on the exceptions: the name in any case, its
 * first value up to the first comma, ASCII whitespace trimmed, then one or more ASCII
 * digits that fit a [Long] - anything else is null, never an exception.
 */
public data class ProcessResponse<out T>(
    val processId: Long?,
    val isAsync: Boolean,
    val result: T,
)

private const val PROCESS_HEADER = "X-Process-Id"

/**
 * The `X-Process-Id` header among [headers] by the rule on [ProcessResponse]; null when
 * absent or unreadable.
 */
internal fun processIdOf(headers: Map<String, List<String>>): Long? {
    val value = headers.entries
        .firstOrNull { it.key.equals(PROCESS_HEADER, ignoreCase = true) }
        ?.value?.firstOrNull()
        ?: return null
    val digits = value.substringBefore(',').trim { it == ' ' || it == '\t' || it == '\n' || it == '\r' || it == '\u000C' || it == '\u000B' }
    if (digits.isEmpty() || digits.any { it !in '0'..'9' }) return null
    // ascii digits only, so the one failure left is a value beyond Long.MAX_VALUE
    return digits.toLongOrNull()
}
