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

package dev.daymor.ultimanexus.jvm.infrastructure.client.rest;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;

/**
 * Adapts a {@link ClientFile} to and from Spring's multipart and binary
 * request/response types for the {@link RestClientTransport}.
 *
 * <p>
 * Kept out of the transport so the transport's coupling and method count stay
 * within the general limits: file transfer touches several Spring HTTP types
 * ({@link MultipartBodyBuilder}, {@link InputStreamResource},
 * {@link ContentDisposition}) that the JSON path does not.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RestClientTransport
 * @since  0.9.0
 */
final class RestClientFiles {

    /** The multipart part name the generated file endpoints bind. */
    private static final String FILE_PART = "file";

    private RestClientFiles() {

        // Not instantiable
    }

    /**
     * Builds the {@code multipart/form-data} body for a file upload — a single
     * {@code file} part streaming the file's content with its known length.
     *
     * @param  file the file to upload.
     * @return      the multipart body.
     */
    static MultiValueMap<String, ?> multipartBody(final ClientFile file) {

        final MultipartBodyBuilder parts = new MultipartBodyBuilder();
        parts.part(FILE_PART, new NamedInputStreamResource(file))
            .contentType(MediaType.parseMediaType(file.contentType()));
        return parts.build();
    }

    /**
     * Builds a {@link ClientFile} from a binary download response, reading the
     * filename and content type off the response headers.
     *
     * @param  entity the binary response entity.
     * @return        the downloaded file, whose stream the caller closes.
     */
    static ClientFile fileOf(final ResponseEntity<byte[]> entity) {

        final byte[] content = bytesOf(entity);
        return new ClientFile(filenameOf(entity), contentTypeOf(entity), new ByteArrayInputStream(content),
            content.length);
    }

    private static byte[] bytesOf(final ResponseEntity<byte[]> entity) {

        final byte @Nullable [] body = entity.getBody();

        if (body == null) {

            return new byte[0];
        }
        return body;
    }

    private static String filenameOf(final ResponseEntity<byte[]> entity) {

        final ContentDisposition disposition = entity.getHeaders().getContentDisposition();
        final @Nullable String filename = disposition.getFilename();

        if (filename == null) {

            return "";
        }
        return filename;
    }

    private static String contentTypeOf(final ResponseEntity<byte[]> entity) {

        final @Nullable MediaType mediaType = entity.getHeaders().getContentType();

        if (mediaType == null) {

            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        return mediaType.toString();
    }

    /**
     * An {@link InputStreamResource} that reports the file's name and known
     * length, so the multipart writer streams the part without buffering it to
     * compute a {@code Content-Length}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @SuppressFBWarnings(
        value = "EQ_DOESNT_OVERRIDE_EQUALS",
        justification = "A one-shot multipart resource is never compared for equality; the added filename / length "
            + "fields do not participate in identity")
    private static final class NamedInputStreamResource extends InputStreamResource {

        /** The file whose name and length this resource reports. */
        private final ClientFile file;

        NamedInputStreamResource(final ClientFile file) {

            super(file.content());
            this.file = file;
        }

        @Override
        public String getFilename() {

            return file.filename();
        }

        @Override
        public long contentLength() throws IOException {

            if (file.size() >= 0) {

                return file.size();
            }
            return super.contentLength();
        }
    }
}
