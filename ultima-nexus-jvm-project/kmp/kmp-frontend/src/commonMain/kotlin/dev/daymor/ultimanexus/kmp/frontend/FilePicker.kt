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

import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpTextResolver
import dev.daymor.ultimanexus.kmp.client.resolve
import dev.daymor.ultimanexus.kmp.client.userMessage

/**
 * Chooses a file to attach, in whatever way the platform asks the person to.
 *
 * An interface rather than an `expect` declaration, and deliberately so: an `expect` obliges every target the module
 * compiles to supply an `actual`, and the target set here is chosen by the consumer's build. A browser, a phone and a
 * desktop pick files through APIs that share no supertype, so a missing `actual` would fail the build of a target that
 * merely has no picker rather than leaving that target without the feature. Supplying an implementation per platform
 * keeps the choice where it belongs — including the choice to use a multiplatform picker library, which the framework
 * does not impose.
 *
 * Returning a [KmpFileUpload] rather than a path or a byte array is what lets the result go straight to a generated
 * client: the upload opens its content when the request is sent, so a large attachment is never whole in memory.
 *
 * A picker whose platform can only reach a file's bytes by waiting — a browser — returns uploads built with
 * [KmpFileUpload.lazy]: the choice reports names, types and sizes at once and each file is read only when its upload is
 * sent, so choosing many files holds none of them and a batch reads one at a time.
 *
 * The framework ships one implementation per platform, so an application does not have to write them:
 * `AndroidFilePicker` (the system photo picker and document chooser), `DesktopFilePicker` (AWT's file dialog) and
 * `BrowserFilePicker` (an `<input type="file">`). Each takes [FilePickerLimits]: a file that is too large, of a type
 * that was not asked for, or one of too many, is refused with a [FilePickerException] -- a `KmpClientException`, so a
 * screen that already shows an upload the server refused shows this too. Dismissing the chooser is still `null`, never
 * an exception.
 *
 * ```kotlin
 * val picker = FilePicker { contentTypes -> chooseFile(contentTypes) }
 *
 * val browser = FilePicker { types ->
 *     chooseBrowserFile(types)?.let { file ->
 *         KmpFileUpload.lazy(file.name, file.type, file.size) { Buffer().apply { write(file.readBytes()) } }
 *     }
 * }
 * ```
 */
public fun interface FilePicker {

    /**
     * Asks the person to choose a file, and reports what they chose.
     *
     * Returning `null` covers every non-choice alike — dismissed, cancelled, nothing selected. They are not
     * distinguished because a screen does the same thing for all of them: leave the form as it was.
     *
     * @param contentTypes the media types to offer, or empty to offer any. A filter the chooser applies for
     *   convenience, never the enforcement — the server checks the upload itself.
     * @return the chosen file, or `null` when nothing was chosen.
     */
    public suspend fun pick(contentTypes: List<String>): KmpFileUpload?

    /**
     * Asks the person to choose any number of files at once, and reports what they chose.
     *
     * For adding several records in one go — a batch of tracks, a folder of photos — where choosing them one dialog at
     * a time would be the slowest part of the task. Every platform's chooser can select several files (a browser's
     * `multiple` input, Android's `OpenMultipleDocuments`, a desktop dialog's multi-select), so an implementation
     * should override this. One that does not still works: it falls back to a single [pick], so a screen offering a
     * batch degrades to one file rather than to nothing.
     *
     * ```kotlin
     * val chosen = picker.pickMany(listOf("audio/mpeg", "audio/flac"))
     * chosen.forEach { file -> drafts += TrackDraft(file) }
     * ```
     *
     * @param contentTypes the media types to offer, or empty to offer any — a convenience filter, never the
     *   enforcement.
     * @return the chosen files in the order the chooser reported them, or an empty list when nothing was chosen.
     */
    public suspend fun pickMany(contentTypes: List<String>): List<KmpFileUpload> = listOfNotNull(pick(contentTypes))
}

/**
 * Where a screen's attachments currently stand: settled, in flight, or failed.
 *
 * Reported separately from [LoadState] because the two genuinely differ: the record is on screen and readable while one
 * of its attachments is still uploading, so folding them together would blank a detail screen to show a spinner for an
 * upload happening beside it.
 *
 * Upload progress is deliberately absent. A determinate bar needs a byte count the transport does not report, and one
 * that jumps straight from nothing to complete is worse than an honest spinner.
 */
public sealed interface FileState {

    /** No attachment activity in progress. */
    public data object Idle : FileState

    /** An attachment is being uploaded or removed. */
    public data object Busy : FileState

    /**
     * The last attachment operation failed.
     *
     * Carries a classified [KmpFailure] rather than a message, for the same reason [LoadState.Failed] does: a renderer
     * handed a string will show it, which is how a server's internal detail reaches a screen.
     *
     * @property failure what went wrong, in terms a screen may render.
     */
    public data class Failed(public val failure: KmpFailure) : FileState {

        /**
         * The sentence a screen shows.
         *
         * @return the user-facing message.
         */
        public fun message(): String = failure.userMessage()

        /**
         * The sentence a screen shows, in the reader's language.
         *
         * @param text resolves the failure's key against the app's translations.
         * @return the translated message, or the built-in wording when untranslated.
         */
        public fun message(text: KmpTextResolver): String = text.resolve(failure)
    }
}
