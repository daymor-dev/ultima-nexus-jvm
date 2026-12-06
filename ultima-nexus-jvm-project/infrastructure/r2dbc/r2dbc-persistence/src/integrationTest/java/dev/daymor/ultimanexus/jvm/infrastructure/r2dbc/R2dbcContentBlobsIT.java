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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.file.BlobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link R2dbcContentBlobs} counts the files sharing an object, and keeps a tenant's ledger
 * its own, against a live PostgreSQL.
 *
 * <p>
 * The cases decide that of two claims of the same checksum exactly one creates the row, that the last reference
 * released drops it, that eight racing claims end with one object and eight references, and that under the row-level
 * strategy two tenants holding one checksum hold two rows that neither can read, count or release for the other,
 * while a pipeline with no tenant is refused before any statement runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcContentBlobsIT {

    /** The plain ledger table. */
    private static final String PLAIN = "plain_blob";

    /** The ledger table of the tenants. */
    private static final String TENANT_TABLE = "tenanted_blob";

    /** The checksum every probe uploads. */
    private static final String CHECKSUM = "abc123";

    /** The key the first claim stores under. */
    private static final String FIRST_KEY = "first-key";

    /** The key the second claim stores under. */
    private static final String SECOND_KEY = "second-key";

    /** The key the first tenant stores under. */
    private static final String ACME_ONE = "acme/one";

    /** The key the other tenant stores under. */
    private static final String GLOBEX_ONE = "globex/one";

    /** Opens the statement dropping a ledger. */
    private static final String DROP = "DROP TABLE IF EXISTS ";

    /** Opens the statement creating a ledger. */
    private static final String CREATE = "CREATE TABLE ";

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The reference count column of a ledger row. */
    private static final String REFS = "refs";

    /** How many claims race. */
    private static final int RACERS = 8;

    /** The autowired reactive template. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The tenant the pipelines of the probes run for. */
    private final AtomicReference<String> bound = new AtomicReference<>();

    /** The thread-confined tenant seam over the holder above. */
    private final TenantContext context = new TenantContext() {

        @Override
        public void set(final Object tenant) {

            bound.set(String.valueOf(tenant));
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(bound.get());
        }

        @Override
        public void clear() {

            bound.set(null);
        }
    };

    @BeforeEach
    void setUp() {

        final DatabaseClient client = template.getDatabaseClient();
        client.sql(DROP + PLAIN)
            .then()
            .then(client.sql(DROP + TENANT_TABLE).then())
            .then(client
                .sql(CREATE
                    + PLAIN
                    + " (content_hash VARCHAR PRIMARY KEY, storage_key VARCHAR NOT NULL, refs INTEGER NOT NULL)")
                .then())
            .then(client.sql(CREATE
                + TENANT_TABLE
                + " (tenant_id VARCHAR(255) NOT NULL, content_hash VARCHAR NOT NULL, storage_key VARCHAR NOT NULL, "
                + "refs INTEGER NOT NULL, PRIMARY KEY (tenant_id, content_hash))").then())
            .block();
        context.clear();
    }

    @Test
    void shouldCreateTheRowOnTheFirstClaimAndShareItOnTheSecond() {

        final R2dbcContentBlobs blobs = new R2dbcContentBlobs(template.getDatabaseClient(), PLAIN);

        StepVerifier.create(blobs.claim(CHECKSUM, FIRST_KEY).then(blobs.claim(CHECKSUM, SECOND_KEY)))
            .expectNext(new BlobClaim(FIRST_KEY, false))
            .verifyComplete();
        assertThat(references(PLAIN, null)).isEqualTo(2);
    }

    @Test
    void shouldKeepTheRowUntilTheLastReferenceIsReleased() {

        final R2dbcContentBlobs blobs = new R2dbcContentBlobs(template.getDatabaseClient(), PLAIN);

        StepVerifier.create(blobs.claim(CHECKSUM, FIRST_KEY)
            .then(blobs.claim(CHECKSUM, SECOND_KEY))
            .then(blobs.release(CHECKSUM))
            .concatWith(blobs.release(CHECKSUM))).expectNext(false, true).verifyComplete();
        assertThat(rows(PLAIN)).isZero();
    }

    @Test
    void shouldLeaveOneObjectAndOneReferencePerClaimWhenTheSameBytesArriveTogether() {

        final R2dbcContentBlobs blobs = new R2dbcContentBlobs(template.getDatabaseClient(), PLAIN);

        StepVerifier.create(Flux.range(0, RACERS)
            .flatMap(racer -> blobs.claim(CHECKSUM, "racer-" + racer))
            .filter(BlobClaim::created)
            .count()).expectNext(1L).verifyComplete();
        assertThat(references(PLAIN, null)).isEqualTo(RACERS);
    }

    @Test
    void shouldKeepTwoTenantsHoldingOneChecksumApart() {

        final R2dbcContentBlobs blobs = tenanted();

        final Mono<BlobClaim> acme = as(ACME, blobs.claim(CHECKSUM, ACME_ONE));
        final Mono<BlobClaim> globex = as(GLOBEX, blobs.claim(CHECKSUM, GLOBEX_ONE));

        StepVerifier.create(acme.then(globex)).expectNext(new BlobClaim(GLOBEX_ONE, true)).verifyComplete();
        assertThat(references(TENANT_TABLE, ACME)).isOne();
        assertThat(references(TENANT_TABLE, GLOBEX)).isOne();
    }

    @Test
    void shouldShareOneObjectBetweenTheClaimsOfOneTenantOnly() {

        final R2dbcContentBlobs blobs = tenanted();

        StepVerifier.create(as(ACME, blobs.claim(CHECKSUM, ACME_ONE)).then(as(ACME, blobs.claim(CHECKSUM, "acme/two"))))
            .expectNext(new BlobClaim(ACME_ONE, false))
            .verifyComplete();
        assertThat(references(TENANT_TABLE, ACME)).isEqualTo(2);
    }

    @Test
    void shouldReleaseOneTenantsReferenceWithoutTouchingTheOthersRow() {

        final R2dbcContentBlobs blobs = tenanted();

        StepVerifier
            .create(as(ACME, blobs.claim(CHECKSUM, ACME_ONE)).then(as(GLOBEX, blobs.claim(CHECKSUM, GLOBEX_ONE)))
                .then(as(ACME, blobs.release(CHECKSUM))))
            .expectNext(true)
            .verifyComplete();
        assertThat(rows(TENANT_TABLE)).isOne();
        assertThat(references(TENANT_TABLE, GLOBEX)).isOne();
    }

    @Test
    void shouldRunNoStatementWhenNoTenantIsBound() {

        final R2dbcContentBlobs blobs = tenanted();

        StepVerifier.create(blobs.claim(CHECKSUM, FIRST_KEY)).expectError(TenantRequiredException.class).verify();
        StepVerifier.create(blobs.release(CHECKSUM)).expectError(TenantRequiredException.class).verify();
        assertThat(rows(TENANT_TABLE)).isZero();
    }

    @Test
    void shouldRequireTenantButStateNoneUnderTheSchemaStrategy() {

        final R2dbcContentBlobs blobs
            = R2dbcContentBlobs.schemaPerTenant(template.getDatabaseClient(), PLAIN, R2dbcTenancy.schema(context));

        StepVerifier.create(blobs.claim(CHECKSUM, FIRST_KEY)).expectError(TenantRequiredException.class).verify();
        StepVerifier.create(as(ACME, blobs.claim(CHECKSUM, FIRST_KEY)))
            .expectNext(new BlobClaim(FIRST_KEY, true))
            .verifyComplete();
    }

    private R2dbcContentBlobs tenanted() {

        return R2dbcContentBlobs.rowLevel(template.getDatabaseClient(), TENANT_TABLE, R2dbcTenancy.rowLevel(context));
    }

    // Runs the work with the tenant in the pipeline's context, as the tenant filter puts it there at the edge.
    private static <T> Mono<T> as(final String tenant, final Mono<T> work) {

        return work.contextWrite(pipeline -> pipeline.put("ultima-nexus.tenant", tenant));
    }

    private long rows(final String table) {

        return template.getDatabaseClient()
            .sql("SELECT COUNT(*) FROM " + table)
            .map(row -> row.get(0, Long.class))
            .one()
            .block();
    }

    private int references(final String table, final String tenant) {

        String sql = "SELECT refs FROM " + table;

        if (tenant != null) {

            sql += " WHERE tenant_id = '" + tenant + "'";
        }
        return template.getDatabaseClient().sql(sql).map(row -> row.get(REFS, Integer.class)).one().block();
    }
}
