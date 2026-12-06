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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FileWrites} and {@link AttachmentWriteLog}, the records of what one attachment
 * operation wrote.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileWritesTest {

    /** The bucket the probes write into. */
    private static final String BUCKET = "track_artwork";

    /** The probe file's name. */
    private static final String FILENAME = "cover.png";

    /** The row the source file is recorded as. */
    private static final String SOURCE_ROW = "source-row";

    /** The row a derived file is recorded as. */
    private static final String DERIVED_ROW = "derived-row";

    /** The probe file. */
    private static final UploadedFile COVER
        = UploadedFile.ofBytes(FILENAME, "image/png", "pixels".getBytes(StandardCharsets.UTF_8));

    @Test
    void shouldStoreTheFileUnderKeysEndingInItsName() {

        final RecordingStorage storage = new RecordingStorage();

        final String key = new FileWrites().store(storage, BUCKET, COVER);

        assertThat(storage.stored).containsExactly(new FileRef(BUCKET, key))
            .allMatch(ref -> ref.key().endsWith(FILENAME));
    }

    @Test
    void shouldRemoveRowsNewestFirstAndThenObjectsWhenUndone() {

        final RecordingStorage storage = new RecordingStorage();
        final List<String> removed = new ArrayList<>();
        final FileWrites writes = new FileWrites();
        final String key = writes.store(storage, BUCKET, COVER);
        writes.record(() -> SOURCE_ROW, removed::add);
        writes.record(() -> DERIVED_ROW, removed::add);

        writes.undoSteps().forEach(Runnable::run);
        removed.addAll(storage.deleted.stream().map(FileRef::key).toList());

        assertThat(removed).containsExactly(DERIVED_ROW, SOURCE_ROW, key);
    }

    @Test
    void shouldHaveNothingToUndoWhenNothingWasWritten() {

        assertThat(new FileWrites().undoSteps()).isEmpty();
    }

    @Test
    void shouldKeepTheIdentifiersOfEveryRowTheOperationInserted() {

        final AttachmentWriteLog log = new AttachmentWriteLog();
        final UUID first = UUID.randomUUID();
        final UUID second = UUID.randomUUID();
        log.row(first, SOURCE_ROW);
        log.row(second, DERIVED_ROW);

        assertThat(List.of(log.kept(), log.rowsNewestFirst())).containsExactly(Set.of(first, second),
            List.of(DERIVED_ROW, SOURCE_ROW));
    }

    @Test
    void shouldRecordAnObjectBeforeItIsWritten() {

        final AttachmentWriteLog log = new AttachmentWriteLog();

        final FileRef object = log.object(BUCKET, "k-cover.png");

        assertThat(log.objects()).containsExactly(object);
    }

    /**
     * A storage port recording what it was asked to store and delete.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class RecordingStorage implements FileStoragePort {

        /** The objects stored, in order. */
        private final List<FileRef> stored = new ArrayList<>();

        /** The objects deleted, in order. */
        private final List<FileRef> deleted = new ArrayList<>();

        @Override
        public FileRef store(final FileStorageRequest request) {

            final FileRef ref = new FileRef(request.bucket(), request.key());
            stored.add(ref);

            return ref;
        }

        @Override
        public FileContent retrieve(final FileRef ref) {

            return new FileContent(new ByteArrayInputStream(new byte[0]), "application/octet-stream", 0L);
        }

        @Override
        public FileContent retrieve(final FileRef ref, final ByteRange range) {

            return retrieve(ref);
        }

        @Override
        public void delete(final FileRef ref) {

            deleted.add(ref);
        }
    }
}
