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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the governed ports over stub clients.
 */
@DisplayName("GovernedChatPort and GovernedEmbeddingPort")
class GovernedChatPortTest {

    /** The provider's reset zone. */
    private static final ZoneId ZONE = ZoneId.of("America/Los_Angeles");

    /** The id of the structured-capable model. */
    private static final String GEMINI_ID = "gemini";

    /** The id of the plain-text model. */
    private static final String GEMMA_ID = "gemma";

    /** The id of the embedding model. */
    private static final String EMBED_ID = "embed";

    /** The model name callers pass, which the governor replaces. */
    private static final String IGNORED = "ignored";

    /** The user text of every call. */
    private static final String HELLO = "hello";

    /** The message of a stub 429. */
    private static final String LIMITED = "limited";

    /** The answer of the fallback. */
    private static final String NO_MODEL = "no model";

    /** Requests a minute fast enough that spacing never matters. */
    private static final int FAST_RPM = 6000;

    /** Tokens a minute no test reaches. */
    private static final long BIG_TPM = 1_000_000L;

    /** Requests a day no test reaches. */
    private static final int PLENTY = 10;

    /** The longest wait a call tolerates, in seconds. */
    private static final int MAX_WAIT_SECONDS = 5;

    /** A retry hint, in seconds. */
    private static final int HINT_SECONDS = 30;

    /** The structured-capable model. */
    private static final ModelLimits GEMINI = new ModelLimits(GEMINI_ID, FAST_RPM, BIG_TPM, PLENTY, true, true, false);

    /** The plain-text model. */
    private static final ModelLimits GEMMA = new ModelLimits(GEMMA_ID, FAST_RPM, BIG_TPM, PLENTY, false, false, false);

    /** The embedding model. */
    private static final ModelLimits EMBED = new ModelLimits(EMBED_ID, FAST_RPM, BIG_TPM, PLENTY, true, true, false);

    /** The day of the fixed clock in the reset zone. */
    private static final LocalDate DAY = LocalDate.parse("2026-10-12");

    /** The tokens a stub reports as used. */
    private static final int REPORTED_TOTAL = 40;

    /** The tokens a stub reports as used, split in prompt and completion. */
    private static final int REPORTED_PROMPT = 30;

    /** The prompts the stub clients received. */
    private final List<AiPrompt> seen = new ArrayList<>();

    /** The models the stub clients answer 429 for. */
    private final List<String> rateLimited = new ArrayList<>();

    /** The ledger the governor counts in. */
    private final InMemoryAiUsageLedger ledger = new InMemoryAiUsageLedger();

    /** The runner under test. */
    private GovernedCalls calls;

    /** The governor behind the runner. */
    private AiQuotaGovernor governor;

    @BeforeEach
    void setUp() {

        governor = new AiQuotaGovernor(new QuotaPolicy(List.of(GEMINI, GEMMA), EMBED, 1.0,
            Duration.ofSeconds(MAX_WAIT_SECONDS), Duration.ofSeconds(1), ZONE), ledger,
            new MutableClock(Instant.parse("2026-10-12T19:00:00Z")));
        calls = new GovernedCalls(governor, AiFallback.none());
    }

    private GovernedChatPort chat() {

        return chatOver(calls);
    }

    private GovernedChatPort chatOver(final GovernedCalls runner) {

        return new GovernedChatPort(runner, this::complete, new StubStructured());
    }

    private String complete(final AiPrompt prompt) {

        seen.add(prompt);

        if (rateLimited.contains(prompt.model())) {

            throw limit(Duration.ofSeconds(HINT_SECONDS));
        }

        return "from " + prompt.model();
    }

    private static AiClientException limit(final Duration hint) {

        return new AiClientException(LIMITED, AiClientException.TOO_MANY_REQUESTS, hint, null);
    }

    @Test
    void shouldAnswerOnTheFirstModelWhenNothingIsLimited() {

        final AiResponse<String> response = chat().completeWithUsage(AiPrompt.of(IGNORED, HELLO));

        assertThat(response.value()).isEqualTo("from gemini");
        assertThat(response.model()).isEqualTo(GEMINI_ID);
        assertThat(response.usage()).isEqualTo(AiUsage.NONE);
    }

    @Test
    void shouldMoveToTheNextModelWhenTheFirstAnswers429() {

        rateLimited.add(GEMINI_ID);

        assertThat(chat().complete(AiPrompt.of(IGNORED, HELLO))).isEqualTo("from gemma");
        assertThat(seen).extracting(AiPrompt::model).containsExactly(GEMINI_ID, GEMMA_ID);
    }

    @Test
    void shouldFailQuotaExhaustedWhenEveryModelAnswers429() {

        rateLimited.add(GEMINI_ID);
        rateLimited.add(GEMMA_ID);

        assertThatThrownBy(() -> chat().complete(AiPrompt.of(IGNORED, HELLO))).isInstanceOf(QuotaExhausted.class);
    }

    @Test
    void shouldSkipTheModelWithoutStructuredOutputWhenTheCallIsStructured() {

        rateLimited.add(GEMINI_ID);

        assertThatThrownBy(() -> chat().complete(AiPrompt.of(IGNORED, HELLO), String.class))
            .isInstanceOf(QuotaExhausted.class);
        assertThat(seen).extracting(AiPrompt::model).containsExactly(GEMINI_ID);
    }

    @Test
    void shouldFoldTheSystemInstructionIntoTheUserTextWhenTheModelTakesNone() {

        rateLimited.add(GEMINI_ID);

        chat().complete(new AiPrompt(IGNORED, "Be brief", HELLO));

        assertThat(seen.getLast().system()).isNull();
        assertThat(seen.getLast().user()).isEqualTo("Be brief\n\nhello");
    }

    @Test
    void shouldAnswerFromTheFallbackWhenTheChainIsSpent() {

        rateLimited.add(GEMINI_ID);
        rateLimited.add(GEMMA_ID);
        final GovernedChatPort port = chatOver(new GovernedCalls(governor, new CannedFallback()));

        assertThat(port.complete(AiPrompt.of(IGNORED, HELLO))).isEqualTo(NO_MODEL);
    }

    @Test
    void shouldPinEmbeddingsToTheOneModelWhenTheCallerNamesAnother() {

        final List<String> models = new ArrayList<>();
        final GovernedEmbeddingPort port = new GovernedEmbeddingPort(calls, new RecordingEmbedding(models));

        assertThat(port.embed("x")).containsExactly(1f);
        assertThat(port.embedAll("other", List.of("a", "b")).value()).hasSize(2);
        assertThat(models).containsExactly(EMBED_ID, EMBED_ID);
    }

    @Test
    void shouldRefuseAnEmbeddingAtOnceWhenTheProviderAnswers429() {

        final GovernedEmbeddingPort port = new GovernedEmbeddingPort(calls, text -> {

            throw limit(Duration.ofSeconds(HINT_SECONDS));
        });

        assertThatThrownBy(() -> port.embed("x")).isInstanceOf(QuotaExhausted.class);
    }

    @Test
    void shouldSettleTheTokensTheProviderReportedWhenTheCompletionReturnsUsage() {

        final GovernedChatPort port = new GovernedChatPort(calls, new MeteredCompletion(), new StubStructured());

        final AiResponse<String> response = port.completeWithUsage(AiPrompt.of(IGNORED, HELLO));

        assertThat(response.usage().totalTokens()).isEqualTo(REPORTED_TOTAL);
        assertThat(ledger.usage(GEMINI_ID, DAY).block().tokensEst()).isEqualTo(REPORTED_TOTAL);
    }

    @Test
    void shouldKeepTheEstimateWhenTheCompletionReportsNoUsage() {

        chat().complete(AiPrompt.of(IGNORED, HELLO));

        assertThat(ledger.usage(GEMINI_ID, DAY).block().tokensEst()).isEqualTo(AiQuotaGovernor.estimateTokens(HELLO));
    }

    /** A completion stub that reports the tokens it used. */
    private static final class MeteredCompletion implements AiCompletionPort {

        @Override
        public String complete(final AiPrompt prompt) {

            return completeWithUsage(prompt).value();
        }

        @Override
        public AiResponse<String> completeWithUsage(final AiPrompt prompt) {

            return new AiResponse<>("metered", AiUsage.of(REPORTED_PROMPT, REPORTED_TOTAL - REPORTED_PROMPT),
                prompt.model());
        }
    }

    /** A structured stub that fails 429 for the models in {@code rateLimited}. */
    private final class StubStructured implements AiStructuredPort {

        @Override
        public <T> T complete(final AiPrompt prompt, final Class<T> type) {

            seen.add(prompt);

            if (rateLimited.contains(prompt.model())) {

                throw limit(Duration.ofSeconds(HINT_SECONDS));
            }

            return type.cast("structured by " + prompt.model());
        }
    }

    /** A fallback answering every free-text refusal with a canned text. */
    private static final class CannedFallback implements AiFallback {

        @Override
        public <T> Optional<T> answer(final AiPrompt prompt, final Class<T> type, final RuntimeException refusal) {

            return Optional.of(type.cast(NO_MODEL));
        }
    }

    /** An embedding stub that records the model of each batch. */
    private static final class RecordingEmbedding implements EmbeddingPort {

        /** The models seen. */
        private final List<String> models;

        RecordingEmbedding(final List<String> seenModels) {

            this.models = seenModels;
        }

        @Override
        public float[] embed(final String text) {

            return new float[] {
                1f
            };
        }

        @Override
        public AiResponse<List<float[]>> embedAll(final String model, final List<String> texts) {

            models.add(String.valueOf(model));

            return AiResponse.unmetered(texts.stream().map(this::embed).toList());
        }
    }
}
