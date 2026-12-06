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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the reconciliation of the attachments whose tables exist once in every tenant's schema: each
 * tenant is read with its tenant bound, within its key prefix, and nothing of another tenant is ever removed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileReconcilerTenantTest {

    /** The instant "now" is fixed at. */
    private static final Instant NOW = Instant.parse("2026-10-31T12:00:00Z");

    /** A file written long before the grace period. */
    private static final Instant OLD = NOW.minus(Duration.ofDays(10));

    /** The bucket of the schema-isolated attachment. */
    private static final String BUCKET = "receipt";

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** An object of a tenant the directory does not list. */
    private static final String UNLISTED = "initech/5-left.pdf";

    /** An object under no tenant's prefix. */
    private static final String STRAY = "stray.pdf";

    /** An object whose prefix only starts like a listed tenant's. */
    private static final String NEAR = "acmeco/6-near.pdf";

    /** The grace period of the removals. */
    private static final Duration GRACE = Duration.ofHours(1);

    /** The table of the attachment, once in each tenant's schema. */
    private static final FileKeyTable FILES = AttachmentDeclarations.table("receipt_file");

    /** A key under the first tenant's prefix that its table records. */
    private static final String ACME_KEPT = "acme/1-kept.pdf";

    /** A key under the first tenant's prefix that no row records. */
    private static final String ACME_ORPHAN = "acme/2-orphan.pdf";

    /** A key under the second tenant's prefix that its table records. */
    private static final String GLOBEX_KEPT = "globex/3-kept.pdf";

    /** A key under the second tenant's prefix that no row records. */
    private static final String GLOBEX_ORPHAN = "globex/4-orphan.pdf";

    /** The tenant bound while the reconciler reads. */
    private final AtomicReference<@Nullable String> bound = new AtomicReference<>();

    /** The store. */
    private final FakeInventory inventory = new FakeInventory();

    /** The tables of every tenant's schema. */
    private final PerTenantReferences references = new PerTenantReferences(bound);

    /** What was reported. */
    private final RecordingListener recorded = new RecordingListener();

    @Test
    void shouldRemoveOnlyTheOrphansOfEachTenantUnderItsOwnPrefix() {

        inventory.put(BUCKET, ACME_KEPT, OLD)
            .put(BUCKET, ACME_ORPHAN, OLD)
            .put(BUCKET, GLOBEX_KEPT, OLD)
            .put(BUCKET, GLOBEX_ORPHAN, OLD);
        references.row(ACME, ACME_KEPT).row(GLOBEX, GLOBEX_KEPT);

        final ReconcileSummary summary
            = reconciler(true).run(new ReconcileOptions(GRACE, true, false, Set.of()), recorded);

        assertThat(inventory.removed()).containsExactlyInAnyOrder(BUCKET + "/" + ACME_ORPHAN,
            BUCKET + "/" + GLOBEX_ORPHAN);
        assertThat(summary.orphans().deleted()).isEqualTo(2);
        assertThat(summary.referenced()).isEqualTo(2);
    }

    @Test
    void shouldNeverOfferTheObjectsOfOtherTenantsAsOrphans() {

        inventory.put(BUCKET, ACME_KEPT, OLD).put(BUCKET, GLOBEX_KEPT, OLD);
        references.row(ACME, ACME_KEPT).row(GLOBEX, GLOBEX_KEPT);

        reconciler(true).run(new ReconcileOptions(GRACE, true, false, Set.of()), recorded);

        assertThat(inventory.removed()).isEmpty();
        assertThat(recorded.orphans()).isEmpty();
    }

    @Test
    void shouldReadEachTenantsTablesWithThatTenantBound() {

        inventory.put(BUCKET, ACME_KEPT, OLD).put(BUCKET, GLOBEX_KEPT, OLD);
        references.row(ACME, ACME_KEPT).row(GLOBEX, GLOBEX_KEPT);

        reconciler(true).run(ReconcileOptions.report(), recorded);

        assertThat(references.readAs()).containsOnly(ACME, GLOBEX);
        assertThat(bound.get()).isNull();
    }

    @Test
    void shouldReportButNeverRemoveAnObjectUnderNoListedTenantsPrefix() {

        inventory.put(BUCKET, ACME_KEPT, OLD).put(BUCKET, UNLISTED, OLD).put(BUCKET, STRAY, OLD).put(BUCKET, NEAR, OLD);
        references.row(ACME, ACME_KEPT).row(GLOBEX, GLOBEX_KEPT);

        final ReconcileSummary summary
            = reconciler(true).run(new ReconcileOptions(GRACE, true, false, Set.of()), recorded);

        assertThat(recorded.orphans()).extracting(Orphan::key).containsExactlyInAnyOrder(UNLISTED, STRAY, NEAR);
        assertThat(recorded.orphans()).extracting(Orphan::outcome).containsOnly(Orphan.Outcome.REPORTED);
        assertThat(inventory.removed()).isEmpty();
        assertThat(summary.clean()).isFalse();
    }

    @Test
    void shouldReportRowWhoseObjectIsNotUnderItsTenantsPrefix() {

        inventory.put(BUCKET, GLOBEX_KEPT, OLD);
        references.row(ACME, GLOBEX_KEPT);

        reconciler(true).run(ReconcileOptions.report(), recorded);

        assertThat(recorded.danglingRows()).extracting(DanglingRow::key).containsExactly(GLOBEX_KEPT);
    }

    @Test
    void shouldRefuseToRunWithoutTenantsAndRemoveNothing() {

        inventory.put(BUCKET, ACME_ORPHAN, OLD);
        final FileReconciler reconciler = reconciler(false);

        assertThatThrownBy(() -> reconciler.run(new ReconcileOptions(GRACE, true, true, Set.of()), recorded))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("TenantDirectory");
        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void shouldRefuseBucketHoldingSchemaTenantsAndSharedAttachments() {

        final AttachmentFileTables shared = AttachmentDeclarations.attachment("Shared", BUCKET, FILES);

        assertThatThrownBy(() -> new FileReconciler(inventory, references, List.of(attachment(), shared),
            Clock.fixed(NOW, ZoneOffset.UTC), runs())).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(BUCKET);
    }

    private FileReconciler reconciler(final boolean withTenants) {

        final @Nullable TenantRuns runs;

        if (withTenants) {

            runs = runs();
        } else {

            runs = null;
        }
        return new FileReconciler(inventory, references, List.of(attachment()), Clock.fixed(NOW, ZoneOffset.UTC), runs);
    }

    private TenantRuns runs() {

        return new TenantRuns() {

            @Override
            public List<String> tenants() {

                return List.of(ACME, GLOBEX);
            }

            @Override
            public void within(final String tenant, final Runnable work) {

                bound.set(tenant);

                try {

                    work.run();
                } finally {

                    bound.set(null);
                }
            }
        };
    }

    private static AttachmentFileTables attachment() {

        return new AttachmentFileTables() {

            @Override
            public String attachment() {

                return "Receipt";
            }

            @Override
            public String bucket() {

                return BUCKET;
            }

            @Override
            public List<FileKeyTable> tables() {

                return List.of(FILES);
            }

            @Override
            public boolean perTenantSchema() {

                return true;
            }
        };
    }

    /** The tables of every tenant's schema: a read sees the rows of the tenant bound at that moment. */
    private static final class PerTenantReferences implements StoredFileReferences {

        /** The tenant bound while the reconciler reads. */
        private final AtomicReference<@Nullable String> bound;

        /** The keys each tenant's table records. */
        private final Map<String, List<String>> keys = new HashMap<>();

        /** The tenants the tables were read as. */
        private final Set<String> readers = new HashSet<>();

        PerTenantReferences(final AtomicReference<@Nullable String> bound) {

            this.bound = bound;
        }

        PerTenantReferences row(final String tenant, final String key) {

            keys.computeIfAbsent(tenant, name -> new ArrayList<>()).add(key);
            return this;
        }

        Set<String> readAs() {

            return readers;
        }

        private List<String> mine() {

            final String tenant = bound.get();

            if (tenant == null) {

                throw new IllegalStateException("The tables were read with no tenant bound");
            }
            readers.add(tenant);
            return keys.getOrDefault(tenant, List.of());
        }

        @Override
        public Set<String> referenced(final List<FileKeyTable> tables, final Collection<String> asked) {

            final Set<String> found = new HashSet<>(mine());
            found.retainAll(asked);
            return found;
        }

        @Override
        public boolean recordsNoKey(final List<FileKeyTable> tables) {

            return mine().isEmpty();
        }

        @Override
        public void forEachRow(final FileKeyTable table, final Consumer<FileKeyRow> consumer) {

            final List<String> mine = mine();

            IntStream.range(0, mine.size())
                .mapToObj(id -> new FileKeyRow(table, String.valueOf(id), "owner", mine.get(id)))
                .forEach(consumer);
        }
    }
}
