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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;

/**
 * The non-AI path a refused call takes instead of failing.
 *
 * <p>
 * Consulted when a governed completion or structured call is refused with
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted}
 * or {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable}.
 * An empty answer lets the refusal through. Embeddings never fall back:
 * vectors of different origins are not comparable.
 * </p>
 *
 * {@snippet :
 *
 * AiFallback fallback = new AiFallback() {
 *
 *     public <T> Optional<T> answer(AiPrompt prompt, Class<T> type, RuntimeException refusal) {
 *
 *         return type == String.class ? Optional.of(type.cast("Summary unavailable")) : Optional.empty();
 *     }
 * };
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface AiFallback {

    /**
     * Answers a refused call without a model.
     *
     * {@snippet :
     *
     * Optional<String> text = fallback.answer(prompt, String.class, refusal);
     * }
     *
     * @param  prompt  the prompt that was refused.
     * @param  type    the answer type; {@code String} for a free-text completion.
     * @param  refusal the refusal, a {@code QuotaExhausted} or an {@code AiUnavailable}.
     * @param  <T>     the answer type.
     * @return         the answer, or empty to let the refusal through.
     */
    <T> Optional<T> answer(AiPrompt prompt, Class<T> type, RuntimeException refusal);

    /**
     * A fallback that never answers.
     *
     * {@snippet :
     *
     * AiFallback none = AiFallback.none();
     * }
     *
     * @return the fallback that lets every refusal through.
     */
    static AiFallback none() {

        return new AiFallback() {

            @Override
            public <T> Optional<T> answer(final AiPrompt prompt, final Class<T> type, final RuntimeException refusal) {

                return Optional.empty();
            }
        };
    }
}
