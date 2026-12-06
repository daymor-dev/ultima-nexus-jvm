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

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral AI prompt.
 *
 * <p>
 * The immutable carrier the generated AI output adapter hands to an AI port.
 * It names the {@code model} that serves this call — a provider model id, or an
 * alias the backend's configuration maps to one; a blank name selects the
 * backend's configured default — the {@code user} message (the rendered prompt text), and an optional
 * {@code system} message that frames the model's behaviour. Whether the call
 * is augmented with retrieved context, which provider serves it, and how the
 * options are applied are the active backend's concern, so no AI-library type
 * leaks into the core.
 * </p>
 *
 * {@snippet :
 *
 * AiPrompt prompt = AiPrompt.of("summarizer", "Summarize: " + article.body());
 *
 * String summary = aiCompletionPort.complete(prompt);
 * }
 *
 * @param  model  the model for this call (an id or a configured alias), or
 *                blank for the backend's default model.
 * @param  system the system message framing the model, or {@code null} when
 *                none is supplied.
 * @param  user   the user message — the rendered prompt text.
 * @author        Malcolm Rozé
 * @see           AiCompletionPort
 * @see           AiStructuredPort
 * @since         0.9.0
 */
public record AiPrompt(String model, @Nullable String system, String user) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param model  the model id or alias, blank for the default.
     * @param system the system message, or {@code null}.
     * @param user   the user message.
     */
    public AiPrompt {

        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(user, "user");
    }

    /**
     * Creates a prompt with no system message.
     *
     * @param  model the model id or alias, blank for the default.
     * @param  user  the user message — the rendered prompt text.
     * @return       the prompt.
     */
    public static AiPrompt of(final String model, final String user) {

        return new AiPrompt(model, null, user);
    }
}
