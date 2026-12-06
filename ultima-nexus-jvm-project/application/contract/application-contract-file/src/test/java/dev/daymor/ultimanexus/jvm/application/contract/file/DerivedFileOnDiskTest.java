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
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for a {@link DerivedFile} that lives on disk and carries metadata: its content is never read into
 * memory to be stored, it is released exactly once, and its metadata is bounded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DerivedFileOnDiskTest {

    /** The duration the tests report. */
    private static final String SECONDS_TEXT = "12.5";

    /** The rendition's name. */
    private static final String NAME = "stream.m4a";

    /** The rendition's media type. */
    private static final String TYPE = "audio/mp4";

    /** The content written to disk. */
    private static final byte[] CONTENT = "rendition".getBytes(StandardCharsets.UTF_8);

    /** The key of the metadata the tests carry. */
    private static final String DURATION = "durationSeconds";

    /** The directory the files live in. */
    @TempDir
    private Path directory;

    private Path written() throws IOException {

        return Files.write(directory.resolve("out.m4a"), CONTENT);
    }

    @Test
    void shouldStoreFromDiskWithoutReadingTheContentIntoMemory() throws IOException {

        // Arrange
        final DerivedFile file = DerivedFile.ofFile(NAME, TYPE, written(), Map.of(), () -> {

            // Nothing to release
        });

        // Act
        final UploadedFile upload = file.asUpload();
        final byte[] streamed;

        try (InputStream content = upload.openStream()) {

            streamed = content.readAllBytes();
        }

        // Assert
        assertThat(file.size()).isEqualTo(CONTENT.length);
        assertThat(upload).returns(NAME, UploadedFile::filename).returns((long) CONTENT.length, UploadedFile::size);
        assertThat(streamed).isEqualTo(CONTENT);
    }

    @Test
    void shouldRunItsReleaseExactlyOnceHoweverOftenItIsReleased() throws IOException {

        // Arrange
        final AtomicInteger releases = new AtomicInteger();
        final DerivedFile file = DerivedFile.ofFile(NAME, TYPE, written(), Map.of(), releases::incrementAndGet);

        // Act
        file.release();
        file.release();
        DerivedFiles.releaseAll(List.of(file));

        // Assert
        assertThat(releases).hasValue(1);
    }

    @Test
    void shouldReleaseEveryFileEvenWhenOneReleaseFails() throws IOException {

        // Arrange
        final AtomicInteger releases = new AtomicInteger();
        final DerivedFile failing = DerivedFile.ofFile(NAME, TYPE, written(), Map.of(), () -> {

            throw new IOException("cannot delete");
        });
        final DerivedFile other = DerivedFile.ofFile("b.m4a", TYPE, written(), Map.of(), releases::incrementAndGet);

        // Act / Assert
        assertThatThrownBy(() -> DerivedFiles.releaseAll(List.of(failing, other)))
            .isInstanceOf(UncheckedIOException.class);
        assertThat(releases).as("the other file is released although the first failed").hasValue(1);
    }

    @Test
    void shouldCarryMetadataAndKeepItWhenCopiedAsUpload() throws IOException {

        // Arrange
        final DerivedFile file = DerivedFile.ofFile(NAME, TYPE, written(), Map.of(DURATION, SECONDS_TEXT), () -> {

            // Nothing to release
        });

        // Act / Assert
        assertThat(file.metadata()).containsExactly(Map.entry(DURATION, SECONDS_TEXT));
        assertThat(new DerivedFile(NAME, TYPE, CONTENT).metadata()).isEmpty();
    }

    @Test
    void shouldRefuseMetadataBeyondItsBounds() {

        // Arrange
        final Map<String, String> tooMany = new HashMap<>();
        IntStream.rangeClosed(1, DerivedFile.MAX_METADATA_ENTRIES + 1).forEach(index -> tooMany.put("k" + index, "v"));

        // Act / Assert
        assertThatThrownBy(() -> new DerivedFile(NAME, TYPE, CONTENT, tooMany))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedFile(NAME, TYPE, CONTENT,
            Map.of(DURATION, "v".repeat(DerivedFile.MAX_METADATA_VALUE_LENGTH + 1))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedFile(NAME, TYPE, CONTENT, Map.of("bad key", "v")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedFile(NAME, TYPE, CONTENT, Map.of(DURATION, "line\nbreak")))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldStillReadItsContentWhenAskedToByCallersOfTheOldApi() throws IOException {

        // Arrange
        final DerivedFile file = DerivedFile.ofFile(NAME, TYPE, written(), Map.of(), () -> {

            // Nothing to release
        });

        // Act / Assert
        assertThat(file.content()).isEqualTo(CONTENT);
    }
}
