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
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link StagedUpload}: a source streamed to a private file in chunks, bounded, and always removed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StagedUploadTest {

    /** The staged source's name. */
    private static final String SOURCE_NAME = "a.flac";

    /** How many chunks make the large source: 256 MiB. */
    private static final int LARGE_CHUNKS = 4096;

    /** The most the staging thread may allocate while staging it. */
    private static final long ALLOCATION_BOUND = 2L * 1024 * 1024;

    /** The chunk size the test streams in. */
    private static final int CHUNK = 64 * 1024;

    /** How many chunks make the streamed source. */
    private static final int CHUNKS = 512;

    /** The streamed source's declared type. */
    private static final String TYPE = "audio/flac";

    private static ByteBuffer nextChunk() {

        return ByteBuffer.wrap(new byte[CHUNK]);
    }

    @Test
    void shouldStreamChunksToFileAndHandThemBackThroughLazyUpload() throws IOException {

        // Arrange / Act
        try (StagedUpload staged = StagedUpload.begin(SOURCE_NAME, TYPE, (long) CHUNK * CHUNKS)) {

            for (int index = 0; index < CHUNKS; index++) {

                staged.write(nextChunk());
            }
            final UploadedFile upload = staged.finish();
            final long read;

            try (InputStream content = upload.openStream()) {

                read = content.transferTo(OutputStream.nullOutputStream());
            }

            // Assert
            assertThat(upload).returns(SOURCE_NAME, UploadedFile::filename).returns(TYPE, UploadedFile::contentType);
            assertThat(upload.size()).isEqualTo((long) CHUNK * CHUNKS).isEqualTo(read);
        }
    }

    @Test
    void shouldCreateTheFilePrivateToTheOwnerAndRemoveItOnClose() throws IOException {

        // Arrange
        Assumptions.assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"),
            "the file system has no POSIX permissions to assert");
        final Path file;
        final Set<PosixFilePermission> permissions;

        // Act
        try (StagedUpload staged = StagedUpload.begin(SOURCE_NAME, TYPE, CHUNK)) {

            staged.write(ByteBuffer.wrap("x".getBytes(StandardCharsets.UTF_8)));
            file = staged.path();
            permissions = Files.getPosixFilePermissions(file);
        }

        // Assert
        assertThat(permissions).containsExactlyInAnyOrder(PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
        assertThat(file).doesNotExist();
    }

    @Test
    void shouldRefuseMoreBytesThanTheStoredSizeAndStillRemoveTheFile() {

        // Arrange
        final Path file;

        // Act / Assert
        try (StagedUpload staged = StagedUpload.begin(SOURCE_NAME, TYPE, CHUNK)) {

            file = staged.path();
            staged.write(nextChunk());

            assertThatThrownBy(() -> staged.write(ByteBuffer.wrap(new byte[1])))
                .isInstanceOf(IllegalStateException.class);
        }
        assertThat(file).doesNotExist();
    }

    @Test
    void shouldRefuseAnUploadFinishedShortOfTheStoredSize() throws IOException {

        // Arrange
        try (StagedUpload staged = StagedUpload.begin(SOURCE_NAME, TYPE, CHUNK)) {

            staged.write(ByteBuffer.wrap(new byte[1]));

            // Act / Assert
            assertThatThrownBy(staged::finish).isInstanceOf(IllegalStateException.class);
        }
    }

    // The proof the staging holds nothing whole: a 256 MiB source goes through one reused buffer while the
    // staging thread's allocation, measured by the JVM, stays under a few buffers.
    @Test
    void shouldStageLargeSourceWithoutAllocatingItsSize() {

        // Arrange
        final com.sun.management.ThreadMXBean threads
            = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        final long thread = Thread.currentThread().threadId();
        final ByteBuffer reused = ByteBuffer.allocate(CHUNK);
        final long size = (long) CHUNK * LARGE_CHUNKS;

        try (StagedUpload staged = StagedUpload.begin(SOURCE_NAME, TYPE, size)) {

            final long before = threads.getThreadAllocatedBytes(thread);

            // Act
            for (int index = 0; index < LARGE_CHUNKS; index++) {

                reused.clear();
                staged.write(reused);
            }
            final UploadedFile upload = staged.finish();
            final long allocated = threads.getThreadAllocatedBytes(thread) - before;

            // Assert
            assertThat(upload.size()).isEqualTo(size);
            assertThat(allocated).as("bytes allocated while staging").isLessThan(ALLOCATION_BOUND);
        }
    }
}
