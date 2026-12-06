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

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral streamed download of a stored object.
 *
 * <p>
 * The carrier the active {@link FileStoragePort} returns from
 * {@link FileStoragePort#retrieve}. It exposes the object as an
 * {@link InputStream}, so the generated download endpoint can pipe it straight
 * to the HTTP response without buffering the whole object in the heap. The
 * caller owns the stream and must close it once the transfer completes. The
 * {@code contentType} is echoed back for the response header, and {@code size}
 * carries the content length when the backend knows it ({@code null}
 * otherwise, so the endpoint omits {@code Content-Length}).
 * </p>
 *
 * {@snippet :
 *
 * try (FileContent content = fileStoragePort.retrieve(ref)) {
 *
 *     content.content().transferTo(responseOutputStream);
 * }
 * }
 *
 * @param  content     the object content stream; the caller closes it.
 * @param  contentType the MIME type the object was stored with.
 * @param  size        the content length in bytes, or {@code null} when
 *                     unknown.
 * @author             Malcolm Rozé
 * @see                FileStoragePort
 * @since              0.9.0
 */
public record FileContent(InputStream content, String contentType, @Nullable Long size) implements AutoCloseable {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param content     the object content stream.
     * @param contentType the MIME type.
     * @param size        the content length, or {@code null}.
     */
    public FileContent {

        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(contentType, "contentType");
    }

    /**
     * Closes the underlying content stream.
     *
     * @throws FileStorageException when the stream cannot be closed.
     */
    @Override
    public void close() {

        try {

            content.close();
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to close file content stream", exception);
        }
    }
}
