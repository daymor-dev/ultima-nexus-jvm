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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the semantic-search service: scope, cache, limits and the typed fallbacks.
 *
 * @author Malcolm Rozé
 */
class SemanticSearchServiceTest {

    /** The embedding model of the tests. */
    private static final String MODEL = "model-a";

    /** The owner metadata key. */
    private static final String OWNER = "owner";

    /** The first owner. */
    private static final String ALICE = "alice";

    /** The second owner. */
    private static final String BOB = "bob";

    /** The query the tests ask. */
    private static final String QUERY = "sad songs";

    /** The route segment of the tests' collection. */
    private static final String NOTES = "notes";

    /** The failure message of a missing model. */
    private static final String NO_MODEL = "no model";

    /** The text of the first owner's note. */
    private static final String NOTE_A1 = "note a1";

    /** A similarity every sad row beats. */
    private static final double CLOSE = 0.9;

    /** How far the query leans to the happy side. */
    private static final float LEAN = 0.1F;

    /** A result size far above the cap. */
    private static final int HUGE = 100;

    /** A result size below the floor. */
    private static final int NEGATIVE = -5;

    /** The capacity of the query cache. */
    private static final long CACHE_SIZE = 10;

    /** A query worded differently but meaning the same to the cache. */
    private static final String SAME_QUERY = "  Sad   SONGS ";

    /** The word the first owner stored. */
    private static final String SAD = "sad";

    /** The word the second owner stored. */
    private static final String HAPPY = "happy";

    /** The longest query accepted in these tests. */
    private static final int MAX_QUERY = 20;

    /** The result cap in these tests. */
    private static final int MAX_LIMIT = 3;

    /** The default result size in these tests. */
    private static final int DEFAULT_LIMIT = 2;

    /** The identifier of the first owner's row. */
    private static final String A_1 = "a1";

    /** The identifier of the second owner's row. */
    private static final String B_1 = "b1";

    /** The text of a keyword hit, before the query. */
    private static final String BY_KEYWORD = "by keyword ";

    /** The model and store. */
    private FakeVectors vectors;

    /** The service under test. */
    private SemanticSearchService service;

    private static Principal user(final String name) {

        return () -> name;
    }

    private static SemanticCollection<String> notesCollection() {

        return new SemanticCollection<>() {

            @Override
            public String name() {

                return NOTES;
            }

            @Override
            public Mono<MetadataFilter> scope(final Principal caller) {

                return Mono.justOrEmpty(caller)
                    .map(who -> MetadataFilter.of(MetadataFilter.Condition.equalTo(OWNER, who.getName())));
            }

            @Override
            public Mono<Map<String, String>> visible(final List<String> ids, final Principal caller) {

                return Mono.just(Map.of(A_1, NOTE_A1, "a2", "note a2", "a3", "note a3", B_1, "note b1"))
                    .map(all -> all.entrySet()
                        .stream()
                        .filter(entry -> ids.contains(entry.getKey()) && entry.getKey().startsWith(initial(caller)))
                        .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
            }
        };
    }

    private static String initial(final Principal caller) {

        return caller.getName().substring(0, 1);
    }

    @BeforeEach
    void setUp() {

        vectors = new FakeVectors().word(SAD, 1.0F, 0.0F)
            .word(HAPPY, 0.0F, 1.0F)
            .word(QUERY, 1.0F, LEAN)
            .word("nothing", -1.0F, -1.0F)
            .store(A_1, SAD, Map.of(OWNER, ALICE))
            .store("a2", HAPPY, Map.of(OWNER, ALICE))
            .store("a3", SAD, Map.of(OWNER, ALICE))
            .store(B_1, SAD, Map.of(OWNER, BOB));
        service = new SemanticSearchService(vectors, vectors, vectors,
            new QueryVectorCache(CACHE_SIZE, Duration.ofHours(1)),
            new SemanticSearchSettings(MODEL, MAX_QUERY, DEFAULT_LIMIT, MAX_LIMIT, 0.0));
    }

    @Test
    void shouldRankOnlyTheCallersRowsWhenOtherOwnersHaveCloserOnes() {

        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, null)).assertNext(result -> {

            assertThat(result.mode()).isEqualTo(SemanticSearchResult.SEMANTIC);
            assertThat(result.results()).extracting(SemanticHit::id).containsExactly(A_1, "a3");
            assertThat(result.results().getFirst().score()).isGreaterThan(CLOSE);
        }).verifyComplete();
    }

    @Test
    void shouldServeBothCallersFromOneEmbeddingWhenTheyAskTheSameQuery() {

        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, null))
            .expectNextCount(1)
            .verifyComplete();
        StepVerifier.create(service.search(notesCollection(), user(BOB), SAME_QUERY, null))
            .assertNext(result -> assertThat(result.results()).extracting(SemanticHit::id).containsExactly(B_1))
            .verifyComplete();

        assertThat(vectors.embeddings()).isEqualTo(1);
        assertThat(vectors.texts()).containsExactly(QUERY);
    }

    @Test
    void shouldDropRankedRowTheScopedLookupDoesNotReturn() {

        final SemanticCollection<String> moved = SemanticCollection.of(NOTES,
            caller -> Mono.just(MetadataFilter.none()), (ids, caller) -> Mono.just(Map.of(A_1, NOTE_A1)));

        StepVerifier.create(service.search(moved, user(ALICE), QUERY, null))
            .assertNext(result -> assertThat(result.results()).extracting(SemanticHit::id).containsExactly(A_1))
            .verifyComplete();
    }

    @Test
    void shouldCapTheResultSizeAndDefaultIt() {

        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, HUGE))
            .assertNext(result -> assertThat(result.results()).hasSize(MAX_LIMIT))
            .verifyComplete();
        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, NEGATIVE))
            .assertNext(result -> assertThat(result.results()).hasSize(1))
            .verifyComplete();
    }

    @Test
    void shouldRejectBlankOrTooLongQueryBeforeEmbeddingAnything() {

        StepVerifier.create(service.search(notesCollection(), user(ALICE), "   ", null))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOfSatisfying(QueryRejectedException.class,
                rejected -> assertThat(rejected.code()).isEqualTo(QueryRejectedException.BLANK)))
            .verify();
        StepVerifier.create(service.search(notesCollection(), user(ALICE), "x".repeat(MAX_QUERY + 1), null))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOfSatisfying(QueryRejectedException.class,
                rejected -> assertThat(rejected.code()).isEqualTo(QueryRejectedException.TOO_LONG)))
            .verify();

        assertThat(vectors.embeddings()).isZero();
    }

    @Test
    void shouldDenyCallerTheCollectionRefusesBeforeEmbeddingAnything() {

        StepVerifier.create(service.search(notesCollection(), null, QUERY, null))
            .expectError(SemanticAccessDeniedException.class)
            .verify();

        assertThat(vectors.embeddings()).isZero();
    }

    @Test
    void shouldAnswerUnavailableWhenNoModelIsConfigured() {

        vectors.failWith(new AiUnavailable(NO_MODEL));

        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, null)).assertNext(result -> {

            assertThat(result.mode()).isEqualTo(SemanticSearchResult.UNAVAILABLE);
            assertThat(result.reason()).isEqualTo(SemanticSearchResult.AI_UNAVAILABLE);
            assertThat(result.results()).isEmpty();
        }).verifyComplete();
    }

    @Test
    void shouldAnswerUnavailableWithTheResumeInstantWhenTheQuotaIsSpent() {

        final Instant resume = Instant.parse("2026-11-01T00:00:00Z");
        vectors.failWith(new QuotaExhausted("rpd", resume));

        StepVerifier.create(service.search(notesCollection(), user(ALICE), QUERY, null)).assertNext(result -> {

            assertThat(result.reason()).isEqualTo(SemanticSearchResult.AI_QUOTA_EXHAUSTED);
            assertThat(result.resumeAt()).isEqualTo(resume);
        }).verifyComplete();
    }

    @Test
    void shouldFallBackToTheCollectionsKeywordSearchWhenTheAiCannotAnswer() {

        vectors.failWith(new AiUnavailable(NO_MODEL));
        final SemanticCollection<String> withFallback = new SemanticCollection<>() {

            @Override
            public String name() {

                return NOTES;
            }

            @Override
            public Mono<MetadataFilter> scope(final Principal caller) {

                return Mono.just(MetadataFilter.none());
            }

            @Override
            public Mono<Map<String, String>> visible(final List<String> ids, final Principal caller) {

                return Mono.just(Map.of());
            }

            @Override
            public
                Mono<List<SemanticHit<String>>> keyword(final String query, final int limit, final Principal caller) {

                return Mono.just(List.of(new SemanticHit<>(A_1, null, BY_KEYWORD + query)));
            }
        };

        StepVerifier.create(service.search(withFallback, user(ALICE), SAME_QUERY, null)).assertNext(result -> {

            assertThat(result.mode()).isEqualTo(SemanticSearchResult.KEYWORD_FALLBACK);
            assertThat(result.reason()).isEqualTo(SemanticSearchResult.AI_UNAVAILABLE);
            assertThat(result.results()).extracting(SemanticHit::item).containsExactly(BY_KEYWORD + QUERY);
        }).verifyComplete();
    }

    @Test
    void shouldSayNothingIsEmbeddedWhenTheCallersScopeHoldsNoRows() {

        StepVerifier.create(service.search(notesCollection(), user("carol"), QUERY, null)).assertNext(result -> {

            assertThat(result.mode()).isEqualTo(SemanticSearchResult.UNAVAILABLE);
            assertThat(result.reason()).isEqualTo(SemanticSearchResult.NOTHING_EMBEDDED);
        }).verifyComplete();
    }

    @Test
    void shouldAnswerSwitchedOffWithoutEmbeddingWhenTheCollectionIsOff() {

        final SemanticCollection<String> off = new SemanticCollection<>() {

            @Override
            public String name() {

                return NOTES;
            }

            @Override
            public Mono<MetadataFilter> scope(final Principal caller) {

                return Mono.just(MetadataFilter.none());
            }

            @Override
            public Mono<Map<String, String>> visible(final List<String> ids, final Principal caller) {

                return Mono.just(Map.of());
            }

            @Override
            public boolean enabled() {

                return false;
            }
        };

        StepVerifier.create(service.search(off, user(ALICE), QUERY, null))
            .assertNext(result -> assertThat(result.reason()).isEqualTo(SemanticSearchResult.SWITCHED_OFF))
            .verifyComplete();

        assertThat(vectors.embeddings()).isZero();
    }
}
