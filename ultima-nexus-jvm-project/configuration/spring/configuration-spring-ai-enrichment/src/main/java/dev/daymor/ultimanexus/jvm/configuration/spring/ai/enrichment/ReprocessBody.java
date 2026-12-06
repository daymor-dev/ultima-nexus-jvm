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
import java.util.Objects;
import java.util.Optional;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;

/**
 * The body of the reprocess route: named rows, or one page of all rows, and whether rows an owner removed the AI value
 * of are redone too.
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/track-tags/reprocess {"ids": ["42"], "includeReverted": false}
 * // POST /api/admin/enrichment/track-tags/reprocess {"all": true, "after": "9001"}
 * ReprocessBody body = new ReprocessBody(List.of("42"), null, null, null);
 * }
 *
 * @param  ids             the identifiers of the rows to redo, absent for an "all rows" page.
 * @param  all             {@code true} for one page of all rows of the source, absent or {@code false} for named rows.
 * @param  after           for all rows, the {@code nextAfter} of the previous answer, absent for the first page.
 * @param  includeReverted {@code true} to redo rows whose AI value was removed by hand too; absent means {@code false}.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record ReprocessBody(
    @Nullable List<@Nullable String> ids, @Nullable Boolean all, @Nullable String after,
    @Nullable Boolean includeReverted) {

    /**
     * Copies the identifiers, keeping a {@code null} entry so the route can refuse it.
     *
     * @param ids             the row identifiers.
     * @param all             whether all rows are asked for.
     * @param after           the cursor.
     * @param includeReverted whether reverted rows are redone.
     */
    public ReprocessBody {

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
     * Turns the body into the engine's request.
     *
     * {@snippet :
     *
     * Optional<ReprocessRequest> request = body.toRequest();
     * }
     *
     * @return the request, empty for a body that names no rows, a {@code null} identifier, both named and all rows,
     *         or a cursor without all rows.
     */
    public Optional<ReprocessRequest> toRequest() {

        final boolean every = Boolean.TRUE.equals(all);
        final List<@Nullable String> named = ids;

        if (every == (named != null)
            || named != null && (named.isEmpty() || named.contains(null))
            || !every && after != null) {

            return Optional.empty();
        }

        ReprocessRequest request = ReprocessRequest.all(after);

        if (named != null) {

            request = ReprocessRequest.ofIds(named.stream().map(Objects::requireNonNull).toList());
        }

        if (Boolean.TRUE.equals(includeReverted)) {

            request = request.includingReverted();
        }
        return Optional.of(request);
    }
}
