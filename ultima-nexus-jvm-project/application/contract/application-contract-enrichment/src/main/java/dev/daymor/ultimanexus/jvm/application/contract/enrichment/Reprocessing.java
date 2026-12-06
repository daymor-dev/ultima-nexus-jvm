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

import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * What a source offers so the AI can redo rows that already have a value.
 *
 * <p>
 * The sweep and the enqueue by identifier skip a row whose value is current: that mark belongs to the application,
 * and only the application can read rows whatever it says. This is that read. A row an owner took the AI value away
 * from by hand (a "reverted" mark, however the application models it) is never offered unless the caller says so
 * explicitly, so an owner's removal is not silently undone; the flag is passed on every call and the source decides
 * what "reverted" means for its rows.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TrackFacts> rows = reprocessing.rows(List.of("42"), RevertedRows.LEAVE_OUT);
 * }
 *
 * @param  <I> the row type of the source.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface Reprocessing<I> {

    /**
     * Reads the rows with the given identifiers whatever their state: a row with a current value, a row in a rejection
     * cool-off, a row never handled. A row that does not exist is left out.
     *
     * {@snippet :
     *
     * Flow.Publisher<TrackFacts> rows = reprocessing.rows(List.of("1", "2"), RevertedRows.LEAVE_OUT);
     * }
     *
     * @param  ids      the identifiers of a queued batch or request.
     * @param  reverted whether a row whose AI value was removed by hand is read too; leaves it out by
     *                  default.
     * @return          the rows.
     */
    Flow.Publisher<I> rows(List<String> ids, RevertedRows reverted);

    /**
     * Reads the identifiers of the rows of the source, whatever their state, in ascending order after a cursor.
     *
     * <p>
     * It lets "redo all rows of the source" go through a bounded page at a time: the caller continues from the last
     * identifier of the page.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<String> page = reprocessing.ids(null, 500, RevertedRows.LEAVE_OUT);
     * }
     *
     * @param  after    the identifier the page follows, {@code null} for the first page.
     * @param  limit    the most identifiers to emit.
     * @param  reverted whether rows whose AI value was removed by hand are listed too.
     * @return          the identifiers, ascending, each matching {@code [A-Za-z0-9._:@-]{1,100}}.
     */
    Flow.Publisher<String> ids(@Nullable String after, int limit, RevertedRows reverted);
}
