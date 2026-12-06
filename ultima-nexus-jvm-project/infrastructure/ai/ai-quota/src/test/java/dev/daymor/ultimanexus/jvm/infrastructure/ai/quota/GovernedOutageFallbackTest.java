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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiProviderUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUpstreamErrorException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The governed chat call when the provider answers 503: it moves to the next model of the chain once, never loops,
 * and lets the typed outage through when no other model takes the call.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GovernedOutageFallbackTest {

    /** The reset zone. */
    private static final ZoneId ZONE = ZoneId.of("America/Los_Angeles");

    /** The first model. */
    private static final String FIRST = "first";

    /** The second model. */
    private static final String SECOND = "second";

    /** The third model, never reached after one move. */
    private static final String THIRD = "third";

    /** The answer of the second model. */
    private static final String FROM_SECOND = "from second";

    /** The user text. */
    private static final String HELLO = "hello";

    /** The embedding model. */
    private static final String EMBED_ID = "embed";

    /** The overload status. */
    private static final int OVERLOADED = 503;

    /** A refused-request status. */
    private static final int REFUSED = 400;

    /** Requests a minute fast enough that spacing never matters. */
    private static final int FAST_RPM = 6000;

    /** Tokens a minute no test reaches. */
    private static final long BIG_TPM = 1_000_000L;

    /** Requests a day no test reaches. */
    private static final int PLENTY = 100;

    /** The longest wait a call tolerates, in seconds. */
    private static final int MAX_WAIT_SECONDS = 5;

    /** The block after an outage, in seconds. */
    private static final int BACKOFF_SECONDS = 30;

    /** The models the stub answers with the given status. */
    private final List<String> failing = new ArrayList<>();

    /** The status the failing models answer with. */
    private int failure = OVERLOADED;

    /** The models the stub was asked, in order. */
    private final List<String> asked = new ArrayList<>();

    private static ModelLimits model(final String id) {

        return new ModelLimits(id, FAST_RPM, BIG_TPM, PLENTY, true, true, false);
    }

    private GovernedCalls callsOver(final String... chain) {

        final List<ModelLimits> models = new ArrayList<>();

        for (final String id: chain) {

            models.add(model(id));
        }
        final AiQuotaGovernor governor = new AiQuotaGovernor(
            new QuotaPolicy(models, model(EMBED_ID), 1.0, Duration.ofSeconds(MAX_WAIT_SECONDS),
                Duration.ofSeconds(BACKOFF_SECONDS), ZONE),
            new InMemoryAiUsageLedger(), new MutableClock(Instant.parse("2026-10-12T19:00:00Z")));

        return new GovernedCalls(governor, AiFallback.none());
    }

    private String ask(final GovernedCalls calls) {

        return calls.chat(AiPrompt.of("ignored", HELLO), AiNeed.TEXT, String.class, this::answer)
            .block(Duration.ofSeconds(MAX_WAIT_SECONDS))
            .value();
    }

    private AiResponse<String> answer(final AiPrompt prompt) {

        asked.add(prompt.model());

        if (failing.contains(prompt.model())) {

            throw AiClientException.of("completion failed", failure, null, new IllegalStateException("high demand"));
        }
        return AiResponse.unmetered("from " + prompt.model());
    }

    @Test
    void shouldMoveToTheNextModelOnceWhenTheFirstIsOverloaded() {

        failing.add(FIRST);

        assertThat(ask(callsOver(FIRST, SECOND, THIRD))).isEqualTo(FROM_SECOND);
        assertThat(asked).containsExactly(FIRST, SECOND);
    }

    @Test
    void shouldSkipTheOverloadedModelOnTheNextCallWhileItIsBlocked() {

        failing.add(FIRST);
        final GovernedCalls calls = callsOver(FIRST, SECOND);

        ask(calls);
        asked.clear();

        assertThat(ask(calls)).isEqualTo(FROM_SECOND);
        assertThat(asked).containsExactly(SECOND);
    }

    @Test
    void shouldStopAfterOneMoveAndRaiseTheTypedOutageWhenTheNextModelIsOverloadedToo() {

        failing.addAll(List.of(FIRST, SECOND, THIRD));

        assertThatThrownBy(() -> ask(callsOver(FIRST, SECOND, THIRD)))
            .isInstanceOf(AiProviderUnavailableException.class);
        assertThat(asked).containsExactly(FIRST, SECOND);
    }

    @Test
    void shouldRaiseTheTypedOutageAtOnceWhenTheChainHasOneModel() {

        failing.add(FIRST);
        final GovernedCalls calls = callsOver(FIRST);

        assertThatThrownBy(() -> ask(calls)).isInstanceOf(AiProviderUnavailableException.class);
        assertThatThrownBy(() -> ask(calls)).isInstanceOf(AiProviderUnavailableException.class);
        assertThat(asked).containsExactly(FIRST, FIRST);
    }

    @Test
    void shouldNotMoveOnAnErrorThatIsNotAnOutage() {

        failing.add(FIRST);
        failure = REFUSED;

        assertThatThrownBy(() -> ask(callsOver(FIRST, SECOND))).isInstanceOf(AiUpstreamErrorException.class);
        assertThat(asked).containsExactly(FIRST);
    }
}
