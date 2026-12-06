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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * The body of the enqueue route: the identifiers of the rows to enrich now.
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/track-tags/enqueue {"ids": ["42", "43"]}
 * EnqueueRequest request = new EnqueueRequest(List.of("42", "43"));
 * }
 *
 * @param  ids the row identifiers; a missing or empty list, or a {@code null} entry, is refused with {@code 400}.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public record EnqueueRequest(@Nullable List<@Nullable String> ids) {

    /**
     * Copies the identifiers, keeping a {@code null} entry so the route can refuse it.
     *
     * @param ids the row identifiers.
     */
    public EnqueueRequest {

        if (ids != null) {

            ids = Collections.unmodifiableList(new ArrayList<>(ids));
        }
    }

    /**
     * Returns the row identifiers.
     *
     * {@snippet :
     *
     * List<String> ids = request.ids();
     * }
     *
     * @return the identifiers, an unmodifiable copy, or {@code null} when the body named none.
     */
    @Override
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP",
        justification = "The list is the unmodifiable copy the constructor made; no caller can change it.")
    public @Nullable List<@Nullable String> ids() {

        return ids;
    }
}
