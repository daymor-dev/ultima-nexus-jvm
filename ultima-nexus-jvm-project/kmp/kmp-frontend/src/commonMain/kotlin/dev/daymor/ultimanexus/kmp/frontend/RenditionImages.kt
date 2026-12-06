/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One size the server renders a record's picture at, as `@ImageRenditions` declared it.
 *
 * The generated screens name the variants from the declaration, so a size chosen here is always one the server has — a
 * name typed by hand would show a placeholder the first time the declaration changed.
 *
 * @property side the rendition's longer side, in pixels — its side, for a square.
 * @property name the variant it is read by, such as `144.webp`.
 */
public data class RenditionVariant(val side: Int, val name: String)

/**
 * The smallest rendition at least [pixels] on its longer side, so what is drawn is never enlarged.
 *
 * A side larger than every rendition gets the largest: there is nothing sharper to fetch, and a slightly soft picture
 * is better than none.
 *
 * ```kotlin
 * listOf(RenditionVariant(144, "144.webp"), RenditionVariant(512, "512.webp")).forSide(132) // the 144 one
 * ```
 *
 * @param pixels the longer side the picture is drawn at, in device pixels.
 * @return the rendition to fetch.
 * @throws NoSuchElementException when the list is empty.
 */
public fun List<RenditionVariant>.forSide(pixels: Int): RenditionVariant {
    val ascending = sortedBy { it.side }

    return ascending.firstOrNull { it.side >= pixels } ?: ascending.last()
}

/**
 * Loads, caches and forgets the renditions of the records a screen shows.
 *
 * **Loading** asks the server for one rendition by an address built from the record alone — the generated read of the
 * rendition set by variant, `/{id}/<name>/variants/{variant}` — so a list costs one small request per visible row
 * rather than a listing and then a download each. The request goes through the generated client like every other
 * download, so it carries the same credential and is re-authenticated the same way. A record with no picture answers
 * 204 No Content (an empty body; an older server answered 404), which is remembered briefly, so a list of records
 * without pictures is not asked about again on every scroll.
 *
 * **Caching** is in memory and bounded by the pixels held rather than by a count: a hundred row thumbnails are a few
 * megabytes, one large detail picture is about as much. Least recently drawn goes first.
 *
 * **Forgetting** follows an upload: [forget] drops what is held for the record and advances [revision], so every drawn
 * picture of it loads again.
 *
 * ```kotlin
 * val images = RenditionImages(variants) { id, variant ->
 *     client.downloadPhotoThumbnailVariant(id, PosterClient.PhotoThumbnailVariant.fromWireName(variant)) {
 *         stream -> stream.readAllBytes()
 *     }
 * }
 * val picture = images.image(id, pixels = 144, codec = codec) // null: draw the placeholder
 * ```
 *
 * @param variants the sizes the server renders, from the generated constants.
 * @param clock measures how long a cached answer has been held.
 * @param fetch reads one rendition's bytes; throws [KmpClientException] when the server refuses or is unreachable.
 *   Last, so a caller passes it as a trailing lambda.
 */
public class RenditionImages(
    private val variants: List<RenditionVariant>,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val fetch: suspend (id: String, variant: String) -> ByteArray,
) {

    init {
        require(variants.isNotEmpty()) { "A rendition set renders at least one size" }
    }

    private val guard = Mutex()

    private val held = LinkedHashMap<Key, Held>()

    private var heldBytes = 0L

    /**
     * What is held, as an immutable snapshot a composable can read without suspending.
     *
     * Replaced wholesale on every write, so a reader always sees one consistent map.
     */
    private var snapshot: Map<Key, ImageBitmap> = emptyMap()

    private val changes = MutableStateFlow(0L)

    /** Advances whenever a record's picture changed on this device, so drawn pictures load again. */
    public val revision: StateFlow<Long> = changes.asStateFlow()

    /**
     * The rendition when it is already held, without asking the server.
     *
     * What a composable draws on its first frame, so a picture scrolled back into view does not flash the placeholder
     * while a load that would answer from memory is dispatched.
     *
     * @param id the record.
     * @param pixels the longer side the picture is drawn at, in device pixels.
     * @return the image, or `null` when it is not held.
     */
    public fun peek(id: String, pixels: Int): ImageBitmap? = snapshot[Key(id, variants.forSide(pixels).name)]

    /**
     * The record's picture at the rendition fitting [pixels].
     *
     * @param id the record.
     * @param pixels the longer side the picture is drawn at, in device pixels.
     * @param codec decodes what the server sends.
     * @return the image, or `null` when the record has none, the server could not be reached, or this device cannot
     *   decode what it sent — in every case the caller draws its placeholder.
     */
    public suspend fun image(id: String, pixels: Int, codec: ImageCodec): ImageBitmap? {
        val variant = variants.forSide(pixels)
        val key = Key(id, variant.name)

        guard
            .withLock { fresh(key) }
            ?.let {
                return it.image
            }

        val loaded =
            try {
                val bytes = fetch(id, variant.name)

                if (bytes.isEmpty()) {
                    // 204 No Content: the record holds no picture, which is not an error and is remembered briefly.
                    Held(null, clock.markNow(), ABSENT_LIFETIME)
                } else {
                    // Off the caller's dispatcher, which is the UI thread for every picture a screen draws.
                    val decoded = withContext(Dispatchers.Default) { codec.decode(bytes, variant.side) }

                    Held(decoded, clock.markNow(), FOUND_LIFETIME)
                }
            } catch (failure: KmpClientException) {
                if (failure.failure.kind != KmpFailureKind.NOT_FOUND) {
                    // Offline, refused, or failing: not remembered, so the picture appears once the reason goes.
                    return null
                }
                Held(null, clock.markNow(), ABSENT_LIFETIME)
            }
        guard.withLock { remember(key, loaded) }

        return loaded.image
    }

    /**
     * Drops what is held for [id] and has every drawn picture of it load again.
     *
     * Called after the record's picture was replaced on this device: its renditions are new, and the held ones — or the
     * remembered "there is none" — are stale.
     *
     * @param id the record.
     */
    public suspend fun forget(id: String) {
        guard.withLock {
            held.keys.filter { it.id == id }.forEach(::drop)
            publish()
        }
        changes.update { it + 1 }
    }

    /**
     * Holds a picture this device has just sent for [id], in place of whatever was held for it.
     *
     * The crop a person confirmed is the picture the server renders from it, so drawing it at once — fitted to each
     * rendition's size — spares every screen a round trip for renditions that show the same thing. It is trusted for as
     * long as a fetched picture, then fetched again like any other.
     *
     * ```kotlin
     * client.uploadArtworkFile(trackId, upload)
     * images.hold(trackId, preview)
     * ```
     *
     * @param id the record.
     * @param image the picture as it was sent.
     */
    public suspend fun hold(id: String, image: ImageBitmap) {
        val fitted = withContext(Dispatchers.Default) { variants.map { it to image.fitWithin(it.side) } }

        guard.withLock {
            held.keys.filter { it.id == id }.forEach(::drop)
            fitted.forEach { (variant, picture) ->
                remember(Key(id, variant.name), Held(picture, clock.markNow(), FOUND_LIFETIME))
            }
        }
        changes.update { it + 1 }
    }

    private fun fresh(key: Key): Held? {
        val found = held[key] ?: return null

        if (found.age.elapsedNow() > found.lifetime) {
            drop(key)
            publish()

            return null
        }
        // Moved to the end, so eviction takes the least recently drawn picture rather than the oldest loaded.
        held.remove(key)
        held[key] = found

        return found
    }

    private fun remember(key: Key, entry: Held) {
        drop(key)
        held[key] = entry
        heldBytes += entry.bytes

        while (heldBytes > MAX_HELD_BYTES && held.isNotEmpty()) {
            drop(held.keys.first())
        }
        publish()
    }

    private fun drop(key: Key) {
        held.remove(key)?.let { heldBytes -= it.bytes }
    }

    private fun publish() {
        snapshot = held.mapNotNull { (key, entry) -> entry.image?.let { key to it } }.toMap()
    }

    private data class Key(val id: String, val variant: String)

    /**
     * One cached answer: an image, or the knowledge that there is none.
     *
     * @property image the decoded rendition, or `null` for a record without a picture.
     * @property age when it was fetched.
     * @property lifetime how long it may be trusted.
     */
    private class Held(val image: ImageBitmap?, val age: TimeMark, val lifetime: Duration) {

        /** What the pixels occupy, which is what the cache is bounded by. */
        val bytes: Long = image?.let { it.width.toLong() * it.height * BYTES_PER_PIXEL } ?: 0L
    }

    private companion object {

        /** Four bytes a pixel, as every target decodes to. */
        const val BYTES_PER_PIXEL = 4L

        /**
         * How many bytes of pixels are held at most: every row thumbnail of a long list and a handful of large
         * pictures, without becoming a noticeable share of a phone's memory.
         */
        const val MAX_HELD_BYTES = 32L * 1024L * 1024L

        /** How long a picture is trusted before it is fetched again, so one replaced elsewhere shows up. */
        val FOUND_LIFETIME: Duration = 10.minutes

        /** How long "this record has no picture" is trusted: short, since pictures are added elsewhere. */
        val ABSENT_LIFETIME: Duration = 30.seconds
    }
}

/**
 * Draws a record's picture from its renditions, or a quiet placeholder while there is none to draw.
 *
 * The box keeps the rendition set's shape at [size] on its longer side whether or not a picture arrives, so a list does
 * not jump as its thumbnails load. It fetches the rendition fitting the drawn size in device pixels, never a larger
 * one, and loads again whenever [images] forgets the record.
 *
 * Without a [LocalImageCodec] nothing can be decoded, so the placeholder stays — the screen that hosts this says why
 * once, rather than every thumbnail repeating it.
 *
 * ```kotlin
 * RenditionImage(images = state.images, id = item.id, size = 48.dp, aspect = CropAspect.SQUARE,
 *     contentDescription = item.title)
 * ```
 *
 * @param images where the picture is loaded from.
 * @param id the record whose picture is drawn.
 * @param size the longer side the picture is drawn at.
 * @param aspect the rendition set's shape, or `null` when each picture keeps its own.
 * @param contentDescription what the picture shows, for a screen reader; `null` when it is decorative.
 * @param modifier applied to the picture's box.
 */
@Composable
public fun RenditionImage(
    images: RenditionImages,
    id: String,
    size: Dp,
    aspect: CropAspect?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val codec = LocalImageCodec.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val revision by images.revision.collectAsState()
    var image by remember(id, pixels) { mutableStateOf(images.peek(id, pixels)) }
    val box =
        (aspect ?: CropAspect.SQUARE).let { shape ->
            if (shape.ratio >= 1f) Modifier.size(size, size / shape.ratio) else Modifier.size(size * shape.ratio, size)
        }

    LaunchedEffect(id, pixels, revision, codec) {
        if (codec != null) {
            image = images.image(id, pixels, codec)
        }
    }

    Box(
        modifier =
            modifier.then(box).clip(RoundedCornerShape(CORNER)).background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        image?.let { shown ->
            Image(
                bitmap = shown,
                contentDescription = contentDescription,
                contentScale = if (aspect == null) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The corner a picture is drawn with, so a square thumbnail does not read as a hole in the screen. */
private val CORNER = 4.dp
