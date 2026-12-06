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
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;
import dev.daymor.ultimanexus.jvm.application.contract.file.TenantObjectKey;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

/**
 * Finds the stored files no row refers to and the rows whose file is missing, and on request removes the orphans.
 *
 * <p>
 * Every {@code @StoreFile} attachment declares the bucket its files go to and the tables whose rows record their
 * keys ({@link AttachmentFileTables}). A stored file is an <em>orphan</em> when no table of its bucket records its
 * key; a row is <em>dangling</em> when its key names no stored file. Only the buckets the attachments declare are
 * looked at, so a store shared with other things is never swept.
 * </p>
 *
 * <p>
 * The reconciliation is built so that removing is the hard thing to do, not the easy one:
 * </p>
 * <ul>
 * <li>Nothing is removed unless {@link ReconcileOptions#delete()} says so.</li>
 * <li>A file younger than the grace period is never removed: an upload stores its bytes before it records its row,
 * so a young unreferenced file may be an upload in flight.</li>
 * <li>Each file is checked again just before it is removed: still there, still not written since, and still
 * unreferenced. A row recorded since the scan, or a second upload of the same key, saves it.</li>
 * <li>A bucket whose tables record no key at all is not swept unless {@link ReconcileOptions#allowEmptyTables()}
 * says so, because an empty database makes every file look like an orphan.</li>
 * <li>The store goes through {@link FileInventoryPort}, never a path.</li>
 * </ul>
 *
 * <p>
 * The attachments of an entity declaring {@code @TenantScoped(strategy = "SCHEMA")} keep their tables once in every
 * tenant's schema, and their objects under the tenant's key prefix ({@link TenantObjectKey}). They are reconciled
 * once per tenant of the {@link TenantRuns}: with the tenant bound, the tables of that tenant's schema are compared
 * with the objects under that tenant's prefix, and only those, so a removal can never take another tenant's object.
 * An object under no listed tenant's prefix is reported and never removed. A reconciler given such attachments and
 * no tenant source refuses to run, and so does one whose bucket holds both kinds of attachment.
 * </p>
 *
 * <p>
 * Memory stays bounded however large the store: the listing is lazy, keys are checked against the tables in batches
 * of {@value #BATCH_SIZE}, findings go to the {@link ReconcileListener} as they are found, and only counters are
 * kept.
 * </p>
 *
 * {@snippet :
 *
 * FileReconciler reconciler = new FileReconciler(inventory, references, attachments, Clock.systemUTC());
 *
 * ReconcileSummary summary = reconciler.run(ReconcileOptions.report(), listener);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReconcileOptions
 * @see    ReconcileListener
 * @since  0.9.0
 */
public final class FileReconciler {

    /** The most keys asked about at once. */
    static final int BATCH_SIZE = 500;

    /** Opens the failure to read a bucket. */
    private static final String LIST_FAILURE = "Failed to list bucket '";

    /** Why an object outside every tenant's prefix is only reported. */
    private static final String OUTSIDE_TENANTS = "outside the key prefix of every tenant; never removed";

    /** The store. */
    private final FileInventoryPort inventory;

    /** The tables. */
    private final StoredFileReferences references;

    /** The declared buckets and their tables, for attachments whose tables every tenant shares. */
    private final BucketIndex index;

    /** The declared buckets and their tables, for attachments whose tables exist in each tenant's schema. */
    private final BucketIndex tenantIndex;

    /** The clock the age of a file is measured with. */
    private final Clock clock;

    /** Runs work per tenant, {@code null} when the application has no tenants. */
    private final @Nullable TenantRuns tenants;

    /**
     * Creates a reconciler of attachments no tenant schema holds.
     *
     * @param inventory   the store, through any backend.
     * @param references  the file tables.
     * @param attachments the attachments, each naming its bucket and tables.
     * @param clock       the clock the age of a file is measured with.
     */
    public FileReconciler(
        final FileInventoryPort inventory, final StoredFileReferences references,
        final Collection<AttachmentFileTables> attachments, final Clock clock) {

        this(inventory, references, attachments, clock, null);
    }

    /**
     * Creates a reconciler.
     *
     * @param  inventory                the store, through any backend.
     * @param  references               the file tables.
     * @param  attachments              the attachments, each naming its bucket and tables.
     * @param  clock                    the clock the age of a file is measured with.
     * @param  tenantRuns               runs work per tenant, for the attachments whose tables exist in each tenant's
     *                                  schema; {@code null} when the application has no tenants.
     * @throws IllegalArgumentException when a bucket is declared by attachments of both kinds.
     */
    public FileReconciler(
        final FileInventoryPort inventory, final StoredFileReferences references,
        final Collection<AttachmentFileTables> attachments, final Clock clock, final @Nullable TenantRuns tenantRuns) {

        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.references = Objects.requireNonNull(references, "references");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tenants = tenantRuns;
        this.index = new BucketIndex(attachments.stream().filter(table -> !table.perTenantSchema()).toList());
        this.tenantIndex = new BucketIndex(attachments.stream().filter(AttachmentFileTables::perTenantSchema).toList());

        for (final String bucket: tenantIndex.buckets()) {

            if (index.declares(bucket)) {

                throw new IllegalArgumentException("The bucket '"
                    + bucket
                    + "' holds the files of a tenant-scoped entity with the SCHEMA strategy and of another attachment: "
                    + "the first is read once per tenant schema, the second once, so one pass would take the other's "
                    + "objects for orphans. Give each its own bucket.");
            }
        }
    }

    /**
     * Lists the buckets the attachments declare.
     *
     * @return the buckets, sorted.
     */
    public List<String> buckets() {

        return Stream.concat(index.buckets().stream(), tenantIndex.buckets().stream()).sorted().toList();
    }

    /**
     * Reconciles the store with the tables.
     *
     * @param  options                  what to do.
     * @param  listener                 receives each finding as it is found.
     * @return                          the totals.
     * @throws IllegalArgumentException when the options name a bucket no attachment declares, or the attachments
     *                                  need tenants the reconciler was given none of.
     * @throws FileStorageException     when the store cannot be read.
     */
    public ReconcileSummary run(final ReconcileOptions options, final ReconcileListener listener) {

        final List<String> selected = select(options);
        final List<String> tenantBuckets = selected.stream().filter(tenantIndex::declares).toList();

        if (!tenantBuckets.isEmpty() && tenants == null) {

            throw new IllegalArgumentException("The buckets "
                + tenantBuckets
                + " hold the files of tenant-scoped entities with the SCHEMA strategy, whose tables exist once in each "
                + "tenant's schema. Reconciling them needs the tenants: publish a TenantDirectory bean (and enable the "
                + "tenancy runtime), or leave these buckets out with --bucket.");
        }
        final ReconcileTotals totals = new ReconcileTotals();
        final Instant cutoff = clock.instant().minus(options.gracePeriod());
        final OrphanRemoval.Services services = new OrphanRemoval.Services(inventory, references, listener, totals);
        final List<String> shared = selected.stream().filter(index::declares).toList();

        for (final String bucket: shared) {

            sweep(bucket, index.tables(bucket), options, cutoff, services);
        }

        for (final String bucket: shared) {

            for (final FileKeyTable table: index.tables(bucket)) {

                checkRows(bucket, table, index, services);
            }
        }

        if (!tenantBuckets.isEmpty()) {

            perTenant(tenantBuckets, options, cutoff, services);
        }
        return totals.summary();
    }

    // Each tenant is read with the tenant bound, through a view of the store that holds only its prefix: what the
    // tenant's tables do not record under its prefix is its own orphan, and nothing else is offered for removal.
    private void perTenant(
        final List<String> buckets, final ReconcileOptions options, final Instant cutoff,
        final OrphanRemoval.Services services) {

        final TenantRuns runs = Objects.requireNonNull(tenants, "tenants");
        final List<String> listed = List.copyOf(runs.tenants());

        for (final String tenant: listed) {

            runs.within(tenant, () -> ofTenant(tenant, buckets, options, cutoff, services));
        }

        for (final String bucket: buckets) {

            reportOutside(bucket, listed, services);
        }
    }

    private void ofTenant(
        final String tenant, final List<String> buckets, final ReconcileOptions options, final Instant cutoff,
        final OrphanRemoval.Services services) {

        final OrphanRemoval.Services scoped = new OrphanRemoval.Services(new TenantPrefixedInventory(inventory, tenant),
            references, services.listener(), services.totals());

        for (final String bucket: buckets) {

            sweep(bucket, tenantIndex.tables(bucket), options, cutoff, scoped);
        }

        for (final String bucket: buckets) {

            for (final FileKeyTable table: tenantIndex.tables(bucket)) {

                checkRows(bucket, table, tenantIndex, scoped);
            }
        }
    }

    // An object under no listed tenant's prefix belongs to a tenant the directory no longer lists, or to nobody: it may
    // be wanted, so it is reported for an operator and never removed.
    private void reportOutside(final String bucket, final List<String> listed, final OrphanRemoval.Services services) {

        try (Stream<StoredObject> objects = inventory.list(bucket)) {

            objects.filter(object -> listed.stream().noneMatch(tenant -> TenantObjectKey.owns(tenant, object.key())))
                .forEachOrdered(object -> {

                    services.totals().found(object.size());
                    services.listener()
                        .orphan(new Orphan(bucket, object.key(), object.size(), object.lastModified(),
                            Orphan.Outcome.REPORTED, OUTSIDE_TENANTS));
                });
        } catch (final UncheckedIOException exception) {

            throw new FileStorageException(LIST_FAILURE + bucket + "'", exception);
        }
    }

    private List<String> select(final ReconcileOptions options) {

        for (final String bucket: options.buckets()) {

            if (!index.declares(bucket) && !tenantIndex.declares(bucket)) {

                throw new IllegalArgumentException(
                    "No attachment declares the bucket '" + bucket + "'; declared: " + buckets());
            }
        }

        if (options.buckets().isEmpty()) {

            return buckets();
        }
        return buckets().stream().filter(options.buckets()::contains).toList();
    }

    private void sweep(
        final String bucket, final List<FileKeyTable> tables, final ReconcileOptions options, final Instant cutoff,
        final OrphanRemoval.Services services) {

        final OrphanRemoval removal = new OrphanRemoval(bucket, tables, options, services);
        final List<StoredObject> batch = new ArrayList<>(BATCH_SIZE);

        try (Stream<StoredObject> objects = services.inventory().list(bucket)) {

            objects.forEachOrdered(object -> {

                batch.add(object);

                if (batch.size() == BATCH_SIZE) {

                    classify(tables, cutoff, batch, removal, services.totals());
                    batch.clear();
                }
            });
        } catch (final UncheckedIOException exception) {

            throw new FileStorageException(LIST_FAILURE + bucket + "'", exception);
        }

        if (!batch.isEmpty()) {

            classify(tables, cutoff, batch, removal, services.totals());
        }
    }

    private void classify(
        final List<FileKeyTable> tables, final Instant cutoff, final List<StoredObject> batch,
        final OrphanRemoval removal, final ReconcileTotals totals) {

        final Set<String> referenced = references.referenced(tables, batch.stream().map(StoredObject::key).toList());

        for (final StoredObject object: batch) {

            if (referenced.contains(object.key())) {

                totals.referenced();
            } else if (object.lastModified().isAfter(cutoff)) {

                totals.young();
            } else {

                removal.orphan(object);
            }
        }
    }

    private void checkRows(
        final String bucket, final FileKeyTable table, final BucketIndex declared,
        final OrphanRemoval.Services services) {

        references.forEachRow(table, row -> {

            final String key = row.key();

            if (key != null && services.inventory().stat(bucket, key).isEmpty()) {

                services.totals().dangling();
                services.listener()
                    .dangling(new DanglingRow(declared.attachmentOf(table), table.table(), row.id(), row.ownerId(),
                        bucket, key));
            }
        });
    }
}
