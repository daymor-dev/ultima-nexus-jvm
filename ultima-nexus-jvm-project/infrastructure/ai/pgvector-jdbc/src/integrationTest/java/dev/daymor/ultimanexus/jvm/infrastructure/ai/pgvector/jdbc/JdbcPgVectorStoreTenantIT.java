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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddedDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving that the JDBC pgvector store keeps each tenant's documents apart: a call
 * that names one tenant never ranks, lists, counts, reads, replaces or deletes another tenant's document, even one
 * with the same id, and a shared document is never seen by a call that names a tenant.
 *
 * @author Malcolm Rozé
 */
class JdbcPgVectorStoreTenantIT {

    /** PostgreSQL with pgvector, shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    /** The table under test. */
    private static final String TABLE = "tenant_vectors";

    /** The model of the store under test. */
    private static final String MODEL = "model-a";

    /** The dimension of the fake embeddings. */
    private static final int DIMENSION = 3;

    /** A tenant. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** The id both tenants use. */
    private static final String SAME_ID = "n1";

    /** The id of a shared document. */
    private static final String SHARED_ID = "s1";

    /** A document text. */
    private static final String CAT = "cat";

    /** A document text. */
    private static final String KITTEN = "kitten";

    /** The metadata key naming who wrote a document. */
    private static final String WRITER = "writer";

    /** The writer of a replaced document. */
    private static final String REPLACED = "acme again";

    /** A table made before the tenant column. */
    private static final String OLDER = "older_vectors";

    /** How many rows the crowded tenant search asks for. */
    private static final int WANTED = 10;

    /** How many rows crowd the neighbourhood, one in ten the searching tenant's. */
    private static final int CROWD = 400;

    /** Every tenth crowd row belongs to the searching tenant. */
    private static final int EVERY_TENTH = 10;

    /** The angle the crowd is spread over, a quarter turn. */
    private static final double ARC = Math.PI / 2;

    /** The number of hits asked for. */
    private static final int TOP_K = 5;

    /** The data source over the container. */
    private PGSimpleDataSource dataSource;

    /** The store under test. */
    private JdbcPgVectorStore store;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    private static String tenantOf(final int index) {

        if (index % EVERY_TENTH == 0) {

            return ACME;
        }
        return GLOBEX;
    }

    private static MetadataFilter of(final String tenant) {

        return MetadataFilter.none().withTenant(tenant);
    }

    private static PgVectorSettings settings(final String table) {

        return new PgVectorSettings(table, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL);
    }

    @BeforeEach
    void setUp() {

        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        new JdbcPgVectorSchemaInitializer(dataSource, settings(TABLE)).afterSingletonsInstantiated();
        new JdbcTemplate(dataSource).update("DELETE FROM " + TABLE);
        store = new JdbcPgVectorStore(dataSource, settings(TABLE), new FakeEmbeddings());
        store.add(List.of(new VectorDocument(SAME_ID, CAT, Map.of(WRITER, ACME), ACME),
            new VectorDocument(SAME_ID, KITTEN, Map.of(WRITER, GLOBEX), GLOBEX),
            new VectorDocument(SHARED_ID, CAT, Map.of(WRITER, "everyone"))));
    }

    @Test
    void shouldRankOnlyTheNamedTenantsDocumentsWhenSearching() {

        final List<VectorDocument> globex = store.search(VectorQuery.of(CAT, TOP_K).withFilter(of(GLOBEX)));
        final List<VectorDocument> shared = store.search(VectorQuery.of(CAT, TOP_K));

        assertThat(globex).singleElement().satisfies(hit -> {

            assertThat(hit.id()).isEqualTo(SAME_ID);
            assertThat(hit.tenant()).isEqualTo(GLOBEX);
            assertThat(hit.metadata()).containsEntry(WRITER, GLOBEX);
        });
        assertThat(shared).singleElement().satisfies(hit -> {

            assertThat(hit.id()).isEqualTo(SHARED_ID);
            assertThat(hit.tenant()).isNull();
        });
    }

    @Test
    void shouldListCountAndReadOnlyTheNamedTenantsDocumentsWhenIdsCollide() {

        assertThat(store.count(of(ACME))).isOne();
        assertThat(store.count(MetadataFilter.none())).isOne();
        assertThat(store.count(of("initech"))).isZero();
        assertThat(store.ids(of(GLOBEX))).containsExactly(SAME_ID);
        assertThat(store.ids(of(GLOBEX), null, TOP_K)).containsExactly(SAME_ID);
        assertThat(store.ids(MetadataFilter.none())).containsExactly(SHARED_ID);
        assertThat(store.metadata(ACME, List.of(SAME_ID, SHARED_ID))).containsOnlyKeys(SAME_ID)
            .extractingByKey(SAME_ID)
            .satisfies(stamp -> assertThat(stamp).containsEntry(WRITER, ACME));
        assertThat(store.metadata(null, List.of(SAME_ID))).isEmpty();
    }

    @Test
    void shouldReplaceAndDeleteOnlyTheNamedTenantsDocumentWhenIdsCollide() {

        store.addEmbedded(MODEL,
            List.of(new EmbeddedDocument(new VectorDocument(SAME_ID, CAT, Map.of(WRITER, REPLACED), ACME), new float[] {
                1.0F, 0.0F, 0.0F
            })));
        store.delete(GLOBEX, List.of(SHARED_ID));
        store.delete(null, List.of(SAME_ID));

        assertThat(store.metadata(ACME, List.of(SAME_ID)).get(SAME_ID)).containsEntry(WRITER, REPLACED);
        assertThat(store.metadata(GLOBEX, List.of(SAME_ID)).get(SAME_ID)).containsEntry(WRITER, GLOBEX);
        assertThat(store.ids(MetadataFilter.none())).containsExactly(SHARED_ID);

        store.delete(ACME, List.of(SAME_ID));

        assertThat(store.ids(of(ACME))).isEmpty();
        assertThat(store.ids(of(GLOBEX))).containsExactly(SAME_ID);
    }

    @Test
    void shouldKeepTheTenantsSearchFullWhenAnotherTenantFillsTheNeighbourhood() {

        final List<EmbeddedDocument> crowd = new ArrayList<>();

        for (int index = 0; index < CROWD; index++) {

            final double angle = index * ARC / CROWD;

            crowd.add(
                new EmbeddedDocument(new VectorDocument("crowd-" + index, CAT, Map.of(), tenantOf(index)), new float[] {
                    (float) Math.cos(angle), (float) Math.sin(angle), 0.0F
                }));
        }
        store.addEmbedded(MODEL, crowd);
        final PGSimpleDataSource indexed = new PGSimpleDataSource();
        indexed.setUrl(POSTGRES.getJdbcUrl());
        indexed.setUser(POSTGRES.getUsername());
        indexed.setPassword(POSTGRES.getPassword());
        indexed.setOptions("-c enable_seqscan=off -c enable_sort=off");

        final List<VectorDocument> hits
            = new JdbcPgVectorStore(indexed, settings(TABLE), new FakeEmbeddings()).searchByVector(new float[] {
                1.0F, 0.0F, 0.0F
            }, WANTED, 0.0, of(ACME));

        assertThat(hits).hasSize(WANTED).allSatisfy(hit -> assertThat(hit.tenant()).isEqualTo(ACME));
    }

    @Test
    void shouldGiveTheTenantColumnToAnOlderTableWhenInitialising() {

        final JdbcTemplate sql = new JdbcTemplate(dataSource);
        sql.execute("DROP TABLE IF EXISTS " + OLDER);
        sql.execute("CREATE TABLE "
            + OLDER
            + " (id text NOT NULL, model text NOT NULL, content text NOT NULL, "
            + "metadata jsonb NOT NULL DEFAULT '{}'::jsonb, embedding vector(3) NOT NULL, PRIMARY KEY (model, id))");
        sql.execute("INSERT INTO "
            + OLDER
            + " (id, model, content, embedding) VALUES ('n1', 'model-a', 'cat', "
            + "'[1,0,0]')");

        new JdbcPgVectorSchemaInitializer(dataSource, settings(OLDER)).afterSingletonsInstantiated();
        new JdbcPgVectorSchemaInitializer(dataSource, settings(OLDER)).afterSingletonsInstantiated();
        final JdbcPgVectorStore older = new JdbcPgVectorStore(dataSource, settings(OLDER), new FakeEmbeddings());
        older.add(List.of(new VectorDocument(SAME_ID, KITTEN, Map.of(), ACME)));

        assertThat(older.ids(MetadataFilter.none())).containsExactly(SAME_ID);
        assertThat(older.ids(of(ACME))).containsExactly(SAME_ID);
    }
}
