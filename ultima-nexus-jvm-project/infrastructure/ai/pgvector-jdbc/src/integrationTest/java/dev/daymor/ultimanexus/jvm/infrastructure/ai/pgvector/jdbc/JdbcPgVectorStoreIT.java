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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc;

import java.time.Instant;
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

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddedDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testcontainers integration test proving the JDBC pgvector store against a
 * real PostgreSQL with the vector extension.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// One test per behaviour of the store, sharing one container.
@SuppressWarnings("PMD.TooManyMethods")
class JdbcPgVectorStoreIT {

    /** PostgreSQL with pgvector, shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    /** A document text. */
    private static final String CAR = "car";

    /** A document text. */
    private static final String CAT = "cat";

    /** A document text. */
    private static final String KITTEN = "kitten";

    /** The similarity floor. */
    private static final double FLOOR = 0.5;

    /** The table under test. */
    private static final String TABLE = "it_vectors";

    /** The model of the store under test. */
    private static final String MODEL = "model-a";

    /** The dimension of the fake embeddings. */
    private static final int DIMENSION = 3;

    /** Another model. */
    private static final String OTHER_MODEL = "model-b";

    /** A metadata key. */
    private static final String TEXT_VERSION = "textVersion";

    /** A metadata key. */
    private static final String KIND = "kind";

    /** A metadata value. */
    private static final String TRACK = "track";

    /** A metadata value. */
    private static final String IMPORT = "import";

    /** The number of stored documents in the listing tests. */
    private static final int THREE = 3;

    /** The number of hits asked for. */
    private static final int TOP_K = 2;

    /** A metadata key. */
    private static final String OWNER = "owner";

    /** An owner. */
    private static final String ALICE = "alice";

    /** Another owner. */
    private static final String BOB = "bob";

    /** The angle the rows are spread over, a quarter turn. */
    private static final double ARC = Math.PI / 2;

    /** Every tenth row belongs to the owner, the rest to someone else. */
    private static final int EVERY_TENTH = 10;

    /** How many hits the starving search asks for. */
    private static final int WANTED = 10;

    /** How many rows another owner crowds the neighbourhood with. */
    private static final int CROWD = 400;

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

    @BeforeEach
    void setUp() {

        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        final PgVectorSettings settings
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL);
        new JdbcPgVectorSchemaInitializer(dataSource, settings).afterSingletonsInstantiated();
        new JdbcTemplate(dataSource).update("DELETE FROM " + TABLE);
        store = new JdbcPgVectorStore(dataSource, settings, new FakeEmbeddings());
    }

    @Test
    void shouldRankOnlyAmongTheRowsThatMeetTheFilterWhenSearching() {

        store.add(List.of(new VectorDocument("t", CAT, Map.of(OWNER, ALICE)),
            new VectorDocument("k", KITTEN, Map.of(OWNER, BOB)), new VectorDocument("c", CAR, Map.of(OWNER, ALICE))));

        final List<VectorDocument> hits = store.search(VectorQuery.of(CAT, TOP_K).withFilter(mine(ALICE)));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("t", "c");
    }

    @Test
    void shouldKeepFilteredSearchFullWhenOtherOwnersFillTheNeighbourhood() {

        final List<EmbeddedDocument> crowd = new ArrayList<>();

        for (int index = 0; index < CROWD; index++) {

            final double angle = index * ARC / CROWD;
            final String owner = ownerOf(index);

            crowd.add(new EmbeddedDocument(new VectorDocument("row-" + index, CAT, Map.of(OWNER, owner)), new float[] {
                (float) Math.cos(angle), (float) Math.sin(angle), 0.0F
            }));
        }
        store.addEmbedded(MODEL, crowd);

        final List<VectorDocument> hits = indexOnly().searchByVector(new float[] {
            1.0F, 0.0F, 0.0F
        }, WANTED, 0.0, mine(ALICE));

        assertThat(hits).hasSize(WANTED).allSatisfy(hit -> assertThat(hit.metadata()).containsEntry(OWNER, ALICE));
    }

    @Test
    void shouldRankLikeTheTextSearchWhenSearchingByVector() {

        store.add(List.of(VectorDocument.of("c", CAR), VectorDocument.of("k", KITTEN), VectorDocument.of("t", CAT)));

        final List<VectorDocument> byText = store.search(VectorQuery.of(CAT, TOP_K));
        final List<VectorDocument> byVector = store.searchByVector(new float[] {
            1.0F, 0.0F, 0.0F
        }, TOP_K, 0.0, MetadataFilter.none());

        assertThat(byVector).isEqualTo(byText);
    }

    @Test
    void shouldRefuseWrongDimensionWhenSearchingByVector() {

        assertThatThrownBy(() -> store.searchByVector(new float[] {
            1.0F, 0.0F
        }, 1, 0.0, MetadataFilter.none())).isInstanceOf(AiClientException.class);
    }

    /**
     * A store whose connections cannot plan anything but the HNSW index, so the filter is applied after the scan.
     *
     * @return the store.
     */
    private JdbcPgVectorStore indexOnly() {

        final PGSimpleDataSource indexed = new PGSimpleDataSource();
        indexed.setUrl(POSTGRES.getJdbcUrl());
        indexed.setUser(POSTGRES.getUsername());
        indexed.setPassword(POSTGRES.getPassword());
        indexed.setOptions("-c enable_seqscan=off -c enable_sort=off");
        return new JdbcPgVectorStore(indexed,
            new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL),
            new FakeEmbeddings());
    }

    private static String ownerOf(final int index) {

        if (index % EVERY_TENTH == 0) {

            return ALICE;
        }
        return BOB;
    }

    private static MetadataFilter mine(final String owner) {

        return MetadataFilter.of(MetadataFilter.Condition.equalTo(OWNER, owner));
    }

    @Test
    void shouldRankNearestFirstAndHonourLimitWhenSearching() {

        store.add(List.of(VectorDocument.of("c", CAR), VectorDocument.of("k", KITTEN), VectorDocument.of("t", CAT)));

        final List<VectorDocument> hits = store.search(VectorQuery.of(CAT, TOP_K));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("t", "k");
        assertThat(hits.getFirst().metadata().get("score")).isEqualTo(1.0);
    }

    @Test
    void shouldReplaceRowWhenIdIsUpsertedAgain() {

        store.add(List.of(new VectorDocument("a", CAT, Map.of("v", 1))));
        store.add(List.of(new VectorDocument("a", CAR, Map.of("v", 2))));

        final List<VectorDocument> hits = store.search(VectorQuery.of(CAR, TOP_K));

        assertThat(hits).hasSize(1);
        assertThat(hits.getFirst().text()).isEqualTo(CAR);
        assertThat(hits.getFirst().metadata()).containsEntry("v", 2);
    }

    @Test
    void shouldDropHitsBelowThresholdWhenSimilarityFloorGiven() {

        store.add(List.of(VectorDocument.of("c", CAR), VectorDocument.of("t", CAT)));

        final List<VectorDocument> hits = store.search(new VectorQuery(CAT, TOP_K, FLOOR));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("t");
    }

    @Test
    void shouldIgnoreRowsOfOtherModelsWhenSearching() {

        store.add(List.of(VectorDocument.of("t", CAT)));
        final PgVectorSettings other
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, OTHER_MODEL);
        new JdbcPgVectorStore(dataSource, other, new FakeEmbeddings()).add(List.of(VectorDocument.of("k", KITTEN)));

        final List<VectorDocument> hits = store.search(VectorQuery.of(CAT, TOP_K));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("t");
    }

    @Test
    void shouldRemoveDocumentWhenDeleted() {

        store.add(List.of(VectorDocument.of("t", CAT), VectorDocument.of("c", CAR)));

        store.delete(null, List.of("t", "missing"));

        assertThat(store.search(VectorQuery.of(CAT, TOP_K))).extracting(VectorDocument::id).containsExactly("c");
    }

    @Test
    void shouldFailWhenEmbeddingDimensionMismatchesTable() {

        assertThatThrownBy(() -> store.add(List.of(VectorDocument.of("w", "wrong"))))
            .isInstanceOf(AiClientException.class)
            .hasMessageContaining("2 dimensions");
    }

    @Test
    void shouldListAndCountIdsByMetadataWhenFilterGiven() {

        store.add(List.of(new VectorDocument("a", CAT, Map.of(TEXT_VERSION, 1, KIND, TRACK)),
            new VectorDocument("b", CAR, Map.of(TEXT_VERSION, 2, KIND, TRACK)),
            new VectorDocument("c", KITTEN, Map.of(KIND, "album"))));

        assertThat(store.ids(MetadataFilter.none())).containsExactly("a", "b", "c");
        assertThat(store.count(MetadataFilter.none())).isEqualTo(THREE);
        assertThat(store.ids(MetadataFilter.of(MetadataFilter.Condition.equalTo(KIND, TRACK)))).containsExactly("a",
            "b");
        assertThat(store.ids(MetadataFilter.of(MetadataFilter.Condition.notEquals(TEXT_VERSION, "2"))))
            .containsExactly("a", "c");
        assertThat(store.count(MetadataFilter.of(MetadataFilter.Condition.missing(TEXT_VERSION)))).isEqualTo(1);
        assertThat(store.count(MetadataFilter.of(MetadataFilter.Condition.exists(TEXT_VERSION),
            MetadataFilter.Condition.equalTo(KIND, TRACK)))).isEqualTo(2);
    }

    @Test
    void shouldPageIdsAfterTheLastOneAndReadTheMetadataOfStoredIdsOnly() {

        store.add(List.of(new VectorDocument("a", CAT, Map.of(KIND, TRACK, TEXT_VERSION, 1)),
            new VectorDocument("b", CAR, Map.of(KIND, TRACK)), new VectorDocument("c", KITTEN, Map.of(KIND, TRACK)),
            new VectorDocument("d", CAT, Map.of(KIND, IMPORT))));
        final MetadataFilter tracks = MetadataFilter.of(MetadataFilter.Condition.equalTo(KIND, TRACK));

        final List<String> first = store.ids(tracks, null, 2);
        final List<String> second = store.ids(tracks, first.getLast(), 2);
        final Map<String, Map<String, Object>> stamps = store.metadata(null, List.of("a", "d", "absent"));

        assertThat(first).containsExactly("a", "b");
        assertThat(second).containsExactly("c");
        assertThat(store.ids(tracks, second.getLast(), 2)).isEmpty();
        assertThat(stamps).containsOnlyKeys("a", "d");
        assertThat(stamps.get("a")).containsEntry(KIND, TRACK).containsEntry(TEXT_VERSION, 1);
        assertThat(store.metadata(null, List.of())).isEmpty();
        assertThatThrownBy(() -> store.ids(tracks, null, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReadOnlyTheRowsOfItsOwnModelWhenReadingMetadata() {

        store.add(List.of(new VectorDocument("a", CAT, Map.of(KIND, TRACK))));
        final JdbcPgVectorStore other = new JdbcPgVectorStore(dataSource,
            new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, OTHER_MODEL),
            new FakeEmbeddings());

        assertThat(other.metadata(null, List.of("a"))).isEmpty();
        assertThat(other.ids(MetadataFilter.none(), null, 1)).isEmpty();
    }

    @Test
    void shouldNotInjectSqlWhenMetadataKeyIsHostile() {

        store.add(List.of(new VectorDocument("a", CAT, Map.of(KIND, TRACK))));

        assertThat(store.count(MetadataFilter.of(MetadataFilter.Condition.equalTo("kind') OR ('1'='1", "x")))).isZero();
        assertThat(store.count(MetadataFilter.none())).isOne();
    }

    @Test
    void shouldCountOnlyTheStoreModelWhenOtherModelsExist() {

        store.add(List.of(VectorDocument.of("t", CAT)));
        final PgVectorSettings other
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, OTHER_MODEL);
        new JdbcPgVectorStore(dataSource, other, new FakeEmbeddings()).add(List.of(VectorDocument.of("k", KITTEN)));

        assertThat(store.ids(MetadataFilter.none())).containsExactly("t");
    }

    @Test
    void shouldStorePrecomputedVectorsWithoutEmbeddingWhenAddEmbedded() {

        store.addEmbedded(MODEL,
            List.of(new EmbeddedDocument(new VectorDocument("p", "never embedded", Map.of(KIND, IMPORT)), new float[] {
                1.0F, 0.0F, 0.0F
            }), new EmbeddedDocument(VectorDocument.of("q", "other"), new float[] {
                0.0F, 1.0F, 0.0F
            })));

        final List<VectorDocument> hits = store.search(VectorQuery.of(CAT, 1));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("p");
        assertThat(hits.getFirst().metadata()).containsEntry(KIND, IMPORT);
        assertThat(store.count(MetadataFilter.none())).isEqualTo(2);
    }

    @Test
    void shouldRefuseVectorsWhenModelDiffersOrDimensionWrong() {

        final EmbeddedDocument row = new EmbeddedDocument(VectorDocument.of("p", CAT), new float[] {
            1.0F, 0.0F, 0.0F
        });

        assertThatThrownBy(() -> store.addEmbedded(OTHER_MODEL, List.of(row))).isInstanceOf(AiClientException.class)
            .hasMessageContaining(OTHER_MODEL);
        assertThatThrownBy(() -> store.addEmbedded(MODEL, List.of(new EmbeddedDocument(row.document(), new float[] {
            1.0F
        })))).isInstanceOf(AiClientException.class).hasMessageContaining("1 dimensions");
    }

    @Test
    void shouldPropagateRefusalsUnwrappedWhenEmbedderRefuses() {

        final QuotaExhausted quota = new QuotaExhausted("spent", Instant.parse("2030-01-01T00:00:00Z"));
        final AiUnavailable unavailable = new AiUnavailable("down");
        final PgVectorSettings settings
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL);
        final JdbcPgVectorStore quotaStore = new JdbcPgVectorStore(dataSource, settings, text -> {

            throw quota;
        });
        final JdbcPgVectorStore downStore = new JdbcPgVectorStore(dataSource, settings, text -> {

            throw unavailable;
        });

        assertThatThrownBy(() -> quotaStore.add(List.of(VectorDocument.of("x", CAT)))).isSameAs(quota);
        assertThatThrownBy(() -> downStore.search(VectorQuery.of(CAT, 1))).isSameAs(unavailable);
    }
}
