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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.metadata.Usage;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;

/**
 * Converts Spring AI's {@link Usage} into the neutral {@link AiUsage}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SpringAiUsage {

    private SpringAiUsage() {

    }

    /**
     * Converts the usage, treating missing counts as zero.
     *
     * @param  usage the Spring AI usage, or {@code null}.
     * @return       the neutral usage.
     */
    static AiUsage of(final @Nullable Usage usage) {

        if (usage == null) {

            return AiUsage.NONE;
        }

        final int prompt = count(usage.getPromptTokens());
        final int completion = count(usage.getCompletionTokens());
        final int total = Math.max(count(usage.getTotalTokens()), prompt + completion);

        return new AiUsage(prompt, completion, total);
    }

    private static int count(final @Nullable Integer tokens) {

        if (tokens == null) {

            return 0;
        }

        return Math.max(tokens, 0);
    }
}
