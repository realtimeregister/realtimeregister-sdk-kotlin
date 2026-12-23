# com.realtimeregister:realtimeregister-kotlin

The Kotlin client for the [Realtime Register API](https://realtimeregister.com/docs/api/):
domains, contacts, DNS, SSL certificates and everything else the api offers, as typed calls
that suspend.

- API version: 2.18.1

## Installation

Requires Java 8 or newer and Kotlin 2.2 or newer. The jar is built for Java 8 whichever JDK
builds it, and its Gradle metadata says so, so a build on an older JVM fails at dependency
resolution. It brings okhttp and kotlinx-coroutines with it: the calls suspend, and
`configureHttp` hands you okhttp's builder.

> **Beta.** This is a 0.x version: its surface can still change from one minor version to the
> next. Pin the minor: write the full version, not a dynamic one such as `+`, and move to a new
> minor deliberately.

From Maven Central:

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("com.realtimeregister:realtimeregister-kotlin:0.1.1")
}
```

The jar carries its R8/ProGuard rules: a minified Android or server build keeps what the
client reads by reflection without rules of your own.

## Getting started

`RealtimeRegisterClient` is the one entry point, with one property per part of the api:
`client.domains`, `client.contacts`, `client.ssl`, ... It talks to production, or to OT&E,
the test environment with keys of its own, with `environment = ApiEnvironment.OTE`. The api
key comes from the environment, never from code; it is the client's for its life. A key
holding a control character - a newline it was read from a file with, say - is refused with
an `IllegalArgumentException` when the client is built, with a message that leaves the key
out: in a header a line break would start another one.

Every operation is a `suspend` function: call it from a coroutine, and cancelling the
coroutine cancels the request. A program without coroutines of its own wraps its calls in
`runBlocking { }`.

```kotlin
import com.realtimeregister.kotlin.ObjectExistsException
import com.realtimeregister.kotlin.RealtimeRegisterClient
import com.realtimeregister.kotlin.models.CreateDomainCommand
import com.realtimeregister.kotlin.models.DomainFields
import com.realtimeregister.kotlin.models.DomainFilter
import com.realtimeregister.kotlin.models.SparseDomain
import kotlinx.coroutines.runBlocking

fun main(): Unit = runBlocking {
    val client = RealtimeRegisterClient(System.getenv("RTR_API_KEY"), System.getenv("RTR_CUSTOMER"))

    // a page of domains, and how many a filter matches without reading any
    val listing = client.domains.listDomains(limit = 10)
    val matching: Long = client.domains.countDomains(filter = listOf(DomainFilter.tld eq "com"))

    // a fields selection is its own method answering its own type, SparseDomain: Domain
    // with every property optional, so the plain read keeps what the spec guarantees
    val sparse: SparseDomain = client.domains.getDomainSparse("example.com", listOf(DomainFields.expiryDate))

    // every billable command can be priced without being executed
    // no customer: the client fills in its own
    val command = CreateDomainCommand(registrant = "mycontact", period = 12)
    val quote = client.domains.createDomainAsQuote("example.com", command)

    // a command that starts a process answers with a ProcessResponse, which destructures
    val (processId, isAsync, domain) = client.domains.createDomain("example.com", command)

    // an error the api sends throws as its type, its body on `model`
    try {
        client.domains.createDomain("example.com", command)
    } catch (error: ObjectExistsException) {
        println("${error.model.identifier} exists already (process ${error.processId})")
    }
}
```

**One client, one customer.** The customer handle a third of this api is scoped to is
given once, when the client is built: the operations under `/customers/{customer}/...`
take none, and the commands that carry it in their body have it filled in. A client speaks
for one customer - build a second one to act for another.

**Unknown values.** A value of an enum this client does not know yet - one the api added
later - reads as the enum's `UNRECOGNIZED` member instead of failing the whole answer. It is
a placeholder to read, not a value to send: a request carrying it is refused unsent, with an
`IllegalArgumentException`.

## Listings

Every listing has, next to the call that reads one page (`listDomains`):

- `countDomains(filter, q)` - how many records match, without reading any.
- `listDomainsPages(...)` - a `Flow` of pages, one request a page as it is collected; the
  listing model is the page, and only the first page pays for the count.
- `listDomainsAll(...)` - a `Flow` of the records themselves, page by page.
- `exportDomains(fields, filter, order, q)` - a `Flow` of every matching record in one
  request, each row read off the wire as it arrives, so the answer is never held whole.
- `exportDomainsTo(sink, fields, filter, order, q)` - the same request, its bytes copied into
  an `OutputStream` as they arrive, unread: for putting an export on disk or through a pipe.

```kotlin
import com.realtimeregister.kotlin.models.DomainFields
import kotlinx.coroutines.flow.take
import java.io.File

client.domains.listDomainsPages(limit = 100).collect { page -> println(page.entities.size) }
client.domains.listDomainsAll().take(25).collect { domain -> println(domain.domainName) }

// an export always names its fields: a row is a selection, a SparseDomain, never the whole
// model. Stopping early - take, first - closes the request
client.domains.exportDomains(listOf(DomainFields.expiryDate)).collect { row ->
    println("${row.domainName} ${row.expiryDate}")
}
File("domains.json").outputStream().use { sink -> client.domains.exportDomainsTo(sink) }
```

**Paging is not a snapshot.** The page and record flows walk the listing as a series of
independent requests, so records created, deleted or re-ordered while you walk can come back
twice or not at all - offsets shift underneath. That is inherent to offset pagination. Use it
for browsing; when the result has to be complete and coherent, take the export: one request,
nothing shifting between pages while you read.

## Filtering

A listing's `filter` takes a list of conditions, and each one goes out as its own query
parameter - so the same field can carry two conditions, which the api ANDs. Every listing
with documented fields has a filter object named after it (`DomainFilter` for `listDomains`,
`ProcessFilter` for `listProcesses`), with one field handle per field, typed by what the
field holds; its methods are infix, and work with a dot as well:

```kotlin
import com.realtimeregister.kotlin.models.DomainFilter
import com.realtimeregister.kotlin.models.DomainOrder
import com.realtimeregister.kotlin.models.DomainStatus
import java.time.OffsetDateTime

val unwanted = client.domains.listDomains(filter = listOf(
    DomainFilter.domainName notLike "a%",       // domainName:not_like=a%
    DomainFilter.domainName notLike "b%",       // domainName:not_like=b%
    DomainFilter.expiryDate lt OffsetDateTime.now().plusDays(30),
    DomainFilter.status.isIn(DomainStatus.OK, DomainStatus.CLIENT_HOLD),
    DomainFilter.autoRenew eq false,
    DomainFilter.premium.isNull(),
))

// a field the listing does not document, or a name only known as text
val custom = client.domains.listDomains(filter = listOf(DomainFilter.field("customField") eq "x"))

// how it sorts, each value from the listing's typed order
val sorted = client.domains.listDomains(order = listOf(DomainOrder.expiryDateDesc, DomainOrder.domainName))
```

A selection names what the entity has, not what it filters on:
`DomainFields.fromText("customField")` is a name only known as text, and
`NotificationFields` holds what every notification has, not the fields of its subtypes.
`DomainOrder.fromText("-customField")` is an order value only known as text. A listing's
conditions, order values and fields fit that listing and no other: the compiler refuses the
rest.

Which operators a handle has follows from the field's type:

| field | handle | operators |
| --- | --- | --- |
| text | `TextField<L>` | `eq ne like notLike gt lt gte lte isIn notIn isNull notNull` |
| integer | `NumberField<T, L>` | `eq ne gt lt gte lte isIn notIn isNull notNull` |
| timestamp | `TimeField<L>` | `eq gt lt gte lte isNull notNull` |
| boolean | `BooleanField<L>` | `eq ne isNull notNull` |
| enum | `EnumField<T, L>` | `eq ne like notLike isIn notIn isNull notNull` |

`eq` sends the field as the key (`tld=sync`), every other operator `field:operator`. A
timestamp (`OffsetDateTime`, `ZonedDateTime` or `Instant`) is sent in UTC with a `Z`, to the
second, with milliseconds only when there are any; an enum as its wire value; `like` and
`notLike` on an enum take a pattern string. `isIn` and `notIn` take one or more values (or
an `Iterable`) and send them as one comma-separated value; `isNull` and `notNull` take none.

A handle refuses what the api cannot be sent, with an `IllegalArgumentException` when the
condition is built, before any request: an empty `isIn`/`notIn`, a value of one that
contains a comma (the api splits on commas), an enum's `UNRECOGNIZED`, and a `field` name
that is not ASCII letters.

## Errors

Every call the api refuses or does not answer throws an `ApiException`, with `statusCode`
(null when nothing answered), `processId` and `model`, the error body the api sent:

- an error type the api names throws as its own class - `ObjectExistsException`,
  `ValidationException`, `ProviderUnavailableException`, ... - whose `model` is that type's
  body (`ObjectExists`, `ValidationDetails`, ...). Those the api answers with a 4xx are `ClientException`s,
  those it answers with a 5xx `ServerException`s, so a retry around `ServerException` catches
  a 503 `ProviderUnavailableException` too.
- a type this client does not know yet is a plain `ClientException` or `ServerException`
  whose `model` is the `SrsError` with its type and message.
- `TransportException`: no answer at all - the connection failed, or a deadline passed.
  Its `cause` is okhttp's `IOException`.

Every one carries the failed call's process id, if the answer had one: whether the api had
created a process by then is not something the status says.

```kotlin
import com.realtimeregister.kotlin.ApiException
import com.realtimeregister.kotlin.ClientException
import com.realtimeregister.kotlin.ServerException
import com.realtimeregister.kotlin.TransportException

try {
    client.domains.getDomain("example.com")
} catch (error: ClientException) {
    // the request was refused: sent again as it is, it is refused again
    println("${error.statusCode} ${error.model?.type}: ${error.message}")
} catch (error: ServerException) {
    // the api failed; it may succeed later
} catch (error: TransportException) {
    // nothing answered
}
```

Every operation also has a `*WithHttpInfo` variant that answers with the whole of the api's
answer - status, headers and body - and hands back an error status as a `ClientError` or
`ServerError` instead of throwing. What the client builds on an operation - `*Sparse`,
`*AsQuote`, `*Cached`, `count*`, `*Pages`, `*All`, `export*` - has none.

## Bytes are bytes

The api carries binary content base64 encoded; this client hands it to you as
`ByteArray`. `downloadCertificate` returns the certificate itself, decoded -
what the bytes are depends on `format`: a zip archive for `ZIP`, PEM text for `CRT`, `CSR`,
`PKCS7` (a PKCS#7 container), `CA_BUNDLE` and `FULLCHAIN` (the certificate followed by its
chain), a json array for `CA` - and `downloadCertificateWithHttpInfo` keeps the base64 text
the api sent.

```kotlin
import com.realtimeregister.kotlin.models.CertificateFormat
import java.io.File

val zip: ByteArray = client.ssl.downloadCertificate(5002000549L, CertificateFormat.ZIP)
File("certificate.zip").writeBytes(zip)
```

## Consenting to a charge

Some charges need explicit consent, such as a premium domain or a registrant change:
without it the api refuses the command with a `BillableAcknowledgmentNeededException`.
You consent by sending a quote's lines back as the command's `billables`, and the quote
comes from a quote call before the command or from the error. `commandBillables` makes
the billables from a quote. It keeps product, action and quantity only, as the api refuses
anything else on a command's billable, and leaves out a line whose action this client does
not know.

```kotlin
import com.realtimeregister.kotlin.BillableAcknowledgmentNeededException
import com.realtimeregister.kotlin.commandBillables
import com.realtimeregister.kotlin.models.CreateDomainCommand
import com.realtimeregister.kotlin.models.UpdateDomainCommand

// from a quote, before the command
val command = CreateDomainCommand(registrant = "mycontact", period = 12)
val quote = client.domains.createDomainAsQuote("example.com", command).quote
client.domains.createDomain("example.com", command.copy(billables = commandBillables(quote)))

// or from the error, sending the same command again
val update = UpdateDomainCommand(registrant = "newcontact")
try {
    client.domains.updateDomain("example.com", update)
} catch (error: BillableAcknowledgmentNeededException) {
    client.domains.updateDomain("example.com", update.copy(billables = commandBillables(error.model.quote)))
}
```

## Caching reference data

Reference data that rarely changes - TLD metadata, brand locales, countries, providers,
registry accounts, price lists, SSL products, validation categories - has a `*Cached` twin
that answers from the client's cache for as long as the api says the answer stays good (a
day for most, half an hour for provider downtime windows). Caching is opt-in per call site:
the plain operation always goes to the api.

```kotlin
import com.realtimeregister.kotlin.CacheProvider
import com.realtimeregister.kotlin.RealtimeRegisterClient

var info = client.providers.infoTldCached("com")
info = client.providers.infoTldCached("com") // answered from the cache, no request

// a cache of your own, for instance a shared redis: anything implementing CacheProvider
val shared = RealtimeRegisterClient(System.getenv("RTR_API_KEY"), cache = myRedisCache)
```

Each client has its own cache, by default in memory (unbounded on purpose - these
operations have few distinct keys). A `CacheProvider` stores strings: `get`, `put` with the
time to keep the entry as a `java.time.Duration`, and `clear`, each a `suspend` function so a
remote store does not block a thread. The cache key starts with the api's base url and the
client's customer handle, so a shared store keeps one environment's and one customer's
answers apart from another's. The handle is an identifier, not a secret: anyone who knows it
can derive the key, and every api key of one customer shares its entries. That separates
tenants in a store you control; it is not a boundary against someone who can already read
the store. The stored value is the answer's model written back as json, so changing a
returned model cannot change the cache.

## Processes

The commands that start a process at the api - every operation whose answer carries
`X-Process-Id`, from `createDomain` to `updateContact` - answer with a `ProcessResponse<T>`
rather than the bare body:

- `processId` - the `X-Process-Id` header, parsed (null if absent or unreadable: the
  first value up to a comma, trimmed, must be ASCII digits that fit a `Long`). It ties
  the call to its notification and to `client.processes.getProcess(processId)`.
- `isAsync` - true when the api answered 202: it accepted the command and a
  notification follows. False on any other 2xx, which does not promise that the process
  has completed - some commands answer 200 while their process still runs.
- `result` - the body; `Unit` for a command that answers without one.

`cancelProcess` and `retrieveDnsZone` answer with their status alone, no body and no
`X-Process-Id`: their `ProcessResponse<Unit>` has a null `processId`, and `isAsync` true
when the api only accepted the command (a cancellation that is requested, a retrieval that
is scheduled).

## Processes and notifications as their types

A process reads as the type its `commandType` maps to - a `CreateDomainProcess`, whose
`command` is the `CreateDomainCommand` that started it - and a notification as the type its
`eventType` maps to, whose `payload` is typed too: a `NotificationPayload`, narrowed by the
type that carries one (`SyncDomainNotification.payload` is a `ChangeNotificationPayload`). A
type this client does not know yet reads as the base. A process that failed after the api
accepted its command has its error in `error`, an `SrsError` read as the type its `type`
maps to - an `ObjectExists`, the model a call's `ObjectExistsException` carries - or
the base for a type added later. `parseNotification` reads a webhook's body the same way,
and refuses a body that is no notification - empty, not json, or without a property every
notification has - with an `IllegalArgumentException`.

A few values the spec leaves untyped - the `infoProcess` answer, and the command of a
process read as the base `Process` - are `Any`: a json object is a `Map<String, Any?>`, a
list a `List<Any?>`, and a number a `Long` when it is integral and a `Double` otherwise,
never a certificate id read as the Double `5.002134211E9`:

```kotlin
import com.realtimeregister.kotlin.models.CreateDomainProcess
import com.realtimeregister.kotlin.models.ObjectExists

when (val process = client.processes.getProcess(5002134197L)) {
    is CreateDomainProcess -> println(process.command.registrant)
    // a command type added after this client was built
    else -> println((process.command as? Map<*, *>)?.get("period"))
}
val failure = client.processes.getProcess(5002134197L).error
if (failure is ObjectExists) println(failure.identifier)
```

## When a command's answer is lost

A command (POST, PUT, PATCH, DELETE) is sent once. If its answer is lost - the connection
fails, or the deadline passes, after the request went out - the call throws a
`TransportException` and the client does not send it again: the api may already have acted
on it, and a second `createDomain` or `renewDomain` is a second charge. To find out, list the
processes for that object created since just before the call, and continue from the process
found - or send the command again if there is none:

```kotlin
import com.realtimeregister.kotlin.TransportException
import com.realtimeregister.kotlin.models.ProcessFilter
import java.time.OffsetDateTime

// a minute early, so a clock that runs ahead of the api's does not hide the process
val sentAt = OffsetDateTime.now().minusMinutes(1)
try {
    client.domains.createDomain("example.com", command)
} catch (lost: TransportException) {
    val found = client.processes.listProcesses(filter = listOf(
        ProcessFilter.type eq "domain",
        ProcessFilter.identifier eq "example.com",
        ProcessFilter.action eq "create",
        ProcessFilter.createdDate gte sentAt,
    ))
    // found.entities empty: the command never ran, send it again; otherwise follow
    // found.entities.first().id as the call's process id
}
```

A read (GET) may be sent again by okhttp when its connection fails; a command never is.

## Deadlines, logging, a proxy or a test double

A read that is not answered within `readTimeout` (a minute) throws a `TransportException`;
an export gets `exportTimeout` (an hour), as it is every matching record in one answer.
A command (any call that is not a GET) gets `commandTimeout` (five minutes) to be answered, as
it can be doing real work at a registry. `connectTimeout` is there too; each is a
`java.time.Duration`. okhttp's own write timeout, the time to send the request body, is left at
its default and can be set through `configureHttp`.

`configureHttp` adds to the okhttp builder: an interceptor for a logger or a test double,
`proxy` for a proxy, a `dispatcher` for more than okhttp's five requests at a time to one
host. The client does not read `HTTPS_PROXY` or `NO_PROXY`: okhttp asks java's
`ProxySelector`, which follows the `https.proxyHost` and `http.nonProxyHosts` system
properties. The client's own interceptor runs after yours and has the last word on the
deadline, and a command still goes out on a client that does not retry. The request an
interceptor sees holds the api key.

```kotlin
import com.realtimeregister.kotlin.RealtimeRegisterClient
import java.net.InetSocketAddress
import java.net.Proxy

val client = RealtimeRegisterClient(
    System.getenv("RTR_API_KEY"), System.getenv("RTR_CUSTOMER"),
    configureHttp = { http ->
        http.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("proxy.internal", 3128)))
        http.addInterceptor { chain ->
            chain.proceed(chain.request()).also { println("${chain.request().url} ${it.code}") }
        }
    },
)
```

## IsProxy

The [IsProxy interface](https://realtimeregister.com/docs/api/isproxy/) is the fastest way to
check many domain names. It is a protocol of its own on a host of its own, so it has a client of
its own, which blocks rather than suspends. A session stays open between calls, because
opening one is what costs the time. End it with `close()`, or leave a `use` block. An object
can be shared between threads.

```kotlin
import com.realtimeregister.kotlin.IsProxy

IsProxy("is.yoursrs.com", System.getenv("RTR_API_KEY")).use { isProxy ->
    val result = isProxy.check("example", "com")
    println("${result.domain} ${if (result.isAvailable) "is available" else "is not available"}")

    // these go out together, and the api answers them side by side
    isProxy.enable("premium")
    for (each in isProxy.checkMany("example", listOf("nl", "com", "net", "org"))) {
        println("${each.domain} ${each.status} ${each.extras["price"].orEmpty()}")
    }
}
```

Every session is encrypted: `STARTTLS`, a certificate verified against the host, and only then
the key. A server that refuses, no session, an answer that cannot be read and a wait past the
read deadline: each throws an `IsProxyConnectionException`. A status this client does not know
yet is kept as `status` gives it. The `reason` function adds why a name is invalid to
`extras`, where the api gives one. The test environment is `is.yoursrs-ote.com`.

## When the api is busy

The api runs only so many of a customer's commands at the same time. When that many are
running and the short queue that waits for one of them to finish is full too, it turns the
next command away with `429 Too Many Requests` - before running it, with no body and no
`Retry-After`. The call throws `TooManyRequestsException`, a `ClientException` like every
4xx: nothing was done and no process was started (`processId` is null), so the same call is
safe to send again once one of the customer's running commands has finished. The client
neither waits nor resends on its own, for a read either - and a command answered 503 is not
resent even when it says `Retry-After: 0`, which okhttp would otherwise follow.

```kotlin
import com.realtimeregister.kotlin.TooManyRequestsException

try {
    client.domains.createDomain("example.com", command)
} catch (busy: TooManyRequestsException) {
    // nothing ran: send it again once one of the customer's commands has finished
}
```

## Source

This client is generated from the API description, and published from
<https://github.com/realtimeregister/realtimeregister-sdk-kotlin>: report issues there.
