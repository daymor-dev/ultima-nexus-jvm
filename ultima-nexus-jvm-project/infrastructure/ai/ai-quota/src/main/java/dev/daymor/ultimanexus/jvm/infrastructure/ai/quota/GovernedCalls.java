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

import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Function;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

/**
 * Runs a blocking port call on the model the {@link AiQuotaGovernor} chose.
 *
 * <p>
 * A chat call is admitted on the first model of the chain that can take it; the prompt is rewritten for that model
 * (its id, the system instruction folded into the user text when the model takes none, a reminder to answer JSON
 * only when the model needs one). A provider 429 blocks that model and the call moves on to the next one, so only
 * a spent chain surfaces as {@link QuotaExhausted}. A provider outage (503, 504, 502, 529) blocks that model for a
 * short while and moves the call to the next model of the chain, once per call; when no other model takes it, or the
 * chain has only one, the typed outage failure reaches the caller. Embeddings stay on their one model and a 429 there
 * is refused
 * at once. The call itself runs on the bounded-elastic scheduler, never on an event-loop thread.
 * </p>
 *
 * {@snippet :
 *
 * Mono<AiResponse<Verdict>> answer
 *     = calls.chat(prompt, AiNeed.STRUCTURED, Verdict.class, chosen -> port.completeWithUsage(chosen, Verdict.class));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedCalls {

    /** The log. */
    private static final Logger LOGGER = LoggerFactory.getLogger(GovernedCalls.class);

    /** How many times one call moves to the next model after the provider answered unavailable. */
    private static final int OVERLOAD_RETRIES = 1;

    /** The governor every call passes. */
    private final AiQuotaGovernor governor;

    /** The non-AI path for a refused call. */
    private final AiFallback fallback;

    /**
     * Creates the runner.
     *
     * @param quotaGovernor the governor every call passes.
     * @param aiFallback    the non-AI path for a refused call.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The governor and fallback are shared singleton collaborators supplied by the container.")
    public GovernedCalls(final AiQuotaGovernor quotaGovernor, final AiFallback aiFallback) {

        this.governor = quotaGovernor;
        this.fallback = aiFallback;
    }

    /**
     * Runs a chat call on the chain.
     *
     * {@snippet :
     *
     * Mono<AiResponse<String>> text
     *     = calls.chat(prompt, AiNeed.TEXT, String.class, chosen -> port.completeWithUsage(chosen));
     * }
     *
     * @param  prompt the prompt; its model is replaced by the chosen one.
     * @param  need   what the call needs from the model.
     * @param  type   the answer type, {@code String} for free text.
     * @param  call   the blocking port call on the prompt rewritten for the chosen model.
     * @param  <T>    the answer type.
     * @return        the response, carrying the model that gave it; {@code QuotaExhausted} or {@code AiUnavailable}
     *                when the call is refused and no fallback answers.
     */
    public <T> Mono<AiResponse<T>> chat(
        final AiPrompt prompt, final AiNeed need, final Class<T> type, final Function<AiPrompt, AiResponse<T>> call) {

        final int parseCallRetries;

        if (need == AiNeed.STRUCTURED) {

            parseCallRetries = 1;
        } else {

            parseCallRetries = 0;
        }

        return attempt(prompt, need, call, new CallRetries(parseCallRetries, OVERLOAD_RETRIES))
            .onErrorResume(failure -> CallSupport.fallbackOr(fallback, prompt, type, failure));
    }

    /**
     * Runs an embedding call on the pinned embedding model.
     *
     * {@snippet :
     *
     * Mono<AiResponse<List<float[]>>> vectors = calls.embedAll(model -> port.embedAll(model, texts));
     * }
     *
     * @param  call the blocking port call, given the pinned model id.
     * @return      the vectors; {@link QuotaExhausted} when the model is spent or the provider refused with 429.
     */
    public Mono<AiResponse<List<float[]>>> embedAll(final Function<String, AiResponse<List<float[]>>> call) {

        return governor.admitEmbedding()
            .flatMap(slot -> run(slot, () -> call.apply(slot.model())).onErrorResume(AiClientException.class,
                failure -> blockedEmbedding(failure, slot.model())));
    }

    private Mono<AiResponse<List<float[]>>> blockedEmbedding(final AiClientException failure, final String model) {

        if (!failure.isRateLimited()) {

            return Mono.error(failure);
        }

        return governor.rateLimited(model, RateLimitReader.kindOf(failure), failure.retryAfter().orElse(null))
            .flatMap(until -> Mono.error(new QuotaExhausted("the provider answered 429 for " + model, until)));
    }

    private <T> Mono<AiResponse<T>> attempt(
        final AiPrompt prompt, final AiNeed need, final Function<AiPrompt, AiResponse<T>> call,
        final CallRetries retries) {

        final int estimated = AiQuotaGovernor.estimateTokens(prompt.system(), prompt.user());

        return governor.admitChat(estimated, need)
            .flatMap(slot -> run(slot,
                () -> call.apply(CallSupport.promptFor(governor.policy(), slot.model(), prompt, need)))
                .flatMap(response -> governor.settle(slot.model(), estimated, response.usage().totalTokens())
                    .thenReturn(response))
                .onErrorResume(AiClientException.class,
                    failure -> moveOn(failure, slot.model(), prompt, need, call, retries)));
    }

    private <T> Mono<AiResponse<T>> run(final Admission slot, final Callable<AiResponse<T>> call) {

        return CallSupport.pause(slot.delay())
            .then(Mono.fromCallable(call).subscribeOn(Schedulers.boundedElastic()))
            .doOnNext(response -> answered(slot.model()))
            .map(response -> CallSupport.withModel(response, slot.model()));
    }

    private void answered(final String model) {

        governor.succeeded(model);

        if (LOGGER.isDebugEnabled()) {

            LOGGER.debug("Answered by {}.", model);
        }
    }

    private <T> Mono<AiResponse<T>> moveOn(
        final AiClientException failure, final String model, final AiPrompt prompt, final AiNeed need,
        final Function<AiPrompt, AiResponse<T>> call, final CallRetries retries) {

        final Mono<AiResponse<T>> next;

        if (failure.isRateLimited()) {

            next = governor.rateLimited(model, RateLimitReader.kindOf(failure), failure.retryAfter().orElse(null))
                .flatMap(until -> attempt(prompt, need, call, retries));
        } else if (failure.isUnavailable() && retries.overload() > 0 && governor.policy().chain().size() > 1) {

            next = governor.overloaded(model, failure.retryAfter().orElse(null))
                .flatMap(until -> attempt(prompt, need, call, retries.afterOverload()))
                .onErrorResume(QuotaExhausted.class, spent -> Mono.error(failure));
        } else {

            next = sameModelOrFail(failure, model, prompt, need, call, retries);
        }
        return next;
    }

    private <T> Mono<AiResponse<T>> sameModelOrFail(
        final AiClientException failure, final String model, final AiPrompt prompt, final AiNeed need,
        final Function<AiPrompt, AiResponse<T>> call, final CallRetries retries) {

        if (!failure.isUnavailable() && retries.parse() > 0 && CallSupport.strictParse(governor.policy(), model)) {

            return attempt(prompt, need, call, retries.afterParse());
        }
        return Mono.error(failure);
    }
}
