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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.Optional;

/**
 * Offset-mode {@link PageRequest} identifying a page by its
 * 1-indexed page number and page size.
 *
 * <p>
 * Construct via {@link PageRequest#ofPage(long)},
 * {@link PageRequest#ofPage(long, int, boolean)}, or
 * {@link PageRequest#ofSize(int)} rather than the canonical
 * constructor.
 * </p>
 *
 * {@snippet :
 *
 * PageRequest req = PageRequest.ofPage(2, 50, true);
 * }
 *
 * @param  page         The 1-indexed page number.
 * @param  size         The page size (must be &gt; 0).
 * @param  requestTotal {@code true} to populate totals on the
 *                      response {@link Page}.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record OffsetPageRequest(long page, int size, boolean requestTotal) implements PageRequest {

    /**
     * Canonical constructor validating page and size bounds.
     */
    public OffsetPageRequest {

        if (page < FIRST_PAGE) {

            throw new IllegalArgumentException("page must be >= " + FIRST_PAGE + ", was " + page);
        }

        if (size <= 0) {

            throw new IllegalArgumentException("size must be > 0, was " + size);
        }
    }

    @Override
    public Mode mode() {

        return Mode.OFFSET;
    }

    @Override
    public Optional<Cursor> cursor() {

        return Optional.empty();
    }

    @Override
    public PageRequest size(final int maxPageSize) {

        return new OffsetPageRequest(page, maxPageSize, requestTotal);
    }

    @Override
    public PageRequest withTotal() {

        if (requestTotal) {

            return this;
        }
        return new OffsetPageRequest(page, size, true);
    }

    @Override
    public PageRequest withoutTotal() {

        if (requestTotal) {

            return new OffsetPageRequest(page, size, false);
        }
        return this;
    }

    /**
     * Returns the 0-indexed offset this request resolves to,
     * computed as {@code (page - 1) * size}. Useful for adapters
     * bridging to libraries that use 0-indexed page numbers
     * (e.g. Spring Data {@code Pageable}).
     *
     * @return The 0-indexed row offset.
     */
    public long offset() {

        return (page - FIRST_PAGE) * size;
    }

    /**
     * Returns the 0-indexed page number this request resolves to.
     * Useful for adapters bridging to libraries that use
     * 0-indexed page numbers.
     *
     * @return {@code page - 1}, always &ge; 0.
     */
    public long zeroIndexedPage() {

        return page - FIRST_PAGE;
    }
}
