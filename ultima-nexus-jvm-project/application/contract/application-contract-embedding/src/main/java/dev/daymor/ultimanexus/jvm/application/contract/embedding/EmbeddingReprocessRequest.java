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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * An explicit request to embed rows again, whatever their vector says.
 *
 * <p>
 * Either named rows ({@link #ofIds}) or one bounded page of all rows of the collection ({@link #all}), never both. The
 * vector is made again even when it is current, which spends embedding requests, so the request is for an operator;
 * a model change needs no such request, the sweep sees the new model's version on its own.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingReprocessRequest named = EmbeddingReprocessRequest.ofIds(List.of("42", "43"));
 *
 * EmbeddingReprocessRequest page = EmbeddingReprocessRequest.all(null);
 * }
 *
 * @param  ids   the identifiers of the rows to embed again, {@code null} for an "all rows" page.
 * @param  all   whether this is a page of all rows of the collection.
 * @param  after for an "all rows" page, the identifier the page follows ({@code nextAfter} of the previous answer),
 *               {@code null} for the first page.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record EmbeddingReprocessRequest(@Nullable List<String> ids, boolean all, @Nullable String after) {

    /**
     * Checks that exactly one of named rows and "all rows" is asked for, and copies the identifiers.
     *
     * @param ids   the identifiers.
     * @param all   whether all rows are asked for.
     * @param after the cursor.
     */
    public EmbeddingReprocessRequest {

        if (all == (ids != null) || !all && after != null) {

            throw new IllegalArgumentException(
                "Name the rows to embed again, or ask for all rows, and give a cursor " + "only with all rows.");
        }

        if (ids != null) {

            ids = Collections.unmodifiableList(new ArrayList<>(ids));
        }
    }

    /**
     * Asks for named rows.
     *
     * {@snippet :
     *
     * EmbeddingReprocessRequest request = EmbeddingReprocessRequest.ofIds(List.of("42"));
     * }
     *
     * @param  ids the identifiers; repeated ones count once.
     * @return     the request.
     */
    public static EmbeddingReprocessRequest ofIds(final List<String> ids) {

        return new EmbeddingReprocessRequest(ids, false, null);
    }

    /**
     * Asks for one page of all rows of the collection.
     *
     * {@snippet :
     *
     * EmbeddingReprocessRequest request = EmbeddingReprocessRequest.all(previous.nextAfter());
     * }
     *
     * @param  after the identifier the page follows, {@code null} for the first page.
     * @return       the request.
     */
    public static EmbeddingReprocessRequest all(final @Nullable String after) {

        return new EmbeddingReprocessRequest(null, true, after);
    }

    /**
     * Returns the identifiers.
     *
     * @return an unmodifiable copy, {@code null} for an "all rows" page.
     */
    @Override
    @SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "The list is an unmodifiable copy.")
    public @Nullable List<String> ids() {

        return ids;
    }
}
