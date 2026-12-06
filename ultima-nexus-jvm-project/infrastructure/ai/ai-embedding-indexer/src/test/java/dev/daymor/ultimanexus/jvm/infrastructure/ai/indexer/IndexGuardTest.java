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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * What the indexer refuses or protects: another collection's vector, the reserved metadata, the text bounds and a
 * payload no sweep wrote.
 */
@DisplayName("EmbeddingIndexer guards")
class IndexGuardTest {

    /** A row. */
    private static final String FIRST = "a";

    /** The first version of a row. */
    private static final String V1 = "v1";

    /** The most characters embedded per text in this fixture. */
    private static final int MAX_CHARS = 5;

    /** A text. */
    private static final String RAIN = "rain";

    /** The payload of a batch of the first row. */
    private static final String ONE_A = "1|a";

    /** More rows than one run of the fixture may queue. */
    private static final int TOO_MANY = 11;

    /** A cut that falls inside a surrogate pair. */
    private static final int SURROGATE_CUT = 3;

    /** The fixture. */
    private final Fixture fixture
        = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withBatchSize(2).withMaxTextChars(MAX_CHARS));

    private static Job job(final String key, final String payload) {

        return new Job("1", JobRequest.of(EmbeddingIndexer.JOB_KIND, key, payload), JobState.RUNNING, 1, null,
            Instant.EPOCH, Instant.EPOCH);
    }

    @Test
    @DisplayName("should leave alone and count as a conflict a row whose identifier holds another collection's vector")
    void shouldNotOverwriteVectorOfAnotherCollection() {

        fixture.vectors().putForeign(FIRST, Map.of(EmbeddingSource.COLLECTION_KEY, "tracks"));
        fixture.source().put(FIRST, V1, RAIN);

        final IndexSweep sweep = fixture.sweep();
        fixture.indexer().run(job(Fixture.NAME, ONE_A)).block();

        assertThat(sweep.reason()).isEqualTo(IndexSweep.Reason.NOTHING_PENDING);
        assertThat(fixture.vectors().requests()).isEmpty();
        assertThat(fixture.status()).isEqualTo(new IndexStatus(Fixture.NAME, 1, 0, 0, 1));
    }

    @Test
    @DisplayName("should take over a vector stored before the indexer managed the collection")
    void shouldEmbedAgainVectorWithoutCollectionKey() {

        fixture.vectors().putForeign(FIRST, Map.of("textVersion", "e1"));
        fixture.source().put(FIRST, V1, RAIN);

        fixture.sweep();
        fixture.drain();

        assertThat(fixture.vectors().documents().get(FIRST).metadata()).containsEntry(EmbeddingSource.COLLECTION_KEY,
            Fixture.NAME);
    }

    @Test
    @DisplayName("should refuse a batch whose source writes a reserved metadata key, before anything is sent")
    void shouldRefuseReservedMetadataKey() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.source().extraMetadata(Map.of(EmbeddingSource.VERSION_KEY, "forged"));

        assertThatThrownBy(() -> fixture.indexer().run(job(Fixture.NAME, ONE_A)).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThat(fixture.vectors().requests()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a metadata value longer than its bound")
    void shouldRefuseOversizedMetadataValue() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.source().extraMetadata(Map.of("owner", "x".repeat(IndexedDocuments.MAX_METADATA_VALUE + 1)));

        assertThatThrownBy(() -> fixture.indexer().run(job(Fixture.NAME, ONE_A)).block())
            .isInstanceOf(NonRetryableJobException.class);
    }

    @Test
    @DisplayName("should cut a long text and never embed a blank one")
    void shouldCutLongTextAndSkipBlankText() {

        fixture.source().put(FIRST, V1, "a long text");
        fixture.source().put("b", V1, "   ");

        fixture.indexer().run(job(Fixture.NAME, "1|a,b")).block();

        assertThat(fixture.vectors().requests()).containsExactly(List.of("a lon"));
        assertThat(IndexedDocuments.cut("ab😀", SURROGATE_CUT)).isEqualTo("ab");
    }

    @Test
    @DisplayName("should refuse without retry a payload no sweep wrote, or a batch of an unknown collection")
    void shouldRefuseMalformedPayloadOrUnknownCollection() {

        assertThatThrownBy(() -> fixture.indexer().run(job(Fixture.NAME, "x|a")).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> fixture.indexer().run(job(Fixture.NAME, "1|a,b,c")).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> fixture.indexer().run(job(Fixture.NAME, "1|bad id")).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> fixture.indexer().run(job("other", ONE_A)).block())
            .isInstanceOf(NonRetryableJobException.class);
    }

    @Test
    @DisplayName("should refuse two sources with one name, and more rows on demand than one run may queue")
    void shouldRefuseDuplicateNamesAndOversizedRequests() {

        final FakeSource one = new FakeSource(EmbeddingDefinition.of(Fixture.NAME, 1));
        final FakeVectors store = new FakeVectors();

        assertThatThrownBy(() -> new EmbeddingIndexer(List.of(one, one), store, store, new FakeQueue(),
            () -> Mono.just(IndexAllowance.unlimited()), Fixture.CLOCK, EmbeddingIndexObserver.NONE))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> fixture.indexer()
            .index(Fixture.NAME, IntStream.range(0, TOO_MANY).mapToObj(Integer::toString).toList())
            .block()).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should derive the same dedupe key from the same rows in any order, and a new one for other rows")
    void shouldDeriveStableDedupeKey() {

        final IndexBatch batch = new IndexBatch(1, List.of("b", FIRST));

        assertThat(batch.dedupeKey(Fixture.NAME))
            .isEqualTo(new IndexBatch(1, List.of(FIRST, "b")).dedupeKey(Fixture.NAME))
            .startsWith("notes:1:")
            .isNotEqualTo(new IndexBatch(1, List.of(FIRST)).dedupeKey(Fixture.NAME));
        assertThat(IndexBatch.decode(batch.encode(), 2)).isEqualTo(batch);
    }
}
