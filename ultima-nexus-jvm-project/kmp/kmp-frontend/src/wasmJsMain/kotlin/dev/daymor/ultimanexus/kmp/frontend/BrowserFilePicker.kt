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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.write

/**
 * The browser's [FilePicker], over a hidden `<input type="file">`.
 *
 * The element is created for each pick and removed afterwards, because a browser opens a chooser only from a real user
 * gesture and a reused input keeps its previous selection -- which would make choosing the same file twice in a row
 * silently do nothing. Call [pick] and [pickMany] from the handler of the click or key press that asked for a file; a
 * call made later, with no gesture behind it, opens no chooser. A chooser the person dismisses ends the pick as
 * "nothing chosen" (the `cancel` event, supported by current browsers), and a pick whose coroutine is cancelled takes
 * its element away.
 *
 * Choosing reads nothing: the upload is [KmpFileUpload.lazy], so a batch of chosen files holds none of them and the
 * transport reads one file at a time, when its turn comes. A browser file can only be read asynchronously, in slices,
 * while the transport reads its source synchronously, so a file is read into memory *in full*, once, when its upload is
 * sent -- the one place this picker cannot stream. That is why the default [FilePickerLimits.maxBytes] here is 256 MiB
 * and not the 2 GiB of the other platforms: a file over the limit is refused when it is chosen, with
 * [FilePickRejection.TOO_LARGE], instead of exhausting the tab's memory halfway through. The slices are a megabyte or
 * so each, so peak memory is the file plus one slice. Anything larger belongs in a direct upload to storage, which does
 * not pass through this type.
 *
 * ```kotlin
 * val picker = BrowserFilePicker(FilePickerLimits(maxBytes = 64L * 1024 * 1024))
 * ```
 *
 * @param limits what is refused before an upload.
 */
public class BrowserFilePicker
internal constructor(private val chooser: BrowserFileChooser, private val limits: FilePickerLimits) : FilePicker {

    /**
     * A picker using the browser's own file chooser.
     *
     * @param limits what is refused before an upload.
     */
    public constructor(
        limits: FilePickerLimits = FilePickerLimits(maxBytes = DEFAULT_MAX_BYTES)
    ) : this(InputElementChooser, limits)

    override suspend fun pick(contentTypes: List<String>): KmpFileUpload? =
        chooser.choose(contentTypes, multiple = false).firstOrNull()?.let { uploadOf(it, contentTypes) }

    override suspend fun pickMany(contentTypes: List<String>): List<KmpFileUpload> {
        val files = chooser.choose(contentTypes, multiple = true)
        limits.checkCount(files.size)

        return files.map { uploadOf(it, contentTypes) }
    }

    private fun uploadOf(file: JsAny, requestedTypes: List<String>): KmpFileUpload {
        val name = fileName(file)
        val size = fileSize(file).toLong()

        return limits.describe(
            name = name,
            contentType = fileType(file).ifBlank { null },
            size = size,
            requestedTypes = requestedTypes,
        ) {
            readInSlices(file, size, name)
        }
    }

    public companion object {

        /** The default size limit in a browser: 256 MiB, because a browser file is held in memory whole when sent. */
        public const val DEFAULT_MAX_BYTES: Long = 256L * 1024 * 1024
    }
}

/** Shows the browser's chooser and reports the `File` objects chosen. */
internal fun interface BrowserFileChooser {

    /**
     * Asks the person to choose.
     *
     * @param contentTypes the types for the input's `accept` attribute; empty offers any.
     * @param multiple whether several files may be chosen.
     * @return the `File` objects chosen, empty when the chooser was dismissed.
     */
    suspend fun choose(contentTypes: List<String>, multiple: Boolean): List<JsAny>
}

private object InputElementChooser : BrowserFileChooser {

    override suspend fun choose(contentTypes: List<String>, multiple: Boolean): List<JsAny> {
        val files = mutableListOf<JsAny>()
        val finished = CompletableDeferred<Unit>()
        val input =
            openChooser(
                accept = contentTypes.joinToString(","),
                multiple = multiple,
                onFile = { file -> files += file },
                onDone = { finished.complete(Unit) },
            )

        try {
            finished.await()
        } finally {
            // Also when the pick was cancelled with the chooser still open.
            removeNode(input)
        }

        return files
    }
}

/**
 * Reads a file in slices into memory, and opens it as a source.
 *
 * Each slice is a multiple of three bytes, so the base64 text a `FileReader` produces for it decodes on its own; a
 * slice is decoded and appended before the next is read, so the text of the whole file never exists at once.
 */
private suspend fun readInSlices(file: JsAny, size: Long, name: String): RawSource {
    val content = Buffer()
    var offset = 0L

    while (offset < size) {
        val end = minOf(size, offset + SLICE_BYTES)
        content.write(Base64.decode(readSliceAsBase64(file, offset.toDouble(), end.toDouble(), name)))
        offset = end
    }

    return content
}

private suspend fun readSliceAsBase64(file: JsAny, start: Double, end: Double, name: String): String {
    val done = CompletableDeferred<String>()
    val reader =
        startRead(
            file = file,
            start = start,
            end = end,
            onText = { text -> done.complete(text) },
            onFailure = {
                done.completeExceptionally(
                    FilePickerException(
                        FilePickRejection.UNREADABLE,
                        "$name could not be read: moved, changed or revoked",
                    )
                )
            },
        )

    try {
        return done.await()
    } finally {
        if (!done.isCompleted) {
            abortRead(reader)
        }
    }
}

/** 768 KiB: divisible by three, so every slice but the last encodes without base64 padding. */
private const val SLICE_BYTES: Long = 3L * 256 * 1024

// Declared as JS functions because the DOM bindings for Kotlin/Wasm cover neither the cancel event nor the data-URL
// read in the shape needed here, and a Kotlin lambda crosses into JS directly as a function.
@JsFun(
    "(accept, multiple, onFile, onDone) => {" +
        " const input = document.createElement('input');" +
        " input.type = 'file'; input.multiple = multiple; if (accept) { input.accept = accept; }" +
        " input.style.display = 'none';" +
        " let finished = false;" +
        " const finish = () => { if (!finished) { finished = true; onDone(); } };" +
        " input.addEventListener('change', () => { for (const f of Array.from(input.files || [])) { onFile(f); } finish(); });" +
        " input.addEventListener('cancel', finish);" +
        " document.body.appendChild(input); input.click(); return input; }"
)
private external fun openChooser(accept: String, multiple: Boolean, onFile: (JsAny) -> Unit, onDone: () -> Unit): JsAny

@JsFun("(node) => node.remove()") private external fun removeNode(node: JsAny)

@JsFun("(file) => file.name") private external fun fileName(file: JsAny): String

@JsFun("(file) => file.type") private external fun fileType(file: JsAny): String

@JsFun("(file) => file.size") private external fun fileSize(file: JsAny): Double

@JsFun(
    "(file, start, end, onText, onFailure) => {" +
        " const reader = new FileReader();" +
        " reader.onload = () => { const r = String(reader.result); onText(r.substring(r.indexOf(',') + 1)); };" +
        " reader.onerror = () => onFailure(); reader.onabort = () => onFailure();" +
        " reader.readAsDataURL(file.slice(start, end)); return reader; }"
)
private external fun startRead(
    file: JsAny,
    start: Double,
    end: Double,
    onText: (String) -> Unit,
    onFailure: () -> Unit,
): JsAny

@JsFun("(reader) => reader.abort()") private external fun abortRead(reader: JsAny)
