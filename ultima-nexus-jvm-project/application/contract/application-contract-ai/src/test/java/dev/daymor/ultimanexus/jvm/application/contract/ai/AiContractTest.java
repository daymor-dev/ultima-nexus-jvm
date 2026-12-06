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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the vendor-neutral AI carriers — defensive copies, null
 * rejection, and the convenience factories.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiContractTest {

    /** A reusable logical model name. */
    private static final String MODEL = "summarizer";

    /** A reusable prompt text. */
    private static final String USER = "Summarize this.";

    /** A sample requested hit count. */
    private static final int HITS = 7;

    /** Sample token counts. */
    private static final int PROMPT_TOKENS = 3;

    /** Sample completion token count. */
    private static final int COMPLETION_TOKENS = 4;

    /** Sample total token count. */
    private static final int TOTAL_TOKENS = 7;

    /** A rate-limit status. */
    private static final int TOO_MANY = 429;

    /** A sample retry wait in seconds. */
    private static final int WAIT_SECONDS = 9;

    /** A reusable failure message. */
    private static final String FAILURE = "boom";

    /** The completion stub's response prefix. */
    private static final String COMPLETED_PREFIX = "completed:";

    @Test
    void shouldExposeNoSystemMessageWhenBuiltFromShortFactory() {

        final AiPrompt prompt = AiPrompt.of(MODEL, USER);

        assertThat(prompt.model()).isEqualTo(MODEL);
        assertThat(prompt.user()).isEqualTo(USER);
        assertThat(prompt.system()).isNull();
    }

    @Test
    void shouldRejectNullUserWhenBuildingPrompt() {

        assertThatThrownBy(() -> new AiPrompt(MODEL, null, null)).isInstanceOf(NullPointerException.class)
            .hasMessage("user");
    }

    @Test
    void shouldDefensivelyCopyMetadataWhenBuildingDocument() {

        final Map<String, Object> source = new HashMap<>();
        source.put("k", "v");

        final VectorDocument document = new VectorDocument("doc-1", USER, source);
        source.put("mutated", "after");

        assertThat(document.metadata()).containsExactly(Map.entry("k", "v"));
    }

    @Test
    void shouldRejectNonPositiveLimitWhenBuildingQuery() {

        assertThatThrownBy(() -> new VectorQuery(USER, 0, 0.0)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("topK");
    }

    @Test
    void shouldCarryNoFilterWhenBuiltWithoutOne() {

        assertThat(VectorQuery.of(USER, HITS).filter().conditions()).isEmpty();
        assertThat(new VectorQuery(USER, HITS, 0.0).filter()).isEqualTo(MetadataFilter.none());
    }

    @Test
    void shouldKeepFilterWhenBuiltWithOne() {

        final MetadataFilter owned = MetadataFilter.of(MetadataFilter.Condition.equalTo("owner", "alice"));

        assertThat(VectorQuery.of(USER, HITS).withFilter(owned).filter()).isEqualTo(owned);
        assertThat(VectorQuery.of(USER, HITS).withFilter(owned).topK()).isEqualTo(HITS);
    }

    @Test
    void shouldDefaultThresholdToZeroWhenBuiltFromLimitFactory() {

        final VectorQuery query = VectorQuery.of(USER, HITS);

        assertThat(query.topK()).isEqualTo(HITS);
        assertThat(query.similarityThreshold()).isZero();
    }

    @Test
    void shouldCarryEmptyMetadataWhenBuiltFromShortFactory() {

        final VectorDocument document = VectorDocument.of(null, USER);

        assertThat(document.id()).isNull();
        assertThat(document.metadata()).isEmpty();
    }

    @Test
    void shouldReportFailureMessageWhenExceptionCreated() {

        final AiClientException exception = new AiClientException(FAILURE, new IllegalStateException());

        assertThat(exception).hasMessage(FAILURE).hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldComposePortsAsLambdasWhenStubbed() {

        final AiCompletionPort completion = prompt -> COMPLETED_PREFIX + prompt.user();
        final EmbeddingPort embedding = text -> new float[] {
            1.0F, 0.0F
        };
        final VectorStorePort store = new VectorStorePort() {

            @Override
            public void add(final List<VectorDocument> documents) {

                // no-op stub
            }

            @Override
            public List<VectorDocument> search(final VectorQuery query) {

                return List.of(VectorDocument.of("hit", query.text()));
            }

            @Override
            public void delete(final @Nullable String tenant, final List<String> ids) {

                // no-op stub
            }
        };

        assertThat(completion.complete(AiPrompt.of(MODEL, USER))).isEqualTo(COMPLETED_PREFIX + USER);
        assertThat(embedding.embed(USER)).containsExactly(1.0F, 0.0F);
        assertThat(store.search(VectorQuery.of(USER))).hasSize(1);
    }

    @Test
    void shouldComputeTotalWhenBuildingUsageFromParts() {

        assertThat(AiUsage.of(PROMPT_TOKENS, COMPLETION_TOKENS))
            .isEqualTo(new AiUsage(PROMPT_TOKENS, COMPLETION_TOKENS, TOTAL_TOKENS));
        assertThatThrownBy(() -> new AiUsage(-1, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReportNoUsageWhenPortDoesNotOverrideUsageMethods() {

        final AiCompletionPort port = prompt -> COMPLETED_PREFIX + prompt.user();

        final AiResponse<String> response = port.completeWithUsage(AiPrompt.of(MODEL, USER));

        assertThat(response.value()).isEqualTo(COMPLETED_PREFIX + USER);
        assertThat(response.usage()).isEqualTo(AiUsage.NONE);
    }

    @Test
    void shouldEmbedBatchOneByOneWhenPortDoesNotOverrideEmbedAll() {

        final EmbeddingPort port = text -> new float[] {
            text.length()
        };

        final AiResponse<List<float[]>> response = port.embedAll(null, List.of("a", "bb"));

        assertThat(response.value()).hasSize(2);
        assertThat(response.value().get(1)).containsExactly(2f);
    }

    @Test
    void shouldExposeStatusAndRetryAfterOnException() {

        final AiClientException failure
            = new AiClientException(FAILURE, TOO_MANY, Duration.ofSeconds(WAIT_SECONDS), null);

        assertThat(failure.status()).isEqualTo(TOO_MANY);
        assertThat(failure.isRateLimited()).isTrue();
        assertThat(failure.retryAfter()).contains(Duration.ofSeconds(WAIT_SECONDS));
        assertThat(new AiClientException(FAILURE).retryAfter()).isEmpty();
        assertThat(new AiClientException(FAILURE).status()).isEqualTo(AiClientException.UNKNOWN_STATUS);
    }

    @Test
    void shouldReportNoUsageWhenReactivePortDoesNotOverrideCompleteWithUsage() {

        final ReactiveAiCompletionPort port = prompt -> subscriber -> {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long count) {

                    subscriber.onNext(COMPLETED_PREFIX + prompt.user());
                    subscriber.onComplete();
                }

                @Override
                public void cancel() {

                    // Nothing to release
                }
            });
        };
        final List<AiResponse<String>> seen = new ArrayList<>();
        final boolean[] done = new boolean[1];

        port.completeWithUsage(AiPrompt.of(MODEL, USER)).subscribe(new Flow.Subscriber<>() {

            @Override
            public void onSubscribe(final Flow.Subscription subscription) {

                subscription.request(1);
            }

            @Override
            public void onNext(final AiResponse<String> item) {

                seen.add(item);
            }

            @Override
            public void onError(final Throwable failure) {

                throw new AssertionError(failure);
            }

            @Override
            public void onComplete() {

                done[0] = true;
            }
        });

        assertThat(seen).singleElement().satisfies(response -> {

            assertThat(response.value()).isEqualTo(COMPLETED_PREFIX + USER);
            assertThat(response.usage()).isEqualTo(AiUsage.NONE);
        });
        assertThat(done[0]).isTrue();
    }

    @Test
    void shouldPassTheUngovernedPortThroughWhenItIsNotGoverned() {

        final AiCompletionPort port = prompt -> "x";

        assertThat(GovernedPort.ungoverned(port, AiCompletionPort.class)).isSameAs(port);
    }

    @Test
    void shouldReturnRawPortOfGovernedPort() {

        final AiCompletionPort raw = prompt -> "raw";
        final class Governed implements AiCompletionPort, GovernedPort {

            @Override
            public String complete(final AiPrompt prompt) {

                return "governed";
            }

            @Override
            public <P> P ungoverned(final Class<P> port) {

                return port.cast(raw);
            }
        }

        assertThat(GovernedPort.ungoverned(new Governed(), AiCompletionPort.class)).isSameAs(raw);
    }
}
