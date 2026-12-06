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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for a tenant-scoped collection of the {@link EmbeddingIndexer}: swept, scanned and indexed one tenant at a
 * time, never deciding anything about another tenant's vectors.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IndexTenancyTest {

    /** The tenant the work runs under. */
    private static final String ACME = "acme";

    /** Another tenant with vectors in the same collection. */
    private static final String GLOBEX = "globex";

    /** A row of the tenant the work runs under. */
    private static final String ROW = "n01";

    /** A vector another tenant's row made. */
    private static final String THEIRS = "n99";

    /** The text of the row. */
    private static final String TEXT = "A note";

    /** The fixture over a tenant-scoped collection. */
    private final Fixture fixture = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withTenantScope());

    private static Context carryingAcme(final Context context) {

        return context.put(TenantPropagation.CONTEXT_KEY, ACME);
    }

    private static Map<String, Object> vector() {

        return Map.of(EmbeddingSource.COLLECTION_KEY, Fixture.NAME, EmbeddingSource.VERSION_KEY, "1:v1");
    }

    private static Job batchOf(final @Nullable String tenant) {

        final JobRequest request
            = JobRequest.of(EmbeddingIndexer.JOB_KIND, Fixture.NAME, new IndexBatch(1, List.of(ROW)).encode());

        return new Job("job-1", request.underTenant(tenant), JobState.RUNNING, 1, null, Fixture.NOW, Fixture.NOW);
    }

    @Test
    @DisplayName("should refuse to sweep a tenant-scoped collection with no tenant, removing nothing")
    void shouldRefuseTheSweepWhenNoTenantIsCarried() {

        fixture.vectors().putForeign(GLOBEX, THEIRS, vector());

        assertThatThrownBy(fixture::sweep).isInstanceOf(TenantRequiredException.class);
        assertThat(fixture.vectors().documents(GLOBEX)).containsKey(THEIRS);
    }

    @Test
    @DisplayName("should remove only the tenant's own vectors whose rows are gone")
    void shouldRemoveOnlyTheTenantsOwnOrphansWhenSweeping() {

        fixture.vectors().putForeign(GLOBEX, THEIRS, vector());
        fixture.vectors().putForeign(ACME, "n98", vector());

        final IndexSweep sweep
            = fixture.indexer().sweep(Fixture.NAME).contextWrite(IndexTenancyTest::carryingAcme).block();

        assertThat(sweep.removed()).isEqualTo(1);
        assertThat(fixture.vectors().documents(GLOBEX)).containsKey(THEIRS);
        assertThat(fixture.vectors().documents(ACME)).doesNotContainKey("n98");
    }

    @Test
    @DisplayName("should store every vector a batch of a tenant-scoped collection makes under the batch's tenant")
    void shouldStoreTheVectorUnderTheBatchsTenant() {

        fixture.source().put(ROW, "v1", TEXT);

        fixture.indexer().run(batchOf(ACME)).block();

        assertThat(fixture.vectors().documents(ACME).get(ROW).tenant()).isEqualTo(ACME);
        assertThat(fixture.vectors().documents()).isEmpty();
    }

    @Test
    @DisplayName("should index a row whose identifier another tenant's vector also has, leaving that vector alone")
    void shouldIndexTheRowWhenAnotherTenantsVectorHasTheSameIdentifier() {

        fixture.source().put(ROW, "v2", TEXT);
        fixture.vectors().putForeign(GLOBEX, ROW, vector());

        fixture.indexer().run(batchOf(ACME)).block();

        assertThat(fixture.vectors().documents(ACME).get(ROW).text()).isEqualTo(TEXT);
        assertThat(fixture.vectors().documents(GLOBEX).get(ROW).text()).isEqualTo("foreign");
    }

    @Test
    @DisplayName("should count a row as pending, not as a conflict, when only another tenant has its identifier")
    void shouldCountTheRowPendingWhenOnlyAnotherTenantHasItsIdentifier() {

        fixture.source().put(ROW, "v1", TEXT);
        fixture.vectors().putForeign(GLOBEX, ROW, vector());

        final IndexStatus status
            = fixture.indexer().status(Fixture.NAME).contextWrite(IndexTenancyTest::carryingAcme).block();

        assertThat(status).isEqualTo(new IndexStatus(Fixture.NAME, 1, 0, 1, 0));
    }

    @Test
    @DisplayName("should never run a batch of a tenant-scoped collection queued with no tenant")
    void shouldRefuseBatchQueuedWithNoTenant() {

        fixture.source().put(ROW, "v1", TEXT);

        assertThatThrownBy(() -> fixture.indexer().run(batchOf(null)).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThat(fixture.vectors().documents()).isEmpty();
    }
}
