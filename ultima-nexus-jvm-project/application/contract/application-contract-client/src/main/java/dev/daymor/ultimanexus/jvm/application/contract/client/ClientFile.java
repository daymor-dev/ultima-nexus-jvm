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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * A vendor-neutral streamed file a generated typed client uploads or receives.
 *
 * <p>
 * Files cross the {@link ClientTransport} boundary as a stream, never buffered
 * whole in memory, so a large attachment never inflates the heap. On the way
 * out, a client method wraps the source stream in a {@code ClientFile} and hands
 * it to the transport as the request body; the transport sends it as a
 * {@code multipart/form-data} {@code file} part. On the way back, the transport
 * hands the response's byte stream back as a {@code ClientFile} the caller reads
 * and then closes.
 * </p>
 *
 * <p>
 * The {@code size} is the known content length in bytes, or {@code -1} when the
 * length is unknown (a download whose response carried no {@code Content-Length}).
 * A caller-supplied upload always knows its length, which lets a multipart
 * transport stream the part without buffering it to compute the length.
 * </p>
 *
 * <p>
 * {@code ClientFile} is {@link AutoCloseable}: a downloaded file owns the
 * response's underlying stream, so the caller closes it (ideally with
 * try-with-resources) once the bytes are consumed.
 * </p>
 *
 * {@snippet :
 *
 * // upload
 * try (InputStream source = Files.newInputStream(path)) {
 *
 *     UUID fileId = client.uploadFile(dossierId, ClientFile.of("report.pdf", "application/pdf", source, length));
 * }
 *
 * // download
 * try (ClientFile file = client.downloadFile(dossierId, fileId)) {
 *
 *     file.content().transferTo(outputStream);
 * }
 * }
 *
 * @param  filename    the file name, never {@code null}.
 * @param  contentType the MIME content type, never {@code null}.
 * @param  content     the file's byte stream, never {@code null}.
 * @param  size        the content length in bytes, or {@code -1} when unknown.
 * @author             Malcolm Rozé
 * @see                ClientTransport
 * @since              0.9.0
 */
public record ClientFile(String filename, String contentType, InputStream content, long size) implements AutoCloseable {

    /** The {@code size} value meaning the content length is unknown. */
    public static final long UNKNOWN_SIZE = -1L;

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param filename    the file name.
     * @param contentType the MIME content type.
     * @param content     the file's byte stream.
     * @param size        the content length, or {@code -1} when unknown.
     */
    public ClientFile {

        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(contentType, "contentType");
        Objects.requireNonNull(content, "content");
    }

    /**
     * Creates a file with a known content length.
     *
     * @param  filename    the file name.
     * @param  contentType the MIME content type.
     * @param  content     the file's byte stream.
     * @param  size        the content length in bytes.
     * @return             the file.
     */
    public static
        ClientFile of(final String filename, final String contentType, final InputStream content, final long size) {

        return new ClientFile(filename, contentType, content, size);
    }

    /**
     * Creates a file whose content length is unknown, for a source stream whose
     * length a caller does not have on hand.
     *
     * @param  filename    the file name.
     * @param  contentType the MIME content type.
     * @param  content     the file's byte stream.
     * @return             the file.
     */
    public static ClientFile of(final String filename, final String contentType, final InputStream content) {

        return new ClientFile(filename, contentType, content, UNKNOWN_SIZE);
    }

    /**
     * Closes the underlying content stream.
     *
     * @throws IOException when the stream cannot be closed.
     */
    @Override
    public void close() throws IOException {

        content.close();
    }
}
