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

package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;

/**
 * Builds a {@code multipart/form-data} body and reconstructs a downloaded file
 * for the {@link JdkHttpClientTransport}, using only the JDK.
 *
 * <p>
 * The JDK {@link HttpRequest} has no multipart helper, so the single {@code file}
 * part is framed by hand: a boundary-delimited preamble, the streamed file
 * content, and a closing boundary — concatenated as a {@link SequenceInputStream}
 * so the content is never buffered whole in memory. The content type header
 * carries the generated boundary.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdkHttpClientTransport
 * @since  0.9.0
 */
final class JdkHttpFiles {

    /** The multipart part name the generated file endpoints bind. */
    private static final String FILE_PART = "file";

    /** The CRLF line separator multipart framing requires. */
    private static final String CRLF = "\r\n";

    /** The fixed boundary token — unique enough for a single generated part. */
    private static final String BOUNDARY = "UltimaNexusClientBoundary8f3a2c1d";

    /** The {@code Content-Disposition} filename-parameter prefix. */
    private static final String FILENAME_PREFIX = "filename=\"";

    /** The default content type for a download whose response omits one. */
    private static final String OCTET_STREAM = "application/octet-stream";

    /** The status of an answer that has no content. */
    private static final int NO_CONTENT = 204;

    private JdkHttpFiles() {

        // Not instantiable
    }

    /**
     * Returns the {@code Content-Type} header value for the multipart body.
     *
     * @return the multipart content type carrying the boundary.
     */
    static String multipartContentType() {

        return "multipart/form-data; boundary=" + BOUNDARY;
    }

    /**
     * Builds the streamed multipart body for a file upload.
     *
     * @param  file the file to upload.
     * @return      a streaming body publisher over the framed multipart content.
     */
    static HttpRequest.BodyPublisher multipartBody(final ClientFile file) {

        final String preamble = "--"
            + BOUNDARY
            + CRLF
            + "Content-Disposition: form-data; name=\""
            + FILE_PART
            + "\"; "
            + FILENAME_PREFIX
            + file.filename()
            + "\""
            + CRLF
            + "Content-Type: "
            + file.contentType()
            + CRLF
            + CRLF;
        final String epilogue = CRLF + "--" + BOUNDARY + "--" + CRLF;
        final SequenceInputStream body = new SequenceInputStream(
            new SequenceInputStream(new ByteArrayInputStream(preamble.getBytes(StandardCharsets.UTF_8)),
                file.content()),
            new ByteArrayInputStream(epilogue.getBytes(StandardCharsets.UTF_8)));
        return HttpRequest.BodyPublishers.ofInputStream(() -> body);
    }

    /**
     * Reconstructs a {@link ClientFile} from a streamed binary download,
     * reading the filename off the {@code Content-Disposition} header and the
     * content type off {@code Content-Type}.
     *
     * @param  response the streamed binary response.
     * @return          the downloaded file, whose stream the caller closes.
     */
    static ClientFile fileOf(final HttpResponse<InputStream> response) {

        // 204 No Content is the answer of a record that holds no file: an empty file of size 0, never an unknown size.
        if (response.statusCode() == NO_CONTENT) {

            return new ClientFile(filenameOf(response), contentTypeOf(response), response.body(), 0L);
        }
        return new ClientFile(filenameOf(response), contentTypeOf(response), response.body(), lengthOf(response));
    }

    private static String filenameOf(final HttpResponse<?> response) {

        final @Nullable String disposition = firstHeader(response, "content-disposition");

        if (disposition == null) {

            return "";
        }
        return filenameFrom(disposition);
    }

    private static String filenameFrom(final String disposition) {

        final int start = disposition.indexOf(FILENAME_PREFIX);

        if (start < 0) {

            return "";
        }
        final int from = start + FILENAME_PREFIX.length();
        final int end = disposition.indexOf('"', from);

        if (end < 0) {

            return "";
        }
        return disposition.substring(from, end);
    }

    private static String contentTypeOf(final HttpResponse<?> response) {

        final @Nullable String contentType = firstHeader(response, "content-type");

        if (contentType == null) {

            return OCTET_STREAM;
        }
        return contentType;
    }

    private static long lengthOf(final HttpResponse<?> response) {

        final @Nullable String length = firstHeader(response, "content-length");

        if (length == null) {

            return ClientFile.UNKNOWN_SIZE;
        }

        try {

            return Long.parseLong(length);
        } catch (final NumberFormatException malformed) {

            return ClientFile.UNKNOWN_SIZE;
        }
    }

    private static @Nullable String firstHeader(final HttpResponse<?> response, final String name) {

        final Map<String, List<String>> headers = response.headers().map();
        final List<String> values = headers.get(name);

        if (values == null || values.isEmpty()) {

            return null;
        }
        return values.getFirst();
    }
}
