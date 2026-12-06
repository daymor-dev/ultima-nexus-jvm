/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.client

import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.InputProvider
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.headers
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.exhausted
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.io.Buffer
import kotlinx.io.buffered
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * A [KmpClientTransport] backed by a Ktor client.
 *
 * Ktor is the multiplatform HTTP client, so one instance of this transport serves every target the shared source set
 * compiles to; the engine differs per platform (OkHttp on Android, Darwin on iOS, CIO on the JVM) but the calling code
 * does not.
 *
 * The transport owns three concerns the generated client deliberately does not: resolving a logical service name to a
 * base URL, expanding the path template, and turning a non-success status into a [KmpClientException]. That split is
 * what lets the same generated client run against different environments without regeneration.
 *
 * ```kotlin
 * val transport = KtorClientTransport(
 *     httpClient = HttpClient(CIO),
 *     baseUrls = mapOf("companies" to "https://api.example.com"),
 * )
 * ```
 *
 * @property httpClient the engine-backed Ktor client.
 * @property baseUrls the base URL per logical service name.
 * @property json the codec decoding response bodies.
 * @property serviceTimeouts the timeouts of each logical service that needs its own, overriding the client's for every
 *   call to that service — the multiplatform peer of the JVM clients' per-service `connect-timeout` / `read-timeout`. A
 *   service without an entry keeps the client's timeouts. Non-empty only on a client with Ktor's `HttpTimeout` plugin
 *   installed, which [kmpHttpClient] does.
 */
public class KtorClientTransport(
    private val httpClient: HttpClient,
    private val baseUrls: Map<String, String>,
    private val json: Json = KmpJson,
    private val serviceTimeouts: Map<String, KmpClientTimeouts> = emptyMap(),
) : KmpClientTransport {

    init {
        // Without the plugin Ktor does not fail a per-request timeout, it drops part of it: the whole-call
        // ceiling is enforced by the plugin alone. A timeout that silently does not apply is worse than a
        // wiring error reported here, where the mistake is made.
        require(serviceTimeouts.isEmpty() || httpClient.pluginOrNull(HttpTimeout) != null) {
            "serviceTimeouts need Ktor's HttpTimeout plugin on the client: build it with kmpHttpClient(...) " +
                "or install(HttpTimeout)."
        }
    }

    override suspend fun send(request: KmpClientRequest) {
        execute(request)
    }

    // Absence covers the status the protocol reserves for it and an empty body on any other
    // success. A 201 answering with only a Location header, or a 200 with no content, is an
    // ordinary REST shape rather than a server defect — decoding "" would raise a serializer
    // error the caller cannot act on. A body that is present but does not decode still throws,
    // because that IS a defect the caller should hear about.
    override suspend fun <T> sendForObject(request: KmpClientRequest, deserializer: KSerializer<T>): T? {
        val response = execute(request)

        if (response.status == HttpStatusCode.NoContent) {
            return null
        }
        val body = response.bodyAsText()

        return if (body.isBlank()) null else json.decodeFromString(deserializer, body)
    }

    override suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T =
        connecting {
            httpClient
                .prepareRequest(urlOf(request)) { applyTo(this, request) }
                .execute { response ->
                    if (!response.status.isSuccess()) {
                        throw rejection(request, response)
                    }

                    block(
                        KtorByteStream(
                            channel = response.bodyAsChannel(),
                            contentLength = response.contentLength(),
                            contentType = response.contentType()?.toString(),
                        )
                    )
                }
        }

    override suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest {
        val headers = mutableMapOf<String, String>()
        headers.putAll(request.headers)

        // The credential the client authenticates its own calls with, recorded by kmpHttpClient: one
        // source, so a resolved request can never carry a different token, or none, while sent calls
        // succeed. Read per call rather than held: a reference resolved now may be fetched much later,
        // by which time a cached token would be the wrong one and the fetch would fail with a 401.
        httpClient.attributes.getOrNull(KmpCredentialsKey)?.current()?.let { token ->
            headers[HttpHeaders.Authorization] = BEARER_PREFIX + token.accessToken
        }

        return KmpResolvedRequest(url = urlOf(request), headers = headers.toMap())
    }

    private suspend fun execute(request: KmpClientRequest): HttpResponse {
        val response = connecting { httpClient.request(urlOf(request)) { applyTo(this, request) } }

        if (!response.status.isSuccess()) {
            throw rejection(request, response)
        }

        return response
    }

    // A request that never reaches the server throws from the engine, in whatever type that engine
    // uses — OkHttp, Darwin and CIO all differ, and a browser's failed fetch surfaces on Kotlin/Wasm as a
    // JsException, which is a Throwable but not an Exception. Catching here is what turns "an unknown exception
    // escaped" into a failure a screen can render, and it is the only place that knows the call was
    // a network call at all.
    private suspend fun <T> connecting(call: suspend () -> T): T =
        try {
            call()
        } catch (rejected: KmpClientException) {
            throw rejected
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (unreachable: Throwable) {
            throw KmpClientException(
                "Request could not reach the server: " + unreachable.message,
                KmpFailure(unreachable.toFailureKind(), unreachable.message),
                unreachable,
            )
        }

    // The response body rides along because it is where the server put its explanation — the
    // framework's own REST layer answers a rejected write with a ProblemDetail naming the field
    // at fault, and "failed with 400" alone would discard exactly that. It is developer detail:
    // it reaches a log through KmpClientException.message and never reaches a screen, which reads
    // the classified kind instead.
    private suspend fun rejection(request: KmpClientRequest, response: HttpResponse): KmpClientException {
        val detail = response.bodyAsText()
        val summary = "Request ${request.method} ${request.expandedPath()} failed with ${response.status.value}."
        val technical = if (detail.isBlank()) summary else "$summary The server said: $detail"

        return KmpClientException(
            technical,
            KmpFailure(KmpFailureKind.ofHttpStatus(response.status.value), technical),
            status = response.status.value,
            problem = problemOf(detail, json),
            retryAfter = retryAfterOf(response.headers[HttpHeaders.RetryAfter]),
        )
    }

    private fun urlOf(request: KmpClientRequest): String {
        val base =
            baseUrls[request.service]
                ?: throw KmpClientException(
                    "No base URL configured for service '${request.service}'. " +
                        "Register it when constructing the transport.",
                    // A misconfigured transport is the application's defect, not the person's, and
                    // nothing they do can resolve it — so they are told only that it did not work.
                    KmpFailure(KmpFailureKind.UNKNOWN, "Unregistered service '${request.service}'."),
                )

        return base.trimEnd('/') + request.expandedPath()
    }

    private fun applyTo(builder: HttpRequestBuilder, request: KmpClientRequest) {
        builder.method = request.method.toKtor()
        (request.timeouts ?: serviceTimeouts[request.service])?.let { timeouts ->
            builder.timeout { applyTimeouts(timeouts) }
        }
        request.queryParameters.forEach { (name, value) -> builder.url.parameters.append(name, value) }
        builder.headers { request.headers.forEach { (name, value) -> append(name, value) } }
        request.file?.let { upload -> builder.setBody(multipartOf(upload)) }
        request.body?.let { payload ->
            builder.contentType(ContentType.Application.Json)
            // The body arrives already encoded (see KmpClientRequest.body), so the transport
            // owns the codec end to end: a caller supplying a bare HttpClient still sends
            // valid JSON rather than failing at request time on a missing plugin.
            builder.setBody(payload)
        }
    }

    // The part is named "file" because that is what the generated file controller binds; the
    // boundary is Ktor's own, since nothing here needs to pin it. Content is written through a
    // channel rather than collected into a ByteArray so an upload of any size stays streaming,
    // which is the whole reason KmpFileUpload carries a source instead of bytes.
    private fun multipartOf(upload: KmpFileUpload): OutgoingContent {
        val shape = multipartWith(upload, InputProvider(upload.size) { Buffer() }, null)

        return OpeningMultipart(shape, upload, ::multipartWith)
    }
}

// The upload's source opens by suspending, and Ktor's InputProvider cannot, so the part is assembled
// when the body is written — a suspend point — from a source opened there. The same boundary is
// used for the measuring copy and the written one so the length announced is the length sent.
private class OpeningMultipart(
    private val shape: MultiPartFormDataContent,
    private val upload: KmpFileUpload,
    private val assemble: (KmpFileUpload, InputProvider, String?) -> MultiPartFormDataContent,
) : OutgoingContent.WriteChannelContent() {

    override val contentType: ContentType = shape.contentType

    override val contentLength: Long? = shape.contentLength

    override suspend fun writeTo(channel: ByteWriteChannel) {
        val opened = upload.open().buffered()

        try {
            assemble(upload, InputProvider(upload.size) { opened }, shape.boundary).writeTo(channel)
        } finally {
            opened.close()
        }
    }
}

private fun multipartWith(upload: KmpFileUpload, provider: InputProvider, boundary: String?): MultiPartFormDataContent {
    val parts = formData {
        append(
            key = FILE_PART,
            value = provider,
            headers =
                Headers.build {
                    append(HttpHeaders.ContentType, upload.contentType)
                    append(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Parameters.FileName + "=" + upload.filename.asQuotedParameter(),
                    )
                },
        )
    }

    return if (boundary == null) MultiPartFormDataContent(parts) else MultiPartFormDataContent(parts, boundary)
}

// The channel is only readable while the enclosing execute block runs, which is exactly the
// lifetime KmpByteStream documents. Wrapping rather than exposing the channel keeps generated
// clients free of Ktor types, so the transport stays replaceable.
private class KtorByteStream(
    private val channel: ByteReadChannel,
    override val contentLength: Long?,
    override val contentType: String?,
) : KmpByteStream {

    override suspend fun readChunk(destination: ByteArray, offset: Int, length: Int): Int {
        if (channel.exhausted()) {
            return -1
        }

        return channel.readAvailable(destination, offset, length)
    }
}

private fun KmpHttpMethod.toKtor(): HttpMethod =
    when (this) {
        KmpHttpMethod.GET -> HttpMethod.Get
        KmpHttpMethod.HEAD -> HttpMethod.Head
        KmpHttpMethod.POST -> HttpMethod.Post
        KmpHttpMethod.PUT -> HttpMethod.Put
        KmpHttpMethod.PATCH -> HttpMethod.Patch
        KmpHttpMethod.DELETE -> HttpMethod.Delete
    }

/** The multipart part name the generated file controller binds its upload to. */
/** The scheme a bearer credential travels under, as RFC 6750 spells it. */
private const val BEARER_PREFIX = "Bearer "

private const val FILE_PART = "file"

// A filename is quoted so a space or a semicolon in it cannot end the parameter early, which is
// what RFC 6266 asks for and what a real music library's filenames make routine.
private fun String.asQuotedParameter(): String = "\"" + replace("\"", "%22") + "\""

// Everything reaching here failed the HTTP call itself: the request left the client and no
// response came back. That IS "could not reach the server", whatever the engine chose to call it,
// so OFFLINE is the floor rather than a guess — the engine's own exception differs per platform
// (OkHttp raises java.io.IOException, Darwin and CIO raise their own) and shares no supertype we
// could catch instead.
//
// A timeout is worth separating from an unreachable host: one is worth retrying immediately, the
// other only once connectivity returns, and a person reading "you appear to be offline" while
// online would reasonably stop trusting the message. The three timeouts are therefore matched by
// TYPE. Ktor declares all three in commonMain and raises them from every engine, so one `is`
// check holds on every platform — where the previous match on `this::class.simpleName` did not:
// R8 rewrites simpleName in an Android release build, so it held in debug and silently stopped
// holding in the build that ships.
private fun Throwable.toFailureKind(): KmpFailureKind =
    when (this) {
        is HttpRequestTimeoutException,
        is ConnectTimeoutException,
        is SocketTimeoutException -> KmpFailureKind.TIMEOUT
        else -> KmpFailureKind.OFFLINE
    }
