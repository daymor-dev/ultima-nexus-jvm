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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;

/**
 * The body of the reprocess route: named rows, or one page of all rows of the collection.
 *
 * {@snippet :
 *
 * // POST /api/admin/embeddings/tracks/reprocess {"ids": ["42"]}
 * // POST /api/admin/embeddings/tracks/reprocess {"all": true, "after": "9001"}
 * EmbeddingReprocessBody body = new EmbeddingReprocessBody(List.of("42"), null, null);
 * }
 *
 * @param  ids   the identifiers of the rows to embed again, absent for an "all rows" page.
 * @param  all   {@code true} for one page of all rows of the collection, absent or {@code false} for named rows.
 * @param  after for all rows, the {@code nextAfter} of the previous answer, absent for the first page.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record EmbeddingReprocessBody(
    @Nullable List<@Nullable String> ids, @Nullable Boolean all, @Nullable String after) {

    /**
     * Copies the identifiers, keeping a {@code null} entry so the route can refuse it.
     *
     * @param ids   the row identifiers.
     * @param all   whether all rows are asked for.
     * @param after the cursor.
     */
    public EmbeddingReprocessBody {

        if (ids != null) {

            ids = Collections.unmodifiableList(new ArrayList<>(ids));
        }
    }

    /**
     * Returns the row identifiers.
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

    /**
     * Turns the body into the indexer's request.
     *
     * {@snippet :
     *
     * Optional<EmbeddingReprocessRequest> request = body.toRequest();
     * }
     *
     * @return the request, empty for a body that names no rows, a {@code null} identifier, both named and all rows, or
     *         a cursor without all rows.
     */
    public Optional<EmbeddingReprocessRequest> toRequest() {

        final boolean every = Boolean.TRUE.equals(all);
        final List<@Nullable String> named = ids;

        if (every == (named != null)
            || named != null && (named.isEmpty() || named.contains(null))
            || !every && after != null) {

            return Optional.empty();
        }

        if (named == null) {

            return Optional.of(EmbeddingReprocessRequest.all(after));
        }
        return Optional.of(EmbeddingReprocessRequest.ofIds(named.stream().map(Objects::requireNonNull).toList()));
    }
}
