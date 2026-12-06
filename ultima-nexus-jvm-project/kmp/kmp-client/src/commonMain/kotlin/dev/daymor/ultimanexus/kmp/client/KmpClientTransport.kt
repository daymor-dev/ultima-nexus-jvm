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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/**
 * The seam a generated multiplatform client sends its requests through.
 *
 * This is the multiplatform peer of the JVM `ClientTransport`. The shape is deliberately the same — one method that
 * takes a request and answers a response — so both sides are recognisably the same contract. Two things differ, and
 * both are forced by the target rather than chosen: every function suspends, because no multiplatform HTTP engine is
 * synchronous; and the response type travels as a `KSerializer` rather than a `Class`, because reflection does not
 * exist outside the JVM.
 *
 * The serializer is passed explicitly on the interface so that implementations stay overridable — a reified type
 * parameter cannot be declared on an interface method. The `reified` extensions below give generated code the
 * convenient spelling on top of it.
 *
 * Implementations resolve [KmpClientRequest.service] to a base URL, expand the path template against
 * [KmpClientRequest.pathVariables], and apply whatever authentication and retry policy the application configured.
 *
 * ```kotlin
 * val transport = KtorClientTransport(baseUrls = mapOf("companies" to "https://api.example.com"))
 * val client = CompanyClient(transport)
 * val company = client.findById(id)
 * ```
 */
public interface KmpClientTransport {

    /**
     * Sends a request whose response body is discarded.
     *
     * @param request the request to send.
     */
    public suspend fun send(request: KmpClientRequest)

    /**
     * Sends a request and decodes its body with the supplied serializer.
     *
     * @param request the request to send.
     * @param deserializer the serializer decoding the response body.
     * @return the decoded body, or `null` when the server answered with none.
     */
    public suspend fun <T> sendForObject(request: KmpClientRequest, deserializer: KSerializer<T>): T?

    /**
     * Sends a request and hands its body to [block] as a stream.
     *
     * The seam for a body that is not JSON — an audio track, an image, a document. The bytes are never collected into a
     * `ByteArray`: doing so would put a whole file on the heap, which is exactly what a mobile client cannot afford for
     * the payloads this method exists to carry. Instead the body arrives as a [KmpByteStream] the caller reads
     * incrementally, and the result of [block] is what this returns.
     *
     * [block] is scoped on purpose. The connection stays open only while it runs and is released when it returns, so
     * the stream must be consumed inside it rather than stored and read later — a stream that escapes the block is
     * already closed. Callers wanting the bytes on disk copy them to a file inside the block; callers wanting them in
     * memory may collect them there, having decided the size is small enough.
     *
     * ```kotlin
     * client.streamTrack(id) { stream ->
     *     stream.copyTo(sink)
     * }
     * ```
     *
     * @param request the request to send.
     * @param block the consumer reading the body; its result is returned.
     * @return whatever [block] returned.
     */
    public suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T

    /**
     * Resolves a request to a URL and headers, without sending it.
     *
     * The seam for a payload something *other than the caller* will fetch. A platform media player, an image view, a
     * download manager and a share sheet are all fetchers: given a reference they open their own connections, issue
     * their own range requests as a listener seeks, and manage their own buffering. Handing one a stream inverts that —
     * the caller would have to pull every byte and push it in, reimplementing the buffering the component already has,
     * above a connection [sendForStream] closes when its block returns.
     *
     * So this answers what the transport would have sent: the service resolved to a base URL, the path template
     * expanded, and whatever credential the application configured. It is the only way to get those without duplicating
     * them, because a transport is built with base URLs and a credential source that nothing else can see.
     *
     * The credential is read per call rather than cached by the caller: a queue built now may still be playing after
     * the token behind it has been replaced.
     *
     * ```kotlin
     * val audio = client.fileUrl(trackId, fileId)
     * player.setMediaItem(audio.url, audio.headers)
     * ```
     *
     * @param request the request to resolve.
     * @return where it would have gone, and what would have travelled with it.
     */
    public suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest
}

/**
 * A fetchable reference to what a request would have returned.
 *
 * Deliberately not a URL alone: a credential belongs in a header, and putting it in the URL would leak it into anything
 * that logs one. Every platform component that fetches for itself accepts per-request headers, so the header form costs
 * nothing.
 *
 * @property url the absolute URL the request would have gone to.
 * @property headers what must travel with it, the credential among them.
 */
public data class KmpResolvedRequest(val url: String, val headers: Map<String, String>)

/**
 * Sends a request and decodes a single response body.
 *
 * @param request the request to send.
 * @return the decoded body, or `null` when the server answered with none.
 */
public suspend inline fun <reified T> KmpClientTransport.sendForObject(request: KmpClientRequest): T? =
    sendForObject(request, serializer<T>())

/**
 * Sends a request and decodes a collection response body.
 *
 * @param request the request to send.
 * @return the decoded elements, empty when the server answered with none.
 */
public suspend inline fun <reified T> KmpClientTransport.sendForList(request: KmpClientRequest): List<T> =
    sendForObject(request, KmpPageSerializer(serializer<T>()))?.content.orEmpty()

/**
 * Sends a request and decodes a collection response body together with the total the server counted.
 *
 * The total is present only when the request asked the server to count (`total=true`): counting costs the server a
 * second query, so it is never done unasked.
 *
 * @param request the request to send.
 * @return the decoded page; empty when the server answered with none.
 */
public suspend inline fun <reified T> KmpClientTransport.sendForPage(request: KmpClientRequest): KmpPage<T> =
    sendForObject(request, KmpPageSerializer(serializer<T>())) ?: KmpPage(emptyList())
