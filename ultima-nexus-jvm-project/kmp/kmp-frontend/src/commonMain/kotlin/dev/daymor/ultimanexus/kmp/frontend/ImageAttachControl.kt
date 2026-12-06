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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.readByteArray

/**
 * Chooses a picture for a record: picks it, frames it to the record's shape on the device, and hands over only the
 * confirmed crop.
 *
 * Choosing opens the platform's [FilePicker], filtered to [contentTypes]. When [aspect] is fixed, the picked image is
 * decoded through the [LocalImageCodec] and shown in [ImageCropper], whose frame keeps that shape while it is moved,
 * resized, zoomed under and turned; only the confirmed crop is handed to [onUpload], as a lossless PNG at most
 * [MAX_CROP_SIDE] pixels on its longer side, so a twelve-megapixel photo is never sent to keep a thumbnail's worth of
 * it. When [aspect] is `null` — the renditions keep each image's own shape — there is nothing to frame and the image is
 * handed over as picked.
 *
 * An image this device cannot decode — an iPhone's HEIC on a desktop, or any image where the application provides no
 * codec — cannot be framed here, and the control says so rather than failing silently: it is handed over as picked, and
 * the server keeps its centre. A file that is none of [contentTypes] is refused on the spot, since the server would
 * refuse it anyway.
 *
 * ```kotlin
 * ImageAttachControl(
 *     picker = picker,
 *     contentTypes = listOf("image/png", "image/jpeg"),
 *     aspect = CropAspect.SQUARE,
 *     busy = uploading,
 *     onUpload = { upload, _ -> state.attachImage(id, upload) },
 * )
 * ```
 *
 * @param picker how this platform asks for a file, or `null` where it cannot.
 * @param contentTypes the image types the record accepts, offered to the picker as a filter.
 * @param aspect the shape to frame the image to, or `null` to send it as picked.
 * @param busy whether an upload is already in flight, which disables choosing another.
 * @param onUpload receives what to send and, when the device could decode it, the crop as it will look.
 * @param modifier applied to the control.
 */
@Composable
public fun ImageAttachControl(
    picker: FilePicker?,
    contentTypes: List<String>,
    aspect: CropAspect?,
    busy: Boolean,
    onUpload: (KmpFileUpload, ImageBitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val codec = LocalImageCodec.current
    val scope = rememberCoroutineScope()
    var cropping by remember { mutableStateOf<ImageBitmap?>(null) }
    var reading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<UiText?>(null) }

    fun choose(platform: FilePicker) {
        scope.launch {
            val picked = platform.pick(contentTypes) ?: return@launch
            val type = imageContentTypeOf(picked.filename, picked.contentType, contentTypes)
            notice = null

            if (type == null) {
                notice = UiText.IMAGE_NOT_ACCEPTED
                return@launch
            }
            val decoded =
                if (aspect == null || codec == null) {
                    null
                } else {
                    reading = true
                    try {
                        // Off the caller's dispatcher, which is the UI thread: decoding a phone photo takes long
                        // enough to drop frames.
                        withContext(Dispatchers.Default) { codec.decode(bytesOf(picked), MAX_DECODE_SIDE) }
                    } finally {
                        reading = false
                    }
                }

            when {
                decoded != null -> cropping = decoded
                aspect == null -> onUpload(picked.withContentType(type), null)
                else -> {
                    notice = UiText.IMAGE_NOT_PREVIEWABLE
                    onUpload(picked.withContentType(type), null)
                }
            }
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
        when {
            picker == null ->
                Text(
                    text = uiText(UiText.ATTACHMENTS_UNSUPPORTED),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            reading || busy -> CircularProgressIndicator(modifier = Modifier.size(SPINNER_SIZE))
            else ->
                OutlinedButton(onClick = { choose(picker) }, modifier = Modifier.pointerCursor()) {
                    Text(text = uiText(UiText.CHOOSE_IMAGE))
                }
        }
        notice?.let { word ->
            Text(
                text = uiText(word),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (word == UiText.IMAGE_NOT_ACCEPTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }

    val framing = cropping
    val shape = aspect

    if (framing != null && shape != null && codec != null) {
        Dialog(onDismissRequest = { cropping = null }) {
            Surface(shape = RoundedCornerShape(DIALOG_CORNER), tonalElevation = DIALOG_ELEVATION) {
                Column(
                    modifier = Modifier.padding(DIALOG_PADDING).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GAP),
                ) {
                    Text(text = uiText(UiText.CROP_IMAGE), style = MaterialTheme.typography.titleMedium)
                    ImageCropper(
                        image = framing,
                        aspect = shape,
                        onConfirm = { crop ->
                            cropping = null
                            onUpload(KmpFileUpload.ofBytes(CROP_FILENAME, PNG, codec.encodePng(crop)), crop)
                        },
                        onCancel = { cropping = null },
                    )
                }
            }
        }
    }
}

/**
 * The accepted image type a picked file is, by what the platform declared or, failing that, by its name.
 *
 * Both, because platforms disagree about what they know: a desktop often has no media type registered for `.heic` or
 * `.webp` and declares such a file `application/octet-stream`, which the server would refuse although the file is a
 * perfectly good image. The name is the fallback, never the first word — a declared type the record accepts is used as
 * declared.
 *
 * ```kotlin
 * imageContentTypeOf("IMG_0042.HEIC", "application/octet-stream", listOf("image/heic")) // "image/heic"
 * ```
 *
 * @param filename the file's name.
 * @param declared the media type the platform declared.
 * @param accepted the types the record accepts; empty accepts any image type.
 * @return the accepted image type, or `null` when the file is none of them.
 */
public fun imageContentTypeOf(filename: String, declared: String, accepted: List<String>): String? {
    val bare = declared.substringBefore(';').trim().lowercase()

    if (bare.startsWith(IMAGE_PREFIX) && accepts(accepted, bare)) {
        return bare
    }
    val byName = TYPES_BY_EXTENSION[filename.substringAfterLast('.', "").lowercase()] ?: return null

    return byName.takeIf { accepts(accepted, it) }
}

private fun accepts(accepted: List<String>, type: String): Boolean = accepted.isEmpty() || type in accepted

/** The raster image types by the extensions files of each are named with. */
private val TYPES_BY_EXTENSION: Map<String, String> =
    mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "avif" to "image/avif",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "tif" to "image/tiff",
        "tiff" to "image/tiff",
    )

// Opened fresh: KmpFileUpload.open yields a new source per call, and the upload that may follow reads again.
private suspend fun bytesOf(file: KmpFileUpload): ByteArray = file.open().buffered().use { it.readByteArray() }

/** The prefix every raster image type starts with. */
private const val IMAGE_PREFIX = "image/"

/** The name a crop is uploaded under; it states the format, which is all a name adds here. */
private const val CROP_FILENAME = "image.png"

/** The type a crop is uploaded as. */
private const val PNG = "image/png"

private val GAP = 8.dp

private val SPINNER_SIZE = 24.dp

private val DIALOG_PADDING = 20.dp

private val DIALOG_CORNER = 16.dp

private val DIALOG_ELEVATION = 6.dp
