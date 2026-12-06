/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

/**
 * Decides, for the orphans of one bucket, whether each is reported or removed, and does it.
 *
 * <p>
 * Removing is guarded three times: the options must ask for it, the bucket's tables must record at least one key
 * (unless told otherwise), and each file is looked at again just before it goes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OrphanRemoval {

    /** The bucket. */
    private final String bucket;

    /** Its tables. */
    private final List<FileKeyTable> tables;

    /** The options of the run. */
    private final ReconcileOptions options;

    /** The store. */
    private final FileInventoryPort inventory;

    /** The tables' reader. */
    private final StoredFileReferences references;

    /** Where findings go. */
    private final ReconcileListener listener;

    /** The run's counters. */
    private final ReconcileTotals totals;

    /** Whether the bucket was checked for recording no key at all. */
    private boolean checked;

    /** Whether removing is allowed in this bucket. */
    private boolean removable;

    OrphanRemoval(
        final String bucket, final List<FileKeyTable> tables, final ReconcileOptions options, final Services services) {

        this.bucket = bucket;
        this.tables = tables;
        this.options = options;
        this.inventory = services.inventory();
        this.references = services.references();
        this.listener = services.listener();
        this.totals = services.totals();
    }

    /**
     * Handles one orphan that is old enough.
     *
     * @param listed the object as the listing showed it.
     */
    void orphan(final StoredObject listed) {

        if (options.delete() && mayRemove()) {

            remove(listed);
        } else {

            report(listed, Orphan.Outcome.REPORTED, null);
        }
    }

    private void remove(final StoredObject listed) {

        final Optional<StoredObject> current = inventory.stat(bucket, listed.key());

        if (current.isEmpty()) {

            return;
        }

        if (changedSince(listed, current.get())) {

            report(listed, Orphan.Outcome.CHANGED, "written or referenced since the scan");
            totals.changed();
        } else {

            delete(listed);
        }
    }

    private void delete(final StoredObject listed) {

        try {

            inventory.remove(bucket, listed.key());
        } catch (final FileStorageException | UncheckedIOException exception) {

            report(listed, Orphan.Outcome.FAILED, exception.getMessage());
            totals.failed();
            return;
        }
        report(listed, Orphan.Outcome.DELETED, null);
        totals.deleted();
    }

    // The last look before a file is removed: written again since it was listed, or recorded by a row since.
    private boolean changedSince(final StoredObject listed, final StoredObject current) {

        return !current.lastModified().equals(listed.lastModified())
            || !references.referenced(tables, List.of(listed.key())).isEmpty();
    }

    // A bucket whose tables record no key at all is most likely the wrong database: nothing is removed from it.
    private boolean mayRemove() {

        if (!checked) {

            checked = true;
            removable = options.allowEmptyTables() || !references.recordsNoKey(tables);

            if (!removable) {

                totals.refused(bucket);
                listener.refused(bucket);
            }
        }
        return removable;
    }

    private void report(final StoredObject object, final Orphan.Outcome outcome, final @Nullable String detail) {

        totals.found(object.size());
        listener.orphan(new Orphan(bucket, object.key(), object.size(), object.lastModified(), outcome, detail));
    }

    /**
     * What an {@link OrphanRemoval} works with besides the bucket.
     *
     * @param inventory  the store.
     * @param references the tables' reader.
     * @param listener   where findings go.
     * @param totals     the run's counters.
     */
    record Services(
        FileInventoryPort inventory, StoredFileReferences references, ReconcileListener listener,
        ReconcileTotals totals) {}
}
