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

import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;

/**
 * Deletes stored objects once the transaction that removed their rows has committed.
 *
 * <p>
 * A row removal rolls back with its transaction; an object deletion does not. Deleting the objects of an
 * owner's files while the transaction is still open would lose them for good when it rolls back and leave
 * rows pointing at nothing. The deletion is therefore registered to run after the commit, so a rolled-back
 * erasure keeps its rows and its objects, and a committed one removes both. Outside a transaction there is
 * nothing to wait for and the objects are deleted at once.
 * </p>
 *
 * <p>
 * Every object is tried even when one fails to delete; the first failure is thrown once all were tried, with the
 * others attached to it as suppressed, so a store that is briefly unreachable cannot hide which objects
 * remain. By then the rows are already gone, so the failure names objects to clean up, never data to
 * recover.
 * </p>
 *
 * {@snippet :
 *
 * List<FileRef> abandoned = trackFiles.detachAll(trackId);
 * AfterCommitFileRemoval.schedule(fileStoragePort, abandoned);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public final class AfterCommitFileRemoval {

    /** Where an object left behind is reported. */
    private static final Logger LOGGER = LoggerFactory.getLogger(AfterCommitFileRemoval.class);

    private AfterCommitFileRemoval() {

        // Not instantiable
    }

    /**
     * Deletes the objects after the current transaction commits, or at once when none is active.
     *
     * @param storage where the objects live.
     * @param objects the objects to delete; nothing is done when empty.
     */
    public static void schedule(final FileStoragePort storage, final List<FileRef> objects) {

        register(storage, objects, AfterCommitFileRemoval::deleteAll);
    }

    /**
     * Deletes the objects after the current transaction commits, or at once when none is active, and only logs
     * an object that cannot be deleted.
     *
     * <p>
     * For a removal that is a side effect of a row the caller already deleted: its failure must not look like a
     * failed delete to the caller, whose row is gone for good. An object left behind is logged at error level
     * with its bucket and key, so it can be cleaned up.
     * </p>
     *
     * @param storage where the objects live.
     * @param objects the objects to delete; nothing is done when empty.
     */
    public static void scheduleLogged(final FileStoragePort storage, final List<FileRef> objects) {

        register(storage, objects, AfterCommitFileRemoval::deleteAllLogged);
    }

    private static void register(final FileStoragePort storage, final List<FileRef> objects, final Removal removal) {

        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(objects, "objects");

        if (objects.isEmpty()) {

            return;
        }
        final List<FileRef> doomed = List.copyOf(objects);

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {

            removal.remove(storage, doomed);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            @Override
            public void afterCommit() {

                removal.remove(storage, doomed);
            }
        });
    }

    private static void deleteAllLogged(final FileStoragePort storage, final List<FileRef> objects) {

        try {

            deleteAll(storage, objects);
        } catch (final FileStorageException failure) {

            LOGGER.error("Deleting the stored objects of removed rows failed; some of these may remain in storage: {}",
                objects, failure);
        }
    }

    private static void deleteAll(final FileStoragePort storage, final List<FileRef> objects) {

        FileStorageException failure = null;

        for (final FileRef object: objects) {

            try {

                storage.delete(object);
            } catch (final FileStorageException exception) {

                if (failure == null) {

                    failure = exception;
                } else {

                    failure.addSuppressed(exception);
                }
            }
        }

        if (failure != null) {

            throw failure;
        }
    }

    /** What removes the objects once their rows are gone. */
    @FunctionalInterface
    private interface Removal {

        /**
         * Deletes the objects.
         *
         * @param storage where the objects live.
         * @param objects the objects to delete.
         */
        void remove(FileStoragePort storage, List<FileRef> objects);
    }
}
