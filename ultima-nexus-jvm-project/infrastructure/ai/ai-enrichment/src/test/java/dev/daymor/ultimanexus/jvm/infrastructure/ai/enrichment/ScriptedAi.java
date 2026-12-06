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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Function;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A fake model: answers by a function of the prompt and remembers every prompt it saw.
 */
final class ScriptedAi implements ReactiveAiStructuredPort {

    /** The prompt tokens the fake reports. */
    private static final int PROMPT_TOKENS = 10;

    /** The answer tokens the fake reports. */
    private static final int ANSWER_TOKENS = 5;

    /** The prompts received. */
    private final List<AiPrompt> seen = new ArrayList<>();

    /** The answer script. */
    private final Function<AiPrompt, Mono<Answer>> script;

    ScriptedAi(final Function<AiPrompt, Mono<Answer>> answers) {

        this.script = answers;
    }

    List<AiPrompt> prompts() {

        return List.copyOf(seen);
    }

    @Override
    public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

        seen.add(prompt);
        return ReactorFlow.toFlow(script.apply(prompt)
            .map(
                answer -> new AiResponse<>(type.cast(answer), AiUsage.of(PROMPT_TOKENS, ANSWER_TOKENS), "fake-model")));
    }
}
