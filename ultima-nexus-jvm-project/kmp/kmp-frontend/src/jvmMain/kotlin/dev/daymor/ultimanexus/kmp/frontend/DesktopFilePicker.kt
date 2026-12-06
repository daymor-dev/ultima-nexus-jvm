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

import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.RawSource
import kotlinx.io.asSource
import kotlinx.io.buffered

/**
 * The JVM desktop's [FilePicker], over AWT's native file dialog.
 *
 * The chosen file is never read here. The upload opens a `FileInputStream` when it is sent, once per attempt, and the
 * transport reads it in chunks, so a long recording is streamed into the request rather than held in memory. A file
 * larger than [FilePickerLimits.maxBytes] is refused when it is chosen, one that cannot be read is refused as
 * [FilePickRejection.UNREADABLE] rather than uploaded as an empty body, and a file that grows past the limit while it
 * is read stops the upload with [FilePickRejection.TOO_LARGE].
 *
 * Which dialog is shown is the [DesktopFileChooser]'s business. The default, [AwtFileChooser], is the platform's own
 * dialog on macOS and Windows, so it looks and behaves like every other open dialog on the machine; a Compose Desktop
 * application that prefers a multiplatform picker library supplies its own chooser and keeps the limits, the types and
 * the streaming. The framework supplies a picker so an application needs no third-party library, and asks only for this
 * one seam for the application that wants a different dialog.
 *
 * ```kotlin
 * val picker = DesktopFilePicker(limits = FilePickerLimits(maxBytes = 200L * 1024 * 1024))
 * application { Window(onCloseRequest = ::exitApplication) { App(picker = picker) } }
 * ```
 *
 * @param chooser shows the dialog and reports the files chosen.
 * @param limits what is refused before an upload.
 */
public class DesktopFilePicker(
    private val chooser: DesktopFileChooser = AwtFileChooser(),
    private val limits: FilePickerLimits = FilePickerLimits(),
) : FilePicker {

    override suspend fun pick(contentTypes: List<String>): KmpFileUpload? =
        chooser.choose(contentTypes, multiple = false).firstOrNull()?.let { uploadOf(it, contentTypes) }

    override suspend fun pickMany(contentTypes: List<String>): List<KmpFileUpload> {
        val files = chooser.choose(contentTypes, multiple = true)
        limits.checkCount(files.size)

        return files.map { uploadOf(it, contentTypes) }
    }

    private suspend fun uploadOf(file: File, requestedTypes: List<String>): KmpFileUpload =
        withContext(Dispatchers.IO) {
            if (!file.isFile || !file.canRead()) {
                throw FilePickerException(FilePickRejection.UNREADABLE, "${file.name} is not a readable file")
            }

            limits.describe(
                name = file.name,
                contentType = probedTypeOf(file),
                size = file.length(),
                requestedTypes = requestedTypes,
            ) {
                openForReading(file)
            }
        }
}

/**
 * Shows a dialog for choosing files on the desktop.
 *
 * The seam between [DesktopFilePicker]'s rules (limits, types, streaming) and the one thing that differs between
 * applications: which dialog the person sees.
 */
public fun interface DesktopFileChooser {

    /**
     * Asks the person to choose, and reports what they chose.
     *
     * Must stop waiting promptly when the calling coroutine is cancelled.
     *
     * @param contentTypes the media types to offer, or empty to offer any; a convenience filter.
     * @param multiple whether several files may be chosen.
     * @return the files chosen, empty when the dialog was dismissed.
     */
    public suspend fun choose(contentTypes: List<String>, multiple: Boolean): List<File>
}

/**
 * AWT's [FileDialog], shown on the event dispatch thread.
 *
 * AWT requires the dialog on that thread and the dialog blocks it until it is dismissed (a nested event loop keeps the
 * window system running), so it is opened by posting to the event queue rather than from the caller's own thread, which
 * is what makes a native dialog hang or never paint. When the calling coroutine is cancelled the dialog is disposed,
 * which is what unblocks it: a screen that is left while the dialog is open does not leave a dialog behind.
 *
 * The file-name filter is a hint, and a coarse one: AWT honours it on some platforms and ignores it on others, which is
 * why [FilePickerLimits.enforceTypes] checks again after the choice.
 *
 * @param owner the window the dialog is modal to, or `null` to let AWT pick.
 * @param title the dialog's title.
 */
public class AwtFileChooser(private val owner: Frame? = null, private val title: String = "Choose a file") :
    DesktopFileChooser {

    override suspend fun choose(contentTypes: List<String>, multiple: Boolean): List<File> {
        if (GraphicsEnvironment.isHeadless()) {
            throw FilePickerException(FilePickRejection.UNAVAILABLE, "there is no display to show a file dialog on")
        }
        val chosen = CompletableDeferred<List<File>>()
        // Touched only on the event dispatch thread, where it is both written and disposed.
        var dialog: FileDialog? = null

        EventQueue.invokeLater {
            if (chosen.isCompleted) {
                return@invokeLater
            }
            try {
                val shown = FileDialog(owner, title, FileDialog.LOAD)
                dialog = shown
                shown.isMultipleMode = multiple
                extensionsAccepting(contentTypes)?.let { extensions ->
                    shown.setFilenameFilter { _, name ->
                        extensions.contains(name.substringAfterLast('.', "").lowercase())
                    }
                }
                shown.isVisible = true
                chosen.complete(shown.files.toList())
            } catch (failure: Exception) {
                chosen.completeExceptionally(
                    FilePickerException(FilePickRejection.UNAVAILABLE, "the file dialog could not be shown", failure)
                )
            }
        }

        try {
            return chosen.await()
        } catch (cancellation: CancellationException) {
            EventQueue.invokeLater { dialog?.dispose() }
            throw cancellation
        }
    }
}

/** The media type the platform knows for a file, or `null`; the shared rules fall back to the extension. */
private fun probedTypeOf(file: File): String? =
    try {
        Files.probeContentType(file.toPath())
    } catch (unreadable: IOException) {
        null
    }

/**
 * Opens the file for streaming, as a failure the picker's callers can tell apart from a dropped connection.
 *
 * A fresh stream on every call, because the upload opens its content once per send attempt and a drained stream would
 * make a retry send nothing.
 */
private fun openForReading(file: File): RawSource =
    try {
        file.inputStream().asSource().buffered()
    } catch (unreadable: IOException) {
        throw FilePickerException(FilePickRejection.UNREADABLE, "${file.name} could not be opened", unreadable)
    } catch (denied: SecurityException) {
        throw FilePickerException(FilePickRejection.UNREADABLE, "${file.name} may not be read", denied)
    }
