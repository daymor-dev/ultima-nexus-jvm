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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorCatalog;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * The indexer against a real PostgreSQL with pgvector: a table of notes read with SQL, the R2DBC vector store and its
 * catalog, and an embedding model that counts its requests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddingIndexerIT {

    /** The database. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
        DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    /** The vector table. */
    private static final String VECTORS = "it_index_vectors";

    /** The collection name. */
    private static final String NAME = "notes";

    /** The start of a delete. */
    private static final String DELETE = "DELETE FROM ";

    /** The start of an update of a note. */
    private static final String UPDATE = "UPDATE " + NoteTable.TABLE;

    /** The second embedding model. */
    private static final String MODEL_B = "model-b";

    /** The third component of every fake vector. */
    private static final float HALF = 0.5F;

    /** The first embedding model. */
    private static final String MODEL_A = "model-a";

    /** The dimension of the fake vectors. */
    private static final int DIMENSION = 3;

    /** The rows per scan page and per batch, small so several pages and batches are crossed. */
    private static final int SMALL = 2;

    /** The notes of the fixture. */
    private static final int NOTES = 5;

    /** The batches the notes fill. */
    private static final int BATCHES = 3;

    /** The notes left once two are deleted or emptied. */
    private static final int LEFT = 3;

    /** The longest wait on the database. */
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** The connection factory. */
    private static ConnectionFactory connections;

    /** The reactive client. */
    private DatabaseClient client;

    /** The embedding requests made. */
    private final AtomicInteger requests = new AtomicInteger();

    /** The refusal the next embedding request signals. */
    private final AtomicReference<@Nullable RuntimeException> refusal = new AtomicReference<>();

    /** The jobs the indexer queued and that did not run yet. */
    private final List<Job> waiting = new ArrayList<>();

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
        connections = ConnectionFactories.get(ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.DRIVER, "postgresql")
            .option(ConnectionFactoryOptions.HOST, POSTGRES.getHost())
            .option(ConnectionFactoryOptions.PORT, POSTGRES.getFirstMappedPort())
            .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
            .option(ConnectionFactoryOptions.DATABASE, POSTGRES.getDatabaseName())
            .build());
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        client = DatabaseClient.create(connections);
        sql("CREATE TABLE IF NOT EXISTS "
            + NoteTable.TABLE
            + " (id text PRIMARY KEY, version int NOT NULL, body text "
            + "NOT NULL)");
        sql(DELETE + NoteTable.TABLE);
        new R2dbcPgVectorSchemaInitializer(connections, settings(MODEL_A)).afterSingletonsInstantiated();
        sql(DELETE + VECTORS);

        for (int index = 0; index < NOTES; index++) {

            sql("INSERT INTO " + NoteTable.TABLE + " VALUES ('n" + index + "', 1, 'rain note " + index + "')");
        }
    }

    private void sql(final String statement) {

        client.sql(statement).fetch().rowsUpdated().block(TIMEOUT);
    }

    private static PgVectorSettings settings(final String model) {

        return new PgVectorSettings(VECTORS, DIMENSION, PgVectorMetric.COSINE, PgVectorIndexType.HNSW, model);
    }

    private ReactiveEmbeddingPort model() {

        return (name, texts) -> ReactorFlow.toFlow(Mono.defer(() -> {

            requests.incrementAndGet();

            final RuntimeException refused = refusal.getAndSet(null);

            if (refused != null) {

                return Mono.error(refused);
            }
            return Mono.just(AiResponse.unmetered(texts.stream().map(text -> new float[] {
                1.0F, text.length(), HALF
            }).toList()));
        }));
    }

    private EmbeddingIndexer indexer(final String model) {

        final ReactiveJobQueuePort queue = mock(ReactiveJobQueuePort.class);

        given(queue.enqueue(any())).willAnswer(call -> {

            final JobRequest request = call.getArgument(0);
            final Job job = new Job(Integer.toString(waiting.size()), request, JobState.PENDING, 0, null, Instant.EPOCH,
                Instant.EPOCH);

            waiting.add(job);
            return ReactorFlow.toFlow(Mono.just(job));
        });
        return new EmbeddingIndexer(
            List.of(new NoteTable(client, EmbeddingDefinition.of(NAME, 1).withBatchSize(SMALL).withPageSize(SMALL))),
            new R2dbcPgVectorStore(connections, settings(model), model()),
            new R2dbcPgVectorCatalog(connections, settings(model)), queue, () -> Mono.just(IndexAllowance.unlimited()),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), EmbeddingIndexObserver.NONE);
    }

    private void drain(final EmbeddingIndexer indexer) {

        while (!waiting.isEmpty()) {

            indexer.run(waiting.removeFirst()).block(TIMEOUT);
        }
    }

    private void indexAll(final EmbeddingIndexer indexer) {

        indexer.sweep(NAME).block(TIMEOUT);
        drain(indexer);
    }

    private IndexStatus status(final EmbeddingIndexer indexer) {

        return indexer.status(NAME).block(TIMEOUT);
    }

    private long stored(final String model) {

        return ReactorFlow
            .toMono(new R2dbcPgVectorCatalog(connections, settings(model))
                .count(MetadataFilter.of(MetadataFilter.Condition.equalTo(EmbeddingSource.COLLECTION_KEY, NAME))))
            .block(TIMEOUT);
    }

    @Test
    void shouldEmbedNewRowsAcrossPagesAndBatchesWhenSwept() {

        final EmbeddingIndexer indexer = indexer(MODEL_A);

        indexAll(indexer);

        assertThat(status(indexer)).isEqualTo(new IndexStatus(NAME, NOTES, NOTES, 0, 0));
        assertThat(requests.get()).isEqualTo(BATCHES);
        assertThat(stored(MODEL_A)).isEqualTo(NOTES);
    }

    @Test
    void shouldEmbedChangedRowAgainAndRemoveDeletedOrEmptiedRows() {

        final EmbeddingIndexer indexer = indexer(MODEL_A);
        indexAll(indexer);
        sql(UPDATE + " SET version = 2, body = 'sunny now' WHERE id = 'n1'");
        sql(DELETE + NoteTable.TABLE + " WHERE id = 'n2'");
        sql(UPDATE + " SET version = 2, body = '' WHERE id = 'n3'");

        assertThat(status(indexer)).isEqualTo(new IndexStatus(NAME, LEFT, 2, 1, 0));

        final IndexSweep sweep = indexer.sweep(NAME).block(TIMEOUT);
        drain(indexer);

        assertThat(sweep.removed()).isEqualTo(2);
        assertThat(sweep.items()).isOne();
        assertThat(status(indexer)).isEqualTo(new IndexStatus(NAME, LEFT, LEFT, 0, 0));
        assertThat(stored(MODEL_A)).isEqualTo(LEFT);
    }

    @Test
    void shouldEmbedEveryRowAgainUnderNewModelAndLeaveTheOldModelsVectorsUnread() {

        indexAll(indexer(MODEL_A));
        final EmbeddingIndexer switched = indexer(MODEL_B);

        assertThat(status(switched).pending()).isEqualTo(NOTES);

        indexAll(switched);

        assertThat(status(switched).current()).isEqualTo(NOTES);
        assertThat(stored(MODEL_B)).isEqualTo(NOTES);
    }

    @Test
    void shouldRetryAtTheResumeInstantAndResumeWhenTheQuotaIsSpentMidRun() {

        final EmbeddingIndexer indexer = indexer(MODEL_A);
        indexer.sweep(NAME).block(TIMEOUT);
        indexer.run(waiting.removeFirst()).block(TIMEOUT);
        refusal.set(new QuotaExhausted("rpd", RESUME));
        final Job refused = waiting.removeFirst();

        assertThatThrownBy(() -> indexer.run(refused).block(TIMEOUT)).isInstanceOf(JobRetryAtException.class);
        assertThat(status(indexer)).isEqualTo(new IndexStatus(NAME, NOTES, 2, LEFT, 0));

        indexer.run(refused).block(TIMEOUT);
        drain(indexer);

        assertThat(status(indexer).current()).isEqualTo(NOTES);
    }
}
