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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.time.Instant;
import java.util.Objects;

/**
 * Who produced a stored value and when: stored beside it so a later prompt version can tell old values apart.
 *
 * {@snippet :
 *
 * EnrichmentStamp stamp = new EnrichmentStamp("gemini-flash", 3, Instant.now());
 * }
 *
 * @param  model         the model that answered, empty when the backend reports none.
 * @param  promptVersion the prompt version of the source's definition.
 * @param  at            the instant the answer was stored.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record EnrichmentStamp(String model, int promptVersion, Instant at) {

    /**
     * Rejects {@code null} components.
     *
     * @param model         the model.
     * @param promptVersion the prompt version.
     * @param at            the instant.
     */
    public EnrichmentStamp {

        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(at, "at");
    }
}
