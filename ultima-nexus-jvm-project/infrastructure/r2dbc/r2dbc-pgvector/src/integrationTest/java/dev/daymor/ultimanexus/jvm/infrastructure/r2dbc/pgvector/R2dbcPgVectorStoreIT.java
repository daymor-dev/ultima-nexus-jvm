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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.Option;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddedDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testcontainers integration test proving the R2DBC pgvector store against a
 * real PostgreSQL with the vector extension.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// One test per behaviour of the store, sharing one container.
@SuppressWarnings("PMD.TooManyMethods")
class R2dbcPgVectorStoreIT {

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

    /** How long a blocking read of a publisher may take. */
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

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

    /** The connection factory over the container. */
    private ConnectionFactory connectionFactory;

    /** The store under test. */
    private R2dbcPgVectorStore store;

    /** The catalog under test. */
    private R2dbcPgVectorCatalog catalog;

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

        connectionFactory = factory(Map.of());
        final PgVectorSettings settings
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL);
        new R2dbcPgVectorSchemaInitializer(connectionFactory, settings).afterSingletonsInstantiated();
        DatabaseClient.create(connectionFactory).sql("DELETE FROM " + TABLE).fetch().rowsUpdated().block(TIMEOUT);
        store = new R2dbcPgVectorStore(connectionFactory, settings, embeddings());
        catalog = new R2dbcPgVectorCatalog(connectionFactory, settings);
    }

    /**
     * Connects to the container.
     *
     * @param  sessionOptions the PostgreSQL session settings every connection starts with.
     * @return                the connection factory.
     */
    private static ConnectionFactory factory(final Map<String, String> sessionOptions) {

        return ConnectionFactories.get(ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.DRIVER, "postgresql")
            .option(ConnectionFactoryOptions.HOST, POSTGRES.getHost())
            .option(ConnectionFactoryOptions.PORT, POSTGRES.getFirstMappedPort())
            .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
            .option(ConnectionFactoryOptions.DATABASE, POSTGRES.getDatabaseName())
            .option(Option.valueOf("options"), sessionOptions)
            .build());
    }

    /**
     * A store whose connections cannot plan anything but the HNSW index, so the filter is applied after the scan.
     *
     * @return the store.
     */
    private R2dbcPgVectorStore indexOnly() {

        return new R2dbcPgVectorStore(factory(Map.of("enable_seqscan", "off", "enable_sort", "off")),
            new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL), embeddings());
    }

    private static ReactiveEmbeddingPort embeddings() {

        final FakeEmbeddings fake = new FakeEmbeddings();
        return (model, texts) -> ReactorFlow.toFlow(Mono.just(fake.embedAll(model, texts)));
    }

    private void add(final VectorDocument... documents) {

        ReactorFlow.toMono(store.add(List.of(documents))).block(TIMEOUT);
    }

    private List<VectorDocument> search(final VectorQuery query) {

        return ReactorFlow.toMono(store.search(query)).block(TIMEOUT);
    }

    @Test
    void shouldRankOnlyAmongTheRowsThatMeetTheFilterWhenSearching() {

        add(new VectorDocument("t", CAT, Map.of(OWNER, ALICE)), new VectorDocument("k", KITTEN, Map.of(OWNER, BOB)),
            new VectorDocument("c", CAR, Map.of(OWNER, ALICE)));

        final List<VectorDocument> hits = search(VectorQuery.of(CAT, TOP_K).withFilter(mine(ALICE)));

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
        ReactorFlow.toMono(store.addEmbedded(MODEL, crowd)).block(TIMEOUT);

        final List<VectorDocument> hits = ReactorFlow.toMono(indexOnly().searchByVector(new float[] {
            1.0F, 0.0F, 0.0F
        }, WANTED, 0.0, mine(ALICE))).block(TIMEOUT);

        assertThat(hits).hasSize(WANTED).allSatisfy(hit -> assertThat(hit.metadata()).containsEntry(OWNER, ALICE));
    }

    @Test
    void shouldRankLikeTheTextSearchWhenSearchingByVector() {

        add(VectorDocument.of("c", CAR), VectorDocument.of("k", KITTEN), VectorDocument.of("t", CAT));

        final List<VectorDocument> byText = search(VectorQuery.of(CAT, TOP_K));
        final List<VectorDocument> byVector = ReactorFlow.toMono(store.searchByVector(new float[] {
            1.0F, 0.0F, 0.0F
        }, TOP_K, 0.0, MetadataFilter.none())).block(TIMEOUT);

        assertThat(byVector).isEqualTo(byText);
    }

    @Test
    void shouldRefuseWrongDimensionWhenSearchingByVector() {

        assertThatThrownBy(() -> ReactorFlow.toMono(store.searchByVector(new float[] {
            1.0F, 0.0F
        }, 1, 0.0, MetadataFilter.none())).block(TIMEOUT)).isInstanceOf(AiClientException.class);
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

        add(VectorDocument.of("c", CAR), VectorDocument.of("k", KITTEN), VectorDocument.of("t", CAT));

        final List<VectorDocument> hits = search(VectorQuery.of(CAT, TOP_K));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("t", "k");
        assertThat(hits.getFirst().metadata().get("score")).isEqualTo(1.0);
    }

    @Test
    void shouldReplaceRowWhenIdIsUpsertedAgain() {

        add(new VectorDocument("a", CAT, Map.of("v", 1)));
        add(new VectorDocument("a", CAR, Map.of("v", 2)));

        final List<VectorDocument> hits = search(VectorQuery.of(CAR, TOP_K));

        assertThat(hits).hasSize(1);
        assertThat(hits.getFirst().text()).isEqualTo(CAR);
        assertThat(hits.getFirst().metadata()).containsEntry("v", 2);
    }

    @Test
    void shouldDropHitsBelowThresholdWhenSimilarityFloorGiven() {

        add(VectorDocument.of("c", CAR), VectorDocument.of("t", CAT));

        assertThat(search(new VectorQuery(CAT, TOP_K, FLOOR))).extracting(VectorDocument::id).containsExactly("t");
    }

    @Test
    void shouldIgnoreRowsOfOtherModelsWhenSearching() {

        add(VectorDocument.of("t", CAT));
        final PgVectorSettings other
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, OTHER_MODEL);
        ReactorFlow
            .toMono(new R2dbcPgVectorStore(connectionFactory, other, embeddings())
                .add(List.of(VectorDocument.of("k", KITTEN))))
            .block(TIMEOUT);

        assertThat(search(VectorQuery.of(CAT, TOP_K))).extracting(VectorDocument::id).containsExactly("t");
    }

    @Test
    void shouldRemoveDocumentWhenDeleted() {

        add(VectorDocument.of("t", CAT), VectorDocument.of("c", CAR));

        ReactorFlow.toMono(store.delete(null, List.of("t", "missing"))).block(TIMEOUT);

        assertThat(search(VectorQuery.of(CAT, TOP_K))).extracting(VectorDocument::id).containsExactly("c");
    }

    @Test
    void shouldFailWhenEmbeddingDimensionMismatchesTable() {

        assertThatThrownBy(() -> add(VectorDocument.of("w", "wrong"))).isInstanceOf(AiClientException.class)
            .hasMessageContaining("2 dimensions");
    }

    private List<String> ids(final MetadataFilter filter) {

        return ReactorFlow.toMono(catalog.ids(filter)).block(TIMEOUT);
    }

    private long count(final MetadataFilter filter) {

        return ReactorFlow.toMono(catalog.count(filter)).block(TIMEOUT);
    }

    @Test
    void shouldListAndCountIdsByMetadataWhenFilterGiven() {

        add(new VectorDocument("a", CAT, Map.of(TEXT_VERSION, 1, KIND, TRACK)),
            new VectorDocument("b", CAR, Map.of(TEXT_VERSION, 2, KIND, TRACK)),
            new VectorDocument("c", KITTEN, Map.of(KIND, "album")));

        assertThat(ids(MetadataFilter.none())).containsExactly("a", "b", "c");
        assertThat(count(MetadataFilter.none())).isEqualTo(THREE);
        assertThat(ids(MetadataFilter.of(MetadataFilter.Condition.equalTo(KIND, TRACK)))).containsExactly("a", "b");
        assertThat(ids(MetadataFilter.of(MetadataFilter.Condition.notEquals(TEXT_VERSION, "2")))).containsExactly("a",
            "c");
        assertThat(count(MetadataFilter.of(MetadataFilter.Condition.missing(TEXT_VERSION)))).isEqualTo(1);
        assertThat(count(MetadataFilter.of(MetadataFilter.Condition.exists(TEXT_VERSION),
            MetadataFilter.Condition.equalTo(KIND, TRACK)))).isEqualTo(2);
    }

    @Test
    void shouldPageIdsAfterTheLastOneAndReadTheMetadataOfStoredIdsOnly() {

        add(new VectorDocument("a", CAT, Map.of(KIND, TRACK, TEXT_VERSION, 1)),
            new VectorDocument("b", CAR, Map.of(KIND, TRACK)), new VectorDocument("c", KITTEN, Map.of(KIND, TRACK)),
            new VectorDocument("d", CAT, Map.of(KIND, IMPORT)));
        final MetadataFilter tracks = MetadataFilter.of(MetadataFilter.Condition.equalTo(KIND, TRACK));

        final List<String> first = ReactorFlow.toMono(catalog.ids(tracks, null, 2)).block(TIMEOUT);
        final List<String> second = ReactorFlow.toMono(catalog.ids(tracks, first.getLast(), 2)).block(TIMEOUT);
        final List<String> last = ReactorFlow.toMono(catalog.ids(tracks, second.getLast(), 2)).block(TIMEOUT);
        final Map<String, Map<String, Object>> stamps
            = ReactorFlow.toMono(catalog.metadata(null, List.of("a", "d", "absent"))).block(TIMEOUT);

        assertThat(first).containsExactly("a", "b");
        assertThat(second).containsExactly("c");
        assertThat(last).isEmpty();
        assertThat(stamps).containsOnlyKeys("a", "d");
        assertThat(stamps.get("a")).containsEntry(KIND, TRACK).containsEntry(TEXT_VERSION, 1);
        assertThat(ReactorFlow.toMono(catalog.metadata(null, List.of())).block(TIMEOUT)).isEmpty();
    }

    @Test
    void shouldReadOnlyTheRowsOfItsOwnModelWhenReadingMetadata() {

        add(new VectorDocument("a", CAT, Map.of(KIND, TRACK)));
        final R2dbcPgVectorCatalog other = new R2dbcPgVectorCatalog(connectionFactory,
            new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, OTHER_MODEL));

        assertThat(ReactorFlow.toMono(other.metadata(null, List.of("a"))).block(TIMEOUT)).isEmpty();
        assertThat(ReactorFlow.toMono(other.ids(MetadataFilter.none(), null, 1)).block(TIMEOUT)).isEmpty();
    }

    @Test
    void shouldSignalTheArgumentErrorWhenPageIsOutOfBounds() {

        assertThatThrownBy(() -> ReactorFlow.toMono(catalog.ids(MetadataFilter.none(), null, 0)).block(TIMEOUT))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNotInjectSqlWhenMetadataKeyIsHostile() {

        add(new VectorDocument("a", CAT, Map.of(KIND, TRACK)));

        assertThat(count(MetadataFilter.of(MetadataFilter.Condition.equalTo("kind') OR ('1'='1", "x")))).isZero();
        assertThat(count(MetadataFilter.none())).isOne();
    }

    @Test
    void shouldStorePrecomputedVectorsWithoutEmbeddingWhenAddEmbedded() {

        ReactorFlow.toMono(store.addEmbedded(MODEL,
            List.of(new EmbeddedDocument(new VectorDocument("p", "never embedded", Map.of(KIND, IMPORT)), new float[] {
                1.0F, 0.0F, 0.0F
            }), new EmbeddedDocument(VectorDocument.of("q", "other"), new float[] {
                0.0F, 1.0F, 0.0F
            })))).block(TIMEOUT);

        final List<VectorDocument> hits = search(VectorQuery.of(CAT, 1));

        assertThat(hits).extracting(VectorDocument::id).containsExactly("p");
        assertThat(hits.getFirst().metadata()).containsEntry(KIND, IMPORT);
        assertThat(count(MetadataFilter.none())).isEqualTo(2);
    }

    @Test
    void shouldRefuseVectorsWhenModelDiffersOrDimensionWrong() {

        final EmbeddedDocument row = new EmbeddedDocument(VectorDocument.of("p", CAT), new float[] {
            1.0F, 0.0F, 0.0F
        });

        assertThatThrownBy(() -> ReactorFlow.toMono(store.addEmbedded(OTHER_MODEL, List.of(row))).block(TIMEOUT))
            .isInstanceOf(AiClientException.class)
            .hasMessageContaining(OTHER_MODEL);
        assertThatThrownBy(
            () -> ReactorFlow.toMono(store.addEmbedded(MODEL, List.of(new EmbeddedDocument(row.document(), new float[] {
                1.0F
            })))).block(TIMEOUT)).isInstanceOf(AiClientException.class).hasMessageContaining("1 dimensions");
    }

    @Test
    void shouldPropagateRefusalsUnwrappedWhenEmbedderRefuses() {

        final QuotaExhausted quota = new QuotaExhausted("spent", Instant.parse("2030-01-01T00:00:00Z"));
        final AiUnavailable unavailable = new AiUnavailable("down");
        final PgVectorSettings settings
            = new PgVectorSettings(TABLE, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, MODEL);
        final R2dbcPgVectorStore quotaStore = new R2dbcPgVectorStore(connectionFactory, settings,
            (model, texts) -> ReactorFlow.toFlow(Mono.error(quota)));
        final R2dbcPgVectorStore downStore = new R2dbcPgVectorStore(connectionFactory, settings,
            (model, texts) -> ReactorFlow.toFlow(Mono.error(unavailable)));

        assertThatThrownBy(
            () -> ReactorFlow.toMono(quotaStore.add(List.of(VectorDocument.of("x", CAT)))).block(TIMEOUT))
            .isSameAs(quota);
        assertThatThrownBy(() -> ReactorFlow.toMono(downStore.search(VectorQuery.of(CAT, 1))).block(TIMEOUT))
            .isSameAs(unavailable);
    }
}
