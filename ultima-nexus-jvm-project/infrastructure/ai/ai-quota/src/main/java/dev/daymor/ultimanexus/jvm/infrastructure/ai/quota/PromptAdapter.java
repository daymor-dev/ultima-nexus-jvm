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

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;

/**
 * Rewrites a prompt for the model the governor chose.
 */
final class PromptAdapter {

    /** Added to the request of models that need to be told to answer JSON only. */
    private static final String STRICT_REMINDER = "\n\nReply with the JSON object only: no prose, no code fence.";

    private PromptAdapter() {

        // Not instantiable
    }

    /**
     * Sets the model, folds the instruction into the user text when the model takes none, adds the reminder.
     *
     * @param  model  the chosen model id.
     * @param  prompt the caller's prompt.
     * @param  need   what the call needs.
     * @param  chosen the chosen model's limits and capabilities.
     * @return        the prompt for the chosen model.
     */
    static AiPrompt forModel(final String model, final AiPrompt prompt, final AiNeed need, final ModelLimits chosen) {

        final String system = prompt.system();
        String user = prompt.user();

        if (need == AiNeed.STRUCTURED && chosen.strictParse()) {

            user += STRICT_REMINDER;
        }

        if (!chosen.systemPrompt() && system != null && !system.isBlank()) {

            return new AiPrompt(model, null, system + "\n\n" + user);
        }

        return new AiPrompt(model, system, user);
    }
}
