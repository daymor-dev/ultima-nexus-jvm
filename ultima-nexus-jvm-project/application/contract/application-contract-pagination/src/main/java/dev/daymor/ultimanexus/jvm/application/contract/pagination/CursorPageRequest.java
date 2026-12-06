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

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Cursor-mode {@link PageRequest} identifying a page by the key
 * values of a boundary row, or the initial cursor page when
 * {@code boundary} is {@code null}.
 *
 * <p>
 * Construct via {@link PageRequest#afterCursor(Cursor, long, int, boolean)} /
 * {@link PageRequest#beforeCursor(Cursor, long, int, boolean)} for
 * subsequent pages, or
 * {@link PageRequest#initialCursor(int, boolean)} for the very
 * first cursor-mode page (where the persistence backend chooses
 * the initial position — typically the first row in the requested
 * sort order).
 * </p>
 *
 * {@snippet :
 *
 * PageRequest first = PageRequest.initialCursor(20, true);
 *
 * PageRequest next = PageRequest.afterCursor(cursor, 1, 20, true);
 * }
 *
 * @param  page         The 1-indexed logical page number relative
 *                      to the cursor anchor.
 * @param  size         The page size (must be &gt; 0).
 * @param  requestTotal {@code true} to populate totals on the
 *                      response.
 * @param  mode         The cursor direction; must be
 *                      {@link Mode#CURSOR_NEXT} or
 *                      {@link Mode#CURSOR_PREVIOUS}.
 * @param  boundary     The cursor bounding this request, or
 *                      {@code null} for the initial
 *                      cursor-mode page.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record CursorPageRequest(long page, int size, boolean requestTotal, Mode mode, @Nullable Cursor boundary)
    implements PageRequest {

    /**
     * Canonical constructor validating all fields.
     */
    public CursorPageRequest {

        if (page < FIRST_PAGE) {

            throw new IllegalArgumentException("page must be >= " + FIRST_PAGE + ", was " + page);
        }

        if (size <= 0) {

            throw new IllegalArgumentException("size must be > 0, was " + size);
        }
        Objects.requireNonNull(mode, "mode");

        if (mode == Mode.OFFSET) {

            throw new IllegalArgumentException("CursorPageRequest requires a cursor mode, not OFFSET");
        }
    }

    @Override
    public Optional<Cursor> cursor() {

        return Optional.ofNullable(boundary);
    }

    @Override
    public PageRequest size(final int maxPageSize) {

        return new CursorPageRequest(page, maxPageSize, requestTotal, mode, boundary);
    }

    @Override
    public PageRequest withTotal() {

        if (requestTotal) {

            return this;
        }
        return new CursorPageRequest(page, size, true, mode, boundary);
    }

    @Override
    public PageRequest withoutTotal() {

        if (requestTotal) {

            return new CursorPageRequest(page, size, false, mode, boundary);
        }
        return this;
    }
}
