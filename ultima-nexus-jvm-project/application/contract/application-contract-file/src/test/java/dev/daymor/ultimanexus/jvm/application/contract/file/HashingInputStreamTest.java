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
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HashingInputStream}, the stream hashing an upload while it is stored.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HashingInputStreamTest {

    /** The SHA-256 of {@code abc}, from FIPS 180-2. */
    private static final String ABC_SHA_256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    /** The SHA-256 of nothing. */
    private static final String EMPTY_SHA_256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    /** The probe content. */
    private static final String ABC = "abc";

    /** The probe content's length. */
    private static final long ABC_LENGTH = 3L;

    @Test
    void shouldHashTheBytesReadThroughBlockReads() throws IOException {

        try (HashingInputStream stream = hashing(ABC)) {

            stream.transferTo(OutputStream.nullOutputStream());

            assertThat(stream.checksum()).isEqualTo(ABC_SHA_256);
        }
    }

    @Test
    void shouldHashTheBytesReadOneByOne() throws IOException {

        try (HashingInputStream stream = hashing(ABC)) {

            final int[] values = {
                stream.read(), stream.read(), stream.read(), stream.read()
            };

            assertThat(values).containsExactly('a', 'b', 'c', -1);
            assertThat(stream.checksum()).isEqualTo(ABC_SHA_256);
        }
    }

    @Test
    void shouldHashAnEmptyStream() throws IOException {

        try (HashingInputStream stream = hashing("")) {

            stream.readAllBytes();

            assertThat(stream.checksum()).isEqualTo(EMPTY_SHA_256);
        }
    }

    @Test
    void shouldCountTheBytesThatPassedThrough() throws IOException {

        try (HashingInputStream stream = hashing(ABC)) {

            stream.readAllBytes();

            assertThat(stream.bytesRead()).isEqualTo(ABC_LENGTH);
        }
    }

    @Test
    void shouldHashBytesSkippedOver() throws IOException {

        try (HashingInputStream stream = hashing(ABC)) {

            final long skipped = stream.skip(2);
            stream.readAllBytes();

            assertThat(List.of(skipped, stream.bytesRead())).containsExactly(2L, ABC_LENGTH);
            assertThat(stream.checksum()).as("a skipped byte is still part of the content").isEqualTo(ABC_SHA_256);
        }
    }

    @Test
    void shouldNotSupportMarkBecauseHashCannotRewind() throws IOException {

        try (HashingInputStream stream = hashing(ABC)) {

            assertThat(stream.markSupported()).isFalse();
        }
    }

    private static HashingInputStream hashing(final String content) {

        return new HashingInputStream(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }
}
