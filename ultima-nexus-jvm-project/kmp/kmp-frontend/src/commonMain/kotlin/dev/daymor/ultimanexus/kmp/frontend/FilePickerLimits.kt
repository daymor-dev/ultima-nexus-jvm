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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import kotlinx.io.Buffer
import kotlinx.io.RawSource

/**
 * What a platform picker refuses before a file leaves the device, so a person is told at once instead of after an
 * upload the server was always going to reject.
 *
 * A convenience, never the enforcement: the server checks an upload itself, and a client-side check can be bypassed by
 * anyone holding the client. What the limits do protect is the device -- a multi-gigabyte file chosen by mistake, a
 * folder of thousands -- and the person's time.
 *
 * ```kotlin
 * val picker = DesktopFilePicker(limits = FilePickerLimits(maxBytes = 50L * 1024 * 1024, maxFiles = 20))
 * ```
 *
 * @property maxBytes the largest file accepted, in bytes. A file larger than this is refused when it is chosen when the
 *   platform reports its size, and while it is read when it does not (or reports a wrong one).
 * @property maxFiles the most files [FilePicker.pickMany] accepts in one choice.
 * @property enforceTypes whether a file whose type is not among the requested ones is refused. The requested types are
 *   otherwise only a filter the chooser applies, and not every chooser applies it; with this on, a file the person
 *   managed to select past the filter is still turned away, by its media type or, failing that, its extension.
 */
public data class FilePickerLimits(
    val maxBytes: Long = DEFAULT_MAX_BYTES,
    val maxFiles: Int = DEFAULT_MAX_FILES,
    val enforceTypes: Boolean = true,
) {

    init {
        require(maxBytes > 0) { "A picker that accepts no bytes accepts nothing: $maxBytes" }
        require(maxFiles > 0) { "A picker that accepts no files accepts nothing: $maxFiles" }
    }

    /**
     * Describes one chosen file as an upload, after checking it against these limits.
     *
     * The platform pickers share this so that the rules are written once: the name is made safe, the type is settled,
     * the size is checked as soon as it is known, and the content is bounded as it is read so a file whose reported
     * size was missing or wrong cannot exceed [maxBytes] either. Nothing is read here; [content] runs when the upload
     * is sent, once per attempt.
     *
     * @param name the name the platform reports, or `null`.
     * @param contentType the media type the platform reports, or `null`.
     * @param size the size in bytes, or `null` when the platform does not say.
     * @param requestedTypes the types the caller asked for; see [enforceTypes].
     * @param content opens the file's bytes; a failure to open it should be raised as an [FilePickerException] with
     *   [FilePickRejection.UNREADABLE].
     * @return the upload.
     * @throws FilePickerException when the file is larger than [maxBytes] or of a type that was not asked for.
     */
    public fun describe(
        name: String?,
        contentType: String?,
        size: Long?,
        requestedTypes: List<String>,
        content: suspend () -> RawSource,
    ): KmpFileUpload {
        val filename = sanitizedFilename(name)
        val type = settledMediaType(contentType, filename)

        if (size != null && size > maxBytes) {
            throw FilePickerException(FilePickRejection.TOO_LARGE, "$filename is $size bytes, the limit is $maxBytes")
        }
        if (enforceTypes && !isAccepted(requestedTypes, filename, type)) {
            throw FilePickerException(
                FilePickRejection.TYPE_NOT_ALLOWED,
                "$filename ($type) was not among $requestedTypes",
            )
        }

        return KmpFileUpload.lazy(filename, type, size?.takeIf { it >= 0 }) { BoundedSource(content(), maxBytes) }
    }

    /**
     * Checks how many files were chosen at once.
     *
     * @param count how many files the chooser returned.
     * @throws FilePickerException when there are more than [maxFiles].
     */
    public fun checkCount(count: Int) {
        if (count > maxFiles) {
            throw FilePickerException(
                FilePickRejection.TOO_MANY_FILES,
                "$count files were chosen, the limit is $maxFiles",
            )
        }
    }

    public companion object {

        /**
         * The default size limit: 2 GiB, large enough for media and small enough to catch a disk image chosen by
         * mistake.
         */
        public const val DEFAULT_MAX_BYTES: Long = 2L * 1024 * 1024 * 1024

        /** The default number of files one choice may return. */
        public const val DEFAULT_MAX_FILES: Int = 100
    }
}

/** Why a picker turned a chosen file away. */
public enum class FilePickRejection {

    /** The file is larger than the picker's limit. */
    TOO_LARGE,

    /** The file is not of a type that was asked for. */
    TYPE_NOT_ALLOWED,

    /** More files were chosen than the picker accepts at once. */
    TOO_MANY_FILES,

    /** The file could not be opened or read: moved, deleted, permission revoked, or a provider that failed. */
    UNREADABLE,

    /** The platform could not show a chooser at all: no display, no activity to launch it from. */
    UNAVAILABLE,
}

/**
 * A chosen file was refused, or could not be read.
 *
 * A [KmpClientException] on purpose: the generated screens already catch that type around an attachment and show its
 * [failure], so a refused pick reaches the person through the path an upload the server refused takes, with no screen
 * changed. The kind is [KmpFailureKind.INVALID] for a file that is wrong ([FilePickRejection.TOO_LARGE],
 * [FilePickRejection.TYPE_NOT_ALLOWED], [FilePickRejection.TOO_MANY_FILES]) and [KmpFailureKind.UNKNOWN] for one that
 * could not be read or a chooser that could not be shown, because the first is something the person can fix by choosing
 * differently and the second is not. [reason] is there for an application that wants its own wording.
 *
 * The message names the file for the log. It is never what a screen renders.
 *
 * ```kotlin
 * try {
 *     picker.pick(listOf("audio/mpeg"))
 * } catch (refused: FilePickerException) {
 *     when (refused.reason) {
 *         FilePickRejection.TOO_LARGE -> notice("That file is too large.")
 *         else -> notice(refused.failure.userMessage())
 *     }
 * }
 * ```
 *
 * @property reason why the file was turned away.
 * @param detail the developer's account, for the log.
 * @param cause the underlying failure, when there is one.
 */
public class FilePickerException(public val reason: FilePickRejection, detail: String, cause: Throwable? = null) :
    KmpClientException(
        message = "$reason: $detail",
        failure = KmpFailure(reason.kind(), "$reason: $detail"),
        cause = cause,
    )

private fun FilePickRejection.kind(): KmpFailureKind =
    when (this) {
        FilePickRejection.TOO_LARGE,
        FilePickRejection.TYPE_NOT_ALLOWED,
        FilePickRejection.TOO_MANY_FILES -> KmpFailureKind.INVALID
        FilePickRejection.UNREADABLE,
        FilePickRejection.UNAVAILABLE -> KmpFailureKind.UNKNOWN
    }

/**
 * A source that refuses to deliver more than [limit] bytes.
 *
 * The platform's reported size can be missing (a content provider that does not say) or wrong (a file that grew after
 * it was chosen), so the check at choosing time is not enough on its own: this one counts what is actually read and
 * fails the moment it passes the limit, so an upload never streams more than the picker promised.
 */
internal class BoundedSource(private val delegate: RawSource, private val limit: Long) : RawSource {

    private var delivered = 0L

    override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        val read = delegate.readAtMostTo(sink, byteCount)

        if (read > 0) {
            delivered += read

            if (delivered > limit) {
                throw FilePickerException(FilePickRejection.TOO_LARGE, "the content passed the limit of $limit bytes")
            }
        }

        return read
    }

    override fun close() {
        delegate.close()
    }
}

/**
 * The name to record for a chosen file, made safe to send.
 *
 * The name comes from the platform and ends up in a multipart header and, on the server, in a stored record, so it is
 * reduced to a bare file name: any directory part is dropped, control characters (which could split a header line) are
 * removed, and the length is bounded. A name that is empty afterwards becomes `attachment`.
 *
 * @param name what the platform reported, or `null`.
 * @return a name of at most 255 characters with no path separator and no control character.
 */
public fun sanitizedFilename(name: String?): String {
    val bare = name.orEmpty().substringAfterLast('/').substringAfterLast('\\')
    val cleaned = bare.filterNot { it.isISOControl() }.trim().trimStart('.')

    return cleaned.take(MAX_FILENAME_LENGTH).ifEmpty { FALLBACK_FILENAME }
}

/**
 * The media type to record for a chosen file.
 *
 * The platform's own answer wins, without its parameters (`audio/mpeg; charset=x` is `audio/mpeg`) and in lower case.
 * When it gives none, or the generic `application/octet-stream`, the file name's extension decides; a name the table
 * does not know stays `application/octet-stream`.
 *
 * @param reported the type the platform reported, or `null`.
 * @param filename the file's name.
 * @return a media type in `type/subtype` form.
 */
public fun settledMediaType(reported: String?, filename: String): String {
    val type = reported?.substringBefore(';')?.trim()?.lowercase().orEmpty()
    val wellFormed = type.count { it == '/' } == 1 && !type.startsWith('/') && !type.endsWith('/')

    if (wellFormed && type != GENERIC_TYPE) {
        return type
    }

    return MEDIA_TYPES_BY_EXTENSION[filename.substringAfterLast('.', "").lowercase()] ?: GENERIC_TYPE
}

/**
 * Whether a file is among the types a caller asked for.
 *
 * Understands what an HTML `accept` list does, because that is the vocabulary callers already use: an exact type
 * (`audio/mpeg`), a family (`audio` with a wildcard subtype), everything (wildcard type and subtype) and an extension
 * (`.flac`). An empty list accepts any file.
 *
 * @param requested the types asked for.
 * @param filename the file's name, for an extension pattern.
 * @param mediaType the file's settled media type.
 * @return `true` when the file matches one of them, or none were asked for.
 */
public fun isAccepted(requested: List<String>, filename: String, mediaType: String): Boolean {
    if (requested.isEmpty()) {
        return true
    }

    return requested.any { pattern ->
        val wanted = pattern.trim().lowercase()

        when {
            wanted.isEmpty() -> false
            wanted == ANY_TYPE || wanted == "*" -> true
            wanted.startsWith('.') -> filename.lowercase().endsWith(wanted)
            wanted.endsWith("/*") -> mediaType.startsWith(wanted.dropLast(1))
            else -> mediaType == wanted
        }
    }
}

/**
 * The file extensions a chooser can filter by for the requested types, or `null` when it cannot filter.
 *
 * For choosers that filter by file name rather than by media type (a desktop file dialog). `null` means offer every
 * file: no type was asked for, everything was asked for, or a requested type is one the extension table cannot name --
 * filtering by what is known would hide files the caller wanted.
 *
 * @param requested the types asked for; see [isAccepted] for the vocabulary.
 * @return the extensions, in lower case without a dot, or `null` to offer all files.
 */
public fun extensionsAccepting(requested: List<String>): Set<String>? {
    if (requested.isEmpty()) {
        return null
    }
    val extensions = linkedSetOf<String>()

    for (pattern in requested) {
        val matching =
            when (val wanted = pattern.trim().lowercase()) {
                ANY_TYPE,
                "*",
                "" -> return null
                else ->
                    if (wanted.startsWith('.')) {
                        setOf(wanted.drop(1))
                    } else {
                        MEDIA_TYPES_BY_EXTENSION.filterValues { isAccepted(listOf(wanted), "", it) }.keys
                    }
            }
        if (matching.isEmpty()) {
            return null
        }
        extensions += matching
    }

    return extensions
}

private const val MAX_FILENAME_LENGTH: Int = 255
private const val FALLBACK_FILENAME: String = "attachment"
private const val GENERIC_TYPE: String = "application/octet-stream"
private const val ANY_TYPE: String = "*/*"

/** The extensions the pickers can name a type for when the platform does not. Deliberately the common ones only. */
private val MEDIA_TYPES_BY_EXTENSION: Map<String, String> =
    mapOf(
        "mp3" to "audio/mpeg",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/opus",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "wav" to "audio/wav",
        "aiff" to "audio/aiff",
        "wma" to "audio/x-ms-wma",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "avif" to "image/avif",
        "bmp" to "image/bmp",
        "tif" to "image/tiff",
        "tiff" to "image/tiff",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "svg" to "image/svg+xml",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "zip" to "application/zip",
    )
