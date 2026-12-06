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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.io.Serializable;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Streams every row matching a query by walking one page at a time.
 *
 * <p>
 * The blocking read side exposes results a page at a time, so a document
 * covering an entire result set is produced by fetching the first page,
 * writing its rows, then fetching the next and repeating until the source
 * reports no further page. Memory is bounded by a single page rather than
 * by the size of the result set, which is what allows a large document to
 * be written without loading it all first.
 * </p>
 *
 * <p>
 * The trade-off is that the export issues one query per page instead of
 * one query overall. When the query pages by offset, rows inserted or
 * deleted between two page fetches shift the offsets underneath the walk,
 * so a row may be repeated or skipped; a keyset-paged query anchors each
 * page to the previous page's last row and does not drift that way. Prefer
 * a keyset-paged query for an export that must be internally consistent.
 * </p>
 *
 * {@snippet :
 * PagedExportRows<UUID, Company> rows
 *     = new PagedExportRows<>(companyRepository, query, company -> property -> switch (property) {
 *
 *         case "name" -> company.getName();
 *         default -> null;
 *     });
 *
 * exportPort.write(columns, rows.iterator(), outputStream);
 * }
 *
 * @param  <I> The entity identifier type.
 * @param  <M> The entity type being exported.
 * @author     Malcolm Rozé
 * @see        ExportPort
 * @since      0.9.0
 */
public class PagedExportRows<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    implements Iterable<ExportRow> {

    /** The paged read side supplying the rows. */
    private final OutputPortFindAll<I, M> source;

    /** The query whose filter, sort and fetch plan the export reproduces. */
    private final FindAllQuery<M> query;

    /** Adapts each entity to the row contract. */
    private final Function<M, ExportRow> rowMapper;

    /** The greatest number of rows to write, or non-positive for no ceiling. */
    private final long maxRows;

    /**
     * Creates a row source walking the pages produced by the given query,
     * with no ceiling on the number of rows written.
     *
     * {@snippet :
     *
     * PagedExportRows<UUID, Company> rows = new PagedExportRows<>(repository, query, mapper);
     * }
     *
     * @param outputPortFindAll The paged read side supplying the rows.
     * @param findAllQuery      The query whose filter, sort and fetch plan
     *                          the export reproduces.
     * @param exportRowMapper   Adapts each entity to the row contract.
     */
    public PagedExportRows(
        final OutputPortFindAll<I, M> outputPortFindAll, final FindAllQuery<M> findAllQuery,
        final Function<M, ExportRow> exportRowMapper) {

        this(outputPortFindAll, findAllQuery, exportRowMapper, -1);
    }

    /**
     * Creates a row source that stops after {@code rowCeiling} rows.
     *
     * <p>
     * The ceiling bounds the work a single download can ask of the
     * database: the walk stops once it has yielded that many rows, leaving
     * the remaining pages unfetched. A non-positive ceiling means the
     * export runs to the end of the result set.
     * </p>
     *
     * {@snippet :
     *
     * PagedExportRows<UUID, Company> rows = new PagedExportRows<>(repository, query, mapper, 10_000);
     * }
     *
     * @param outputPortFindAll The paged read side supplying the rows.
     * @param findAllQuery      The query whose filter, sort and fetch plan
     *                          the export reproduces.
     * @param exportRowMapper   Adapts each entity to the row contract.
     * @param rowCeiling        The greatest number of rows to write, or a
     *                          non-positive value for no ceiling.
     */
    public PagedExportRows(
        final OutputPortFindAll<I, M> outputPortFindAll, final FindAllQuery<M> findAllQuery,
        final Function<M, ExportRow> exportRowMapper, final long rowCeiling) {

        this.source = Objects.requireNonNull(outputPortFindAll, "outputPortFindAll");
        this.query = Objects.requireNonNull(findAllQuery, "findAllQuery");
        this.rowMapper = Objects.requireNonNull(exportRowMapper, "exportRowMapper");
        this.maxRows = rowCeiling;
    }

    /**
     * Returns an iterator fetching each page only when its first row is
     * requested.
     *
     * {@snippet :
     *
     * Iterator<ExportRow> iterator = rows.iterator();
     * }
     *
     * @return A lazy iterator over every matching row.
     */
    @Override
    public Iterator<ExportRow> iterator() {

        return new PageWalkingIterator();
    }

    /**
     * Walks the pages of the query, fetching each one only when its first
     * row is requested.
     */
    private final class PageWalkingIterator implements Iterator<ExportRow> {

        /** The query fetching the page that has not been read yet. */
        private FindAllQuery<M> nextQuery = query;

        /** The rows of the page currently being read. */
        private List<M> buffer = List.of();

        /** The position of the next row to return within the buffer. */
        private int cursor;

        /** Whether the source reported that no further page follows. */
        private boolean exhausted;

        /** How many rows have been yielded so far. */
        private long written;

        @Override
        public boolean hasNext() {

            if (maxRows > 0 && written >= maxRows) {

                return false;
            }

            while (cursor >= buffer.size() && !exhausted) {

                advance();
            }

            return cursor < buffer.size();
        }

        @Override
        public ExportRow next() {

            if (!hasNext()) {

                throw new NoSuchElementException("No further export rows are available.");
            }

            final M entity = buffer.get(cursor);
            cursor++;
            written++;
            return rowMapper.apply(entity);
        }

        private void advance() {

            final Page<M> page = source.findAll(nextQuery);
            buffer = page.content();
            cursor = 0;

            if (page.hasNext()) {

                nextQuery = new FindAllQuery<>(page.nextPageRequest(), nextQuery.order(), nextQuery.fetchPlan());
            } else {

                exhausted = true;
            }
        }
    }
}
