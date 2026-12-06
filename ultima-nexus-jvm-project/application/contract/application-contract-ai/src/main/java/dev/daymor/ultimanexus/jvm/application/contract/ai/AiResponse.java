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

import java.util.Objects;

/**
 * A value an AI port produced together with what the call cost.
 *
 * <p>
 * Returned by the {@code ...WithUsage} and batch methods of the AI ports, so a
 * caller that counts tokens against a quota reads the provider's own figures
 * instead of estimating them. {@code model} is the model that answered, which
 * is the one the prompt named or, for a blank name, the backend default.
 * </p>
 *
 * {@snippet :
 *
 * AiResponse<Summary> answer = structuredPort.completeWithUsage(AiPrompt.of("flash", text), Summary.class);
 *
 * Summary summary = answer.value();
 *
 * int spent = answer.usage().totalTokens();
 * }
 *
 * @param  <T>   the produced value type.
 * @param  value the produced value.
 * @param  usage the reported token usage, {@link AiUsage#NONE} when unreported.
 * @param  model the model that answered, empty when the backend does not say.
 * @author       Malcolm Rozé
 * @see          AiUsage
 * @since        0.9.0
 */
public record AiResponse<T>(T value, AiUsage usage, String model) {

    /**
     * Rejects {@code null} components.
     */
    public AiResponse {

        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(usage, "usage");
        Objects.requireNonNull(model, "model");
    }

    /**
     * Wraps a value from a backend that reports neither usage nor model.
     *
     * @param  <T>   the value type.
     * @param  value the value.
     * @return       the response.
     */
    public static <T> AiResponse<T> unmetered(final T value) {

        return new AiResponse<>(value, AiUsage.NONE, "");
    }
}
