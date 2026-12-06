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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests {@link CascadingFileDelete}: the files of a row go with it, after the commit, and only when the row did.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CascadingFileDeleteTest {

    /** The object of the fixture attachment. */
    private static final FileRef OBJECT = new FileRef("bucket", "key");

    /** The step the row delete records. */
    private static final String DELETE = "delete";

    /** The prefix of the step a detacher records. */
    private static final String DETACH = "detach:";

    /** The row id the fixtures delete. */
    private static final String ID = "row-1";

    @AfterEach
    void endTransaction() {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldDetachTheFilesAfterTheRowIsDeletedAndDeleteTheObjectsAfterCommit() {

        final List<String> steps = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage();
        final Function<String, List<FileRef>> detacher = id -> {

            steps.add(DETACH + id);
            return List.of(OBJECT);
        };
        TransactionSynchronizationManager.initSynchronization();

        CascadingFileDelete.run(storage, ID, List.of(detacher), () -> steps.add(DELETE));

        assertThat(steps).containsExactly(DELETE, DETACH + ID);
        assertThat(storage.deleted).isEmpty();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        assertThat(storage.deleted).containsExactly(OBJECT);
    }

    @Test
    void shouldLeaveTheFilesAloneWhenTheDeleteFails() {

        final RecordingStorage storage = new RecordingStorage();
        final List<String> detached = new ArrayList<>();
        final Function<String, List<FileRef>> detacher = id -> {

            detached.add(id);
            return List.of(OBJECT);
        };

        assertThatThrownBy(() -> CascadingFileDelete.run(storage, ID, List.of(detacher), () -> {

            throw new IllegalStateException("not found");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(detached).isEmpty();
        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void shouldNotFailTheDeleteWhenAnObjectCannotBeDeleted() {

        final RecordingStorage storage = new RecordingStorage();
        storage.failing = true;

        CascadingFileDelete.run(storage, ID, List.of(id -> List.of(OBJECT)), () -> {

            // the row is deleted
        });

        assertThat(storage.deleted).isEmpty();
    }

    /** A port recording the objects it was asked to delete. */
    private static final class RecordingStorage implements FileStoragePort {

        /** The deleted objects, in order. */
        private final List<FileRef> deleted = new ArrayList<>();

        /** Whether every deletion fails. */
        private boolean failing;

        @Override
        public FileRef store(final FileStorageRequest request) {

            throw new UnsupportedOperationException();
        }

        @Override
        public FileContent retrieve(final FileRef ref) {

            throw new UnsupportedOperationException();
        }

        @Override
        public FileContent retrieve(final FileRef ref, final ByteRange range) {

            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(final FileRef ref) {

            if (failing) {

                throw new FileStorageException("unreachable");
            }
            deleted.add(ref);
        }
    }
}
