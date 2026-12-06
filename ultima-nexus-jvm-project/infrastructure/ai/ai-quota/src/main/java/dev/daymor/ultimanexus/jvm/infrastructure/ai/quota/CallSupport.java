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
import java.util.Optional;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

/**
 * Small steps of a governed call: the pause before a slot, the model on a response, the fallback on a refusal.
 */
final class CallSupport {

    private CallSupport() {

        // Not instantiable
    }

    static Mono<Void> pause(final Duration wait) {

        if (wait.isZero() || wait.isNegative()) {

            return Mono.empty();
        }

        return Mono.delay(wait).then();
    }

    static <T> AiResponse<T> withModel(final AiResponse<T> response, final String model) {

        if (response.model().isBlank()) {

            return new AiResponse<>(response.value(), response.usage(), model);
        }

        return response;
    }

    static <T> Mono<AiResponse<T>> fallbackOr(
        final AiFallback fallback, final AiPrompt prompt, final Class<T> type, final Throwable failure) {

        if (!(failure instanceof QuotaExhausted || failure instanceof AiUnavailable)) {

            return Mono.error(failure);
        }

        final Optional<T> answer = fallback.answer(prompt, type, (RuntimeException) failure);

        if (answer.isPresent()) {

            return Mono.just(AiResponse.unmetered(answer.get()));
        }

        return Mono.error(failure);
    }

    static AiPrompt promptFor(final QuotaPolicy policy, final String model, final AiPrompt prompt, final AiNeed need) {

        final ModelLimits chosen = policy.limitsOf(model);

        if (chosen == null) {

            return new AiPrompt(model, prompt.system(), prompt.user());
        }

        return PromptAdapter.forModel(model, prompt, need, chosen);
    }

    static boolean strictParse(final QuotaPolicy policy, final String model) {

        final ModelLimits chosen = policy.limitsOf(model);

        return chosen != null && chosen.strictParse();
    }
}
