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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the vendor-neutral file-storage contracts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileStorageContractTest {

    /** Sample bucket name. */
    private static final String BUCKET = "invoices";

    /** Sample object key. */
    private static final String KEY = "2026/inv-1.pdf";

    /** Sample content type. */
    private static final String CONTENT_TYPE = "application/pdf";

    /** Sample content length. */
    private static final long SIZE = 42L;

    /** Sample failure message. */
    private static final String FAILURE_MESSAGE = "object missing";

    @Test
    void shouldCarryCoordinatesWhenRefCreated() {

        final FileRef ref = new FileRef(BUCKET, KEY);

        assertThat(ref.bucket()).isEqualTo(BUCKET);
        assertThat(ref.key()).isEqualTo(KEY);
    }

    @Test
    void shouldRejectNullBucketWhenRefCreated() {

        assertThatThrownBy(() -> new FileRef(null, KEY)).isInstanceOf(NullPointerException.class).hasMessage("bucket");
    }

    @Test
    void shouldDefaultSizeToNullWhenRequestCreatedWithoutLength() {

        final FileStorageRequest request = FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, emptyStream());

        assertThat(request.size()).isNull();
        assertThat(request.bucket()).isEqualTo(BUCKET);
        assertThat(request.key()).isEqualTo(KEY);
        assertThat(request.contentType()).isEqualTo(CONTENT_TYPE);
    }

    @Test
    void shouldRejectNullContentWhenRequestCreated() {

        assertThatThrownBy(() -> FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("content");
    }

    @Test
    void shouldExposeStreamAndMetadataWhenContentCreated() {

        try (FileContent content = new FileContent(emptyStream(), CONTENT_TYPE, SIZE)) {

            assertThat(content.contentType()).isEqualTo(CONTENT_TYPE);
            assertThat(content.size()).isEqualTo(SIZE);
            assertThat(content.content()).isNotNull();
        }
    }

    @Test
    void shouldCloseUnderlyingStreamWhenContentClosed() {

        final AtomicBoolean closed = new AtomicBoolean();

        new FileContent(trackingStream(closed), CONTENT_TYPE, null).close();

        assertThat(closed).isTrue();
    }

    @Test
    void shouldForwardToFunctionalPortWhenStored() {

        final FileRef expected = new FileRef(BUCKET, KEY);
        final FileStoragePort port = new StubPort(expected);

        final FileRef ref = port.store(FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, emptyStream()));

        assertThat(ref).isSameAs(expected);
    }

    @Test
    void shouldTranslateFailureToNeutralExceptionWhenOperationFails() {

        final FileStorageException exception = new FileStorageException(FAILURE_MESSAGE);

        assertThat(exception).hasMessage(FAILURE_MESSAGE);
    }

    private static InputStream emptyStream() {

        return new ByteArrayInputStream(new byte[0]);
    }

    private static InputStream trackingStream(final AtomicBoolean closed) {

        return new InputStream() {

            @Override
            public int read() {

                return -1;
            }

            @Override
            public void close() {

                closed.set(true);
            }
        };
    }

    private record StubPort(FileRef ref) implements FileStoragePort {

        /** The body every stubbed retrieval answers with. */
        private static final String BODY = "body";

        @Override
        public FileRef store(final FileStorageRequest request) {

            return ref;
        }

        @Override
        public FileContent retrieve(final FileRef fileRef) {

            return new FileContent(new ByteArrayInputStream(BODY.getBytes(StandardCharsets.UTF_8)), CONTENT_TYPE, null);
        }

        @Override
        public FileContent retrieve(final FileRef fileRef, final ByteRange range) {

            final byte[] body = BODY.getBytes(StandardCharsets.UTF_8);
            final int first = (int) range.firstByteOrStart();

            return new FileContent(new ByteArrayInputStream(body, first, (int) range.length()), CONTENT_TYPE,
                range.length());
        }

        @Override
        public void delete(final FileRef fileRef) {

            // no-op stub
        }
    }
}
