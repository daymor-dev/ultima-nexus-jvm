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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * An explicit request to have the AI redo rows, whatever their current value.
 *
 * <p>
 * Either named rows ({@link #ofIds}) or one bounded page of all rows of the source ({@link #all}), never both. A
 * row whose AI value an owner removed by hand is redone only when {@link #includeReverted} is {@code true}, so the
 * removal is never silently undone. The request is the same on the engine, the admin route and the clients.
 * </p>
 *
 * {@snippet :
 *
 * ReprocessRequest named = ReprocessRequest.ofIds(List.of("42", "43"));
 *
 * ReprocessRequest page = ReprocessRequest.all(null).includingReverted();
 * }
 *
 * @param  ids             the identifiers of the rows to redo, {@code null} for an "all rows" page.
 * @param  all             whether this is a page of all rows of the source.
 * @param  after           for an "all rows" page, the identifier the page follows ({@code nextAfter} of the previous
 *                         answer), {@code null} for the first page.
 * @param  includeReverted whether rows whose AI value was removed by hand are redone too.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record ReprocessRequest(
    @Nullable List<String> ids, boolean all, @Nullable String after, boolean includeReverted) {

    /**
     * Checks that exactly one of named rows and "all rows" is asked for, and copies the identifiers.
     *
     * @param ids             the identifiers.
     * @param all             whether all rows are asked for.
     * @param after           the cursor.
     * @param includeReverted whether reverted rows are redone.
     */
    public ReprocessRequest {

        if (all == (ids != null) || (!all && after != null)) {

            throw new IllegalArgumentException(
                "Name the rows to redo, or ask for all rows, and give a cursor only " + "with all rows.");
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
     * ReprocessRequest request = ReprocessRequest.ofIds(List.of("42"));
     * }
     *
     * @param  ids the identifiers; repeated ones count once.
     * @return     the request, reverted rows left alone.
     */
    public static ReprocessRequest ofIds(final List<String> ids) {

        return new ReprocessRequest(ids, false, null, false);
    }

    /**
     * Asks for one page of all rows of the source.
     *
     * {@snippet :
     *
     * ReprocessRequest request = ReprocessRequest.all(previous.nextAfter());
     * }
     *
     * @param  after the identifier the page follows, {@code null} for the first page.
     * @return       the request, reverted rows left alone.
     */
    public static ReprocessRequest all(final @Nullable String after) {

        return new ReprocessRequest(null, true, after, false);
    }

    /**
     * Returns the same request that also redoes the rows whose AI value was removed by hand.
     *
     * {@snippet :
     *
     * ReprocessRequest request = ReprocessRequest.ofIds(List.of("42")).includingReverted();
     * }
     *
     * @return the request with the explicit flag set.
     */
    public ReprocessRequest includingReverted() {

        return new ReprocessRequest(ids, all, after, true);
    }

    /**
     * Tells how a read for this request treats the rows whose AI value was removed by hand.
     *
     * {@snippet :
     *
     * RevertedRows reverted = request.reverted();
     * }
     *
     * @return {@link RevertedRows#INCLUDE} only when the request says so explicitly.
     */
    public RevertedRows reverted() {

        if (includeReverted) {

            return RevertedRows.INCLUDE;
        }
        return RevertedRows.LEAVE_OUT;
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
