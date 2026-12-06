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
 * Tests {@link AfterCommitFileRemoval}: objects go after a commit, never on a rollback, and at once without a
 * transaction.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AfterCommitFileRemovalTest {

    /** The bucket of the fixture objects. */
    private static final String BUCKET = "bucket";

    /** The first fixture object. */
    private static final FileRef FIRST = new FileRef(BUCKET, "first");

    /** The second fixture object. */
    private static final FileRef SECOND = new FileRef(BUCKET, "second");

    @AfterEach
    void endTransaction() {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldKeepTheObjectsUntilTheTransactionCommits() {

        final RecordingStorage storage = new RecordingStorage();
        TransactionSynchronizationManager.initSynchronization();

        AfterCommitFileRemoval.schedule(storage, List.of(FIRST, SECOND));

        assertThat(storage.deleted).isEmpty();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        assertThat(storage.deleted).containsExactly(FIRST, SECOND);
    }

    @Test
    void shouldKeepTheObjectsWhenTheTransactionRollsBack() {

        final RecordingStorage storage = new RecordingStorage();
        TransactionSynchronizationManager.initSynchronization();

        AfterCommitFileRemoval.schedule(storage, List.of(FIRST));
        TransactionSynchronizationManager.getSynchronizations()
            .forEach(synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        assertThat(storage.deleted).isEmpty();
    }

    @Test
    void shouldDeleteImmediatelyWithoutTransaction() {

        final RecordingStorage storage = new RecordingStorage();

        AfterCommitFileRemoval.schedule(storage, List.of(FIRST));

        assertThat(storage.deleted).containsExactly(FIRST);
    }

    @Test
    void shouldTryEveryObjectBeforeReportingFailure() {

        final RecordingStorage storage = new RecordingStorage();
        storage.failing = FIRST;

        assertThatThrownBy(() -> AfterCommitFileRemoval.schedule(storage, List.of(FIRST, SECOND)))
            .isInstanceOf(FileStorageException.class);
        assertThat(storage.deleted).containsExactly(SECOND);
    }

    @Test
    void shouldLogInsteadOfThrowingWhenTheQuietRemovalFails() {

        final RecordingStorage storage = new RecordingStorage();
        storage.failing = FIRST;

        AfterCommitFileRemoval.scheduleLogged(storage, List.of(FIRST, SECOND));

        assertThat(storage.deleted).containsExactly(SECOND);
    }

    @Test
    void shouldKeepTheObjectsOfTheQuietRemovalUntilTheTransactionCommits() {

        final RecordingStorage storage = new RecordingStorage();
        TransactionSynchronizationManager.initSynchronization();

        AfterCommitFileRemoval.scheduleLogged(storage, List.of(FIRST));

        assertThat(storage.deleted).isEmpty();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        assertThat(storage.deleted).containsExactly(FIRST);
    }

    @Test
    void shouldDoNothingForNoObjects() {

        final RecordingStorage storage = new RecordingStorage();

        AfterCommitFileRemoval.schedule(storage, List.of());

        assertThat(TransactionSynchronizationManager.isSynchronizationActive()).isFalse();
        assertThat(storage.deleted).isEmpty();
    }

    /** A port recording the objects it was asked to delete. */
    private static final class RecordingStorage implements FileStoragePort {

        /** The deleted objects, in order. */
        private final List<FileRef> deleted = new ArrayList<>();

        /** An object whose deletion fails. */
        private FileRef failing;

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

            if (ref.equals(failing)) {

                throw new FileStorageException("unreachable");
            }
            deleted.add(ref);
        }
    }
}
