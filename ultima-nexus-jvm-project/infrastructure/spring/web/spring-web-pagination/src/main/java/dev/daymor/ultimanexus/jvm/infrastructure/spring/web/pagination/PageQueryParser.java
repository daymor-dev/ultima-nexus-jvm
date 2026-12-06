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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Direction;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Parses the framework's pagination query parameters into a
 * {@link FindAllQuery}.
 *
 * <p>
 * Reading query parameters is the same job whichever web stack asks for it —
 * only the way the parameters are fetched differs — so the servlet and
 * reactive argument resolvers both delegate here rather than each carrying a
 * copy of the rules. That is what keeps
 * {@code ?page=&size=&sort=&total=&cursor=&after=&before=&expand=} meaning
 * exactly the same thing on both stacks.
 * </p>
 *
 * <p>
 * Supported parameters:
 * </p>
 * <ul>
 * <li>{@code page} — 1-indexed page number; ignored when {@code after} or
 * {@code before} is present.</li>
 * <li>{@code size} — page size, clamped to
 * {@link PaginationProperties#maxSize()}.</li>
 * <li>{@code sort} (repeatable) — {@code field,direction[,ignoreCase]}
 * triplets.</li>
 * <li>{@code total} — whether to compute total-element and total-page
 * counts.</li>
 * <li>{@code cursor=true} — opt into cursor mode for the initial page.
 * Ignored when {@code after} or {@code before} is present.</li>
 * <li>{@code after} / {@code before} — opaque cursor tokens. Mutually
 * exclusive; {@code after} wins.</li>
 * <li>{@code expand} (repeatable, also comma-separated) — dotted
 * relationship paths to fetch eagerly.</li>
 * </ul>
 *
 * {@snippet :
 *
 * FindAllQuery<Item> query = parser.parse(parameters);
 * }
 *
 * @author Malcolm Rozé
 * @see    PaginationProperties
 * @see    CursorEncoder
 * @since  0.9.0
 */
public final class PageQueryParser {

    /** Name of the page-number query parameter. */
    public static final String PAGE_PARAM = "page";

    /** Name of the page-size query parameter. */
    public static final String SIZE_PARAM = "size";

    /** Name of the sort-directive query parameter (repeatable). */
    public static final String SORT_PARAM = "sort";

    /** Name of the totals-toggle query parameter. */
    public static final String TOTAL_PARAM = "total";

    /** Name of the cursor-next query parameter. */
    public static final String AFTER_PARAM = "after";

    /** Name of the cursor-previous query parameter. */
    public static final String BEFORE_PARAM = "before";

    /** Name of the cursor-mode opt-in query parameter. */
    public static final String CURSOR_PARAM = "cursor";

    /** Name of the eager-fetch query parameter (repeatable). */
    public static final String EXPAND_PARAM = "expand";

    /** Comma separator used to split combined {@code ?expand=a,b} values. */
    private static final String COMMA = ",";

    /** Minimum number of tokens in a {@code ?sort=} triplet. */
    private static final int SORT_TRIPLET_MIN_LENGTH = 2;

    /** Token recognised as the descending-direction marker. */
    private static final String DESC_DIRECTION_TOKEN = "desc";

    /** Token recognised as the case-insensitive flag. */
    private static final String IGNORE_CASE_TOKEN = "ignorecase";

    /** Runtime pagination configuration. */
    private final PaginationProperties properties;

    /** Cursor encoder used to decode opaque {@code ?after} / {@code ?before} tokens. */
    private final CursorEncoder cursorEncoder;

    /**
     * Creates a parser using the given runtime configuration and cursor
     * encoder.
     *
     * @param paginationProperties The pagination configuration.
     * @param encoder              The cursor encoder.
     */
    public PageQueryParser(final PaginationProperties paginationProperties, final CursorEncoder encoder) {

        this.properties = Objects.requireNonNull(paginationProperties, "properties");
        this.cursorEncoder = Objects.requireNonNull(encoder, "cursorEncoder");
    }

    /**
     * Parses the query parameters into a {@link FindAllQuery}.
     *
     * @param  parameters The request's query parameters.
     * @param  <T>        The entity type the ordering is bound to.
     * @return            The parsed query.
     */
    public <T> FindAllQuery<T> parse(final PageQueryParameters parameters) {

        final int size = clampSize(parseInt(parameters.first(SIZE_PARAM), properties.defaultSize()));
        final boolean total = parseBoolean(parameters.first(TOTAL_PARAM), properties.defaultRequestTotal());
        final Order<Object> order = parseSort(parameters.all(SORT_PARAM));
        final PageRequest request = resolvePageRequest(parameters, size, total);
        final FetchPlan fetchPlan = parseFetchPlan(parameters.all(EXPAND_PARAM));
        return new FindAllQuery<>(request, order.cast(), fetchPlan);
    }

    /**
     * Returns the {@link FindAllQuery} used when a request carries no
     * parameters at all.
     *
     * @param  <T> The entity type the ordering is bound to.
     * @return     The default query.
     */
    public <T> FindAllQuery<T> defaults() {

        return FindAllQuery.of(PageRequest.ofSize(properties.defaultSize()), Order.unsorted());
    }

    private PageRequest resolvePageRequest(final PageQueryParameters parameters, final int size, final boolean total) {

        final String afterToken = parameters.first(AFTER_PARAM);
        final String beforeToken = parameters.first(BEFORE_PARAM);
        final boolean cursorOptIn = parseBoolean(parameters.first(CURSOR_PARAM), false);
        final PageRequest request;

        if (afterToken != null && !afterToken.isBlank()) {

            request = PageRequest.afterCursor(cursorEncoder.decode(afterToken), PageRequest.FIRST_PAGE, size, total);
        } else if (beforeToken != null && !beforeToken.isBlank()) {

            request = PageRequest.beforeCursor(cursorEncoder.decode(beforeToken), PageRequest.FIRST_PAGE, size, total);
        } else if (cursorOptIn) {

            request = PageRequest.initialCursor(size, total);
        } else {

            request = PageRequest.ofPage(pageNumber(parameters), size, total);
        }
        return request;
    }

    // Refused rather than clamped like the size: a page before the first is a caller counting from
    // zero, and answering it with the first page would hand that caller the same rows again for the
    // page it believes comes next.
    private static long pageNumber(final PageQueryParameters parameters) {

        final long page = parseLong(parameters.first(PAGE_PARAM), PageRequest.FIRST_PAGE);

        if (page < PageRequest.FIRST_PAGE) {

            throw new InvalidInputException(
                "Invalid input: page: pages are numbered from " + PageRequest.FIRST_PAGE + ", was " + page);
        }
        return page;
    }

    private int clampSize(final int requested) {

        if (requested <= 0) {

            return properties.defaultSize();
        }

        if (requested > properties.maxSize()) {

            return properties.maxSize();
        }
        return requested;
    }

    private static FetchPlan parseFetchPlan(final List<String> expandValues) {

        final List<String> paths = new ArrayList<>(expandValues.size());

        for (final String raw: expandValues) {

            if (raw.isBlank()) {

                continue;
            }

            for (final String token: raw.split(COMMA)) {

                final String trimmed = token.trim();

                if (!trimmed.isBlank()) {

                    paths.add(trimmed);
                }
            }
        }

        if (paths.isEmpty()) {

            return FetchPlan.empty();
        }
        return FetchPlan.of(paths);
    }

    private static Order<Object> parseSort(final List<String> sortValues) {

        final List<Sort<? super Object>> sorts = new ArrayList<>(sortValues.size());

        for (final String raw: sortValues) {

            final Sort<Object> sort = parseSingleSort(raw);

            if (sort != null) {

                sorts.add(sort);
            }
        }

        if (sorts.isEmpty()) {

            return Order.unsorted();
        }
        return Order.by(sorts);
    }

    private static @Nullable Sort<Object> parseSingleSort(final @Nullable String raw) {

        if (raw == null || raw.isBlank()) {

            return null;
        }
        final String[] parts = raw.split(COMMA);
        final String property;

        if (parts.length >= SORT_TRIPLET_MIN_LENGTH) {

            property = parts[0].trim();
        } else {

            property = "";
        }
        final Sort<Object> result;

        if (property.isBlank()) {

            result = null;
        } else {

            result = Sort.of(property, parseDirection(parts[1]), parseIgnoreCase(parts));
        }
        return result;
    }

    private static Direction parseDirection(final String raw) {

        if (DESC_DIRECTION_TOKEN.equalsIgnoreCase(raw.trim())) {

            return Direction.DESC;
        }
        return Direction.ASC;
    }

    private static boolean parseIgnoreCase(final String... parts) {

        return parts.length > SORT_TRIPLET_MIN_LENGTH
            && IGNORE_CASE_TOKEN.equalsIgnoreCase(parts[SORT_TRIPLET_MIN_LENGTH].trim());
    }

    private static long parseLong(final @Nullable String raw, final long fallback) {

        if (raw == null || raw.isBlank()) {

            return fallback;
        }

        try {

            return Long.parseLong(raw);
        } catch (final NumberFormatException ignored) {

            return fallback;
        }
    }

    private static int parseInt(final @Nullable String raw, final int fallback) {

        if (raw == null || raw.isBlank()) {

            return fallback;
        }

        try {

            return Integer.parseInt(raw);
        } catch (final NumberFormatException ignored) {

            return fallback;
        }
    }

    private static boolean parseBoolean(final @Nullable String raw, final boolean fallback) {

        if (raw == null || raw.isBlank()) {

            return fallback;
        }
        return Boolean.parseBoolean(raw);
    }
}
