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

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests proving every governed port hands back exactly the port it wraps, and nothing else.
 */
@DisplayName("GovernedPort of the governed AI ports")
class GovernedPortTest {

    /** The model of the one-model chain. */
    private static final ModelLimits MODEL = new ModelLimits("only", 60, 1_000_000L, 10, true, true, false);

    /** The governor-backed runner, never called here. */
    private final GovernedCalls calls
        = new GovernedCalls(
            new AiQuotaGovernor(new QuotaPolicy(List.of(MODEL), MODEL, 0.9, Duration.ofSeconds(1),
                Duration.ofMinutes(1), ZoneId.of("UTC")), new InMemoryAiUsageLedger(), Clock.systemUTC()),
            AiFallback.none());

    /** The raw blocking pair. */
    private final RawChat rawChat = new RawChat();

    /** The raw reactive pair. */
    private final RawReactiveChat rawReactive = new RawReactiveChat();

    @Test
    void shouldHandBackTheRawBlockingChatPortsWhenTheyAreAskedFor() {

        final GovernedChatPort governed = new GovernedChatPort(calls, rawChat, rawChat);

        assertThat(GovernedPort.ungoverned(governed, AiCompletionPort.class)).isSameAs(rawChat);
        assertThat(GovernedPort.ungoverned(governed, AiStructuredPort.class)).isSameAs(rawChat);
        assertThatThrownBy(() -> governed.ungoverned(EmbeddingPort.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHandBackTheRawEmbeddingPortsWhenTheyAreAskedFor() {

        final EmbeddingPort raw = text -> new float[0];
        final ReactiveEmbeddingPort rawReactiveEmbedding = (model, texts) -> subscriber -> {};
        final GovernedEmbeddingPort blocking = new GovernedEmbeddingPort(calls, raw);
        final GovernedReactiveEmbeddingPort reactive = new GovernedReactiveEmbeddingPort(calls, rawReactiveEmbedding);

        assertThat(GovernedPort.ungoverned(blocking, EmbeddingPort.class)).isSameAs(raw);
        assertThat(GovernedPort.ungoverned(reactive, ReactiveEmbeddingPort.class)).isSameAs(rawReactiveEmbedding);
        assertThatThrownBy(() -> blocking.ungoverned(AiCompletionPort.class))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reactive.ungoverned(EmbeddingPort.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHandBackTheRawReactiveChatPortsWhenTheyAreAskedFor() {

        final GovernedReactiveChatPort governed = new GovernedReactiveChatPort(calls, rawReactive, rawReactive);

        assertThat(GovernedPort.ungoverned(governed, ReactiveAiCompletionPort.class)).isSameAs(rawReactive);
        assertThat(GovernedPort.ungoverned(governed, ReactiveAiStructuredPort.class)).isSameAs(rawReactive);
        assertThatThrownBy(() -> governed.ungoverned(AiCompletionPort.class))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnThePortItselfWhenItIsNotGoverned() {

        assertThat(GovernedPort.ungoverned(rawChat, AiCompletionPort.class)).isSameAs(rawChat);
    }

    static final class RawChat implements AiCompletionPort, AiStructuredPort {

        @Override
        public String complete(final AiPrompt prompt) {

            return "raw";
        }

        @Override
        public <T> T complete(final AiPrompt prompt, final Class<T> type) {

            throw new UnsupportedOperationException();
        }
    }

    static final class RawReactiveChat implements ReactiveAiCompletionPort, ReactiveAiStructuredPort {

        @Override
        public Flow.Publisher<String> complete(final AiPrompt prompt) {

            return subscriber -> {};
        }

        @Override
        public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

            return subscriber -> {};
        }
    }
}
