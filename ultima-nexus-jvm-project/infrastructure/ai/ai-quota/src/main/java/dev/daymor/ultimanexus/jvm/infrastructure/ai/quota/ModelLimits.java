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

import java.util.Objects;

/**
 * The free limits and capabilities of one model.
 *
 * {@snippet :
 *
 * ModelLimits lite = new ModelLimits("gemini-3.5-flash-lite", 15, 250_000L, 500, true, true, false);
 * }
 *
 * @param  id               the provider's model id.
 * @param  rpm              requests per minute.
 * @param  tpm              tokens per minute.
 * @param  rpd              requests per day.
 * @param  structuredOutput whether the model can answer structured requests; a structured call skips it otherwise.
 * @param  systemPrompt     whether the model accepts a system prompt; when not, the instruction is put in front of the
 *                          user text.
 * @param  strictParse      whether an answer that does not parse is asked again once, with a reminder.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ModelLimits(
    String id, int rpm, long tpm, int rpd, boolean structuredOutput, boolean systemPrompt, boolean strictParse) {

    /** Rejects a blank id or a non-positive rate. */
    public ModelLimits {

        Objects.requireNonNull(id, "id");

        if (id.isBlank() || rpm < 1 || tpm < 1 || rpd < 0) {

            throw new IllegalArgumentException("a model needs an id, rpm >= 1, tpm >= 1 and rpd >= 0: " + id);
        }
    }
}
