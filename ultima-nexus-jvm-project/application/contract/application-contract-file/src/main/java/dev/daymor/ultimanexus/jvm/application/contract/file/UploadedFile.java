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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Objects;

/**
 * A file on its way into an attachment, before anything of it is stored.
 *
 * <p>
 * What an inspector checks and a derivation reads. The {@link #contentType()} is what the sender
 * declared — accepted against the attachment's declared types, but only the sender's word about the
 * bytes; reading the bytes is how an inspector confirms it. The content is reopened by each reader
 * through its {@link FileSource}, so the order the readers run in does not matter to any of them.
 * </p>
 *
 * {@snippet :
 *
 * UploadedFile upload = UploadedFile.ofBytes("cover.png", "image/png", bytes);
 *
 * byte[] content = upload.readAllBytes();
 * }
 *
 * @param  filename    the file's name as the sender gave it.
 * @param  contentType the media type the sender declared.
 * @param  size        the content length in bytes.
 * @param  source      opens the content, once per reader.
 * @author             Malcolm Rozé
 * @see                FileContentInspector
 * @see                FileDerivation
 * @since              0.9.0
 */
public record UploadedFile(String filename, String contentType, long size, FileSource source) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param filename    the file's name.
     * @param contentType the declared media type.
     * @param size        the content length.
     * @param source      opens the content.
     */
    public UploadedFile {

        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(contentType, "contentType");
        Objects.requireNonNull(source, "source");
    }

    /**
     * Returns a file whose content is held in memory.
     *
     * <p>
     * The array is copied, so the caller may reuse its own afterwards.
     * </p>
     *
     * @param  filename    the file's name.
     * @param  contentType the declared media type.
     * @param  content     the whole content.
     * @return             the file.
     */
    public static UploadedFile ofBytes(final String filename, final String contentType, final byte[] content) {

        final byte[] held = Arrays.copyOf(content, content.length);

        return new UploadedFile(filename, contentType, held.length, () -> new ByteArrayInputStream(held));
    }

    /**
     * Opens a new stream over the whole content.
     *
     * @return                      a stream positioned at the first byte; the caller closes it.
     * @throws UncheckedIOException when the content cannot be opened.
     */
    public InputStream openStream() {

        try {

            return source.open();
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to open the uploaded file " + filename, exception);
        }
    }

    /**
     * Reads the whole content.
     *
     * <p>
     * For a reader that needs every byte at once — an image has to be decoded whole. The size of what
     * is read is bounded by the attachment's declared {@code maxSize}, which an inspected or derived-from
     * attachment is required to declare.
     * </p>
     *
     * @return                      the content.
     * @throws UncheckedIOException when the content cannot be read.
     */
    public byte[] readAllBytes() {

        try (InputStream content = openStream()) {

            return content.readAllBytes();
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read the uploaded file " + filename, exception);
        }
    }
}
