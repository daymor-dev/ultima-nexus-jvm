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

package dev.daymor.ultimanexus.kmp.frontend

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.RawSource
import kotlinx.io.asSource
import kotlinx.io.buffered

/**
 * Android's [FilePicker], over the Activity Result API.
 *
 * Android's guidance is to let the system pick rather than to ask for storage permissions: the person chooses, and the
 * app receives a `content://` URI it may read, nothing more. Two system choosers are used accordingly. When every
 * requested type is an image or a video, the **photo picker** (`PickVisualMedia`) is used -- the system's own, backed
 * by Google Play services on older devices, with a grid of the person's recent media and no permission needed. For
 * anything else, or when the types are unrestricted, the **document chooser** (`OpenDocument`) is used. Neither needs a
 * manifest permission.
 *
 * The chosen content is never read here. The upload opens the URI through the [ContentResolver] when it is sent, once
 * per attempt, and the transport reads it in chunks, so a long recording streams into the request rather than being
 * held in memory. A URI that cannot be opened (revoked, deleted, a provider that failed) is refused as
 * [FilePickRejection.UNREADABLE] rather than uploaded as an empty body.
 *
 * The URI a chooser returns is readable by the app for as long as the process lives (a photo-picker URI until the app
 * is stopped), which covers sending a file chosen a moment ago. A file to be uploaded long after it was chosen should
 * be copied into the app's own storage first.
 *
 * Register the picker while the Activity is being created, before it is started:
 * ```kotlin
 * class MainActivity : ComponentActivity() {
 *     private val picker = AndroidFilePicker.registerIn(this)
 *
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         super.onCreate(savedInstanceState)
 *         setContent { App(picker = picker) }
 *     }
 * }
 * ```
 *
 * A pick that is still open when its coroutine is cancelled is abandoned: the result, if the person still chooses
 * something, is dropped. A second pick started while one is open dismisses the first as "nothing chosen".
 *
 * Created only through [registerIn]; the Activity is held only for as long as it lives.
 */
public class AndroidFilePicker
private constructor(
    private val resolver: ContentResolver,
    private val limits: FilePickerLimits,
    private val launchers: Launchers,
) : FilePicker {

    /** The registered choosers, one per kind and cardinality. */
    private class Launchers(
        val document: ActivityResultLauncher<Array<String>>,
        val documents: ActivityResultLauncher<Array<String>>,
        val media: ActivityResultLauncher<PickVisualMediaRequest>,
        val medias: ActivityResultLauncher<PickVisualMediaRequest>,
    )

    /** The pick waiting for a chooser's answer. Touched on the main thread only. */
    private var pending: CompletableDeferred<List<Uri>>? = null

    override suspend fun pick(contentTypes: List<String>): KmpFileUpload? =
        choose(contentTypes, multiple = false).firstOrNull()?.let { uploadOf(it, contentTypes) }

    override suspend fun pickMany(contentTypes: List<String>): List<KmpFileUpload> {
        val uris = choose(contentTypes, multiple = true)
        limits.checkCount(uris.size)

        return uris.map { uploadOf(it, contentTypes) }
    }

    // The launcher may only be used on the main thread, and the result arrives there, so the waiting pick is only ever
    // touched from one thread.
    private suspend fun choose(contentTypes: List<String>, multiple: Boolean): List<Uri> =
        withContext(Dispatchers.Main.immediate) {
            val awaiting = CompletableDeferred<List<Uri>>()

            pending?.complete(emptyList())
            pending = awaiting

            try {
                startChooser(contentTypes, multiple)
                awaiting.await()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } finally {
                if (pending === awaiting) {
                    pending = null
                }
            }
        }

    private fun startChooser(contentTypes: List<String>, multiple: Boolean) {
        val visual = visualMediaRequestOf(contentTypes)

        when {
            visual != null && multiple -> launchers.medias.launch(visual)
            visual != null -> launchers.media.launch(visual)
            multiple -> launchers.documents.launch(documentTypesOf(contentTypes))
            else -> launchers.document.launch(documentTypesOf(contentTypes))
        }
    }

    private fun completeWith(uris: List<Uri>) {
        pending?.complete(uris)
        pending = null
    }

    private suspend fun uploadOf(uri: Uri, requestedTypes: List<String>): KmpFileUpload =
        withContext(Dispatchers.IO) {
            val details = detailsOf(resolver, uri)

            limits.describe(
                name = details.name,
                contentType = resolver.getType(uri),
                size = details.size,
                requestedTypes = requestedTypes,
            ) {
                openForReading(resolver, uri)
            }
        }

    public companion object {

        /**
         * Registers the choosers against an Activity.
         *
         * Registration has to happen before the Activity is started, which is why this is a factory to call while the
         * Activity is constructed or in `onCreate`, never from a composable: `registerForActivityResult` throws once
         * the Activity is started, so doing it on recomposition would fail on the first one after a configuration
         * change.
         *
         * @param activity the Activity the choosers are launched from.
         * @param limits what is refused before an upload.
         * @return the picker.
         */
        public fun registerIn(
            activity: ComponentActivity,
            limits: FilePickerLimits = FilePickerLimits(),
        ): AndroidFilePicker {
            lateinit var picker: AndroidFilePicker

            val launchers =
                Launchers(
                    document =
                        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                            picker.completeWith(listOfNotNull(uri))
                        },
                    documents =
                        activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                            picker.completeWith(uris)
                        },
                    media =
                        activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                            picker.completeWith(listOfNotNull(uri))
                        },
                    medias =
                        activity.registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
                            picker.completeWith(uris)
                        },
                )
            picker = AndroidFilePicker(activity.applicationContext.contentResolver, limits, launchers)

            // A pick open when the Activity goes (a rotation, the system reclaiming it) can no longer be answered to
            // this picker's caller through that Activity's launchers; ending it as "nothing chosen" frees the caller
            // instead of leaving it waiting for a result that will never come.
            activity.lifecycle.addObserver(
                LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_DESTROY) {
                        picker.completeWith(emptyList())
                    }
                }
            )

            return picker
        }
    }
}

/** What the content provider says about a URI; either part may be absent. */
private class UriDetails(val name: String?, val size: Long?)

private fun detailsOf(resolver: ContentResolver, uri: Uri): UriDetails {
    var name: String? = null
    var size: Long? = null

    try {
        // Only the two columns asked for: a null projection asks the provider for every column it has.
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor
            ->
            if (cursor.moveToFirst()) {
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)

                if (nameColumn >= 0 && !cursor.isNull(nameColumn)) {
                    name = cursor.getString(nameColumn)
                }
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    size = cursor.getLong(sizeColumn).takeIf { it >= 0 }
                }
            }
        }
    } catch (@Suppress("TooGenericExceptionCaught") failed: RuntimeException) {
        // A content provider is another app's code: a permission it revoked, an argument it dislikes, a process that
        // died all surface as different runtime exceptions, and none of them is the person's mistake to see raw.
        throw FilePickerException(FilePickRejection.UNREADABLE, "the chosen file's provider failed", failed)
    }

    return UriDetails(name ?: uri.lastPathSegment, size)
}

/**
 * A fresh stream per call: the upload opens its content once per send attempt, and a drained stream would send nothing.
 */
private fun openForReading(resolver: ContentResolver, uri: Uri): RawSource =
    try {
        val stream =
            resolver.openInputStream(uri)
                ?: throw FilePickerException(FilePickRejection.UNREADABLE, "the provider returned no content")
        stream.asSource().buffered()
    } catch (unreadable: IOException) {
        throw FilePickerException(FilePickRejection.UNREADABLE, "the chosen file could not be opened", unreadable)
    } catch (@Suppress("TooGenericExceptionCaught") failed: RuntimeException) {
        if (failed is FilePickerException) {
            throw failed
        }
        throw FilePickerException(FilePickRejection.UNREADABLE, "the chosen file's provider failed", failed)
    }

/**
 * The photo picker request when every requested type is an image or a video, `null` when the document chooser applies.
 *
 * The photo picker offers images, videos or both and nothing else, so it cannot honour a request for audio or a
 * document; an unrestricted request also goes to the document chooser, since it asks for any file.
 */
private fun visualMediaRequestOf(contentTypes: List<String>): PickVisualMediaRequest? {
    val families = contentTypes.map { it.trim().lowercase().substringBefore('/') }

    if (families.isEmpty() || families.any { it != "image" && it != "video" }) {
        return null
    }
    val only = contentTypes.singleOrNull()?.trim()
    val mediaType =
        when {
            families.toSet().size > 1 -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
            // One exact type, such as image/png, narrows the grid itself; a family or several types cannot be said to
            // the photo picker, so it shows the family and the check after the choice does the narrowing.
            only != null && !only.endsWith("/*") -> ActivityResultContracts.PickVisualMedia.SingleMimeType(only)
            families.first() == "image" -> ActivityResultContracts.PickVisualMedia.ImageOnly
            else -> ActivityResultContracts.PickVisualMedia.VideoOnly
        }

    return PickVisualMediaRequest.Builder().setMediaType(mediaType).build()
}

/** The MIME types an `OpenDocument` chooser is offered; the wildcard when none were asked for. */
private fun documentTypesOf(contentTypes: List<String>): Array<String> =
    if (contentTypes.isEmpty()) arrayOf("*/*") else contentTypes.map { it.trim() }.toTypedArray()
